package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.capabilities.gas.GasTankGasTank;
import mekanism.common.inventory.slot.gas.GasInventorySlot;
import mekanism.common.tile.TileEntityGasTank;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityGasTank.class, remap = false)
public class GasTankTile implements Holding.Tile {

    @Shadow public GasTankGasTank gasTank;

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @ModifyExpressionValue(method = "handTank", at = {@At(value = "INVOKE", target = "Lmekanism/common/tier/GasTankTier;getStorage()I"), @At(value = "INVOKE", target = "Lmekanism/common/tier/GasTankTier;getOutput()I")})
    private int holdingDumping(int original) {
        return EnchantmentEffect.holdingCapacity(original, nin$holding);
    }

    /** Mekanism moves an item's rate once a tick, so a Holding tank moves that many times over, until one moves nothing. */
    @WrapOperation(method = "onAsyncUpdateServer", at = {@At(value = "INVOKE", target = "Lmekanism/common/inventory/slot/gas/GasInventorySlot;drainTank()Z"),
            @At(value = "INVOKE", target = "Lmekanism/common/inventory/slot/gas/GasInventorySlot;fillTank()Z")})
    private boolean holdingSlot(GasInventorySlot instance, Operation<Boolean> original) {
        boolean moved = false;
        for (int i = EnchantmentEffect.holdingCapacity(1, nin$holding); i > 0; i--) {
            int stored = gasTank.getStored();
            moved |= original.call(instance);
            if (gasTank.getStored() == stored) break;
        }
        return moved;
    }

}

@Mixin(value = GasTankGasTank.class, remap = false)
class GasTankTileStorage {

    @Shadow @Final private TileEntityGasTank tile;

    @ModifyReturnValue(method = "getCapacity", at = @At("RETURN"))
    private int holdingCapacity(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) tile).nin$getHoldingLevel());
    }

    @ModifyExpressionValue(method = {"getInsertRate", "getExtractRate"}, at = @At(value = "INVOKE", target = "Lmekanism/common/tier/GasTankTier;getOutput()I"))
    private int holdingRate(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) tile).nin$getHoldingLevel());
    }

}
