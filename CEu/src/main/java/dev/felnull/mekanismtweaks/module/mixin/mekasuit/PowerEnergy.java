package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.api.gear.IModule;
import moremekasuitmodules.common.MekaSuitMoreModules;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Each piece takes for the attack damage its Power Enhancement Units add to a hit as much as Meka-Tool for its own, and adds none without it. */
@RequiresMod("moremekasuitmodules")
@Mixin(EntityPlayer.class)
abstract class PowerEnergy extends EntityLivingBase {

    PowerEnergy(World world) {
        super(world);
    }

    @ModifyExpressionValue(method = "attackTargetEntityWithCurrentItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/ai/attributes/IAttributeInstance;getAttributeValue()D", ordinal = 0))
    private double leaveOutUnpowered(double damage) {
        for (IModule<?> power : ModuleEffect.worn(this, MekaSuitMoreModules.POWER_ENHANCEMENT_UNIT)) if (!power.canUseEnergy(this, nin$energy(power))) damage -= power.getInstalledCount();
        return damage;
    }

    @ModifyExpressionValue(method = "attackTargetEntityWithCurrentItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;attackEntityFrom(Lnet/minecraft/util/DamageSource;F)Z", ordinal = 0))
    private boolean payForPower(boolean hit) {
        if (hit) for (IModule<?> power : ModuleEffect.worn(this, MekaSuitMoreModules.POWER_ENHANCEMENT_UNIT)) if (power.canUseEnergy(this, nin$energy(power))) power.useEnergy(this, nin$energy(power));
        return hit;
    }

    @Unique
    private static double nin$energy(IModule<?> power) {
        return (double) MekanismTweaks.energyUsagePower * power.getInstalledCount();
    }

}
