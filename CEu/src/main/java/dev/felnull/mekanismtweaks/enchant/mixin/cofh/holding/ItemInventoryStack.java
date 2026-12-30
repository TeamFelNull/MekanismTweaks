package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import mekanism.common.inventory.ItemStackMekanismInventory;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ItemStackMekanismInventory.class, remap = false)
public interface ItemInventoryStack {

    @Accessor("stack")
    ItemStack nin$getStack();

}
