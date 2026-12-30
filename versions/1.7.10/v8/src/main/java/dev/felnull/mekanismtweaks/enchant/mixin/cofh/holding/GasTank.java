package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.item.ItemBlockGasTank;
import mekanism.common.tile.TileEntityGasTank;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ItemBlockGasTank.class, remap = false)
public class GasTank {

    /** Before the gas is put in, since the tank's capacity limits it. */
    @Inject(method = "placeBlockAt", at = @At(value = "INVOKE", target = "Lmekanism/api/gas/GasTank;setGas(Lmekanism/api/gas/GasStack;)V"))
    private void placeHolding(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) ItemStack stack, @Local TileEntityGasTank tileEntity) {
        ((Holding.Tile) tileEntity).nin$setHoldingLevel(stack);
    }

}
