package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import mekanism.common.capabilities.ItemCapabilityWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Whether an item's handler has its stack yet: its tank reads its capacity once while being made, before. */
@Mixin(value = ItemCapabilityWrapper.ItemCapability.class, remap = false)
public interface ItemCapabilityStack {

    @Accessor("wrapper")
    ItemCapabilityWrapper nin$getWrapper();

}
