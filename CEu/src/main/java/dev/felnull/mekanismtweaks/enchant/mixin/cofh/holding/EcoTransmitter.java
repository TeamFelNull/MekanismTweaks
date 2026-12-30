package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import aeternal.ecoenergistics.common.block.BlockEcoTransmitter;
import aeternal.ecoenergistics.common.item.ItemBlockEcoTransmitter;
import aeternal.ecoenergistics.common.tile.transmitter.TileEntityEcoSidedPipe;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** EcoEnergistics' transmitters, a copy of Mekanism's beside them, not its subclasses. */
@RequiresMod("mekanismecoenergistics")
@Mixin(value = BlockEcoTransmitter.class, remap = false)
abstract class EcoTransmitter implements Holding.TransmitterBlock {
}

@RequiresMod("mekanismecoenergistics")
@Mixin(value = ItemBlockEcoTransmitter.class, remap = false)
class EcoTransmitterItem {

    /** Before the tier, which sizes the tile's buffer. */
    @Inject(method = "placeBlockAt", at = @At(value = "INVOKE", target = "Laeternal/ecoenergistics/common/tile/transmitter/TileEntityEcoSidedPipe;setBaseTier(Laeternal/ecoenergistics/common/tier/MEETiers;)V"))
    private void placeHolding(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) ItemStack stack, @Local TileEntityEcoSidedPipe tileEntity) {
        ((Holding.Tile) tileEntity).nin$setHoldingLevel(stack);
    }

    @SideOnly(Side.CLIENT)
    @ModifyExpressionValue(method = "addInformation", at = {@At(value = "INVOKE", target = "Laeternal/ecoenergistics/common/tier/EcoCableTier;getCableCapacity()I", remap = false),
            @At(value = "INVOKE", target = "Laeternal/ecoenergistics/common/tier/EcoPipeTier;getPipeCapacity()I", remap = false),
            @At(value = "INVOKE", target = "Laeternal/ecoenergistics/common/tier/EcoTubeTier;getTubeCapacity()I", remap = false)}, remap = true)
    private int showHoldingRate(int original, @Local(argsOnly = true) ItemStack itemstack) {
        return EnchantmentEffect.holdingCapacity(original, itemstack);
    }

}
