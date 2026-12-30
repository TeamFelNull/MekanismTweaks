package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.jerry.mekextras.common.block.BlockExtraWasteBarrel;
import com.jerry.mekextras.common.item.ItemBlockExtraMachine;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekceumoremachine.common.block.BlockTierRadioactiveWasteBarrel;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The add-ons' Radioactive Waste Barrels as storage blocks; CEu's is a machine type. */
@RequiresMod("mekanism_extras")
@Mixin(value = BlockExtraWasteBarrel.class, remap = false)
abstract class WasteBarrel implements Holding.StorageBlock {
}

@RequiresMod("mekanism_extras")
@Mixin(value = ItemBlockExtraMachine.class, remap = false)
class ExtraWasteBarrelTooltip {

    /** Within int, as the tank, so the creative one's stays infinite. */
    @SideOnly(Side.CLIENT)
    @ModifyExpressionValue(method = "addInformation", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/tier/RWBTier;getStorage()J", remap = false), remap = true)
    private long showHoldingStorage(long storage, @Local(argsOnly = true) ItemStack stack) {
        return Math.min(Integer.MAX_VALUE, (long) EnchantmentEffect.holdingCapacity((double) storage, stack));
    }

}

@RequiresMod("mekceumoremachine")
@Mixin(value = BlockTierRadioactiveWasteBarrel.class, remap = false)
abstract class TierWasteBarrel implements Holding.StorageBlock {
}
