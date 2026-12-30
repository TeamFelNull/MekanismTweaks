package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import mekanism.common.block.BlockBasic;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;


/** The level goes from the item to the block before the block takes the item's contents, which its capacity limits. */
@Mixin(ItemBlock.class)
public class PlacedBlock {

    @Inject(method = "placeBlockAt", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;onBlockPlacedBy(Lnet/minecraft/world/World;IIILnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;)V", remap = true), remap = false)
    private void placeHolding(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ, int metadata, CallbackInfoReturnable<Boolean> cir) {
        TileEntity tile = world.getTileEntity(x, y, z);
        if (!(tile instanceof Holding.Tile)) return;
        ((Holding.Tile) tile).nin$setHoldingLevel(stack);
        if (!world.isRemote && ((Holding.Tile) tile).nin$getHoldingLevel() > 0) MultiblockHolding.placed(tile);
    }

}

@Mixin(value = BlockBasic.class, remap = false)
class PlacedMekanismBlock implements Holding.TileBlock {
}
