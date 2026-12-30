package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import mekanism.common.block.BlockBasic;
import mekanism.common.block.BlockMachine;
import mekanism.generators.common.block.BlockGenerator;
import mekanism.generators.common.block.BlockReactor;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;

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

@Mixin(value = {BlockBasic.class, BlockMachine.class}, remap = false)
class PlacedMekanismBlock implements Holding.TileBlock {
}

@RequiresMod("mekanismgenerators")
@Mixin(value = BlockGenerator.class, remap = false)
class PlacedGeneratorsBlock implements Holding.TileBlock {
}

/** Drops as a flower pot does, still there while its drops are made, as Mekanism drops it without looking at it. */
@RequiresMod("mekanismgenerators")
@Pseudo
@Mixin(value = BlockReactor.class, targets = {
        "mekanism.nuclear.common.block.BlockFissionReactorComponent",
        "mekanism.nuclear.common.block.BlockFissionReactorPort",
        "mekanism.nuclear.common.block.BlockFissionReactorLogicAdapter",
        "mekanism.nuclear.common.block.BlockSPSCasing",
        "mekanism.nuclear.common.block.BlockSPSPort",
        "mekanism.nuclear.common.block.BlockSuperchargedCoil"
}, remap = false)
abstract class PlacedReactorBlock extends Block implements Holding.TileBlock {

    PlacedReactorBlock() {
        super(null);
    }

    @Override
    public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int metadata, int fortune) {
        ArrayList<ItemStack> drops = super.getDrops(world, x, y, z, metadata, fortune);
        for (ItemStack drop : drops) Holding.dropHolding(world.getTileEntity(x, y, z), drop);
        return drops;
    }

    @Override
    public ItemStack getPickBlock(MovingObjectPosition target, World world, int x, int y, int z, EntityPlayer player) {
        ItemStack stack = super.getPickBlock(target, world, x, y, z, player);
        if (stack != null) Holding.dropHolding(world.getTileEntity(x, y, z), stack);
        return stack;
    }

    @Override
    public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z, boolean willHarvest) {
        return willHarvest || super.removedByPlayer(world, player, x, y, z, false);
    }

    @Override
    public void harvestBlock(World worldIn, EntityPlayer player, int x, int y, int z, int meta) {
        super.harvestBlock(worldIn, player, x, y, z, meta);
        worldIn.setBlockToAir(x, y, z);
    }
}

/** By a wrench. */
@RequiresMod("mekanismgenerators")
@Mixin(value = BlockReactor.class, remap = false)
class ReactorBlockWrench {

    @ModifyExpressionValue(method = "dismantleBlock", at = @At(value = "NEW", target = "net/minecraft/item/ItemStack"))
    private ItemStack dropHolding(ItemStack itemStack, @Local(argsOnly = true) World world, @Local(argsOnly = true, ordinal = 0) int x, @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true, ordinal = 2) int z) {
        Holding.dropHolding(world.getTileEntity(x, y, z), itemStack);
        return itemStack;
    }

}
