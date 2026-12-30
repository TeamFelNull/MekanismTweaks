package dev.felnull.mekanismtweaks.upgrade;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.IExtendedGasTank;
import mekanism.api.gas.IGasHandler;
import mekanism.api.infuse.InfuseObject;
import mekanism.api.infuse.InfuseRegistry;
import mekanism.common.InfuseStorage;
import mekanism.common.inventory.slot.gas.GasInventorySlot;
import mekanism.common.recipe.GasConversionHandler;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;

/**
 * Secondary fuel from the items in the slot not yet converted, when the tank or storage runs short of what the machine uses.
 */
public class UseUnconvertedSecondaryFuel {

    public static ItemStack use(ItemStack stack, Object storage, Object ingredient, long needed) {
        if (storage instanceof IExtendedGasTank) return gas((IExtendedGasTank) storage, needed, stack);
        if (storage instanceof IExtendedFluidTank && ingredient instanceof FluidStack)
            return fluid((IExtendedFluidTank) storage, (FluidStack) ingredient, needed, stack);
        if (storage instanceof InfuseStorage) return infuse((InfuseStorage) storage, needed, stack);
        return stack;
    }

    /**
     * Puts gas from the slot into the tank, beyond its capacity if need be, until it holds what the machine uses: from a gas container's contents,
     * as often as its rate allows, or by converting items.
     */
    private static ItemStack gas(IExtendedGasTank tank, long needed, ItemStack stack) {
        needed = Math.min(needed, Integer.MAX_VALUE);
        if (!MekanismTweaks.useUnconvertedSecondaryFuel || tank.getStored() >= needed || stack.isEmpty()) return stack;

        ItemStack container = stack.getCount() == 1 ? stack.copy() : ItemStack.EMPTY;
        IGasHandler contents = GasInventorySlot.getCapability(container);
        if (contents != null) {
            GasStack gas = contents.drawGas(null, Integer.MAX_VALUE, false);
            if (gas == null || !tank.canReceiveType(gas.getGas())) return stack;
            while (tank.getStored() < needed) {
                GasStack drawn = contents.drawGas(null, (int) Math.min(Integer.MAX_VALUE, needed - tank.getStored()), true);
                if (drawn == null || drawn.amount <= 0) return container;
                add(tank, drawn);
            }
            return container;
        }
        GasStack perItem = GasConversionHandler.getConversionGas(stack, tank::canReceiveType);
        if (perItem == null) return stack;

        int items = (int) Math.min(stack.getCount(), (needed - tank.getStored() + perItem.amount - 1) / perItem.amount);
        add(tank, perItem.withAmount((int) Math.min(Integer.MAX_VALUE, (long) items * perItem.amount)));
        stack.shrink(items);
        return stack.isEmpty() ? ItemStack.EMPTY : stack;
    }

    private static ItemStack fluid(IExtendedFluidTank tank, FluidStack ingredient, long needed, ItemStack stack) {
        needed = Math.min(needed, Integer.MAX_VALUE);
        int stored = tank.getFluidAmount();
        if (!MekanismTweaks.useUnconvertedSecondaryFuel || stored >= needed || stack.getCount() != 1 || !tank.isFluidValid(ingredient)) return stack;
        FluidStack present = tank.getFluid();
        if (present != null && !present.isFluidEqual(ingredient)) return stack;
        IFluidHandlerItem contents = FluidUtil.getFluidHandler(stack.copy());
        if (contents == null) return stack;
        while (stored < needed) {
            FluidStack drawn = contents.drain(new FluidStack(ingredient, (int) (needed - stored)), true);
            if (drawn == null || drawn.amount <= 0) break;
            stored = (int) Math.min(Integer.MAX_VALUE, (long) stored + drawn.amount);
            tank.setStackUnchecked(new FluidStack(ingredient, stored));
        }
        return contents.getContainer();
    }

    /** Converts items in the slot into the infuse storage until it holds what the machine uses. */
    private static ItemStack infuse(InfuseStorage storage, long needed, ItemStack stack) {
        if (!MekanismTweaks.useUnconvertedSecondaryFuel || storage.getAmount() >= needed || stack.isEmpty()) return stack;
        InfuseObject perItem = InfuseRegistry.getObject(stack);
        if (perItem == null || perItem.stored <= 0 || !storage.canReceive(perItem)) return stack;

        int items = (int) Math.min(stack.getCount(), (needed - storage.getAmount() + perItem.stored - 1) / perItem.stored);
        storage.increase(perItem, items);
        stack.shrink(items);
        return stack.isEmpty() ? ItemStack.EMPTY : stack;
    }

    /** Puts gas into the tank, beyond its capacity if need be. */
    private static void add(IExtendedGasTank tank, GasStack gas) {
        tank.setStackUnchecked(gas.copy().withAmount((int) Math.min(Integer.MAX_VALUE, (long) tank.getStored() + gas.amount)));
    }

    /** A machine with secondary fuel or infuse converted from the items in its slot. */
    public interface Machine {

        /** Converts items in the slot until the tank holds what the machine uses. */
        default void nin$useUnconvertedSecondaryFuel(Object ingredient, long needed) {
        }

    }

}
