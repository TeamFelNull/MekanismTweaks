package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.PageTurner;
import dev.felnull.mekanismtweaks.enchant.PagedRoom;
import mekanism.api.Action;
import mekanism.api.IContentsListener;
import mekanism.api.inventory.IInventorySlot;
import mekanism.client.gui.GuiConfigurableTile;
import mekanism.client.gui.GuiHybridStorage;
import mekanism.common.capabilities.fluid.BasicFluidTank;
import mekanism.common.capabilities.fluid.VariableCapacityFluidTank;
import mekanism.common.capabilities.gas.BasicGasTank;
import mekanism.common.capabilities.gas.VariableCapacityGasTank;
import mekanism.common.capabilities.holder.slot.IInventorySlotHolder;
import mekanism.common.capabilities.holder.slot.InventorySlotHelper;
import mekanism.common.inventory.container.ContainerHybridStorage;
import mekanism.common.inventory.slot.BasicInventorySlot;
import mekanism.common.tile.TileEntityHybridStorage;
import mekanism.common.tile.component.TileComponentConfig;
import mekanism.common.tile.prefab.TileEntityContainerBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * CEu makes the Hybrid Storage's gas and fluid tanks of a fixed capacity with the tile, before the level is known, so they become tanks asking it. The item
 * slots come in 4 pages per level, the rest after all of CEu's own for these to keep their places.
 */
@Mixin(value = TileEntityHybridStorage.class, remap = false)
public abstract class HybridStorageTile extends TileEntityContainerBlock implements Holding.PlacedTile, Holding.Pages, PagedRoom.Finder<EnumFacing> {

    @Shadow public TileComponentConfig configComponent;
    @Shadow @Final private List<IInventorySlot> storageSlots;
    @Unique private int nin$holding;
    @Unique private int nin$madePages;
    @Unique private int nin$page;
    @Unique private final PagedRoom nin$room = new PagedRoom();

    HybridStorageTile() {
        super(null);
    }

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
        if (nin$madePages == nin$getPages()) return;
        ((Holding.Slots) this).nin$remakeSlots();
        nin$room.clear();
        configComponent.setupItemStorageConfig(storageSlots);
        nin$page = Math.min(nin$page, nin$madePages - 1);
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

    @ModifyReturnValue(method = {"getMaxEnergy", "getMaxOutput"}, at = @At("RETURN"))
    private double holdingEnergy(double original) {
        return EnchantmentEffect.holdingCapacity(original, nin$holding);
    }

    @Inject(method = "getInitialInventory", at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/holder/slot/InventorySlotHelper;build()Lmekanism/common/capabilities/holder/slot/IInventorySlotHolder;"))
    private void addPages(IContentsListener listener, CallbackInfoReturnable<IInventorySlotHolder> cir, @Local InventorySlotHelper builder) {
        nin$madePages = nin$getPages();
        int size = storageSlots.size();
        for (int slot = 0; slot < size * nin$madePages; slot++) {
            BasicInventorySlot first = (BasicInventorySlot) storageSlots.get(slot % size);
            if (slot >= size) storageSlots.add(builder.addSlot(BasicInventorySlot.at(listener, first.getGuiX(), first.getGuiY())));
            nin$onPage(slot / size, (BasicInventorySlot) storageSlots.get(slot));
        }
    }

    @WrapOperation(method = {"getOrCreateGasTank1", "getOrCreateGasTank2"}, at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/gas/BasicGasTank;create(ILmekanism/api/IContentsListener;)Lmekanism/common/capabilities/gas/BasicGasTank;"))
    private BasicGasTank holdingGasTank(int capacity, IContentsListener listener, Operation<BasicGasTank> original) {
        return VariableCapacityGasTank.create(() -> EnchantmentEffect.holdingCapacity(capacity, nin$holding),
                BasicGasTank.alwaysTrueBi, BasicGasTank.alwaysTrueBi, BasicGasTank.alwaysTrue, listener);
    }

    @WrapOperation(method = "getOrCreateFluidTank", at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/fluid/BasicFluidTank;create(ILmekanism/api/IContentsListener;)Lmekanism/common/capabilities/fluid/BasicFluidTank;"))
    private BasicFluidTank holdingFluidTank(int capacity, IContentsListener listener, Operation<BasicFluidTank> original) {
        return VariableCapacityFluidTank.create(() -> EnchantmentEffect.holdingCapacity(capacity, nin$holding),
                BasicFluidTank.alwaysTrueBi, BasicFluidTank.alwaysTrueBi, BasicFluidTank.alwaysTrue, listener);
    }

}

@Mixin(value = GuiHybridStorage.class, remap = false)
abstract class HybridStorageGui extends GuiConfigurableTile<TileEntityHybridStorage, ContainerHybridStorage> {

    HybridStorageGui() {
        super(null, null);
    }

    /** At the top of the slots of the gauges. */
    @Inject(method = "addGuiElements", at = @At("TAIL"))
    private void addPageTurner(CallbackInfo ci) {
        addButton(new PageTurner(this, (Holding.Pages) tileEntity, 114, 178));
    }

}
