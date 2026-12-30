package dev.felnull.mekanismtweaks.misc;

import mekanism.common.item.ItemAtomicDisassembler;
import net.minecraft.item.ItemStack;

public final class AtomicDisassemblerMode {

    public static final int EXTENDED_VEIN = 5;

    public static boolean extended(ItemStack stack) {
        return stack != null && stack.getItem() instanceof ItemAtomicDisassembler
                && ((ItemAtomicDisassembler) stack.getItem()).getMode(stack) == EXTENDED_VEIN;
    }

}
