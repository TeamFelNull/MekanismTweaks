package dev.felnull.mekanismtweaks.module.mixin;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.module.StageLabels;
import mekanism.api.gear.config.ModuleEnumData;
import mekanism.api.text.IHasTextComponent;
import mekanism.client.gui.element.custom.module.GuiModuleScreen;
import mekanism.client.render.IFancyFontRenderer.TextAlignment;
import mekanism.common.content.gear.ModuleConfigItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.text.ITextComponent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

import java.util.List;

/** Mekanism spaces the options by whole pixels, which many stages do not have. */
@Mixin(targets = "mekanism.client.gui.element.custom.module.EnumToggle", remap = false)
class StageSlider {

    @Shadow @Final private static int BAR_START;
    @Shadow @Final private ModuleConfigItem<Enum<? extends IHasTextComponent>> data;
    @Shadow @Final private int barLength;
    @Shadow @Final private int optionDistance;
    @Unique private float[][] nin$labels; // The left and right of those drawn.

    @Definition(id = "optionDistance", field = "Lmekanism/client/gui/element/custom/module/EnumToggle;optionDistance:I")
    @Expression("this.optionDistance * ?")
    @ModifyExpressionValue(method = {"renderBackground", "click"}, at = @At("MIXINEXTRAS:EXPRESSION"))
    private int placeSelected(int center) {
        return MekanismTweaks.moduleTweakerTweaks ? nin$center(data.get().ordinal()) : center;
    }

    @Definition(id = "optionDistance", field = "Lmekanism/client/gui/element/custom/module/EnumToggle;optionDistance:I")
    @Expression("this.optionDistance * ?")
    @ModifyExpressionValue(method = "renderForeground", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int placeOption(int center, @Local(ordinal = 3) int i) {
        return MekanismTweaks.moduleTweakerTweaks ? nin$center(i) : center;
    }

    @WrapOperation(method = "renderForeground", at = @At(value = "INVOKE", target = "Lmekanism/client/gui/element/custom/module/GuiModuleScreen;drawScaledScrollingString(Lnet/minecraft/util/text/ITextComponent;FFLmekanism/client/render/IFancyFontRenderer$TextAlignment;IFFZFJ)V"),
            slice = @Slice(from = @At(value = "INVOKE", target = "Lmekanism/api/gear/config/ModuleEnumData;getEnums()Ljava/util/List;")))
    private void labelStages(GuiModuleScreen parent, ITextComponent text, float x, float y, TextAlignment alignment, int color, float width, float maxLengthPad, boolean shadow, float textScale, long msVisible, Operation<Void> original, @Local(ordinal = 3) int i) {
        if (!MekanismTweaks.moduleTweakerTweaks) {
            original.call(parent, text, x, y, alignment, color, width, maxLengthPad, shadow, textScale, msVisible);
            return;
        }
        if (i == 0) nin$placeLabels(parent, textScale);
        if (nin$labels[i] == null) return;
        float left = BAR_START + nin$center(i) < parent.getStringWidth(text) * textScale / 2 ? x : x + optionDistance / 2 - BAR_START - nin$center(i); // The element's, from the place Mekanism gives the label.
        original.call(parent, nin$text(i), left + nin$labels[i][0] - maxLengthPad, y, alignment, color, nin$labels[i][1] - nin$labels[i][0] + 2 * maxLengthPad, maxLengthPad, shadow, textScale, msVisible);
    }

    @Unique
    private void nin$placeLabels(GuiModuleScreen parent, float scale) {
        float[] widths = new float[nin$options().size()];
        for (int option = 0; option < widths.length; option++) widths[option] = parent.getStringWidth(nin$text(option));
        nin$labels = StageLabels.place(widths, data.get().ordinal(), BAR_START, barLength, scale, new ScaledResolution(Minecraft.getMinecraft()).getScaleFactor());
    }

    @Unique
    private ITextComponent nin$text(int option) {
        return ((IHasTextComponent) nin$options().get(option)).getTextComponent();
    }

    @Unique
    private int nin$center(int option) {
        return Math.round((float) barLength * option / Math.max(1, nin$options().size() - 1));
    }

    @Unique
    private List<? extends Enum<?>> nin$options() {
        return ((ModuleEnumData<?>) data.getData()).getEnums();
    }

}
