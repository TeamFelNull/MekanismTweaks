package dev.felnull.mekanismtweaks.mixin.enchant.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.HoldingChestGui;
import dev.felnull.mekanismtweaks.IHoldingContainer;
import mekanism.client.gui.GuiMekanism;
import mekanism.client.gui.GuiPersonalChest;
import net.minecraft.client.gui.inventory.GuiContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = GuiMekanism.class, remap = false)
public class PersonalChestTexture {

    @WrapOperation(method = "drawGuiContainerBackgroundLayer(FII)V", at = @At(value = "INVOKE", target = "Lmekanism/client/gui/GuiMekanism;drawTexturedModalRect(IIIIII)V", remap = true), remap = true)
    private void drawHoldingChest(GuiMekanism instance, int x, int y, int textureX, int textureY, int width, int height, Operation<Void> original) {
        if (instance instanceof GuiPersonalChest) {
            IHoldingContainer container = (IHoldingContainer) ((GuiContainer) instance).inventorySlots;
            if (container.getChestSlots() > 54) {
                HoldingChestGui.draw(instance, x, y, container.getChestColumns(), container.getChestRows());
                return;
            }
        }
        original.call(instance, x, y, textureX, textureY, width, height);
    }

}
