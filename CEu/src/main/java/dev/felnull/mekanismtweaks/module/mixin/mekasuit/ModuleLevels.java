package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.api.gear.IModule;
import mekanism.common.content.gear.mekasuit.ModuleElectrolyticBreathingUnit;
import mekanism.common.content.gear.mekasuit.ModuleHydraulicPropulsionUnit.JumpBoost;
import mekanism.common.content.gear.mekasuit.ModuleHydraulicPropulsionUnit.StepAssist;
import mekanism.common.content.gear.mekasuit.ModuleJetpackUnit.ThrustMultiplier;
import mekanism.common.content.gear.mekasuit.ModuleLocomotiveBoostingUnit.SprintBoost;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.gmut.VerticalSpeed;
import net.minecraftforge.common.util.EnumHelper;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = ThrustMultiplier.class, remap = false)
class JetpackLevels {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addThrustLevels(CallbackInfo ci) {
        for (int stage = 5; stage <= MekanismTweaks.maxJetpack; stage++)
            EnumHelper.addEnum(ThrustMultiplier.class, "STAGE_" + stage, new Class<?>[]{float.class}, (float) stage);
    }

}

@Mixin(value = SprintBoost.class, remap = false)
class SprintLevels {

    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE", target = "Lmekanism/common/content/gear/mekasuit/ModuleLocomotiveBoostingUnit$SprintBoost;values()[Lmekanism/common/content/gear/mekasuit/ModuleLocomotiveBoostingUnit$SprintBoost;"))
    private static SprintBoost[] addSprintLevels(SprintBoost[] modes) {
        for (int stage = 5; stage <= MekanismTweaks.maxSprint; stage++)
            EnumHelper.addEnum(SprintBoost.class, "STAGE_" + stage, new Class<?>[]{float.class}, ModuleEffect.sprintBoost(stage));
        return SprintBoost.values();
    }

}

/** As many as the speed boost of Gravitational Modulating Unit has. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = VerticalSpeed.class, remap = false)
class VerticalSpeedLevels {

    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekasuit/gmut/VerticalSpeed;values()[Lmoremekasuitmodules/common/content/gear/mekanism/mekasuit/gmut/VerticalSpeed;"))
    private static VerticalSpeed[] addVerticalSpeeds(VerticalSpeed[] modes) {
        for (int stage = 5; stage <= MekanismTweaks.maxSprint; stage++)
            EnumHelper.addEnum(VerticalSpeed.class, "STAGE_" + stage, new Class<?>[]{float.class}, ModuleEffect.verticalSpeed(stage));
        return VerticalSpeed.values();
    }

}

@Mixin(value = JumpBoost.class, remap = false)
class JumpLevels {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addJumpLevels(CallbackInfo ci) {
        for (int stage = 5; stage <= MekanismTweaks.maxJump; stage++)
            EnumHelper.addEnum(JumpBoost.class, "STAGE_" + stage, new Class<?>[]{float.class}, ModuleEffect.jumpBoost(stage));
    }

}

@Mixin(value = StepAssist.class, remap = false)
class StepLevels {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addStepLevels(CallbackInfo ci) {
        for (int stage = 5; stage <= MekanismTweaks.maxJump; stage++)
            EnumHelper.addEnum(StepAssist.class, "STAGE_" + stage, new Class<?>[]{float.class}, ModuleEffect.stepHeight(stage));
    }

}

@Mixin(value = ModuleElectrolyticBreathingUnit.class, remap = false)
class BreathingFromUnits {

    @ModifyReturnValue(method = "getMaxRate", at = @At("RETURN"))
    private int limitProduction(int rate, IModule<ModuleElectrolyticBreathingUnit> module) {
        return ModuleEffect.breathing(module.getInstalledCount());
    }

}
