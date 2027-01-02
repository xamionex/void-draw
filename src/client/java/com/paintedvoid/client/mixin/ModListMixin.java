package com.paintedvoid.client.mixin;

//? if <1.21.9
/*import com.paintedvoid.client.compat.ModList;*/
import net.minecraft.client.gui.components.AbstractSelectionList;
import org.spongepowered.asm.mixin.Mixin;
//? if <1.21.9 {
/*import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}

/** Before 1.21.9 the game thinks that all rows of a list have the same height, and nothing can change that from outside. */
@Mixin(AbstractSelectionList.class)
public abstract class ModListMixin {
    //? if <1.21.9 {
    /*@Inject(method = "getEntryAtPosition", at = @At("HEAD"), cancellable = true)
    private void paintedvoid$rowAt(double x, double y, CallbackInfoReturnable<Object> cir) {
        if ((Object) this instanceof ModList<?> list) cir.setReturnValue(list.rowAt(x, y));
    }
    *///?}
}
