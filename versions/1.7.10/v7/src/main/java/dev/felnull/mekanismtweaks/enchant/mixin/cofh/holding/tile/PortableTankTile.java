package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.tile.TileEntityPortableTank;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = TileEntityPortableTank.class, remap = false)
public class PortableTankTile implements Holding.Tile {

    @Shadow public FluidTank fluidTank;

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
        fluidTank.setCapacity(EnchantmentEffect.holdingCapacity(TileEntityPortableTank.MAX_FLUID, level));
    }

    @ModifyConstant(method = "activeEmit", constant = @Constant(intValue = 100))
    private int holdingOutput(int output) {
        return EnchantmentEffect.holdingCapacity(output, nin$holding);
    }

    /** Mekanism handles one container a tick, so a Holding tank handles that many times over, until one moves nothing. */
    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityPortableTank;manageInventory()V"))
    private void holdingSlot(TileEntityPortableTank instance, Operation<Void> original) {
        for (int i = EnchantmentEffect.holdingCapacity(1, nin$holding); i > 0; i--) {
            ItemStack input = ItemStack.copyItemStack(instance.getStackInSlot(0));
            int stored = fluidTank.getFluidAmount();
            original.call(instance);
            if (instance.getStackInSlot(0) == null || ItemStack.areItemStacksEqual(input, instance.getStackInSlot(0)) && stored == fluidTank.getFluidAmount()) break;
        }
    }

}
