package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.PageTurner;
import mekanism.client.gui.GuiMekanism;
import mekanism.client.gui.GuiMekanismTile;
import mekanism.client.gui.GuiPersonalStorageTile;
import mekanism.client.gui.item.GuiPersonalStorageItem;
import mekanism.common.inventory.container.ContainerPersonalChest;
import mekanism.common.inventory.container.item.PersonalStorageItemContainer;
import mekanism.common.tile.TileEntityPersonalChest;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GuiPersonalStorageTile.class, remap = false)
abstract class PersonalChestGui extends GuiMekanismTile<TileEntityPersonalChest, ContainerPersonalChest> {

    PersonalChestGui() {
        super(null, null);
    }

    @Override
    protected void addGuiElements() {
        super.addGuiElements();
        addButton(new PageTurner(this, (Holding.Pages) tileEntity, 61, 126));
    }

}

@Mixin(value = GuiPersonalStorageItem.class, remap = false)
abstract class PersonalChestItemGui extends GuiMekanism<PersonalStorageItemContainer> {

    PersonalChestItemGui() {
        super(null);
    }

    @Inject(method = "addGuiElements", at = @At("TAIL"))
    private void addPageTurner(CallbackInfo ci) {
        addButton(new PageTurner(this, (Holding.Pages) ((PersonalChestContainer) inventorySlots).nin$getItemInventory(), 61, 126));
    }

}
