package dev.felnull.mekanismtweaks.mixin.enchant.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import dev.felnull.mekanismtweaks.IHoldingTile;
import mekanism.common.base.IFluidItemWrapper;
import mekanism.common.item.ItemBlockMachine;
import mekanism.common.tile.TileEntityFluidTank;
import net.minecraft.item.ItemStack;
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
        ((IHoldingTile) tile).setHoldingLevel(stack);
    }

    @ModifyExpressionValue(method = "addInformation", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/FluidTankTier;getStorage()I", remap = false), remap = true, require = 0) // addInformation is client only.
    private int showHoldingCapacity(int original, @Local(argsOnly = true) ItemStack itemstack) {
        return ((IFluidItemWrapper) this).getCapacity(itemstack);
    }

}
