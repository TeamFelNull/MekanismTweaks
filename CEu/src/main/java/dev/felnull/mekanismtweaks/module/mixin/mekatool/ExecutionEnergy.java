package dev.felnull.mekanismtweaks.module.mixin.mekatool;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import moremekasuitmodules.common.content.gear.mekanism.mekatool.MekaToolCombatHandler;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

/** By the health it takes past the hit, 10 times MekaSuit's for the damage it absorbs. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = MekaToolCombatHandler.class, remap = false)
class ExecutionEnergy {

    @WrapOperation(method = "onLivingDamage", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekatool/MekaToolCombatHandler;consumeToolEnergy(Lnet/minecraft/entity/player/EntityPlayer;D)Z"))
    private boolean payForHealth(EntityPlayer player, double usage, Operation<Boolean> original, @Local(argsOnly = true) LivingDamageEvent event) {
        float health = Math.max(0, event.getEntityLiving().getHealth() - event.getAmount());
        return original.call(player, (double) MekanismTweaks.energyUsageExecution * health);
    }

}
