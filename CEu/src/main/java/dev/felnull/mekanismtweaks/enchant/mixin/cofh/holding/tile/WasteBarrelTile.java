package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.jerry.mekextras.common.tile.TileEntityLargeCapRadioactiveWasteBarrel;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.IContentsListener;
import mekanism.api.gas.Gas;
import mekanism.common.capabilities.gas.BasicGasTank;
import mekanism.common.capabilities.gas.VariableCapacityGasTank;
import mekanism.common.tile.TileEntityRadioactiveWasteBarrel;
import mekceumoremachine.common.tile.machine.TileEntityTierRadioactiveWasteBarrel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Predicate;

/** The Radioactive Waste Barrel's tank, made once at a fixed capacity, so it becomes one that reads it; also Extras' below. */
@Mixin(value = TileEntityRadioactiveWasteBarrel.class, remap = false)
class WasteBarrelTile implements Holding.PlacedTile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @WrapOperation(method = "getInitialGasTanks", at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/gas/BasicGasTank;input(ILjava/util/function/Predicate;Lmekanism/api/IContentsListener;)Lmekanism/common/capabilities/gas/BasicGasTank;"))
    private BasicGasTank holdingTank(int capacity, Predicate<Gas> validator, IContentsListener listener, Operation<BasicGasTank> original) {
        return VariableCapacityGasTank.input(() -> EnchantmentEffect.holdingCapacity(capacity, nin$holding), validator, listener);
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = TileEntityLargeCapRadioactiveWasteBarrel.class, remap = false)
class ExtraWasteBarrelTile implements Holding.PlacedTile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @WrapOperation(method = "getInitialGasTanks", at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/gas/BasicGasTank;input(ILjava/util/function/Predicate;Lmekanism/api/IContentsListener;)Lmekanism/common/capabilities/gas/BasicGasTank;"))
    private BasicGasTank holdingTank(int capacity, Predicate<Gas> validator, IContentsListener listener, Operation<BasicGasTank> original) {
        return VariableCapacityGasTank.input(() -> EnchantmentEffect.holdingCapacity(capacity, nin$holding), validator, listener);
    }

}

/** MoreMachine's barrel resizes its tank to the tier, and again here, as the level comes. */
@RequiresMod("mekceumoremachine")
@Mixin(value = TileEntityTierRadioactiveWasteBarrel.class, remap = false)
class TierWasteBarrelTile implements Holding.PlacedTile {

    @Unique private int nin$holding;

    @Shadow
    private void updateTankCapacity() {
        throw new AssertionError();
    }

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
        updateTankCapacity();
    }

    @ModifyReturnValue(method = "getTankCapacity", at = @At("RETURN"))
    private int holdingCapacity(int capacity) {
        return EnchantmentEffect.holdingCapacity(capacity, nin$holding);
    }

}
