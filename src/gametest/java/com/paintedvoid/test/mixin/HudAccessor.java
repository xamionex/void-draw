package com.paintedvoid.test.mixin;

//? if <26.2
/*import net.minecraft.client.gui.Gui;*/
//? if >=26.2
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

//? if >=26.2 {
@Mixin(Hud.class)
//?} else
/*@Mixin(Gui.class)*/
public interface HudAccessor {
    @Accessor Component getOverlayMessageString();
}
