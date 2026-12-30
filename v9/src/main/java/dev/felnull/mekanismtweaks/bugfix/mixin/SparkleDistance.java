package dev.felnull.mekanismtweaks.bugfix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import mekanism.client.ClientProxy;
import mekanism.client.SparkleAnimation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = ClientProxy.class, remap = false)
class SparkleDistance {

    @WrapOperation(method = "doSparkle", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/BlockPos;distanceSq(Lnet/minecraft/util/math/Vec3i;)D", remap = true))
    private double distanceToBounds(BlockPos instance, Vec3i to, Operation<Double> original, @Local(argsOnly = true) SparkleAnimation anim) {
        SparkleCorners bounds = (SparkleCorners) anim;
        BlockPos first = bounds.getCorner1(), second = bounds.getCorner2();
        return to.distanceSq(
                MathHelper.clamp(to.getX(), Math.min(first.getX(), second.getX()), Math.max(first.getX(), second.getX())),
                MathHelper.clamp(to.getY(), Math.min(first.getY(), second.getY()), Math.max(first.getY(), second.getY())),
                MathHelper.clamp(to.getZ(), Math.min(first.getZ(), second.getZ()), Math.max(first.getZ(), second.getZ())));
    }

    @ModifyConstant(method = "doSparkle", constant = @Constant(doubleValue = 16 * 16))
    private double distanceOfParticles(double distance) {
        return 32 * 32; // As far as Minecraft draws them.
    }

}
