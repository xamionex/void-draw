package com.paintedvoid.client;

import com.paintedvoid.PaintedVoid;
import net.minecraft.client.Minecraft;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;
import org.spongepowered.asm.util.Annotations;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/** Other mods can change with every update. The game still starts if something of them that we hook into is gone, and the log says what's missing. */
public final class OtherModHooks implements IMixinConfigPlugin {
    /** Their classes are loaded by then. */
    private static final int TICKS = 100;
    /** What Mixin calls the methods that are hooked in, like "handler$abc000$paintedvoid$name". */
    private static final Pattern HOOK = Pattern.compile("\\w+\\$[a-z]{3}\\d{3}\\$paintedvoid\\$.*");

    /** The classes with our hooks that weren't looked at yet. */
    private static final Map<String, ClassNode> CHANGED = new ConcurrentHashMap<>();
    /** Others can also have hooks that are meant to be missing in some versions. */
    private static final Set<String> MIXINS = ConcurrentHashMap.newKeySet();

    @Override
    public void postApply(String target, ClassNode changed, String mixin, IMixinInfo info) {
        MIXINS.add(mixin);
        CHANGED.put(target, changed);
    }

    /** Not right after they were changed, because some hooks are only put in at the very end. */
    static void tick(Minecraft client) {
        if (CHANGED.isEmpty() || client.player == null || client.player.tickCount < TICKS) return;
        for (String target : CHANGED.keySet()) {
            Set<String> missing = missing(CHANGED.remove(target));
            if (!missing.isEmpty()) PaintedVoid.LOGGER.warn("Some things can look wrong, because Void Paint doesn't know this version of {}: {}", target, missing);
        }
    }

    private static Set<String> missing(ClassNode changed) {
        Set<String> hooks = new HashSet<>();
        for (MethodNode m : changed.methods) if (HOOK.matcher(m.name).matches() && MIXINS.contains(mixinOf(m))) hooks.add(m.name);
        for (MethodNode m : changed.methods)
            for (AbstractInsnNode i : m.instructions) if (i instanceof MethodInsnNode call && call.owner.equals(changed.name)) hooks.remove(call.name);
        return hooks;
    }

    private static String mixinOf(MethodNode method) {
        AnnotationNode merged = Annotations.getVisible(method, MixinMerged.class);
        return merged == null ? "" : Annotations.getValue(merged, "mixin", "");
    }

    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() { return null; }

    @Override
    public boolean shouldApplyMixin(String target, String mixin) { return true; }

    @Override
    public void acceptTargets(Set<String> ours, Set<String> others) {}

    @Override
    public List<String> getMixins() { return null; }

    @Override
    public void preApply(String target, ClassNode changed, String mixin, IMixinInfo info) {}
}
