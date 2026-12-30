package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.item.ItemBlockBasic;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ItemBlockBasic.class, remap = false)
public class InductionMatrix {

    /** Before the contents are put in, as the cell's energy, since its capacity limits them. */
    @Inject(method = "restorePlacementData", at = @At("HEAD"))
    private void placeHolding(CallbackInfo ci, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) TileEntity tileEntity) {
        if (tileEntity instanceof Holding.Tile) ((Holding.Tile) tileEntity).nin$setHoldingLevel(stack);
    }

    @SideOnly(Side.CLIENT)
    @ModifyExpressionValue(method = "addInformation", at = {@At(value = "INVOKE", target = "Lmekanism/common/tier/InductionCellTier;getMaxEnergy()D", remap = false),
            @At(value = "INVOKE", target = "Lmekanism/common/tier/InductionProviderTier;getOutput()D", remap = false)}, remap = true)
    private double showHoldingCapacity(double original, @Local(argsOnly = true) ItemStack itemstack) {
        return Holding.isPlacedTile(itemstack) ? EnchantmentEffect.holdingCapacity(original, itemstack) : original;
    }

}
