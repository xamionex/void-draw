package com.paintedvoid.client.mixin;

import com.paintedvoid.client.PaintFlag;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Block.class)
public class PaintFlagBlockMixin implements PaintFlag {
    @Unique private volatile boolean paintedvoid$painted;

    @Override public boolean paintedvoid$isPainted() { return paintedvoid$painted; }
    @Override public void paintedvoid$setPainted(boolean painted) { paintedvoid$painted = painted; }
}
