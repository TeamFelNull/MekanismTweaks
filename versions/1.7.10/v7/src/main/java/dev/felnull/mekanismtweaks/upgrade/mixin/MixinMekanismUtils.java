package dev.felnull.mekanismtweaks.upgrade.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.upgrade.UpgradeEffect;
import mekanism.common.IUpgradeManagement;
import mekanism.common.util.MekanismUtils;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = MekanismUtils.class, remap = false)
public class MixinMekanismUtils {

    @WrapMethod(method = "getTicks")
    private static int speed(IUpgradeManagement mgmt, int def, Operation<Integer> original) {
        return UpgradeEffect.speed(mgmt.getSpeedMultiplier(), def);
    }

    @WrapMethod(method = "getEnergyPerTick")
    private static double energy(IUpgradeManagement mgmt, double def, Operation<Double> original) {
        return UpgradeEffect.energy(mgmt.getSpeedMultiplier(), mgmt.getEnergyMultiplier(), def);
    }

    @WrapMethod(method = "getMaxEnergy(Lmekanism/common/IUpgradeManagement;D)D")
    private static double energyBuffer(IUpgradeManagement mgmt, double def, Operation<Double> original) {
        return UpgradeEffect.energyBuffer(mgmt.getSpeedMultiplier(), mgmt.getEnergyMultiplier(), def);
    }

    @WrapMethod(method = "getMaxEnergy(Lnet/minecraft/item/ItemStack;Lmekanism/common/IUpgradeManagement;D)D")
    private static double itemEnergyBuffer(ItemStack itemStack, IUpgradeManagement mgmt, double def, Operation<Double> original) {
        return UpgradeEffect.energyBuffer(mgmt.getSpeedMultiplier(itemStack), mgmt.getEnergyMultiplier(itemStack), def);
    }

    @WrapMethod(method = "getSecondaryEnergyPerTickMean")
    private static double gas(IUpgradeManagement mgmt, int def, Operation<Double> original) {
        return UpgradeEffect.gas(mgmt.getSpeedMultiplier(), mgmt.getEnergyMultiplier(), def);
    }

}
