package dev.felnull.mekanismtweaks.module.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.module.UnitLevels;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.api.text.ILangEntry;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleCounterattackUnit;
import moremekasuitmodules.common.content.gear.mekanism.mekatool.ModuleExecutionUnit;
import moremekasuitmodules.common.content.gear.mekanism.mekatool.ModuleKnockbackControlUnit;
import moremekasuitmodules.common.content.gear.mekanism.mekatool.ModuleLootingAmplificationUnit;
import net.minecraftforge.common.util.EnumHelper;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.Mixin;

/** Looting, Knockback, Execution and Counterattack units each have a step of their own, where MoreMekaSuitModules has five of two units. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = {ModuleLootingAmplificationUnit.LootingLevel.class, ModuleKnockbackControlUnit.KnockbackStrength.class, ModuleExecutionUnit.ExecutionLevel.class, ModuleCounterattackUnit.CounterLevel.class}, remap = false)
abstract class UnitSteps implements UnitLevels.Step {

    @ModifyVariable(method = "<init>*", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private static int stepByUnit(int units, @Local(argsOnly = true, ordinal = 0) int ordinal) {
        return ordinal + 1;
    }

    @WrapOperation(method = "getUnlockedLevelCount", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(II)I"))
    private static int unlockByUnit(int steps, int unlocked, Operation<Integer> original, int installedCount) {
        return original.call(steps, installedCount);
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = {ModuleLootingAmplificationUnit.class, ModuleKnockbackControlUnit.class, ModuleExecutionUnit.class, ModuleCounterattackUnit.class}, remap = false)
class UnitStepsLimit {

    @ModifyExpressionValue(method = "*", at = @At(value = "CONSTANT", args = "intValue=10"))
    private int leaveToInstalled(int most) {
        return Integer.MAX_VALUE;
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleLootingAmplificationUnit.LootingLevel.class, remap = false)
class LootingSteps {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addSteps(CallbackInfo ci) {
        for (int stage = 6; stage <= MekanismTweaks.maxLooting; stage++)
            EnumHelper.addEnum(ModuleLootingAmplificationUnit.LootingLevel.class, "STAGE_" + stage, new Class<?>[]{int.class}, stage);
    }

}

/** By the strength of a level of Knockback, 0.5, a unit. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleKnockbackControlUnit.KnockbackStrength.class, remap = false)
class KnockbackSteps {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addSteps(CallbackInfo ci) {
        for (int stage = 6; stage <= MekanismTweaks.maxKnockback; stage++)
            EnumHelper.addEnum(ModuleKnockbackControlUnit.KnockbackStrength.class, "STAGE_" + stage, new Class<?>[]{int.class}, stage);
    }

    @WrapOperation(method = "<init>*", at = @At(value = "INVOKE", target = "Ljava/lang/Integer;toString(I)Ljava/lang/String;"))
    private String showStrength(int units, Operation<String> original) {
        return Float.toString(0.5F * units);
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleKnockbackControlUnit.class, remap = false)
class KnockbackByLevel {

    @ModifyExpressionValue(method = "getEffectiveStrength", at = @At(value = "CONSTANT", args = "floatValue=0.2"))
    private float strengthOfLevel(float strength) {
        return 0.5F;
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleExecutionUnit.ExecutionLevel.class, remap = false)
class ExecutionSteps {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addSteps(CallbackInfo ci) {
        for (int stage = 6; stage <= MekanismTweaks.maxExecution; stage++)
            EnumHelper.addEnum(ModuleExecutionUnit.ExecutionLevel.class, "STAGE_" + stage, new Class<?>[]{int.class}, stage);
    }

}

/** By the damage, 10% a unit, rather than the units. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleCounterattackUnit.CounterLevel.class, remap = false)
class CounterattackSteps {

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void addSteps(CallbackInfo ci) {
        for (int stage = 6; stage <= MekanismTweaks.maxCounterattack; stage++)
            EnumHelper.addEnum(ModuleCounterattackUnit.CounterLevel.class, "STAGE_" + stage, new Class<?>[]{int.class}, stage);
    }

    @WrapOperation(method = "<init>*", at = @At(value = "INVOKE", target = "Ljava/lang/Integer;toString(I)Ljava/lang/String;"))
    private String showDamage(int units, Operation<String> original) {
        return 10 * units + "%";
    }

}

@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleCounterattackUnit.class, remap = false)
class CounterattackDamageName {

    @ModifyArg(method = "init", at = @At(value = "INVOKE", target = "Lmekanism/api/gear/config/ModuleConfigItemCreator;createConfigItem(Ljava/lang/String;Lmekanism/api/text/ILangEntry;Lmekanism/api/gear/config/ModuleConfigData;)Lmekanism/api/gear/config/IModuleConfigItem;"))
    private ILangEntry nameByDamage(ILangEntry description) {
        return () -> "mekanismtweaks.module.counter_damage";
    }

}
