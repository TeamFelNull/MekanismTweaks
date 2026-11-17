package dev.felnull.mekanismtweaks.mixin.enchant.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import dev.felnull.mekanismtweaks.IHoldingContainer;
import dev.felnull.mekanismtweaks.IHoldingTile;
import mekanism.common.inventory.InventoryPersonalChest;
import mekanism.common.inventory.container.ContainerPersonalChest;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = ContainerPersonalChest.class, remap = false)
public abstract class PersonalChestContainer implements IHoldingContainer {

    @Unique
    private int mekanismTweaks$slots = 54;

    @Shadow
    public abstract IInventory getInv();

    @Override
    public int getChestSlots() {
        return mekanismTweaks$slots;
    }

    @Inject(method = "addAndOpen", at = @At("HEAD"))
    private void holdingSlots(InventoryPlayer inventory, CallbackInfo ci) {
        IInventory inv = getInv();
        if (inv instanceof IHoldingTile) mekanismTweaks$slots = EnchantmentEffect.holdingSlots(54, ((IHoldingTile) inv).getHoldingLevel());
        else if (inv instanceof InventoryPersonalChest) mekanismTweaks$slots = EnchantmentEffect.holdingSlots(54, ((InventoryPersonalChest) inv).getStack());
    }

    @ModifyConstant(method = "addSlots", constant = @Constant(intValue = 6))
    private int holdingRows(int rows) {
        return getChestRows();
    }

    @ModifyConstant(method = "addSlots", constant = @Constant(intValue = 9))
    private int holdingColumns(int columns) {
        return getChestColumns();
    }

    @ModifyReturnValue(method = "getInventoryOffset", at = @At("RETURN"))
    private int holdingInventoryOffset(int original) {
        return original + getExtraHeight();
    }

    @Inject(method = "addAndOpen", at = @At(value = "INVOKE", target = "Lmekanism/common/inventory/container/ContainerPersonalChest;openInventory(Lnet/minecraft/entity/player/InventoryPlayer;)V"))
    private void centerPlayerInventory(InventoryPlayer inventory, CallbackInfo ci) {
        List<Slot> slots = ((Container) (Object) this).inventorySlots;
        for (int slot = mekanismTweaks$slots; slot < slots.size(); slot++) slots.get(slot).xPos += getExtraWidth() / 2;
    }

    @ModifyConstant(method = "transferStackInSlot", constant = @Constant(intValue = 54), remap = true)
    private int holdingChestSlots(int slots) {
        return mekanismTweaks$slots;
    }

    @ModifyConstant(method = "slotClick", constant = @Constant(intValue = 81), remap = true)
    private int holdingHotbarStart(int start) {
        return mekanismTweaks$slots + 27;
    }

}
