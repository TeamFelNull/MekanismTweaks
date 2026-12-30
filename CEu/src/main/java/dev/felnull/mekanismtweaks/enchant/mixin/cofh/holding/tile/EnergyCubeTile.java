package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.capabilities.energy.EnergyCubeEnergyContainer;
import mekanism.common.inventory.slot.EnergyInventorySlot;
import mekanism.common.tile.TileEntityEnergyCube;
import mekanism.common.util.StorageUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.IntSupplier;

@Mixin(value = TileEntityEnergyCube.class, remap = false)
abstract class EnergyCubeTile {

    @ModifyExpressionValue(method = "/^lambda\\$new\\$/", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/EnergyCubeTier;getOutput()D"))
    private double holdingEjection(double original) {
        return ((TileEntityEnergyCube) (Object) this).getMaxOutput();
    }

    @ModifyExpressionValue(method = "getEnergyContainer(Lmekanism/api/IContentsListener;)Lmekanism/common/capabilities/energy/EnergyCubeEnergyContainer;", at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/energy/EnergyCubeEnergyContainer;create(Ljava/util/function/Supplier;Ljava/util/function/DoubleSupplier;Ljava/util/function/DoubleConsumer;Lmekanism/api/IContentsListener;)Lmekanism/common/capabilities/energy/EnergyCubeEnergyContainer;"))
    private EnergyCubeEnergyContainer holdingContainer(EnergyCubeEnergyContainer container) {
        ((Holding.Part) container).nin$setHolding(((Holding.Tile) this)::nin$getHoldingLevel);
        return container;
    }

    /** Mekanism moves an item's rate once a tick, so a Holding cube moves that many times over, until one moves nothing. */
    @WrapOperation(method = "onUpdateServer", at = {@At(value = "INVOKE", target = "Lmekanism/common/inventory/slot/EnergyInventorySlot;drainContainer()V"),
            @At(value = "INVOKE", target = "Lmekanism/common/inventory/slot/EnergyInventorySlot;fillContainerOrConvert()V")})
    private void holdingSlot(EnergyInventorySlot instance, Operation<Void> original) {
        TileEntityEnergyCube cube = (TileEntityEnergyCube) (Object) this;
        int transfers = EnchantmentEffect.holdingCapacity(1, ((Holding.Tile) this).nin$getHoldingLevel());
        original.call(instance);
        for (int i = 1; i < transfers && !instance.isEmpty(); i++) {
            double stored = cube.getEnergy();
            double itemEnergy = StorageUtils.getStoredEnergy(instance.getStack());
            int count = instance.getStack().getCount();
            original.call(instance);
            if (cube.getEnergy() == stored && instance.getStack().getCount() == count
                    && StorageUtils.getStoredEnergy(instance.getStack()) == itemEnergy) break;
        }
    }

}

@Mixin(value = EnergyCubeEnergyContainer.class, remap = false)
class EnergyCubeTileStorage implements Holding.Part {

    @Unique private IntSupplier nin$holding = () -> 0;

    @Override
    public void nin$setHolding(IntSupplier level) {
        nin$holding = level;
    }

    @ModifyReturnValue(method = "getMaxEnergy", at = @At("RETURN"))
    private double holdingCapacity(double original) {
        return EnchantmentEffect.holdingCapacity(original, nin$holding.getAsInt());
    }

    @ModifyExpressionValue(method = {"getInsertRate", "getExtractRate"}, at = @At(value = "INVOKE", target = "Lmekanism/common/tier/EnergyCubeTier;getOutput()D"))
    private double holdingRate(double original) {
        return EnchantmentEffect.holdingCapacity(original, nin$holding.getAsInt());
    }

}
