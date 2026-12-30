package dev.felnull.mekanismtweaks.render.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.render.FlameBatch;
import mekanism.client.render.entity.RenderFlame;
import mekanism.common.entity.EntityFlame;
import net.minecraft.client.renderer.RenderGlobal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderGlobal.class)
class FlameBatching {

    @Inject(method = "renderEntities", at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/profiler/Profiler;endStartSection(Ljava/lang/String;)V", args = "ldc=entities"))
    private void gatherFlames(CallbackInfo ci) {
        FlameBatch.start();
    }

    @Inject(method = "renderEntities", at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/profiler/Profiler;endStartSection(Ljava/lang/String;)V", args = "ldc=blockentities"))
    private void drawFlames(CallbackInfo ci) {
        FlameBatch.finish();
    }

}

@Mixin(value = RenderFlame.class, remap = false)
class GatheredFlame {

    /** Once its alpha and size are known. */
    @Inject(method = "doRender(Lmekanism/common/entity/EntityFlame;DDDFF)V", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glPushMatrix()V"), cancellable = true)
    private void gather(EntityFlame entity, double x, double y, double z, float f, float partialTick, CallbackInfo ci, @Local(ordinal = 2) float alpha, @Local(ordinal = 3) float size) {
        if (FlameBatch.add(entity, x, y, z, partialTick, alpha, size)) ci.cancel();
    }

}
