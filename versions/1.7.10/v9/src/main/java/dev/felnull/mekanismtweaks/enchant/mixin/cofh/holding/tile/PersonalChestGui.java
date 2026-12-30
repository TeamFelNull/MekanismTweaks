package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.PageTurner;
import mekanism.client.gui.GuiMekanism;
import mekanism.client.gui.GuiPersonalChest;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = GuiPersonalChest.class, remap = false)
abstract class PersonalChestGui extends GuiMekanism {

    PersonalChestGui() {
        super(null);
    }

    @Override
    public void initGui() {
        super.initGui();
        buttonList.add(new PageTurner((Holding.Pages) inventorySlots, guiLeft + 61, guiTop + 134));
    }

}
