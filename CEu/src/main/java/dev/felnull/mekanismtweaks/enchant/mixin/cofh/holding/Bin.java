package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import cofh.core.init.CoreEnchantments;
import com.jerry.mekextras.common.block.BlockExtraBin;
import com.jerry.mekextras.common.item.ItemBlockExtraBin;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.IContentsListener;
import mekanism.common.block.BlockBasic;
import mekanism.common.inventory.BinMekanismInventory;
import mekanism.common.inventory.slot.BinInventorySlot;
import mekanism.common.item.ItemBlockBasic;
import mekanism.common.tile.TileEntityBin;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The Bin's item, whose inventory (in crafting) and tooltip read the capacity from the tier, and the block's insertion by hand. */
@Mixin(value = BinMekanismInventory.class, remap = false)
class Bin {

    @ModifyExpressionValue(method = "getInitialInventory", at = @At(value = "INVOKE", target = "Lmekanism/common/inventory/slot/BinInventorySlot;create(Lmekanism/api/IContentsListener;Lmekanism/common/tier/BinTier;)Lmekanism/common/inventory/slot/BinInventorySlot;"))
    private BinInventorySlot holdingSlot(BinInventorySlot slot) {
        ItemStack stack = Holding.stackOf((IContentsListener) this);
        ((Holding.Part) slot).nin$setHolding(() -> EnchantmentHelper.getEnchantmentLevel(CoreEnchantments.holding, stack));
        return slot;
    }

    @ModifyExpressionValue(method = "getMaxStorage", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/BinTier;getStorage()I"))
    private int holdingStorage(int storage) {
        return Holding.holdingCapacity(storage, (IContentsListener) this);
    }

}

@Mixin(value = ItemBlockBasic.class, remap = false)
class BinTooltip {

    @SideOnly(Side.CLIENT)
    @ModifyExpressionValue(method = "addInformation", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/BinTier;getStorage()I", remap = false), remap = true)
    private int showHoldingStorage(int storage, @Local(argsOnly = true) ItemStack itemstack) {
        return EnchantmentEffect.holdingCapacity(storage, itemstack);
    }

}

@Mixin(value = BlockBasic.class, remap = false)
class BinInsert {

    @ModifyExpressionValue(method = "onBlockActivated", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/BinTier;getStorage()I", remap = false), remap = true)
    private int holdingStorage(int storage, @Local TileEntityBin bin) {
        return EnchantmentEffect.holdingCapacity(storage, ((Holding.Tile) bin).nin$getHoldingLevel());
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = BlockExtraBin.class, remap = false)
abstract class ExtraBin implements Holding.StorageBlock {
}

@RequiresMod("mekanism_extras")
@Mixin(value = ItemBlockExtraBin.class, remap = false)
class ExtraBinTooltip {

    @SideOnly(Side.CLIENT)
    @ModifyExpressionValue(method = "addInformation", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/tier/BTier;getStorage()I", remap = false), remap = true)
    private int showHoldingStorage(int storage, @Local(argsOnly = true) ItemStack stack) {
        return EnchantmentEffect.holdingCapacity(storage, stack);
    }

}
