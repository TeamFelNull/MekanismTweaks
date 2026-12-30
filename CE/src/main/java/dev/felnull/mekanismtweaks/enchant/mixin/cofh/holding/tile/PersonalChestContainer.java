package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.inventory.container.ContainerPersonalChest;
import mekanism.common.inventory.slot.SlotPersonalChest;
import net.minecraft.inventory.IInventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = ContainerPersonalChest.class, remap = false)
public abstract class PersonalChestContainer implements Holding.Pages {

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

    @ModifyConstant(method = "addSlots", constant = @Constant(intValue = 6))
    private int holdingRows(int rows) {
        return rows * nin$getPages();
    }

    @WrapOperation(method = "addSlots", at = @At(value = "NEW", target = "(Lnet/minecraft/inventory/IInventory;III)Lmekanism/common/inventory/slot/SlotPersonalChest;"))
    private SlotPersonalChest placeOnPage(IInventory inventory, int index, int x, int y, Operation<SlotPersonalChest> original) {
        int page = index / 54;
        return nin$onPage(page, original.call(inventory, index, x, y - page * 6 * 18));
    }

    @ModifyConstant(method = "transferStackInSlot", constant = @Constant(intValue = 54), remap = true)
    private int holdingChestSlots(int slots) {
        return slots * nin$getPages();
    }

    @ModifyConstant(method = "slotClick", constant = @Constant(intValue = 81), remap = true)
    private int holdingHotbarStart(int start) {
        return start + 54 * (nin$getPages() - 1);
    }

}
