package dev.felnull.mekanismtweaks.upgrade.mixin;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.upgrade.MufflerEffect;
import mekanism.common.Upgrade;
import net.minecraft.block.Block;
import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.renderer.RenderGlobal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderGlobal.class)
class MufflerBlockBreak {

    // The block id (bits 0-11) and metadata (bits 12-19) that playAuxSFX reads are not touched by the encoding in the upper bits.
    @Expression("(? + 1.0) / 2.0")
    @ModifyExpressionValue(method = "playAuxSFX", at = @At("MIXINEXTRAS:EXPRESSION"))
    private float scaleBreakSound(float volume, @Local(argsOnly = true, ordinal = 4) int data) {
        return volume * (MufflerEffect.isEncoded(data) ? Math.max(0, 1 - (float) MufflerEffect.getMuffling(data) / Upgrade.MUFFLING.getMax()) : 1);
    }

    @WrapOperation(method = "playAuxSFX", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/EffectRenderer;addBlockDestroyEffects(IIILnet/minecraft/block/Block;I)V"))
    private void scaleBreakParticles(EffectRenderer instance, int x, int y, int z, Block block, int meta,
                                     Operation<Void> original, @Local(argsOnly = true, ordinal = 4) int data) {
        MufflerEffect.withParticleContext(data, () -> original.call(instance, x, y, z, block, meta));
    }

}

@Mixin(EffectRenderer.class)
class MufflerParticles {

    @Inject(method = "addEffect", at = @At("HEAD"), cancellable = true)
    private void filterBreakParticles(EntityFX effect, CallbackInfo ci) {
        if (!MufflerEffect.shouldShowParticle()) ci.cancel();
    }

}
