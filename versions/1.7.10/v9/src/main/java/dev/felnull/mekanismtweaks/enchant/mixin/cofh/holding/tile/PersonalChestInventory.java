package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import mekanism.common.inventory.InventoryPersonalChest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = InventoryPersonalChest.class, remap = false)
public class PersonalChestInventory {

    @ModifyArg(method = "<init>(Lnet/minecraft/item/ItemStack;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/inventory/InventoryBasic;<init>(Ljava/lang/String;ZI)V", remap = true), index = 2)
    private static int holdingSlots(int slotCount, @Local(argsOnly = true) ItemStack stack) {
        return slotCount + 54 * (EnchantmentEffect.holdingPages(stack) - 1);
    }

    @ModifyArg(method = "<init>(Lnet/minecraft/entity/player/EntityPlayer;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/inventory/InventoryBasic;<init>(Ljava/lang/String;ZI)V", remap = true), index = 2)
    private static int holdingSlotsInHand(int slotCount, @Local(argsOnly = true) EntityPlayer player) {
        return slotCount + 54 * (EnchantmentEffect.holdingPages(player.getCurrentEquippedItem()) - 1);
    }

}
