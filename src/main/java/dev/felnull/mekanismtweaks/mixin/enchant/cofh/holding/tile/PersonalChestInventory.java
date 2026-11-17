package dev.felnull.mekanismtweaks.mixin.enchant.cofh.holding.tile;

import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import mekanism.common.inventory.InventoryPersonalChest;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = InventoryPersonalChest.class, remap = false)
public class PersonalChestInventory {

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/inventory/InventoryBasic;<init>(Ljava/lang/String;ZI)V", remap = true), index = 2)
    private static int holdingSlots(int slotCount, @Local(argsOnly = true) ItemStack stack) {
        return EnchantmentEffect.holdingSlots(slotCount, stack);
    }

}
