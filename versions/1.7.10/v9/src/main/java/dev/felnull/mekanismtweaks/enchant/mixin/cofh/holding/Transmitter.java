package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import codechicken.multipart.TMultiPart;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.multipart.ItemPartTransmitter;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ItemPartTransmitter.class, remap = false)
public class Transmitter {

    @ModifyReturnValue(method = "newPart", at = @At("RETURN"))
    private TMultiPart placeHolding(TMultiPart original, ItemStack stack) {
        if (original instanceof Holding.Tile) ((Holding.Tile) original).nin$setHoldingLevel(stack);
        return original;
    }

    @SideOnly(Side.CLIENT)
    @ModifyExpressionValue(method = "addInformation", at = {@At(value = "FIELD", target = "Lmekanism/common/Tier$CableTier;cableCapacity:I", remap = false),
            @At(value = "FIELD", target = "Lmekanism/common/Tier$PipeTier;pipeCapacity:I", remap = false),
            @At(value = "FIELD", target = "Lmekanism/common/Tier$PipeTier;pipePullAmount:I", remap = false),
            @At(value = "FIELD", target = "Lmekanism/common/Tier$TubeTier;tubeCapacity:I", remap = false),
            @At(value = "FIELD", target = "Lmekanism/common/Tier$TubeTier;tubePullAmount:I", remap = false),
            @At(value = "FIELD", target = "Lmekanism/common/Tier$TransporterTier;pullAmount:I", remap = false)}, remap = true)
    private int showHoldingRate(int original, @Local(argsOnly = true) ItemStack itemstack) {
        return EnchantmentEffect.holdingCapacity(original, itemstack);
    }

}
