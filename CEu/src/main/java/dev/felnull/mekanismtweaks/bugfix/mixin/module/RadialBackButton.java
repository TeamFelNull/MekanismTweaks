package dev.felnull.mekanismtweaks.bugfix.mixin.module;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mekanism.client.gui.GuiRadialSelector;
import net.minecraft.client.renderer.GlStateManager;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

/** Mekanism draws the back button's background with textures on, so it takes a color of whichever was drawn last, often a transparent one. */
@Mixin(value = GuiRadialSelector.class, remap = false)
public class RadialBackButton {

    @WrapOperation(method = "render(IIFFLmekanism/api/radial/RadialData;)V", at = @At(value = "INVOKE", target = "Lmekanism/client/gui/GuiRadialSelector;drawTorus(FFFF)V"))
    private void drawUntextured(GuiRadialSelector instance, float startAngle, float sizeAngle, float inner, float outer, Operation<Void> original) {
        GlStateManager.disableTexture2D();
        original.call(instance, startAngle, sizeAngle, inner, outer);
        GlStateManager.enableTexture2D();
    }

}
