package dev.felnull.mekanismtweaks.bugfix.mixin.module;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Mekanism divides the slider's length by the options after the first, of which a module with only one has none. */
@Mixin(targets = "mekanism.client.gui.element.custom.module.EnumToggle", remap = false)
class SingleOptionSlider {

    @ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE", target = "Ljava/util/List;size()I"))
    private int divideByOne(int options) {
        return Math.max(2, options);
    }

}
