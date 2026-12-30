package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.energy.IEnergizedItem;
import mekanism.api.energy.IEnergyContainer;
import mekanism.common.capabilities.ItemCapabilityWrapper;
import mekanism.common.capabilities.energy.MachineEnergyContainer;
import mekanism.common.capabilities.energy.item.ItemStackMekanismEnergyHandler;
import mekanism.common.item.interfaces.ILegacyEnergizedItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Collections;
import java.util.List;

/**
 * Mekanism's energy storage, with SanitizeEnergyStorage: its capacities are round in joules, of which an RF is 2.5, and 1.25 times them are round in RF.
 */
@Mod.EventBusSubscriber(modid = "mekanismtweaks")
public class EnergyStorage {

    private static final ResourceLocation LEGACY_ENERGY = new ResourceLocation("mekanismtweaks", "legacy_energy");

    /** A capacity or a rate; a creative one's unbounded capacity stays the largest value. */
    public static double sanitize(double energy) {
        return MekanismTweaks.sanitizeEnergyStorage ? Math.min(Double.MAX_VALUE, energy * 1.25) : energy;
    }

    public static long sanitize(long energy) {
        return MekanismTweaks.sanitizeEnergyStorage ? (long) sanitize((double) energy) : energy;
    }

    /** Adapts the old double-valued store after the item's own capabilities. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void attachLegacyEnergy(AttachCapabilitiesEvent<ItemStack> event) {
        if (!MekanismTweaks.enableMiscFeatures) return;
        ItemStack stack = event.getObject();
        Item item = stack.getItem();
        // CEu's legacy interface already reads the strict capability, so adapting it would recurse.
        if (item instanceof IEnergizedItem && !(item instanceof ILegacyEnergizedItem))
            event.addCapability(LEGACY_ENERGY, new ItemCapabilityWrapper(stack, new LegacyHandler()));
    }

    private static final class LegacyHandler extends ItemStackMekanismEnergyHandler {

        @Override
        protected List<IEnergyContainer> getInitialContainers() {
            ItemStack stack = getStack();
            IEnergizedItem item = (IEnergizedItem) stack.getItem();
            return Collections.singletonList(MachineEnergyContainer.create(
                    () -> item.getEnergy(stack), energy -> item.setEnergy(stack, energy), () -> item.getMaxEnergy(stack),
                    () -> item.getMaxTransfer(stack), automation -> item.canSend(stack), automation -> item.canReceive(stack), null));
        }

        @Override
        protected void load() {
            // The item reads its existing NBT directly.
        }

        @Override
        public void onContentsChanged() {
            // The item writes its existing NBT directly.
        }

    }

}
