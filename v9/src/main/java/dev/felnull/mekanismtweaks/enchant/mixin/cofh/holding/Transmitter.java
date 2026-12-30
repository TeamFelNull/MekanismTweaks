package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.item.ItemBlockTransmitter;
import mekanism.common.tile.transmitter.TileEntitySidedPipe;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ItemBlockTransmitter.class, remap = false)
public class Transmitter {

    /** Before the tier, which sizes the tile's buffer. */
    @Inject(method = "placeBlockAt", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/transmitter/TileEntitySidedPipe;setBaseTier(Lmekanism/common/tier/BaseTier;)V"))
    private void placeHolding(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) ItemStack stack, @Local TileEntitySidedPipe tileEntity) {
        ((Holding.Tile) tileEntity).nin$setHoldingLevel(stack);
    }

    @SideOnly(Side.CLIENT)
    @ModifyExpressionValue(method = "addInformation", at = {@At(value = "INVOKE", target = "Lmekanism/common/tier/CableTier;getCableCapacity()I", remap = false),
            @At(value = "INVOKE", target = "Lmekanism/common/tier/PipeTier;getPipeCapacity()I", remap = false),
            @At(value = "INVOKE", target = "Lmekanism/common/tier/PipeTier;getPipePullAmount()I", remap = false),
            @At(value = "INVOKE", target = "Lmekanism/common/tier/TubeTier;getTubeCapacity()I", remap = false),
            @At(value = "INVOKE", target = "Lmekanism/common/tier/TubeTier;getTubePullAmount()I", remap = false),
            @At(value = "INVOKE", target = "Lmekanism/common/tier/TransporterTier;getPullAmount()I", remap = false),
            @At(value = "INVOKE", target = "Lmekanism/common/tier/TransporterTier;getSpeed()I", remap = false)}, remap = true)
    private int showHoldingRate(int original, @Local(argsOnly = true) ItemStack itemstack) {
        return EnchantmentEffect.holdingCapacity(original, itemstack);
    }

    @SideOnly(Side.CLIENT)
    @ModifyExpressionValue(method = "addInformation", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/ConductorTier;getInverseHeatCapacity()D", remap = false), remap = true)
    private double showHoldingHeatCapacity(double original, @Local(argsOnly = true) ItemStack itemstack) {
        return original / EnchantmentEffect.holdingCapacity(1d, itemstack);
    }

}
