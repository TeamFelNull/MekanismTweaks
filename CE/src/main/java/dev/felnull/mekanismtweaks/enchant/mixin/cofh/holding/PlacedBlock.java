package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import mekanism.common.block.BlockBasic;
import mekanism.common.block.BlockMachine;
import mekanism.generators.common.block.BlockGenerator;
import mekanism.generators.common.block.BlockReactor;
import mekanism.nuclear.common.block.BlockFissionReactorLogicAdapter;
import mekanism.nuclear.common.block.BlockFissionReactorPort;
import mekanism.nuclear.common.block.BlockSPSPort;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The level goes from the item to the block before the block takes the item's contents, which its capacity limits. */
@Mixin(ItemBlock.class)
public class PlacedBlock {

    @Inject(method = "setTileEntityNBT", at = @At("HEAD"))
    private static void placeHolding(World worldIn, EntityPlayer player, BlockPos pos, ItemStack stackIn, CallbackInfoReturnable<Boolean> cir) {
        TileEntity tile = worldIn.getTileEntity(pos);
        if (!(tile instanceof Holding.Tile)) return;
        ((Holding.Tile) tile).nin$setHoldingLevel(stackIn);
        if (!worldIn.isRemote && ((Holding.Tile) tile).nin$getHoldingLevel() > 0) MultiblockHolding.placed(tile);
    }

}

@Mixin(value = {BlockBasic.class, BlockMachine.class}, remap = false)
class PlacedMekanismBlock implements Holding.TileBlock {
}

@RequiresMod("mekanismgenerators")
@Mixin(value = BlockGenerator.class, remap = false)
class PlacedGeneratorsBlock implements Holding.TileBlock {
}

@RequiresMod("mekanismnuclear")
@Mixin(value = {BlockFissionReactorPort.class, BlockFissionReactorLogicAdapter.class, BlockSPSPort.class}, remap = false)
class PlacedNuclearPort implements Holding.TileBlock {
}

/** Drops as a flower pot does, still there while its drops are made, as Mekanism drops it without looking at it. */
@RequiresMod("mekanismgenerators")
@Pseudo
@Mixin(value = BlockReactor.class, targets = {
        "mekanism.nuclear.common.block.BlockFissionReactorComponent",
        "mekanism.nuclear.common.block.BlockSPSCasing",
        "mekanism.nuclear.common.block.BlockSuperchargedCoil"
}, remap = false)
abstract class PlacedReactorBlock extends Block implements Holding.TileBlock {

    PlacedReactorBlock() {
        super(null);
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        super.getDrops(drops, world, pos, state, fortune);
        for (ItemStack drop : drops) Holding.dropHolding(world.getTileEntity(pos), drop);
    }

    @Override
    public ItemStack getPickBlock(IBlockState state, RayTraceResult target, World world, BlockPos pos, EntityPlayer player) {
        ItemStack stack = super.getPickBlock(state, target, world, pos, player);
        Holding.dropHolding(world.getTileEntity(pos), stack);
        return stack;
    }

    @Override
    public boolean removedByPlayer(IBlockState state, World world, BlockPos pos, EntityPlayer player, boolean willHarvest) {
        return willHarvest || super.removedByPlayer(state, world, pos, player, false);
    }

    @Override
    public void harvestBlock(World worldIn, EntityPlayer player, BlockPos pos, IBlockState state, TileEntity te, ItemStack stack) {
        super.harvestBlock(worldIn, player, pos, state, te, stack);
        worldIn.setBlockToAir(pos);
    }

}
