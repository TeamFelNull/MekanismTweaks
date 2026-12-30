package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.IContentsListener;
import mekanism.common.inventory.InventoryPersonalChest;
import mekanism.common.inventory.ItemStackMekanismInventory;
import mekanism.common.inventory.slot.BasicInventorySlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = InventoryPersonalChest.class, remap = false)
public abstract class PersonalChestInventory extends ItemStackMekanismInventory implements Holding.Pages {

    @Unique private int nin$page;

    PersonalChestInventory() {
        super(null);
    }

    @Override
    public int nin$getPages() {
        return EnchantmentEffect.holdingPages(stack);
    }

    @Override
    public int nin$getPage() {
        return nin$page;
    }

    @Override
    public void nin$setPage(int page) {
        nin$page = page;
    }

    @ModifyConstant(method = "getInitialInventory", constant = @Constant(intValue = 6))
    private int holdingRows(int rows) {
        return rows * nin$getPages();
    }

    @WrapOperation(method = "getInitialInventory", at = @At(value = "INVOKE", target = "Lmekanism/common/inventory/slot/BasicInventorySlot;at(Lmekanism/api/IContentsListener;II)Lmekanism/common/inventory/slot/BasicInventorySlot;"))
    private BasicInventorySlot placeOnPage(IContentsListener listener, int x, int y, Operation<BasicInventorySlot> original) {
        int page = (y - 18) / (6 * 18);
        return nin$onPage(page, original.call(listener, x, y - page * 6 * 18));
    }

}
