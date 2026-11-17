package dev.felnull.mekanismtweaks.mixin.enchant.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.IHoldingTile;
import mekanism.api.gas.IGasItem;
import mekanism.common.item.ItemBlockGasTank;
import mekanism.common.tile.TileEntityGasTank;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ItemBlockGasTank.class, remap = false)
public class GasTank {

    @Inject(method = "placeBlockAt", at = @At(value = "INVOKE", target = "Lmekanism/api/gas/GasTank;setMaxGas(I)V", shift = At.Shift.AFTER))
    private void placeHolding(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) ItemStack stack, @Local TileEntityGasTank tileEntity) {
        ((IHoldingTile) tileEntity).setHoldingLevel(stack);
    }

    @ModifyExpressionValue(method = "addInformation", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/GasTankTier;getStorage()I", remap = false), remap = true, require = 0) // addInformation is client only.
    private int showHoldingCapacity(int original, @Local(argsOnly = true) ItemStack itemstack) {
        return ((IGasItem) this).getMaxGas(itemstack);
    }

}
