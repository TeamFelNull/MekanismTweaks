package dev.felnull.mekanismtweaks.mixin.enchant.cofh.holding.tile;

import dev.felnull.mekanismtweaks.EnchantmentEffect;
import dev.felnull.mekanismtweaks.IHoldingTile;
import mekanism.common.tier.FluidTankTier;
import mekanism.common.tile.TileEntityFluidTank;
import net.minecraftforge.fluids.FluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = TileEntityFluidTank.class, remap = false)
public class FluidTankTile implements IHoldingTile {

    @Shadow
    public FluidTankTier tier;

    @Shadow
    public FluidTank fluidTank;

    @Unique
    private int mekanismTweaks$holding;

    @Override
    public int getHoldingLevel() {
        return mekanismTweaks$holding;
    }

    @Override
    public void setHoldingLevel(int level) {
        mekanismTweaks$holding = level;
        fluidTank.setCapacity(mekanismTweaks$capacity(tier.getStorage()));
    }

    @Unique
    private int mekanismTweaks$capacity(int storage) {
        return EnchantmentEffect.holdingCapacity(storage, mekanismTweaks$holding);
    }

    @ModifyArg(method = {"upgrade", "handlePacketData"}, at = @At(value = "INVOKE", target = "Lnet/minecraftforge/fluids/FluidTank;setCapacity(I)V"))
    private int holdingCapacity(int capacity) {
        return mekanismTweaks$capacity(capacity);
    }

    @ModifyArg(method = "readFromNBT", at = @At(value = "INVOKE", target = "Lnet/minecraftforge/fluids/FluidTank;setCapacity(I)V", remap = false), remap = true)
    private int holdingCapacityOnLoad(int capacity) {
        return mekanismTweaks$capacity(capacity);
    }

}
