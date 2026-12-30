package dev.felnull.mekanismtweaks.upgrade.mixin;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.upgrade.MufflerEffect;
import mekanism.common.Upgrade;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderGlobal.class)
class MufflerBlockBreak {

    @ModifyArg(method = "playEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;getStateById(I)Lnet/minecraft/block/state/IBlockState;"), index = 0)
    private int unmaskBreakSoundState(int id) {
        return MufflerEffect.isEncoded(id) ? MufflerEffect.getVanillaData(id) : id;
    }

    @Expression("(? + 1.0) / 2.0")
    @ModifyExpressionValue(method = "playEvent", at = @At("MIXINEXTRAS:EXPRESSION"))
    private float scaleBreakSound(float volume, @Local(argsOnly = true, ordinal = 1) int data) {
        return volume * (MufflerEffect.isEncoded(data) ? Math.max(0, 1 - (float) MufflerEffect.getMuffling(data) / Upgrade.MUFFLING.getMaxInstalled()) : 1);
    }

    @WrapOperation(method = "playEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleManager;addBlockDestroyEffects(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)V"))
    private void scaleBreakParticles(ParticleManager instance, BlockPos pos, IBlockState state,
                                     Operation<Void> original, @Local(argsOnly = true, ordinal = 1) int data) {
        MufflerEffect.withParticleContext(data, () -> original.call(instance, pos, state));
    }

}

@Mixin(ParticleManager.class)
class MufflerParticles {

    @Inject(method = "addEffect", at = @At("HEAD"), cancellable = true)
    private void filterBreakParticles(Particle effect, CallbackInfo ci) {
        if (!MufflerEffect.shouldShowParticle()) ci.cancel();
    }

}
