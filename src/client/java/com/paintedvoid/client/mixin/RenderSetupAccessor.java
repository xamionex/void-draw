package com.paintedvoid.client.mixin;

import net.minecraft.client.renderer.rendertype.RenderSetup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(RenderSetup.class)
public interface RenderSetupAccessor {
    /** The values aren't public, see TextureBindingAccessor. */
    @Accessor("textures")
    Map<String, ?> paintedvoid$textures();
}
