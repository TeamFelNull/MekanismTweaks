package dev.felnull.mekanismtweaks.mixin.enchant.cofh.holding.tile;

import dev.felnull.mekanismtweaks.IHoldingContainer;
import mekanism.client.gui.GuiPersonalChest;
import net.minecraft.client.gui.inventory.GuiContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = GuiPersonalChest.class, remap = false)
public class PersonalChestGui {

    @Unique
    private IHoldingContainer mekanismTweaks$container() {
        return (IHoldingContainer) ((GuiContainer) (Object) this).inventorySlots;
    }

    @ModifyConstant(method = {"<init>(Lnet/minecraft/entity/player/InventoryPlayer;Lmekanism/common/tile/TileEntityPersonalChest;)V", "<init>(Lnet/minecraft/entity/player/InventoryPlayer;Lmekanism/common/inventory/InventoryPersonalChest;)V"}, constant = @Constant(intValue = 26))
    private int holdingWidth(int width) {
        return width + mekanismTweaks$container().getExtraWidth();
    }

    @ModifyConstant(method = {"<init>(Lnet/minecraft/entity/player/InventoryPlayer;Lmekanism/common/tile/TileEntityPersonalChest;)V", "<init>(Lnet/minecraft/entity/player/InventoryPlayer;Lmekanism/common/inventory/InventoryPersonalChest;)V"}, constant = @Constant(intValue = 64))
    private int holdingHeight(int height) {
        return height + mekanismTweaks$container().getExtraHeight();
    }

    @ModifyArg(method = "drawGuiContainerForegroundLayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/FontRenderer;drawString(Ljava/lang/String;III)I", ordinal = 1), index = 1, remap = true)
    private int centerInventoryLabel(int x) {
        return x + mekanismTweaks$container().getExtraWidth() / 2;
    }

}
