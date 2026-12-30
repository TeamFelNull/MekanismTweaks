package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import dev.felnull.mekanismtweaks.RequiresMod;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleAutomaticAttackUnit;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleImpactWaveUnit;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleOreVisualEnhancementUnit;
import net.minecraftforge.common.util.EnumHelper;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.Mixin;

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleAutomaticAttackUnit.Range.class, remap = false)
class AutomaticAttackRange {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addRanges(CallbackInfo ci) {
        for (int stage = 5; stage <= MekanismTweaks.maxKillAura; stage++)
            EnumHelper.addEnum(ModuleAutomaticAttackUnit.Range.class, "STAGE_" + stage, new Class<?>[]{int.class}, (int) ModuleEffect.entityRange(stage));
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleImpactWaveUnit.class, remap = false)
class ImpactWaveStages {

    @ModifyArg(method = "init", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(II)I"), index = 1)
    private int unlockStages(int max) {
        return ModuleImpactWaveUnit.ImpactRadius.values().length;
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleImpactWaveUnit.DamageScale.class, remap = false)
class ImpactWaveDamage {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addDamageScales(CallbackInfo ci) {
        for (int stage = 5; stage <= MekanismTweaks.maxImpactWave; stage++)
            EnumHelper.addEnum(ModuleImpactWaveUnit.DamageScale.class, "STAGE_" + stage, new Class<?>[]{float.class}, (float) ModuleEffect.impactDamage(stage));
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleImpactWaveUnit.ImpactRadius.class, remap = false)
class ImpactWaveRadius {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addRadii(CallbackInfo ci) {
        for (int stage = 5; stage <= MekanismTweaks.maxImpactWave; stage++)
            EnumHelper.addEnum(ModuleImpactWaveUnit.ImpactRadius.class, "STAGE_" + stage, new Class<?>[]{float.class}, (float) ModuleEffect.impactRadius(stage));
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleImpactWaveUnit.TriggerHeight.class, remap = false)
class ImpactWaveHeight {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addHeights(CallbackInfo ci) {
        for (int stage = 5; stage <= MekanismTweaks.maxImpactWave; stage++)
            EnumHelper.addEnum(ModuleImpactWaveUnit.TriggerHeight.class, "STAGE_" + stage, new Class<?>[]{float.class}, (float) ModuleEffect.impactHeight(stage));
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleOreVisualEnhancementUnit.Range.class, remap = false)
class OreVisualRange {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addRanges(CallbackInfo ci) {
        for (int stage = 6; stage <= MekanismTweaks.maxXray; stage++)
            EnumHelper.addEnum(ModuleOreVisualEnhancementUnit.Range.class, "STAGE_" + stage, new Class<?>[]{int.class}, (int) ModuleEffect.oreRange(stage));
    }

}
