package dev.felnull.mekanismtweaks.bugfix.mixin.module;

import dev.felnull.mekanismtweaks.RequiresMod;
import moremekasuitmodules.client.OreVisualEnhancementRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.shader.Framebuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MoreMekaSuitModules keeps the depth texture of its spheres while the window changes its size, and the game is only drawn as far as the texture reaches. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = OreVisualEnhancementRenderer.class, remap = false)
abstract class ScannerDepthResize {

    @Shadow private int framebufferObject;
    @Unique private int nin$width;
    @Unique private int nin$height;

    @Shadow protected abstract void uninstallDepthTexture(Framebuffer framebuffer);

    @Inject(method = "installDepthTexture", at = @At("TAIL"))
    private void rememberSize(Framebuffer framebuffer, CallbackInfo ci) {
        nin$width = framebuffer.framebufferTextureWidth;
        nin$height = framebuffer.framebufferTextureHeight;
    }

    @Inject(method = "preRenderScannerEffect", at = @At("HEAD"))
    private void dropOldSize(CallbackInfo ci) {
        Framebuffer framebuffer = Minecraft.getMinecraft().getFramebuffer();
        if (framebufferObject == 0 || framebuffer.framebufferTextureWidth == nin$width && framebuffer.framebufferTextureHeight == nin$height) return;
        framebufferObject = framebuffer.framebufferObject; // Made anew with the size.
        uninstallDepthTexture(framebuffer);
    }

}
