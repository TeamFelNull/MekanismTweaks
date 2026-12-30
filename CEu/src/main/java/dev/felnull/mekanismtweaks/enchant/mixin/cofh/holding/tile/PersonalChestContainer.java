package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import mekanism.common.inventory.InventoryPersonalChest;
import mekanism.common.inventory.container.item.PersonalStorageItemContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = PersonalStorageItemContainer.class, remap = false)
public interface PersonalChestContainer {

    @Accessor("itemInventory")
    InventoryPersonalChest nin$getItemInventory();

}
