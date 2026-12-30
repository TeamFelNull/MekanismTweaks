package dev.felnull.mekanismtweaks.enchant.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.api.energy.EnergizedItemManager;
import mekanism.common.integration.forgeenergy.ForgeEnergyItemWrapper;
import mekanism.common.integration.ic2.IC2ItemManager;
import mekanism.common.integration.tesla.TeslaItemWrapper;
import mekanism.common.item.ItemEnergized;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Unbreaking spares the energy a Mekanism item loses in any way but giving it to another storage, as vanilla's spares the durability lost to any cause. The
 * ways of giving below mark themselves, so what they move keeps out.
 */
@Mixin(value = ItemEnergized.class, remap = false)
class UnbreakingEnergy {

    @WrapMethod(method = "setEnergy")
    private void spareEnergy(ItemStack itemStack, double amount, Operation<Void> original) {
        if (amount >= ((ItemEnergized) (Object) this).getEnergy(itemStack) || EnchantmentEffect.givingEnergy() || !EnchantmentEffect.negateDamage(itemStack))
            original.call(itemStack, amount);
    }

    @WrapMethod(method = "extractEnergy")
    private int giveEnergy(ItemStack theItem, int energy, boolean simulate, Operation<Integer> original) {
        return EnchantmentEffect.givingEnergy(() -> original.call(theItem, energy, simulate));
    }

}

@Mixin(value = EnergizedItemManager.class, remap = false)
class UnbreakingEnergyDischarge {

    @WrapMethod(method = "discharge")
    private static double giveEnergy(ItemStack itemStack, double amount, Operation<Double> original) {
        return EnchantmentEffect.givingEnergy(() -> original.call(itemStack, amount));
    }

}

@Mixin(value = IC2ItemManager.class, remap = false)
class UnbreakingEnergyIC2 {

    @WrapMethod(method = "discharge")
    private double giveEnergy(ItemStack itemStack, double amount, int tier, boolean ignoreTransferLimit, boolean external, boolean simulate, Operation<Double> original) {
        return EnchantmentEffect.givingEnergy(() -> original.call(itemStack, amount, tier, ignoreTransferLimit, external, simulate));
    }

}

@Mixin(value = ForgeEnergyItemWrapper.class, remap = false)
class UnbreakingEnergyForge {

    @WrapMethod(method = "extractEnergy")
    private int giveEnergy(int maxExtract, boolean simulate, Operation<Integer> original) {
        return EnchantmentEffect.givingEnergy(() -> original.call(maxExtract, simulate));
    }

}

@Mixin(value = TeslaItemWrapper.class, remap = false)
class UnbreakingEnergyTesla {

    @WrapMethod(method = "takePower")
    private long giveEnergy(long power, boolean simulate, Operation<Long> original) {
        return EnchantmentEffect.givingEnergy(() -> original.call(power, simulate));
    }

}
