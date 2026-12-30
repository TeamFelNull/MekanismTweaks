package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.jerry.mekextras.common.block.BlockExtraChemicalTank;
import com.jerry.mekextras.common.block.BlockExtraFluidTank;
import com.jerry.mekextras.common.item.ItemBlockExtraMachine;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Extras' fluid and chemical tanks as storage blocks, and their items' capacities, which also cap the contents they keep. */
@RequiresMod("mekanism_extras")
@Mixin(value = {BlockExtraFluidTank.class, BlockExtraChemicalTank.class}, remap = false)
abstract class ExtraTank implements Holding.StorageBlock {
}

@RequiresMod("mekanism_extras")
@Mixin(value = ItemBlockExtraMachine.class, remap = false)
class ExtraTankItem {

    @ModifyReturnValue(method = {"getFluidCapacity", "getGasCapacity"}, at = @At("RETURN"))
    private int holdingCapacity(int original, ItemStack stack) {
        return ((ItemBlockExtraMachine) (Object) this).getBlock() instanceof Holding.StorageBlock ? EnchantmentEffect.holdingCapacity(original, stack) : original;
    }

}
