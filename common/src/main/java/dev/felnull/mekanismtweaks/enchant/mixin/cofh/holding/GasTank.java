package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.gas.IGasItem;
import mekanism.common.item.ItemBlockGasTank;
import mekanism.common.tile.TileEntityGasTank;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ItemBlockGasTank.class, remap = false)
public class GasTank {

    @Inject(method = "placeBlockAt", at = @At(value = "INVOKE", target = "Lmekanism/api/gas/GasTank;setMaxGas(I)V", shift = At.Shift.AFTER))
    private void placeHolding(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) ItemStack stack, @Local TileEntityGasTank tileEntity) {
        ((Holding.Tile) tileEntity).nin$setHoldingLevel(stack);
    }

    @SideOnly(Side.CLIENT)
    @ModifyExpressionValue(method = "addInformation", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/GasTankTier;getStorage()I", remap = false), remap = true)
    private int showHoldingCapacity(int original, @Local(argsOnly = true) ItemStack itemstack) {
        return ((IGasItem) this).getMaxGas(itemstack);
    }

}
