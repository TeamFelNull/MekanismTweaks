package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import mekanism.mekasuit.common.config.MekaSuitConfig;
import mekanism.mekasuit.common.content.gear.MekaSuitMobilityHandler;
import mekanism.mekasuit.common.content.gear.MekaSuitMobilityHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaSuitMobilityHandler.class, remap = false)
class SwimBoost {

    @Inject(method = "tickSwimBoost", at = @At("HEAD"))
    private static void boostSwimming(EntityPlayer player, ItemStack pants, CallbackInfo ci) {
        int boost = MekaSuitMobilityHelper.getHydrostaticLevel(pants);
        ModuleEffect.boostSwimming(player, player.isInWater() && MekaSuitMobilityHelper.hasSwimBoost(pants)
                && MekaSuitMobilityHelper.canUseEnergy(pants, player, MekaSuitConfig.suitHydrostaticRepulsionUsage * boost) ? boost : 0);
    }

    @Inject(method = "onPlayerTick", at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/content/gear/MekaSuitMobilityHandler;releaseStepAssist(Lnet/minecraft/entity/player/EntityPlayer;)V"))
    private void stopSwimBoost(CallbackInfo ci, @Local EntityPlayer player) {
        ModuleEffect.boostSwimming(player, 0); // Without the MekaSuit's pants and boots, tickSwimBoost is skipped.
    }

    @ModifyExpressionValue(method = "tickSwimBoost", at = @At(value = "FIELD", target = "Lmekanism/mekasuit/common/config/MekaSuitConfig;suitHydrostaticRepulsionUsage:J"))
    private static long payForSwimBoost(long usage, @Local(argsOnly = true) ItemStack pants) {
        return usage * MekaSuitMobilityHelper.getHydrostaticLevel(pants);
    }

    @ModifyExpressionValue(method = "tickSwimBoost", at = @At(value = "INVOKE", target = "Ljava/lang/Math;sqrt(D)D"))
    private static double replaceMotionBoost(double horizontal) {
        return 0; // The swim speed takes the place of CE's speeding up of the motion.
    }

}

@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaSuitMobilityHelper.class, remap = false)
class SwimBoostFromFirst {

    @ModifyConstant(method = "hasSwimBoost", constant = @Constant(intValue = 4))
    private static int boostFromFirstUnit(int stacks) {
        return 1;
    }

}
