package dev.felnull.mekanismtweaks.render.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.render.GlintEffect;
import mekanism.client.render.MekanismRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Display lists compiled from an atlas icon flow over it in the glint (GlintEffect.callList). 1.7.10 calls GL11 itself, so
 * this covers Mekanism's lists, such as the fluids in its tanks.
 */
@Mixin(value = MekanismRenderer.DisplayInteger.class, remap = false)
public class GlintAtlasList {

    @WrapOperation(method = "createAndStart", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glNewList(II)V"))
    private static void startList(int list, int mode, Operation<Void> original) {
        original.call(list, mode);
        GlintEffect.startList(list);
    }

    @WrapOperation(method = "endList", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glEndList()V"))
    private static void endList(Operation<Void> original) {
        original.call();
        GlintEffect.endList();
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glCallList(I)V"))
    private void callIcons(int list, Operation<Void> original) {
        if (!GlintEffect.callList(list, () -> original.call(list))) original.call(list);
    }

}
