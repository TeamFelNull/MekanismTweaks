package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.capabilities.fluid.FluidTankFluidTank;
import mekanism.common.tile.TileEntityFluidTank;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TileEntityFluidTank.class, remap = false)
public class FluidTankTile implements Holding.Tile {

    @Shadow public FluidTankFluidTank fluidTank;

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @ModifyExpressionValue(method = "activeEmit", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/FluidTankTier;getOutput()I"))
    private int holdingOutput(int output) {
        return EnchantmentEffect.holdingCapacity(output, nin$holding);
    }

    /** Mekanism handles one container a tick, so a Holding tank handles that many times over, until one moves nothing. */
    @WrapOperation(method = "onUpdateServer", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityFluidTank;manageInventory()V"))
    private void holdingSlot(TileEntityFluidTank instance, Operation<Void> original) {
        for (int i = EnchantmentEffect.holdingCapacity(1, nin$holding); i > 0; i--) {
            ItemStack input = instance.getStackInSlot(0).copy();
            int stored = fluidTank.getFluidAmount();
            original.call(instance);
            if (instance.getStackInSlot(0).isEmpty() || ItemStack.areItemStacksEqual(input, instance.getStackInSlot(0)) && stored == fluidTank.getFluidAmount()) break;
        }
    }

}

@Mixin(value = FluidTankFluidTank.class, remap = false)
class FluidTankTileStorage {

    @Shadow @Final private TileEntityFluidTank tile;

    @ModifyReturnValue(method = "getCapacity", at = @At("RETURN"))
    private int holdingCapacity(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) tile).nin$getHoldingLevel());
    }

    @ModifyExpressionValue(method = "getRate", at = @At(value = "INVOKE", target = "Ljava/util/function/IntSupplier;getAsInt()I"))
    private int holdingRate(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) tile).nin$getHoldingLevel());
    }

}
