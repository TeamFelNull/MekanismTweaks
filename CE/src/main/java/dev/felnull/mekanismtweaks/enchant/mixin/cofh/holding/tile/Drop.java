package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.RequiresMod;
import mekanism.common.block.BlockBasic;
import mekanism.common.block.BlockEnergyCube;
import mekanism.common.block.BlockGasTank;
import mekanism.common.block.BlockMachine;
import mekanism.generators.common.block.BlockGenerator;
import mekanism.nuclear.common.block.BlockFissionReactorLogicAdapter;
import mekanism.nuclear.common.block.BlockFissionReactorPort;
import mekanism.nuclear.common.block.BlockSPSPort;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** On the drop as it is made, before the tier and the contents, which the item's capacity limits. */
@Mixin(value = {BlockBasic.class, BlockEnergyCube.class, BlockGasTank.class, BlockMachine.class}, remap = false)
public class Drop {

    @ModifyExpressionValue(method = "getDropItem", at = @At(value = "NEW", target = "net/minecraft/item/ItemStack"))
    private ItemStack dropHolding(ItemStack drop, @Local(argsOnly = true) IBlockAccess world, @Local(argsOnly = true) BlockPos pos) {
        Holding.dropHolding(world.getTileEntity(pos), drop);
        return drop;
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = BlockGenerator.class, remap = false)
class DropGenerator {

    @ModifyExpressionValue(method = "getDropItem", at = @At(value = "NEW", target = "net/minecraft/item/ItemStack"))
    private ItemStack dropHolding(ItemStack itemStack, @Local(argsOnly = true) IBlockAccess world, @Local(argsOnly = true) BlockPos pos) {
        Holding.dropHolding(world.getTileEntity(pos), itemStack);
        return itemStack;
    }

}

@RequiresMod("mekanismnuclear")
@Mixin(value = {BlockFissionReactorPort.class, BlockFissionReactorLogicAdapter.class, BlockSPSPort.class}, remap = false)
class DropNuclearPort {

    @ModifyExpressionValue(method = "getDropItem", at = @At(value = "NEW", target = "net/minecraft/item/ItemStack"))
    private ItemStack dropHolding(ItemStack itemStack, @Local(argsOnly = true) IBlockAccess world, @Local(argsOnly = true) BlockPos pos) {
        Holding.dropHolding(world.getTileEntity(pos), itemStack);
        return itemStack;
    }

}
