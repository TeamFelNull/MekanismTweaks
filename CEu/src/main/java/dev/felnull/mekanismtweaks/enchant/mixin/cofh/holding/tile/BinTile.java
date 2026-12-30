package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.jerry.mekextras.common.inventory.slot.ExtraBinSlot;
import com.jerry.mekextras.common.tile.TileEntityExtraBin;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.inventory.slot.BinInventorySlot;
import mekanism.common.tile.TileEntityBin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.IntSupplier;

/** The Bin's capacity, which CEu reads from the tier where it is needed, and the slot reads from it alone. */
@Mixin(value = TileEntityBin.class, remap = false)
class BinTile implements Holding.Tile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @ModifyExpressionValue(method = "*", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/BinTier;getStorage()I"))
    private int holdingStorage(int storage) {
        return EnchantmentEffect.holdingCapacity(storage, nin$holding);
    }

    @ModifyExpressionValue(method = "getInitialInventory", at = @At(value = "INVOKE", target = "Lmekanism/common/inventory/slot/BinInventorySlot;create(Lmekanism/api/IContentsListener;Ljava/util/function/Supplier;)Lmekanism/common/inventory/slot/BinInventorySlot;"))
    private BinInventorySlot holdingSlot(BinInventorySlot slot) {
        ((Holding.Part) slot).nin$setHolding(this::nin$getHoldingLevel);
        return slot;
    }

}

@Mixin(value = BinInventorySlot.class, remap = false)
class BinTileSlot implements Holding.Part {

    @Unique private IntSupplier nin$holding = () -> 0;

    @Override
    public void nin$setHolding(IntSupplier level) {
        nin$holding = level;
    }

    @ModifyReturnValue(method = "getLimit", at = @At("RETURN"))
    private int holdingLimit(int limit) {
        return EnchantmentEffect.holdingCapacity(limit, nin$holding.getAsInt());
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = TileEntityExtraBin.class, remap = false)
class ExtraBinTile implements Holding.PlacedTile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @ModifyExpressionValue(method = "*", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/tier/BTier;getStorage()I"))
    private int holdingStorage(int storage) {
        return EnchantmentEffect.holdingCapacity(storage, nin$holding);
    }

    @ModifyExpressionValue(method = "getInitialInventory", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/inventory/slot/ExtraBinSlot;create(Lmekanism/api/IContentsListener;Ljava/util/function/Supplier;)Lcom/jerry/mekextras/common/inventory/slot/ExtraBinSlot;"))
    private ExtraBinSlot holdingSlot(ExtraBinSlot slot) {
        ((Holding.Part) slot).nin$setHolding(this::nin$getHoldingLevel);
        return slot;
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = ExtraBinSlot.class, remap = false)
class ExtraBinTileSlot implements Holding.Part {

    @Unique private IntSupplier nin$holding = () -> 0;

    @Override
    public void nin$setHolding(IntSupplier level) {
        nin$holding = level;
    }

    @ModifyReturnValue(method = "getLimit", at = @At("RETURN"))
    private int holdingLimit(int limit) {
        return EnchantmentEffect.holdingCapacity(limit, nin$holding.getAsInt());
    }

}
