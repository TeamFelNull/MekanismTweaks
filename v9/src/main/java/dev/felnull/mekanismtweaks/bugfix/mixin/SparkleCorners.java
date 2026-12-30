package dev.felnull.mekanismtweaks.bugfix.mixin;

import mekanism.client.SparkleAnimation;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = SparkleAnimation.class, remap = false)
public interface SparkleCorners {

    @Accessor("corner1") BlockPos getCorner1();

    @Accessor("corner2") BlockPos getCorner2();

}
