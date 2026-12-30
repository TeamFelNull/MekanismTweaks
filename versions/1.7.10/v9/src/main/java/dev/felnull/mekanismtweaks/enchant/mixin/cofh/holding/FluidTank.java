package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.item.ItemBlockMachine;
import mekanism.common.tile.TileEntityFluidTank;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.IFluidContainerItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ItemBlockMachine.class, remap = false)
public class FluidTank {

    @ModifyReturnValue(method = "getCapacity", at = @At("RETURN"))
    private int holdingCapacity(int original, ItemStack container) {
        return EnchantmentEffect.holdingCapacity(original, container);
    }

    @Inject(method = "placeBlockAt", at = @At(value = "INVOKE", target = "Lnet/minecraftforge/fluids/FluidTank;setCapacity(I)V", shift = At.Shift.AFTER))
    private void placeHolding(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) ItemStack stack, @Local TileEntityFluidTank tile) {
        ((Holding.Tile) tile).nin$setHoldingLevel(stack);
    }

    @SideOnly(Side.CLIENT)
    @ModifyExpressionValue(method = "addInformation", at = @At(value = "FIELD", target = "Lmekanism/common/Tier$FluidTankTier;storage:I", remap = false), remap = true)
    private int showHoldingCapacity(int storage, @Local(argsOnly = true) ItemStack itemstack) {
        return ((IFluidContainerItem) this).getCapacity(itemstack);
    }

}
