package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.PagedRoom;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.common.inventory.slot.BasicInventorySlot;
import mekanism.common.tile.TileEntityPersonalChest;
import mekanism.common.tile.prefab.TileEntityContainerBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import java.util.function.BiPredicate;

/**
 * CEu makes the slots, placed for the GUI, before the level comes, so the level makes them again.
 */
@Mixin(value = TileEntityPersonalChest.class, remap = false)
public abstract class PersonalChestTile extends TileEntityContainerBlock implements Holding.Tile, Holding.Pages, PagedRoom.Finder<EnumFacing> {

    @Unique private int nin$holding;
    @Unique private int nin$page;
    @Unique private final PagedRoom nin$room = new PagedRoom();

    PersonalChestTile() {
        super(null);
    }

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
        if (getInventorySlots(null).size() == 54 * nin$getPages()) return;
        ((Holding.Slots) this).nin$remakeSlots();
        nin$room.clear();
        nin$page = Math.min(nin$page, nin$getPages() - 1);
    }

    @Override
    public int nin$getPages() {
        return EnchantmentEffect.holdingPages(nin$holding);
    }

    @Override
    public int nin$getPage() {
        return nin$page;
    }

    @Override
    public void nin$setPage(int page) {
        nin$page = page;
    }

    @Override
    public int nin$nextSlot(int from, ItemStack stack, EnumFacing side) {
        return nin$getPages() > 1 ? nin$room.nextSlot(getInventorySlots(side), from, stack) : from;
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, EnumFacing side, Action action) {
        return nin$nextSlot(slot, stack, side) == slot ? super.insertItem(slot, stack, side, action) : stack;
    }

    @ModifyConstant(method = "getInitialInventory", constant = @Constant(intValue = 6))
    private int holdingRows(int rows) {
        return rows * nin$getPages();
    }

    @WrapOperation(method = "getInitialInventory", at = @At(value = "INVOKE", target = "Lmekanism/common/inventory/slot/BasicInventorySlot;at(Ljava/util/function/BiPredicate;Ljava/util/function/BiPredicate;Lmekanism/api/IContentsListener;II)Lmekanism/common/inventory/slot/BasicInventorySlot;"))
    private BasicInventorySlot placeOnPage(BiPredicate<ItemStack, AutomationType> canExtract, BiPredicate<ItemStack, AutomationType> canInsert, IContentsListener listener, int x, int y, Operation<BasicInventorySlot> original) {
        int page = (y - 18) / (6 * 18);
        return nin$onPage(page, original.call(canExtract, canInsert, listener, x, y - page * 6 * 18));
    }

}
