package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.gear.IModule;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.CounterattackHandler;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleCounterattackUnit;
import moremekasuitmodules.common.MekaSuitMoreModules;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.DamageSource;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Each piece takes for the damage its units return as much as MekaSuit for damage it absorbs, and returns none without it. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = CounterattackHandler.class, remap = false)
class CounterattackEnergy {

    @WrapOperation(method = "onLivingAttack", at = @At(value = "INVOKE", target = "Lmoremekasuitmodules/common/content/gear/mekanism/mekasuit/CounterattackHandler;getEffectiveCounterModules(Lnet/minecraft/entity/EntityLivingBase;)I"))
    private int leaveOutUnpowered(EntityLivingBase wearer, Operation<Integer> original, @Local(argsOnly = true) LivingAttackEvent event) {
        int units = original.call(wearer);
        for (IModule<?> module : ModuleEffect.worn(wearer, MekaSuitMoreModules.COUNTERATTACK_UNIT)) if (!nin$isPowered(module, event.getAmount())) units -= nin$units(module);
        return units;
    }

    @WrapOperation(method = "onLivingAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;attackEntityFrom(Lnet/minecraft/util/DamageSource;F)Z", remap = true))
    private boolean payForDamage(EntityLivingBase attacker, DamageSource source, float damage, Operation<Boolean> original, @Local(argsOnly = true) LivingAttackEvent event) {
        boolean hit = original.call(attacker, source, damage);
        if (hit) for (IModule<?> module : ModuleEffect.worn(event.getEntityLiving(), MekaSuitMoreModules.COUNTERATTACK_UNIT))
            if (nin$isPowered(module, event.getAmount())) module.useEnergy(event.getEntityLiving(), nin$energy(module, event.getAmount()));
        return hit;
    }

    @Unique
    private static int nin$units(IModule<?> module) {
        return ((ModuleCounterattackUnit) module.getCustomInstance()).getEffectiveCount(module.getInstalledCount());
    }

    @Unique
    private static double nin$energy(IModule<?> module, float damage) {
        return (double) MekanismTweaks.energyUsageCounterattack * damage * nin$units(module) / 10;
    }

    /** For mobs too, for whom the module answers it can use none. */
    @Unique
    private static boolean nin$isPowered(IModule<?> module, float damage) {
        IEnergyContainer energy = module.getEnergyContainer();
        return energy != null && energy.getEnergy() >= nin$energy(module, damage);
    }

}
