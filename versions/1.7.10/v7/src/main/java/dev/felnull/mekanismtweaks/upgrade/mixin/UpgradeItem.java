package dev.felnull.mekanismtweaks.upgrade.mixin;

import mekanism.common.item.ItemMachineUpgrade;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = ItemMachineUpgrade.class, remap = false)
public class UpgradeItem {

    /** Allows all upgrades to stack up to 64. */
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemMachineUpgrade;setMaxStackSize(I)Lnet/minecraft/item/Item;", remap = true))
    private int stackUpTo64(int p_77625_1_) {
        return 64;
    }

}
