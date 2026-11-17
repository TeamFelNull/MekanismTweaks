package dev.felnull.mekanismtweaks;

import cofh.core.init.CoreEnchantments;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemStack;

public interface IHoldingTile {

    String NBT_KEY = "Holding";

    int getHoldingLevel();

    void setHoldingLevel(int level);

    default void setHoldingLevel(ItemStack stack) {
        setHoldingLevel(EnchantmentHelper.getEnchantmentLevel(CoreEnchantments.holding, stack));
    }

}
