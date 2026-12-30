package dev.felnull.mekanismtweaks.upgrade;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.GasTank;
import mekanism.api.gas.IGasItem;
import mekanism.api.infuse.InfuseObject;
import mekanism.api.infuse.InfuseRegistry;
import mekanism.common.tile.TileEntityMetallurgicInfuser;
import net.minecraft.item.ItemStack;

import javax.annotation.Nullable;

/**
 * Secondary fuel from the items in the slot not yet converted, when the tank or storage runs short of what the machine uses.
 */
public class UseUnconvertedSecondaryFuel {

    public static ItemStack use(ItemStack stack, Object storage, Object ingredient, int needed) {
        if (storage instanceof GasTank) return gas((GasTank) storage, needed, stack, (GasStack) ingredient);
        if (storage instanceof TileEntityMetallurgicInfuser) return infuse((TileEntityMetallurgicInfuser) storage, needed, stack);
        return stack;
    }

    /**
     * Puts gas from the slot into the tank, beyond its capacity if need be, until it holds what the machine uses this tick: from a gas item's contents,
     * as often as its rate allows, or by converting items. [perItem] is the gas the machine takes from the item, or null when it takes none now.
     */
    private static ItemStack gas(GasTank tank, int needed, ItemStack stack, @Nullable GasStack perItem) {
        if (stack == null || !MekanismTweaks.useUnconvertedSecondaryFuel || tank.getStored() >= needed) return stack;

        if (stack.getItem() instanceof IGasItem) {
            IGasItem item = (IGasItem) stack.getItem();
            GasStack contents = item.getGas(stack);
            if (contents == null || perItem == null && tank.getGasType() != contents.getGas()) return stack; // A full tank takes nothing now, but the same gas.
            while (tank.getStored() < needed) {
                GasStack removed = item.removeGas(stack, needed - tank.getStored());
                if (removed == null || removed.amount <= 0) return stack;
                add(tank, removed);
            }
            return stack;
        }
        if (perItem == null) return stack;

        int items = (int) Math.min(stack.stackSize, ((long) needed - tank.getStored() + perItem.amount - 1) / perItem.amount);
        add(tank, new GasStack(perItem.getGas(), items * perItem.amount));
        stack.stackSize -= items;
        return stack.stackSize == 0 ? null : stack;
    }

    /** Puts gas into the tank, beyond its capacity if need be. */
    private static void add(GasTank tank, GasStack gas) {
        int received = tank.receive(gas, true);
        if (received < gas.amount) tank.getGas().amount += gas.amount - received;
    }

    /** Converts items in the slot into the infuse storage until it holds what an operation uses. */
    private static ItemStack infuse(TileEntityMetallurgicInfuser infuser, int needed, ItemStack stack) {
        InfuseObject perItem = MekanismTweaks.useUnconvertedSecondaryFuel && stack != null ? InfuseRegistry.getObject(stack) : null;
        if (perItem == null || infuser.infuseStored >= needed || infuser.type != null && infuser.type != perItem.type) return stack;

        int items = Math.min(stack.stackSize, (needed - infuser.infuseStored + perItem.stored - 1) / perItem.stored);
        infuser.type = perItem.type;
        infuser.infuseStored += items * perItem.stored;
        stack.stackSize -= items;
        return stack.stackSize == 0 ? null : stack;
    }

}
