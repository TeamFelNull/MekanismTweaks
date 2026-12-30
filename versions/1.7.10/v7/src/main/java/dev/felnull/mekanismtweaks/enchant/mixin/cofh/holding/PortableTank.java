package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.item.ItemBlockMachine;
import mekanism.common.tile.TileEntityPortableTank;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ItemBlockMachine.class, remap = false)
public class PortableTank {

    @ModifyReturnValue(method = "getCapacity", at = @At("RETURN"))
    private int holdingCapacity(int original, ItemStack container) {
        return EnchantmentEffect.holdingCapacity(original, container);
    }

    @ModifyExpressionValue(method = "fill", at = @At(value = "CONSTANT", args = "intValue=14000")) // Mekanism 8 inlines TileEntityPortableTank.MAX_FLUID.
    private int holdingCapacityToFill(int capacity, @Local(argsOnly = true) ItemStack container) {
        return EnchantmentEffect.holdingCapacity(capacity, container);
    }

    @ModifyExpressionValue(method = "onItemRightClick", at = @At(value = "CONSTANT", args = "intValue=14000"), remap = true)
    private int holdingCapacityToPickUp(int capacity, @Local(argsOnly = true) ItemStack itemstack) {
        return EnchantmentEffect.holdingCapacity(capacity, itemstack);
    }

    @ModifyExpressionValue(method = "onUpdate", at = @At(value = "CONSTANT", args = "floatValue=14000.0F"), remap = true)
    private float holdingScale(float capacity, @Local(argsOnly = true) ItemStack itemstack) {
        return (float) EnchantmentEffect.holdingCapacity(capacity, itemstack);
    }

    /** Before the fluid is put in. */
    @ModifyExpressionValue(method = "placeBlockAt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getTileEntity(III)Lnet/minecraft/tileentity/TileEntity;", remap = true))
    private TileEntity placeHolding(TileEntity tile, @Local(argsOnly = true) ItemStack stack) {
        if (tile instanceof TileEntityPortableTank) ((Holding.Tile) tile).nin$setHoldingLevel(stack);
        return tile;
    }

}
