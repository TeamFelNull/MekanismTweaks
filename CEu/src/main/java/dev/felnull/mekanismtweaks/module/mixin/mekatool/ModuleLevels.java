package dev.felnull.mekanismtweaks.module.mixin.mekatool;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import mekanism.api.EnumColor;
import mekanism.api.text.ILangEntry;
import mekanism.common.content.gear.mekatool.ModuleAttackAmplificationUnit.AttackDamage;
import mekanism.common.content.gear.mekatool.ModuleBlastingUnit.BlastRadius;
import mekanism.common.content.gear.mekatool.ModuleExcavationEscalationUnit.ExcavationMode;
import mekanism.common.content.gear.mekatool.ModuleFarmingUnit.FarmingRadius;
import mekanism.common.content.gear.mekatool.ModuleVeinMiningUnit.ExcavationRange;
import net.minecraftforge.common.util.EnumHelper;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = AttackDamage.class, remap = false)
class AttackLevels {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addAttackLevels(CallbackInfo ci) {
        for (int stage = 5; stage <= MekanismTweaks.maxAttack; stage++)
            EnumHelper.addEnum(AttackDamage.class, "STAGE_" + stage, new Class<?>[]{int.class}, ModuleEffect.attackDamage(stage));
    }

}

@Mixin(value = FarmingRadius.class, remap = false)
class FarmingLevels {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addFarmingLevels(CallbackInfo ci) {
        for (int stage = 5; stage <= MekanismTweaks.maxFarming; stage++)
            EnumHelper.addEnum(FarmingRadius.class, "STAGE_" + stage, new Class<?>[]{int.class}, ModuleEffect.farmingDiameter(stage));
    }

}

@Mixin(value = BlastRadius.class, remap = false)
class BlastingModes {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addBlastingModes(CallbackInfo ci) {
        nin$add("INSANE", 5, EnumColor.INDIGO);
        nin$add("LUDICROUS", 6, EnumColor.PINK);
        nin$add("ZPM", 7, EnumColor.AQUA);
        nin$add("ULTIMATE", 8, EnumColor.DARK_GREEN);
    }

    @Unique
    private static void nin$add(String name, int radius, EnumColor color) {
        String suffix = name.toLowerCase(java.util.Locale.ROOT);
        ILangEntry label = () -> "mekanismtweaks.radial.blasting." + suffix;
        EnumHelper.addEnum(BlastRadius.class, name, new Class<?>[]{int.class, ILangEntry.class, EnumColor.class, String.class},
                radius, label, color, "blasting_" + suffix);
    }

}

@Mixin(value = ExcavationMode.class, remap = false)
class ExcavationModes {

    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE", target = "Lmekanism/common/content/gear/mekatool/ModuleExcavationEscalationUnit$ExcavationMode;values()[Lmekanism/common/content/gear/mekatool/ModuleExcavationEscalationUnit$ExcavationMode;"))
    private static ExcavationMode[] addExcavationModes(ExcavationMode[] modes) {
        nin$add("ULTIMATE", 256, EnumColor.PURPLE);
        nin$add("OVERCLOCKED", 512, EnumColor.DARK_GREEN);
        nin$add("SUPREME", 1024, EnumColor.DARK_RED);
        nin$add("LUNATIC", 2048, EnumColor.PINK);
        return ExcavationMode.values();
    }

    @Unique
    private static void nin$add(String name, int efficiency, EnumColor color) {
        String suffix = name.toLowerCase(java.util.Locale.ROOT);
        ILangEntry label = () -> "mekanismtweaks.radial.speed." + suffix;
        EnumHelper.addEnum(ExcavationMode.class, name, new Class<?>[]{ILangEntry.class, int.class, EnumColor.class, String.class},
                label, efficiency, color, "speed_" + suffix);
    }

}

@Mixin(value = ExcavationRange.class, remap = false)
class VeinRanges {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addVeinRanges(CallbackInfo ci) {
        EnumHelper.addEnum(ExcavationRange.class, "INSANE", new Class<?>[]{int.class}, 10);
        EnumHelper.addEnum(ExcavationRange.class, "LUDICROUS", new Class<?>[]{int.class}, 12);
        EnumHelper.addEnum(ExcavationRange.class, "ZPM", new Class<?>[]{int.class}, 14);
        EnumHelper.addEnum(ExcavationRange.class, "ULTIMATE", new Class<?>[]{int.class}, 16);
        for (int stage = 9; stage <= MekanismTweaks.maxVein; stage++)
            EnumHelper.addEnum(ExcavationRange.class, "STAGE_" + stage, new Class<?>[]{int.class}, 2 * stage);
    }

}
