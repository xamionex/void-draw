package com.paintedvoid.client.mixin;

//? if >=1.21.2
import com.paintedvoid.client.compat.MobStates;
//? if >=1.21.2 {
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
//?} else
/*import net.minecraft.client.Minecraft;*/
import org.spongepowered.asm.mixin.Mixin;
//? if >=1.21.2
import org.spongepowered.asm.mixin.Unique;

/** Remembers whose painting a mob has, because the mob itself isn't there anymore when it's drawn. Before 1.21.2 it is. */
//? if >=1.21.2 {
@Mixin(EntityRenderState.class)
public class EntityRenderStateMixin implements MobStates.HasKey {
    @Unique
    private Identifier paintedvoid$key;

    @Override
    public Identifier paintedvoid$getKey() { return paintedvoid$key; }

    @Override
    public void paintedvoid$setKey(Identifier key) { paintedvoid$key = key; }
}
//?} else {
/*@Mixin(Minecraft.class)
public class EntityRenderStateMixin {}
*///?}
