package dev.felnull.mekanismtweaks.module.mixin.mekatool;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.EnumColor;
import mekanism.api.radial.mode.NestedRadialMode;
import mekanism.client.gui.GuiRadialSelector;
import mekanism.common.content.gear.mekatool.ModuleBlastingUnit.BlastRadius;
import mekanism.common.content.gear.mekatool.ModuleExcavationEscalationUnit.ExcavationMode;
import mekanism.common.item.ItemMekaTool;
import net.minecraft.util.text.ITextComponent;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.Comparator;
import java.util.List;

@Mixin(value = ItemMekaTool.class, remap = false)
class RadialOrder {

    @ModifyArg(method = "getRadialData", at = @At(value = "INVOKE", target = "Lmekanism/common/lib/radial/data/NestingRadialData;<init>(Lnet/minecraft/util/ResourceLocation;Ljava/util/List;)V"), index = 1)
    private List<NestedRadialMode> orderModes(List<NestedRadialMode> nestedModes) {
        nestedModes.sort(Comparator.comparingInt(RadialOrder::nin$order)
                .thenComparing(mode -> mode.nestedData().getIdentifier()));
        return nestedModes;
    }

    @Unique
    private static int nin$order(NestedRadialMode mode) {
        switch (mode.nestedData().getIdentifier().toString()) {
            case "mekanism:excavation_mode": return 0;
            case "mekanism:blasting_mode": return 1;
            case "mekanism:vein_mining_mode": return 2;
            default: return 3;
        }
    }

}

@Mixin(value = BlastRadius.class, remap = false)
class BlastingColors {

    @ModifyExpressionValue(method = {"color", "sliceName"}, at = @At(value = "FIELD", target = "Lmekanism/common/content/gear/mekatool/ModuleBlastingUnit$BlastRadius;color:Lmekanism/api/EnumColor;"))
    private EnumColor tierColor(EnumColor color) {
        if (!MekanismTweaks.radialMenuTweaks) return color;
        switch (((BlastRadius) (Object) this).getRadius()) {
            case 0: return EnumColor.GREY;
            case 1: return EnumColor.DARK_GREEN;
            case 2: return EnumColor.ORANGE;
            case 3: return EnumColor.YELLOW;
            case 4: return EnumColor.DARK_GREY;
            default: return color;
        }
    }

    @ModifyReturnValue(method = "sliceName", at = @At("RETURN"))
    private ITextComponent underlineUltimate(ITextComponent name) {
        if (MekanismTweaks.radialMenuTweaks && ((BlastRadius) (Object) this).getRadius() == 8) name.getStyle().setUnderlined(true);
        return name;
    }

}

@Mixin(value = ExcavationMode.class, remap = false)
class ExcavationColors {

    @ModifyExpressionValue(method = {"color", "sliceName"}, at = @At(value = "FIELD", target = "Lmekanism/common/content/gear/mekatool/ModuleExcavationEscalationUnit$ExcavationMode;color:Lmekanism/api/EnumColor;"))
    private EnumColor tierColor(EnumColor color) {
        if (!MekanismTweaks.radialMenuTweaks) return color;
        switch ((ExcavationMode) (Object) this) {
            case OFF: return EnumColor.GREY;
            case SLOW: return EnumColor.AQUA;
            default: return color;
        }
    }

}

@Mixin(value = GuiRadialSelector.class, remap = false)
class RadialMenuShades {

    @Definition(id = "color", method = "Lnet/minecraft/client/renderer/GlStateManager;color(FFFF)V", remap = true)
    @Expression("color(0.3, 0.3, 0.3, 0.5)")
    @WrapOperation(method = "render(IIFFLmekanism/api/radial/RadialData;)V", at = @At("MIXINEXTRAS:EXPRESSION"))
    private void shadeBase(float red, float green, float blue, float alpha, Operation<Void> original) {
        if (MekanismTweaks.radialMenuTweaks) original.call(0.2F, 0.2F, 0.2F, 0.3F);
        else original.call(red, green, blue, alpha);
    }

    @ModifyArg(method = "render(IIFFLmekanism/api/radial/RadialData;)V", at = @At(value = "INVOKE", target = "Lmekanism/client/render/MekanismRenderer;color(Lmekanism/api/EnumColor;F)V"), index = 1)
    private float shadeSelected(float alpha) {
        return MekanismTweaks.radialMenuTweaks ? 0.4F : alpha;
    }

    @Definition(id = "color", method = "Lnet/minecraft/client/renderer/GlStateManager;color(FFFF)V", remap = true)
    @Expression("color(0.6, 0.6, 0.6, 0.7)")
    @WrapOperation(method = "render(IIFFLmekanism/api/radial/RadialData;)V", at = @At("MIXINEXTRAS:EXPRESSION"))
    private void shadeHovered(float red, float green, float blue, float alpha, Operation<Void> original) {
        if (MekanismTweaks.radialMenuTweaks) original.call(0.6F, 0.6F, 0.6F, 0.3F);
        else original.call(red, green, blue, alpha);
    }

}
