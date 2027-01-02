import java.nio.file.FileSystems
import java.nio.file.Files
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.readText
import kotlin.io.path.writeText

plugins {
    id("dev.kikugie.loom-back-compat")
}

val minecraft = sc.current.version
val java = if (sc.current.parsed >= "26.1") 25 else 21
val modId = property("mod_id") as String

version = "${property("mod_version")}+$minecraft"
group = property("maven_group") as String
base.archivesName = property("archives_base_name") as String

repositories {
    maven("https://maven.terraformersmc.com/") {
        name = "Terraformers"
        content { includeGroup("com.terraformersmc") }
    }
    maven("https://maven.maxhenkel.de/repository/public") {
        name = "Simple Voice Chat"
        content { includeGroup("de.maxhenkel.voicechat") }
    }
}

loom {
    splitEnvironmentSourceSets()
    mods.register(modId) {
        sourceSet(sourceSets["main"])
        sourceSet(sourceSets["client"])
    }
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraft")
    loomx.applyMojangMappings()
    modImplementation("net.fabricmc:fabric-loader:${sc.properties["deps.fabric_loader"]}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${sc.properties["deps.fabric_api"]}")
    // the oldest loaders for it only have a version that can't wrap methods
    if (minecraft == "1.21.1") include("io.github.llamalad7:mixinextras-fabric:0.5.0")
    // optional for players, its list of mods opens our options
    add(if (java == 25) "clientCompileOnly" else "modClientCompileOnly", "com.terraformersmc:modmenu:${sc.properties["deps.modmenu"]}") { isTransitive = false }
    // the same one for all versions
    findProperty("voicechat_api_version")?.let { "compileOnly"("de.maxhenkel.voicechat:voicechat-api:$it") { isTransitive = false } }
}

extensions.configure<JavaPluginExtension> {
    toolchain.languageVersion = JavaLanguageVersion.of(java)
}

tasks.withType<JavaCompile>().configureEach { options.release = java }

tasks.withType<ProcessResources>().configureEach {
    // the oldest one that works, and some mods need a newer one than the others
    val fabricApi = (findProperty("fabric_api_$minecraft") ?: sc.properties["minecraft.fabric_api"]).toString()
    val values = mapOf("version" to version.toString(), "minecraft" to sc.properties["minecraft.range"], "loader" to sc.properties["minecraft.loader"], "fabric_api" to fabricApi, "java" to java.toString())
    inputs.properties(values)
    filesMatching(listOf("fabric.mod.json", "*.mixins.json")) { expand(values) }
    // before 26.3, the game also includes files where that's commented out, and can't load any resources if one is missing
    filesMatching("**/shaders/**") { filter { if (it.startsWith("//#")) "" else it } }
}

// what belongs to one version has to stay in the places that are made for it
val checkConditions by tasks.registering {
    val places = rootProject.fileTree("src") {
        include("**/*.java")
        exclude("**/compat/**", "**/mixin/**")
    }
    inputs.files(places)
    doLast {
        val wrong = places.filter { Regex("""//\?|/\*\?""").containsMatchIn(it.readText()) }
        if (!wrong.isEmpty) throw GradleException("Only the compat package and the mixins can check the version of Minecraft: ${wrong.joinToString { it.name }}")
    }
}
tasks.named("compileJava") { dependsOn(checkConditions) }

fabricApi {
    configureTests {
        createSourceSet = true
        modId = "${property("mod_id")}-test"
        enableGameTests = false
        enableClientGameTests = true
        eula = true
    }
}
// what a normal game needs to run the tests, in the folder testMods
val testJar by tasks.registering(Jar::class) {
    from(sourceSets["gametest"].output)
    archiveClassifier = "gametest"
    destinationDirectory = layout.buildDirectory.dir("tmp")
}
val testJarForGame: TaskProvider<out org.gradle.jvm.tasks.Jar> = if (java == 25) testJar else tasks.register<net.fabricmc.loom.task.RemapJarTask>("remapTestJar") {
    inputFile = testJar.flatMap { it.archiveFile }
    classpath.from(sourceSets["gametest"].compileClasspath)
    archiveClassifier = "gametest-remapped"
    destinationDirectory = layout.buildDirectory.dir("tmp")
}
val testTool = configurations.detachedConfiguration(
    if (sc.current.parsed >= "1.21.4") dependencies.create(fabricApi.module("fabric-client-gametest-api-v1", sc.properties["deps.fabric_api"]))
    else dependencies.create(files(layout.buildDirectory.file("tmp/fabric-client-gametest-api-v1-4.1.1.jar")))
).apply { isTransitive = false }
tasks.register<Sync>("testMods") {
    from(testJarForGame, testTool)
    into(layout.buildDirectory.dir("testMods"))
}
findProperty("voicechat_api_version")?.let { dependencies { "gametestCompileOnly"("de.maxhenkel.voicechat:voicechat-api:$it") { isTransitive = false } } }
// the tests have a second player who isn't really connected, which the older ones can't keep track of
if (sc.current.parsed < "26.1") loom.runs.named("clientGameTest") { property("fabric.client.gametest.disableNetworkSynchronizer", "true") }
// Fabric has the client game tests from 1.21.4 on. Older versions don't have everything that they change in the game, but what's missing isn't needed.
if (sc.current.parsed < "1.21.4") {
    val original = configurations.detachedConfiguration(dependencies.create("net.fabricmc.fabric-api:fabric-client-gametest-api-v1:4.1.1+6816ccd404") { (this as ModuleDependency).isTransitive = false }).singleFile
    val tool = layout.buildDirectory.file("tmp/fabric-client-gametest-api-v1-4.1.1.jar").get().asFile
    if (!tool.exists()) {
        tool.parentFile.mkdirs()
        original.copyTo(tool)
        FileSystems.newFileSystem(tool.toPath()).use { jar ->
            val mixins = jar.getPath("fabric-client-gametest-api-v1.mixins.json")
            mixins.writeText(mixins.readText().replace("\"defaultRequire\": 1", "\"defaultRequire\": 0"))
            // the loader of a normal game checks it, and the file isn't the same anymore
            jar.getPath("META-INF").listDirectoryEntries("FABRIC*").forEach { Files.delete(it) }
        }
    }
    dependencies { "modGametestImplementation"(files(tool)) }
}
