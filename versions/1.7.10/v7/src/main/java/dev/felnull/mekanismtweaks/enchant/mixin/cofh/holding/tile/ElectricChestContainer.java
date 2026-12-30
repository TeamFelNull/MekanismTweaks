package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.inventory.container.ContainerElectricChest;
import mekanism.common.inventory.slot.SlotElectricChest;
import net.minecraft.inventory.IInventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = ContainerElectricChest.class, remap = false)
public abstract class ElectricChestContainer implements Holding.Pages {

    @Unique private int nin$page;

    @Shadow public abstract IInventory getInv();

    @Override
    public int nin$getPages() {
        return getInv().getSizeInventory() / 54;
    }

    @Override
    public int nin$getPage() {
        return nin$page;
    }

    @Override
    public void nin$setPage(int page) {
        nin$page = page;
    }

    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 6))
    private int holdingRows(int rows) {
        return rows * nin$getPages();
    }

    /** The slots of the pages after the first are after the energy slot, which stays at 54. */
    @WrapOperation(method = "<init>", at = @At(value = "NEW", target = "(Lnet/minecraft/inventory/IInventory;III)Lmekanism/common/inventory/slot/SlotElectricChest;", ordinal = 0))
    private SlotElectricChest placeOnPage(IInventory inventory, int index, int x, int y, Operation<SlotElectricChest> original) {
        int page = index / 54;
        return nin$onPage(page, original.call(inventory, page == 0 ? index : index + 1, x, y - page * 6 * 18));
    }

    /** The container's energy slot comes after all pages, and the player's slots after it. */
    @ModifyConstant(method = "transferStackInSlot", constant = {@Constant(intValue = 54), @Constant(intValue = 55)}, remap = true)
    private int holdingChestSlots(int slot) {
        return slot + 54 * (nin$getPages() - 1);
    }

}
