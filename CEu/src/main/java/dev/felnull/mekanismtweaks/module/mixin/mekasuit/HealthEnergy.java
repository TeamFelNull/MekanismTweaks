package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.google.common.collect.Multimap;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.gear.ICustomModule;
import mekanism.api.gear.IModule;
import mekanism.api.gear.ModuleData;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleHPBootsUnit;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Each unit's max health takes energy every tick, and is gone without it. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleHPBootsUnit.class, remap = false)
abstract class HealthEnergy implements ICustomModule<ModuleHPBootsUnit> {

    @Override
    public void tickServer(IModule<ModuleHPBootsUnit> module, EntityPlayer player) {
        if (nin$isPowered(module)) module.useEnergy(player, (double) MekanismTweaks.energyUsageHP * module.getInstalledCount());
    }

    @Inject(method = "multimapModule", at = @At("HEAD"), cancellable = true)
    private void leaveOutUnpowered(IModule<ModuleHPBootsUnit> module, ItemStack stack, EntityEquipmentSlot slot, Multimap<String, AttributeModifier> multimap, CallbackInfo ci) {
        if (!nin$isPowered(module)) ci.cancel();
    }

    @Unique
    private static boolean nin$isPowered(IModule<?> module) {
        IEnergyContainer energy = module.getEnergyContainer();
        return energy != null && energy.getEnergy() >= (double) MekanismTweaks.energyUsageHP * module.getInstalledCount();
    }

}

/** Taking energy, it can be turned off in the Module Tweaker, which MoreMekaSuitModules leaves out. */
@RequiresMod("moremekasuitmodules")
@Mixin(value = ModuleData.class, remap = false)
class HealthSwitch {

    @ModifyReturnValue(method = "isNoDisable", at = @At("RETURN"))
    private boolean canDisable(boolean original) {
        return original && !((ModuleData<?>) (Object) this).getName().equals("hp_boots_unit");
    }

}
