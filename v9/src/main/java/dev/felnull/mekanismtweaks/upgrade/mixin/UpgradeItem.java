package dev.felnull.mekanismtweaks.upgrade.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = mekanism.common.item.ItemUpgrade.class, remap = false)
public class UpgradeItem {

    /** Allows all upgrades to stack up to 64. */
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemUpgrade;setMaxStackSize(I)Lnet/minecraft/item/Item;", remap = true))
    private int stackUpTo64(int maxStackSize) {
        return 64;
    }

}
