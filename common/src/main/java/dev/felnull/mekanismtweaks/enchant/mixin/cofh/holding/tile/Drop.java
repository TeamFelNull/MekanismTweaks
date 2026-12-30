package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.block.BlockBasic;
import mekanism.common.block.BlockEnergyCube;
import mekanism.common.block.BlockGasTank;
import mekanism.common.block.BlockMachine;
import mekanism.common.tile.TileEntityPersonalChest;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = {BlockEnergyCube.class, BlockGasTank.class, BlockMachine.class}, remap = false)
public class Drop {

    /** Before the contents are copied, since the item's capacity limits them. */
    @Inject(method = "getDropItem", at = @At(value = "INVOKE", target = "Lmekanism/common/base/ITierItem;setBaseTier(Lnet/minecraft/item/ItemStack;Lmekanism/common/tier/BaseTier;)V", shift = At.Shift.AFTER))
    private void dropHolding(IBlockState state, IBlockAccess world, BlockPos pos, CallbackInfoReturnable<ItemStack> cir, @Local(ordinal = 0) ItemStack itemStack) {
        Holding.dropHolding(world.getTileEntity(pos), itemStack);
    }

    @ModifyReturnValue(method = "getDropItem", at = @At("RETURN"))
    private ItemStack dropChestHolding(ItemStack original, IBlockState state, IBlockAccess world, BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TileEntityPersonalChest) Holding.dropHolding(tile, original); // Its items are not limited, and it has no tier to set.
        return original;
    }

}

/** Mekanism sets the tier on the drop through the item's class here. */
@Mixin(value = BlockBasic.class, remap = false)
class DropBasic {

    @Inject(method = "getDropItem", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemBlockBasic;setBaseTier(Lnet/minecraft/item/ItemStack;Lmekanism/common/tier/BaseTier;)V", shift = At.Shift.AFTER))
    private void dropHolding(IBlockState state, IBlockAccess world, BlockPos pos, CallbackInfoReturnable<ItemStack> cir, @Local(ordinal = 0) ItemStack ret) {
        Holding.dropHolding(world.getTileEntity(pos), ret);
    }

}
