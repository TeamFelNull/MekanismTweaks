package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.block.BlockBasic;
import mekanism.common.block.BlockEnergyCube;
import mekanism.common.block.BlockGasTank;
import mekanism.common.block.BlockMachine;
import mekanism.generators.common.block.BlockGenerator;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = {BlockEnergyCube.class, BlockGasTank.class, BlockMachine.class}, remap = false)
public class Drop {

    /** Before the contents are copied, since the item's capacity limits them. */
    @Inject(method = "getPickBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;setTagCompound(Lnet/minecraft/nbt/NBTTagCompound;)V", shift = At.Shift.AFTER, remap = true))
    private void dropHolding(MovingObjectPosition target, World world, int x, int y, int z, EntityPlayer player, CallbackInfoReturnable<ItemStack> cir, @Local ItemStack itemStack) {
        Holding.dropHolding(world.getTileEntity(x, y, z), itemStack);
    }

}

@Mixin(value = BlockBasic.class, remap = false)
class DropBasic {

    @ModifyExpressionValue(method = "getPickBlock", at = @At(value = "NEW", target = "net/minecraft/item/ItemStack"))
    private ItemStack dropHolding(ItemStack ret, @Local(argsOnly = true) World world, @Local(argsOnly = true, ordinal = 0) int x, @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true, ordinal = 2) int z) {
        Holding.dropHolding(world.getTileEntity(x, y, z), ret);
        return ret;
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = BlockGenerator.class, remap = false)
class DropGenerator {

    @ModifyExpressionValue(method = "getPickBlock", at = @At(value = "NEW", target = "net/minecraft/item/ItemStack"))
    private ItemStack dropHolding(ItemStack itemStack, @Local(argsOnly = true) World world, @Local(argsOnly = true, ordinal = 0) int x, @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true, ordinal = 2) int z) {
        Holding.dropHolding(world.getTileEntity(x, y, z), itemStack);
        return itemStack;
    }

}
