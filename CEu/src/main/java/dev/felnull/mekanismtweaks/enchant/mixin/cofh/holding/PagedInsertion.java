package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import dev.felnull.mekanismtweaks.enchant.PagedRoom;
import mekanism.common.capabilities.holder.IHolder;
import mekanism.common.capabilities.proxy.ProxyHandler;
import mekanism.common.capabilities.proxy.ProxyItemHandler;
import mekanism.common.inventory.slot.BasicInventorySlot;
import mekanism.common.lib.inventory.TransitRequest;
import mekanism.api.inventory.ISidedItemHandler;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.items.IItemHandler;
import org.apache.commons.lang3.ArrayUtils;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mekanism's ejection goes straight to the slots of a paged storage with room for the item, in the same order, rather than trying thousands one by one. */
@Mixin(value = TransitRequest.class, remap = false)
public class PagedInsertion {

    @WrapOperation(method = "addToInventoryUnchecked(Lnet/minecraftforge/items/IItemHandler;I)Lmekanism/common/lib/inventory/TransitRequest$TransitResponse;", at = @At(value = "INVOKE", target = "Lnet/minecraftforge/items/IItemHandler;insertItem(ILnet/minecraft/item/ItemStack;Z)Lnet/minecraft/item/ItemStack;"))
    private ItemStack skipToRoom(IItemHandler inventory, int slot, ItemStack stack, boolean simulate, Operation<ItemStack> original, @Local(ordinal = 2) LocalIntRef i) {
        return nin$insertNext(inventory, slot, stack, simulate, original, i);
    }

    @WrapOperation(method = "getPredictedInsert", at = @At(value = "INVOKE", target = "Lnet/minecraftforge/items/IItemHandler;insertItem(ILnet/minecraft/item/ItemStack;Z)Lnet/minecraft/item/ItemStack;"))
    private ItemStack skipToPredictedRoom(IItemHandler inventory, int slot, ItemStack stack, boolean simulate, Operation<ItemStack> original, @Local LocalIntRef i) {
        return nin$insertNext(inventory, slot, stack, simulate, original, i);
    }

    @Unique
    private ItemStack nin$insertNext(IItemHandler inventory, int slot, ItemStack stack, boolean simulate, Operation<ItemStack> original, LocalIntRef i) {
        if (!(inventory instanceof PagedRoom.Finder)) return original.call(inventory, slot, stack, simulate);
        int next = ((PagedRoom.Finder<?>) inventory).nin$nextSlot(slot, stack, null);
        i.set(next);
        return next < inventory.getSlots() ? original.call(inventory, next, stack, simulate) : stack;
    }

}

@Mixin(value = ProxyItemHandler.class, remap = false)
abstract class PagedInsertionHandler extends ProxyHandler implements PagedRoom.Finder<Void> {

    @Shadow @Final private ISidedItemHandler inventory;

    PagedInsertionHandler(EnumFacing side, IHolder holder) {
        super(side, holder);
    }

    @SuppressWarnings("unchecked")
    @Override
    public int nin$nextSlot(int from, ItemStack stack, Void ignored) {
        return inventory instanceof PagedRoom.Finder ? ((PagedRoom.Finder<EnumFacing>) inventory).nin$nextSlot(from, stack, side) : from;
    }

}

/** Even the changes without an update, which only the comparator hears of. */
@Mixin(value = BasicInventorySlot.class, remap = false)
class PagedInsertionSlot implements PagedRoom.Watched {

    @Unique private Runnable[] nin$watchers = {};

    @Override
    public void nin$watch(Runnable watcher) {
        nin$watchers = ArrayUtils.add(nin$watchers, watcher);
    }

    @Inject(method = "notifyComparatorListener", at = @At("HEAD"))
    private void tellWatchers(CallbackInfo ci) {
        for (Runnable watcher : nin$watchers) watcher.run();
    }

}
