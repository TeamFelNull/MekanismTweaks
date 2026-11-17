package dev.felnull.mekanismtweaks.mixin.enchant.cofh.holding.tile;

import dev.felnull.mekanismtweaks.IHoldingContainer;
import mekanism.client.gui.GuiPersonalChest;
import mekanism.client.gui.element.GuiTileEntityElement;
import mekanism.client.gui.element.tab.GuiSecurityTab;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = GuiSecurityTab.class, remap = false)
public abstract class PersonalChestTab extends GuiTileEntityElement<TileEntity> {

    PersonalChestTab() {
        super(null, null, null, null);
    }

    @ModifyConstant(method = {"getBounds", "renderBackground", "inBounds"}, constant = {@Constant(intValue = 176), @Constant(intValue = 179), @Constant(intValue = 197)})
    private int besideHoldingChest(int x) {
        if (!(guiObj instanceof GuiPersonalChest)) return x;
        return x + ((IHoldingContainer) ((GuiContainer) guiObj).inventorySlots).getExtraWidth();
    }

}
