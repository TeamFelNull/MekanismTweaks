package dev.felnull.mekanismtweaks.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.GlintEffect;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.client.render.item.MekanismItemStackRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla skips the glint for built-in item renderers, so draw the model again as RenderItem#renderEffect does.
 */
@Mixin(value = MekanismItemStackRenderer.class, remap = false)
public class Glint {

    @WrapOperation(method = "renderByItem", at = @At(value = "INVOKE", target = "Lmekanism/client/render/item/MekanismItemStackRenderer;renderWithTransform(Lnet/minecraft/item/ItemStack;)V", remap = false), remap = true)
    private void renderGlint(MekanismItemStackRenderer instance, ItemStack stack, Operation<Void> original) {
        GlStateManager.pushMatrix(); // renderWithTransform leaves its rotations on the matrix.
        original.call(instance, stack);
        GlStateManager.popMatrix();
        if (!stack.hasEffect()) return;
        Minecraft.getMinecraft().getTextureManager().bindTexture(GlintEffect.GLINT);
        GlStateManager.depthMask(false);
        GlStateManager.depthFunc(GL11.GL_EQUAL);
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_COLOR, GlStateManager.DestFactor.ONE);
        GlStateManager.color(0.5F, 0.25F, 0.8F, 1);
        GlStateManager.matrixMode(GL11.GL_TEXTURE);
        GlintEffect.renderingGlint = true;
        double ticks = Minecraft.getSystemTime() / 50D * MekanismTweaks.glintVanillaSpeed;
        for (int pass = 0; pass < 2; pass++) {
            GlStateManager.pushMatrix();
            if (MekanismTweaks.glintMekanismItemFlow) { // As vanilla items, made for a small part of the atlas, so slow on the model's own texture.
                float scale = MekanismTweaks.glintMekanismItemFlowScale;
                GlStateManager.scale(scale, scale, scale);
                if (scale > 0 && MekanismTweaks.glintMekanismItemFlowSpeed > 0) {
                    long period = Math.max(1, (long) ((pass == 0 ? 3000 : 4873) * 8 / scale / MekanismTweaks.glintMekanismItemFlowSpeed)); // Wraps after a whole texture at any scale; at least 1 ms, or very large values would divide by 0.
                    GlStateManager.translate((pass == 0 ? 1 : -1) * (Minecraft.getSystemTime() % period) / (float) period / scale, 0, 0);
                }
                GlStateManager.rotate(pass == 0 ? -50 : 10, 0, 0, 1);
            } else { // As worn armor, which also uses its own texture.
                float scale = 1F / 3 * MekanismTweaks.glintMekanismArmorScale; // Vanilla armor's 1/3.
                int angle = 30 - pass * 60;
                double flow = ticks * (0.001 + pass * 0.003) * 20 * scale; // Vanilla armor translates by this along the rotated axis.
                double u = -flow * Math.sin(Math.toRadians(angle)), v = flow * Math.cos(Math.toRadians(angle));
                GlStateManager.translate((float) (u - Math.floor(u)), (float) (v - Math.floor(v)), 0); // The same offset less whole textures, small enough for float.
                GlStateManager.scale(scale, scale, scale);
                GlStateManager.rotate(angle, 0, 0, 1);
            }
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.pushMatrix();
            original.call(instance, stack);
                GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_TEXTURE);
            GlStateManager.popMatrix();
        }
        GlintEffect.renderingGlint = false;
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.enableLighting();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.depthMask(true);
        Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
    }

}
