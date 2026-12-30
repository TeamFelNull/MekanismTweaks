package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.misc.MekaGearLevels;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import mekanism.mekasuit.api.gear.ModuleData;
import mekanism.mekasuit.api.gear.ModuleTarget;
import mekanism.mekasuit.api.gear.ModuleType;
import mekanism.mekasuit.common.content.gear.MekaSuitBreathingHelper;
import mekanism.mekasuit.common.content.gear.MekaSuitJetpackHelper;
import mekanism.mekasuit.common.content.gear.MekaSuitMobilityHelper;
import mekanism.mekasuit.common.content.gear.MekaSuitModules;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaSuitBreathingHelper.class, remap = false)
class BreathingLevels {

    @ModifyReturnValue(method = "getMaxProductionRate", at = @At("RETURN"))
    private static int extendProduction(int production, int installedCount) {
        return installedCount > 4 ? ModuleEffect.breathing(installedCount) : production;
    }

}

@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaSuitJetpackHelper.class, remap = false)
class JetpackLevels {

    @WrapOperation(method = "getThrustMultiplier", at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/content/gear/MekaSuitJetpackHelper;multiplier(Ljava/lang/String;)F"))
    private static float extendThrust(String value, Operation<Float> original, @Local(argsOnly = true) ModuleData module) {
        int stage = MekaGearLevels.stage(value);
        return stage >= 5 ? stage : original.call(value);
    }

}

@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaSuitMobilityHelper.class, remap = false)
class MobilityLevels {

    @ModifyReturnValue(method = "getSprintBoost", at = @At("RETURN"))
    private static float extendSprintBoost(float boost, ItemStack pants) {
        ModuleData unit = MekaSuitMobilityHelper.getEnabled(pants, ModuleTarget.PANTS, MekaSuitModules.LOCOMOTIVE_BOOSTING_UNIT);
        int stage = unit == null ? 0 : MekaGearLevels.stage(unit.getMode());
        return stage >= 5 ? ModuleEffect.sprintBoost(stage) : boost;
    }

    @ModifyExpressionValue(method = {"getSneakSpeed", "sneakSpeed"}, at = @At(value = "CONSTANT", args = "floatValue=1.0"))
    private static float extendSneakSpeed(float most) {
        return Float.MAX_VALUE;
    }

    @ModifyReturnValue(method = "getJumpBoost", at = @At("RETURN"))
    private static float extendJumpBoost(float boost, ItemStack boots) {
        int stage = nin$setting(boots, MekaSuitModules.HYDRAULIC_PROPULSION_UNIT, "jump_boost");
        return stage >= 5 ? ModuleEffect.jumpBoost(stage) : boost;
    }

    @ModifyReturnValue(method = "getStepHeight", at = @At("RETURN"))
    private static float extendStepAssist(float height, ItemStack boots) {
        int stage = nin$setting(boots, MekaSuitModules.HYDRAULIC_PROPULSION_UNIT, "step_assist");
        return stage >= 5 ? ModuleEffect.stepHeight(stage) : height;
    }

    @Unique
    private static int nin$setting(ItemStack boots, ModuleType type, String key) {
        ModuleData unit = MekaSuitMobilityHelper.getEnabled(boots, ModuleTarget.BOOTS, type);
        return unit == null ? 0 : MekaGearLevels.stage(unit.getEnumConfig(key));
    }

}
