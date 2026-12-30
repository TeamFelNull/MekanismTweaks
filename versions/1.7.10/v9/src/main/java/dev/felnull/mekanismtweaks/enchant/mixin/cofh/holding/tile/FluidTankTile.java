package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.Tier.FluidTankTier;
import mekanism.common.tile.TileEntityFluidTank;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = TileEntityFluidTank.class, remap = false)
public class FluidTankTile implements Holding.Tile {

    @Shadow public FluidTankTier tier;

    @Shadow public FluidTank fluidTank;

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
        fluidTank.setCapacity(nin$capacity(tier.storage));
    }

    @Unique
    private int nin$capacity(int storage) {
        return EnchantmentEffect.holdingCapacity(storage, nin$holding);
    }

    @ModifyArg(method = {"upgrade", "handlePacketData"}, at = @At(value = "INVOKE", target = "Lnet/minecraftforge/fluids/FluidTank;setCapacity(I)V"))
    private int holdingCapacity(int capacity) {
        return nin$capacity(capacity);
    }

    @ModifyArg(method = "readFromNBT", at = @At(value = "INVOKE", target = "Lnet/minecraftforge/fluids/FluidTank;setCapacity(I)V", remap = false), remap = true)
    private int holdingCapacityOnLoad(int capacity) {
        return nin$capacity(capacity);
    }

    @ModifyExpressionValue(method = "activeEmit", at = @At(value = "FIELD", target = "Lmekanism/common/Tier$FluidTankTier;output:I"))
    private int holdingOutput(int output) {
        return nin$capacity(output);
    }

    /** Mekanism handles one container a tick, so a Holding tank handles that many times over, until one moves nothing. */
    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityFluidTank;manageInventory()V"))
    private void holdingSlot(TileEntityFluidTank instance, Operation<Void> original) {
        for (int i = nin$capacity(1); i > 0; i--) {
            ItemStack input = ItemStack.copyItemStack(instance.getStackInSlot(0));
            int stored = fluidTank.getFluidAmount();
            original.call(instance);
            if (instance.getStackInSlot(0) == null || ItemStack.areItemStacksEqual(input, instance.getStackInSlot(0)) && stored == fluidTank.getFluidAmount()) break;
        }
    }

}
