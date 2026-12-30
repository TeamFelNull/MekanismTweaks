package dev.felnull.mekanismtweaks.module;

import net.minecraft.item.ItemStack;

/** Gear whose modules write their enchantments' levels into its own, as the Meka-Tool and the MekaSuit; each version's Mixin gives it this. */
public interface IModularGear {

    /** Takes the levels Mekanism's modules at work have written off the gear's own, and gives them as the modules'. */
    void nin$splitModuleLevels(ItemStack stack);

}
