package dev.felnull.mekanismtweaks;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidTankProperties;
import net.minecraftforge.fluids.capability.templates.FluidHandlerItemStack;

/**
 * The capability is created before the stack's enchantments are known, so read Holding whenever the capacity is used.
 */
public class HoldingFluidHandler extends FluidHandlerItemStack {

    private final int baseCapacity;

    public HoldingFluidHandler(ItemStack container, int capacity) {
        super(container, capacity);
        baseCapacity = capacity;
    }

    private void updateCapacity() {
        capacity = EnchantmentEffect.holdingCapacity(baseCapacity, container);
    }

    @Override
    public IFluidTankProperties[] getTankProperties() {
        updateCapacity();
        return super.getTankProperties();
    }

    @Override
    public int fill(FluidStack resource, boolean doFill) {
        updateCapacity();
        return super.fill(resource, doFill);
    }

}
