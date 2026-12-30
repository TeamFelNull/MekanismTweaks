package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.tile.TileEntityElectricBlock;
import mekanism.common.tile.TileEntityEnergyCube;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityEnergyCube.class, remap = false)
public class EnergyCubeTile implements Holding.Tile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @ModifyReturnValue(method = "getMaxEnergy", at = @At("RETURN"))
    private double holdingCapacity(double original) {
        return EnchantmentEffect.holdingCapacity(original, nin$holding);
    }

    @ModifyReturnValue(method = "getMaxOutput", at = @At("RETURN"))
    private double holdingOutput(double original) {
        return EnchantmentEffect.holdingCapacity(original, nin$holding);
    }

    @WrapOperation(method = "onUpdate", at = {@At(value = "INVOKE", target = "Lmekanism/common/util/ChargeUtils;charge(ILmekanism/common/tile/TileEntityElectricBlock;)V"),
            @At(value = "INVOKE", target = "Lmekanism/common/util/ChargeUtils;discharge(ILmekanism/common/tile/TileEntityElectricBlock;)V")})
    private void holdingSlot(int slotID, TileEntityElectricBlock storer, Operation<Void> original) {
        Holding.atSlotSpeed(nin$holding, () -> original.call(slotID, storer));
    }

}
