package com.paintedvoid.test.mixin;

import net.minecraft.client.KeyboardHandler;
//? if >=1.21.9
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(KeyboardHandler.class)
public interface KeyboardHandlerInvoker {
    //? if >=1.21.9
    @Invoker void invokeKeyPress(long window, int action, KeyEvent event);
}
