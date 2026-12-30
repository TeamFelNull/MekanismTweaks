package dev.felnull.mekanismtweaks.render.mixin;

import dev.felnull.mekanismtweaks.render.GlintEffect;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelRenderer.class)
public class GlintTextureSize {

    @Shadow @Final private ModelBase baseModel;

    @Inject(method = "render", at = @At("HEAD"))
    private void fitGlint(float scale, CallbackInfo ci) {
        GlintEffect.drawPart((ModelRenderer) (Object) this, baseModel);
    }

}
