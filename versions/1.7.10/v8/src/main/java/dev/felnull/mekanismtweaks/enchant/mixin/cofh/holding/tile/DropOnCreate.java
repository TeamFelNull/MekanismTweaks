package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import cofh.core.enchantment.CoFHEnchantment;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.block.BlockEnergyCube;
import mekanism.common.block.BlockGasTank;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Mekanism 8's Energy Cube and Gas Tank, whose items get no tag before the contents. */
@Mixin(value = {BlockEnergyCube.class, BlockGasTank.class}, remap = false)
public class DropOnCreate {

    /** As soon as the item is made, before the contents are copied, since its capacity limits them. */
    @ModifyExpressionValue(method = "getPickBlock", at = @At(value = "NEW", target = "net/minecraft/item/ItemStack"))
    private ItemStack dropHolding(ItemStack itemStack, @Local(argsOnly = true) World world, @Local(argsOnly = true, ordinal = 0) int x, @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true, ordinal = 2) int z) {
        TileEntity tile = world.getTileEntity(x, y, z);
        int level = tile instanceof Holding.Tile ? ((Holding.Tile) tile).nin$getHoldingLevel() : 0;
        if (level > 0) itemStack.addEnchantment(CoFHEnchantment.holding, level);
        return itemStack;
    }

}
