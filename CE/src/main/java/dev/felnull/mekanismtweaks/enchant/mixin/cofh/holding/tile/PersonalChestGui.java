package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.PageTurner;
import mekanism.client.gui.GuiMekanismTile;
import mekanism.client.gui.GuiPersonalChest;
import mekanism.ultimate.client.gui.GuiPersonalBarrel;
import mekanism.common.tile.TileEntityPersonalChest;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = GuiPersonalChest.class, remap = false)
abstract class PersonalChestGui extends GuiMekanismTile<TileEntityPersonalChest> {

    PersonalChestGui() {
        super(null, null);
    }

    @Override
    public void initGui() {
        super.initGui();
        buttonList.add(new PageTurner((Holding.Pages) inventorySlots, guiLeft + 61, guiTop + 134));
    }

}

@Mixin(value = GuiPersonalBarrel.class, remap = false)
abstract class PersonalBarrelGui extends GuiMekanismTile<TileEntityPersonalChest> {

    PersonalBarrelGui() {
        super(null, null);
    }

    @Override
    public void initGui() {
        super.initGui();
        buttonList.add(new PageTurner((Holding.Pages) inventorySlots, guiLeft + 61, guiTop + 134));
    }

}
