plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "26.4.1"

stonecutter handlers { inherit("java", "glsl") }

// The source is written for the newest Minecraft. What only has another name in older versions is renamed here, and everything else is in the compat package.
// Only names that can't mean anything else belong here, because the whole text of every file is searched.
stonecutter parameters {
    fun since(version: String, vararg names: Pair<String, String>) = replacements.string(current.parsed >= version) {
        for ((old, new) in names) replace(old, new)
    }

    since("1.21.2",
        "MobSpawnType" to "EntitySpawnReason",
        "SheepFurLayer" to "SheepWoolLayer",
        "WardenEmissiveLayer" to "LivingEntityEmissiveLayer",
    )
    replacements.regex(current.parsed >= "1.21.2") {
        replace("(?!)" to "", """\bDirection\.getApproximateNearest\(""" to "Direction.getNearest(")
    }
    since("1.21.5",
        ".moveTo(" to ".snapTo(",
        "com.mojang.blaze3d.platform.GlStateManager;" to "com.mojang.blaze3d.opengl.GlStateManager;",
        "MobEffects.MOVEMENT_SPEED" to "MobEffects.SPEED",
        "entity.animal.Sheep;" to "entity.animal.sheep.Sheep;",
        "entity.animal.Wolf;" to "entity.animal.wolf.Wolf;",
    )
    replacements.regex(current.parsed >= "1.21.5") {
        replace("""\bMobEffects\.JUMP\b""" to "MobEffects.JUMP_BOOST", """\bMobEffects\.JUMP_BOOST\b""" to "MobEffects.JUMP")
    }
    since("1.21.9",
        "com.paintedvoid.client.compat.InputWithModifiers;" to "net.minecraft.client.input.InputWithModifiers;",
        "com.paintedvoid.client.compat.KeyEvent;" to "net.minecraft.client.input.KeyEvent;",
        "com.paintedvoid.client.compat.MouseButtonEvent;" to "net.minecraft.client.input.MouseButtonEvent;",
    )
    // models are drawn right away before this version, and the place to draw them has another type
    replacements.regex(current.parsed >= "1.21.9") {
        replace("(?!)" to "", """\b(?:Ordered)?SubmitNodeCollector\b""" to "MultiBufferSource")
    }
    replacements.regex(current.parsed >= "1.21.4") {
        replace("(?!)" to "", """\bclient([./])resources[./]model[./]EquipmentClientInfo\b""" to "world$1item$1equipment$1EquipmentModel")
        replace("(?!)" to "", """(?<![./])\bEquipmentClientInfo\b""" to "EquipmentModel")
        replace("(?!)" to "", """\bResourceKey<EquipmentAsset>""" to "ResourceLocation")
    }
    since("1.21.11",
        "org.jetbrains.annotations.Nullable" to "org.jspecify.annotations.Nullable",
        "ResourceLocation" to "Identifier",
        "net.minecraft.Util;" to "net.minecraft.util.Util;",
        ".hasImpulse" to ".needsSync",
        ".canInteractWithEntity(" to ".isWithinEntityInteractionRange(",
        "entity.animal.Cat;" to "entity.animal.feline.Cat;",
        "entity.animal.TropicalFish;" to "entity.animal.fish.TropicalFish;",
        "entity.animal.horse." to "entity.animal.equine.",
        "entity.animal.coppergolem." to "entity.animal.golem.",
        "entity.projectile.Arrow;" to "entity.projectile.arrow.Arrow;",
        "entity.vehicle.AbstractBoat;" to "entity.vehicle.boat.AbstractBoat;",
        "entity/vehicle/AbstractBoat;" to "entity/vehicle/boat/AbstractBoat;",
    )
    since("26.1",
        "PayloadTypeRegistry.playS2C()" to "PayloadTypeRegistry.clientboundPlay()",
        "PayloadTypeRegistry.playC2S()" to "PayloadTypeRegistry.serverboundPlay()",
        "ServerEntityWorldChangeEvents" to "ServerEntityLevelChangeEvents",
        "AFTER_PLAYER_CHANGE_WORLD" to "AFTER_PLAYER_CHANGE_LEVEL",
        "client.keybinding.v1.KeyBindingHelper" to "client.keymapping.v1.KeyMappingHelper",
        "KeyBindingHelper.registerKeyBinding(" to "KeyMappingHelper.registerKeyMapping(",
        "net.minecraft.client.gui.render.state." to "net.minecraft.client.renderer.state.gui.",
        ".submitGuiElement(" to ".addGuiElement(",
        ".getTags()" to ".entityTags()",
        ".submitPicturesInPictureState(" to ".addPicturesInPictureState(",
        "DefaultVertexFormat.NEW_ENTITY" to "DefaultVertexFormat.ENTITY",
        "net.fabricmc.fabric.api.renderer.v1." to "net.fabricmc.fabric.api.client.renderer.v1.",
        "net.minecraft.client.renderer.block.model.BakedQuad;" to "net.minecraft.client.resources.model.geometry.BakedQuad;",
        "net.minecraft.client.renderer.block.model.SimpleModelWrapper;" to "net.minecraft.client.resources.model.SimpleModelWrapper;",
        "net.minecraft.client.resources.model.QuadCollection;" to "net.minecraft.client.resources.model.geometry.QuadCollection;",
        "BlockModelPart" to "BlockStateModelPart",
        "net.minecraft.world.level.BlockAndTintGetter;" to "net.minecraft.client.renderer.block.BlockAndTintGetter;",
    )
    replacements.regex(current.parsed >= "1.21.11") {
        replace("(?!)" to "", """(?:rendertype[./])?\bRenderTypes?\b""" to "RenderType")
        replace("(?!)" to "", """\bclient([./])model[./](?:object|monster)[./]\w+[./]""" to "client$1model$1")
    }
    replacements.regex(current.parsed >= "26.1") {
        replace("""\bGuiGraphics\b""" to "GuiGraphicsExtractor", """\bGuiGraphicsExtractor\b""" to "GuiGraphics")
        replace("(?!)" to "", """\brenderer([./])block[./]dispatch[./]""" to "renderer$1block$1model$1")
        replace("(?!)" to "", """\brenderer([./])state[./]level[./]""" to "renderer$1state$1")
        replace("(?!)" to "", """(?:sprite\.)?\bSpriteId\b""" to "Material")
        replace("(?!)" to "", """(?:sprite\.)?\bSpriteGetter\b""" to "MaterialSet")
    }
    since("26.2",
        "applyInstantenousEffect" to "applyInstantaneousEffect",
    )
    // the class with all entities was split off from EntityType, which still exists
    replacements.regex(current.parsed >= "26.2") {
        replace("""\bEntityType\.([A-Z][A-Z_]+)\b""" to "EntityTypes.$1", """\bEntityTypes\.([A-Z][A-Z_]+)\b""" to "EntityType.$1")
        replace("(?!)" to "", """\.EntityTypes;""" to ".EntityType;")
    }
    since("26.3",
        ".invulnerableTime" to ".damageCooldownTime",
        "InputConstants.Type.KEYSYM" to "InputConstants.Type.KEYBOARD",
        ".mulPose(Axis." to ".rotate(Axis.",
        "com.mojang.blaze3d.pipeline.BindGroupLayout;" to "com.mojang.renderpearl.api.pipeline.BindGroupLayout;",
        "com.mojang.blaze3d.pipeline.BlendFunction;" to "com.mojang.renderpearl.api.pipeline.BlendFunction;",
        "com/mojang/blaze3d/pipeline/ColorTargetState;" to "com/mojang/renderpearl/api/pipeline/ColorTargetState;",
        "com.mojang.blaze3d.pipeline.ColorTargetState;" to "com.mojang.renderpearl.api.pipeline.ColorTargetState;",
        "com.mojang.blaze3d.pipeline.DepthStencilState;" to "com.mojang.renderpearl.api.pipeline.DepthStencilState;",
        "com.mojang.blaze3d.PrimitiveTopology;" to "com.mojang.renderpearl.api.pipeline.PrimitiveTopology;",
        "com.mojang.blaze3d.shaders.UniformType;" to "com.mojang.renderpearl.api.pipeline.UniformType;",
        "com.mojang.blaze3d.buffers." to "com.mojang.renderpearl.api.buffers.",
        "com.mojang.blaze3d.systems.RenderPass;" to "com.mojang.renderpearl.api.commands.RenderPass;",
        "com.mojang.blaze3d.textures." to "com.mojang.renderpearl.api.textures.",
    )
    // shaders, where the numbers are only needed for Vulkan
    replacements.regex(current.parsed >= "26.3") {
        replace("#moj_import <" to "#include <", "#include <" to "#moj_import <")
        replace("(?!)" to "", """layout\(location = \d+\) (in|out)\b""" to "$1")
        replace("(?!)" to "", "#version 460 core" to "#version 330 core")
    }
    // only this version has them somewhere else
    replacements.string(current.parsed >= "26.3" && current.parsed < "26.4") {
        replace("com.mojang.blaze3d.vertex.VertexFormat;", "com.mojang.renderpearl.api.vertex.VertexFormat;")
        replace("com.mojang.blaze3d.pipeline.RenderPipeline", "com.mojang.renderpearl.api.pipeline.RenderPipeline")
        replace("com/mojang/blaze3d/pipeline/RenderPipeline", "com/mojang/renderpearl/api/pipeline/RenderPipeline")
    }
    since("26.4",
        "com.mojang.brigadier.arguments.IntegerArgumentType" to "net.minecraft.commands.arguments.IntegerArgument",
        "IntegerArgumentType." to "IntegerArgument.",
        "com.mojang.brigadier.arguments.BoolArgumentType" to "net.minecraft.commands.arguments.BooleanArgument",
        "BoolArgumentType." to "BooleanArgument.",
        "net.minecraft.client.renderer.RenderPipelines;" to "net.minecraft.client.renderer.pipeline.RenderPipelines;",
    )
}
