package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.PageTurner;
import mekanism.client.gui.GuiElectricChest;
import mekanism.client.gui.GuiMekanism;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GuiElectricChest.class, remap = false)
abstract class ElectricChestGui extends GuiMekanism {

    ElectricChestGui() {
        super(null);
    }

    @Inject(method = "initGui", at = @At("TAIL"), remap = true)
    private void addPageTurner(CallbackInfo ci) {
        buttonList.add(new PageTurner((Holding.Pages) inventorySlots, guiLeft + 61, guiTop + 134));
    }

    /** Whether it is locked is said right of the page turner. */
    @ModifyConstant(method = "drawGuiContainerForegroundLayer", constant = @Constant(intValue = 97), remap = true)
    private int moveLockLabel(int x) {
        return ((Holding.Pages) inventorySlots).nin$getPages() > 1 ? 120 : x;
    }

}
