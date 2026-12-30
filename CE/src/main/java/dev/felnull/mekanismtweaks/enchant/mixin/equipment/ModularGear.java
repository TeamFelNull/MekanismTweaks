package dev.felnull.mekanismtweaks.enchant.mixin.equipment;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerEnergy;
import dev.felnull.mekanismtweaks.misc.MekaToolEnergy;
import mekanism.api.energy.IEnergizedItem;
import mekanism.mekasuit.common.content.gear.MekaSuitBreathingHelper;
import mekanism.mekasuit.common.content.gear.MekaSuitDamageHandler;
import mekanism.mekasuit.common.content.gear.MekaSuitElytraHelper;
import mekanism.mekasuit.common.content.gear.MekaSuitGravitationalHelper;
import mekanism.mekasuit.common.content.gear.MekaSuitInhalationHelper;
import mekanism.mekasuit.common.content.gear.MekaSuitJetpackHelper;
import mekanism.mekasuit.common.content.gear.MekaSuitMobilityHelper;
import mekanism.mekasuit.common.content.gear.MekaSuitNutritionalHelper;
import mekanism.mekasuit.common.content.gear.MekaSuitVisionHelper;
import mekanism.mekasuit.common.item.ItemMekaSuitArmor;
import mekanism.mekasuit.common.item.ItemMekaSuitBodyarmor;
import mekanism.mekasuit.common.item.ItemMekaTool;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The Meka-Tool's hit takes the energy of its enchantments' part too, and with Adaptive only for the part of it the target needed. */
@RequiresMod("mekanismmekasuit")
@Mixin(value = ItemMekaTool.class, remap = false)
class ModularGearHit {

    @ModifyArg(method = "hitEntity", remap = true, at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/item/ItemMekaTool;setEnergy(Lnet/minecraft/item/ItemStack;D)V", remap = false), index = 1)
    private double chargeEnchantedHit(double energy, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true, ordinal = 0) EntityLivingBase target) {
        return ((IEnergizedItem) this).getEnergy(stack) - AtomicDisassemblerEnergy.neededHitEnergy(MekaToolEnergy.hit(stack, target.getCreatureAttribute()).energy);
    }

}

/**
 * Unbreaking saves the energy the MekaSuit uses, its units' too, at each use, as the MekaSuit is no ItemEnergized, whose energy UnbreakingEnergy spares for the
 * Meka-Tool. Charging other items moves the energy rather than using it, so it keeps out.
 */
@RequiresMod("mekanismmekasuit")
@Mixin(value = {MekaSuitBreathingHelper.class, MekaSuitInhalationHelper.class, MekaSuitNutritionalHelper.class, MekaSuitVisionHelper.class}, remap = false)
class ModularGearSuit {

    @WrapWithCondition(method = {"tick", "tickServer"}, at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/item/ItemMekaSuitArmor;setEnergy(Lnet/minecraft/item/ItemStack;D)V"))
    private static boolean saveEnergy(ItemMekaSuitArmor instance, ItemStack stack, double amount) {
        return !EnchantmentEffect.negateDamage(stack);
    }

}

@RequiresMod("mekanismmekasuit")
@Mixin(value = {MekaSuitDamageHandler.class, MekaSuitInhalationHelper.class}, remap = false)
class ModularGearSuitDamage {

    @WrapWithCondition(method = "onLivingHurt", at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/item/ItemMekaSuitArmor;setEnergy(Lnet/minecraft/item/ItemStack;D)V"))
    private boolean saveEnergy(ItemMekaSuitArmor instance, ItemStack stack, double amount) {
        return !EnchantmentEffect.negateDamage(stack);
    }

}

@RequiresMod("mekanismmekasuit")
@Mixin(value = {MekaSuitElytraHelper.class, MekaSuitGravitationalHelper.class}, remap = false)
class ModularGearSuitFlight {

    @WrapWithCondition(method = "useEnergy", at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/item/ItemMekaSuitBodyarmor;setEnergy(Lnet/minecraft/item/ItemStack;D)V"))
    private static boolean saveEnergy(ItemMekaSuitBodyarmor instance, ItemStack stack, double amount) {
        return !EnchantmentEffect.negateDamage(stack);
    }

}

@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaSuitMobilityHelper.class, remap = false)
class ModularGearSuitMobility {

    @WrapWithCondition(method = "useEnergy", at = @At(value = "INVOKE", target = "Lmekanism/api/energy/IEnergizedItem;setEnergy(Lnet/minecraft/item/ItemStack;D)V"))
    private static boolean saveEnergy(IEnergizedItem instance, ItemStack stack, double amount) {
        return !EnchantmentEffect.negateDamage(stack);
    }

}

@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaSuitJetpackHelper.class, remap = false)
class ModularGearSuitHydrogen {

    @WrapWithCondition(method = "useFuel", at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/item/ItemMekaSuitBodyarmor;useGas(Lnet/minecraft/item/ItemStack;I)V"))
    private static boolean saveHydrogen(ItemMekaSuitBodyarmor instance, ItemStack stack, int amount) {
        return !EnchantmentEffect.negateDamage(stack);
    }

}

@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaSuitNutritionalHelper.class, remap = false)
class ModularGearSuitPaste {

    @WrapWithCondition(method = "tick", at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/content/gear/MekaSuitNutritionalHelper;setStored(Lnet/minecraft/item/ItemStack;I)V"))
    private static boolean savePaste(ItemStack stack, int amount) {
        return !EnchantmentEffect.negateDamage(stack);
    }

}
