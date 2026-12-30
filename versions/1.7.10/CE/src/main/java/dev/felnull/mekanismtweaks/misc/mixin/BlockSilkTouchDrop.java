package dev.felnull.mekanismtweaks.misc.mixin;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The block's Silk Touch drop as used by harvestBlock. */
@Mixin(Block.class)
public interface BlockSilkTouchDrop {

    @Invoker("createStackedBlock")
    ItemStack nin$getSilkTouchDrop(int meta);

}
