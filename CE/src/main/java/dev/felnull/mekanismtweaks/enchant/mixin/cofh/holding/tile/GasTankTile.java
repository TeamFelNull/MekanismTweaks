package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.gas.GasTank;
import mekanism.common.tier.GasTankTier;
import mekanism.common.tile.TileEntityGasTank;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = TileEntityGasTank.class, remap = false)
public class GasTankTile implements Holding.Tile {

    @Shadow public GasTankTier tier;

    @Shadow public GasTank gasTank;

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
        gasTank.setMaxGas(nin$capacity(tier.getStorage()));
    }

    @Unique
    private int nin$capacity(int storage) {
        return EnchantmentEffect.holdingCapacity(storage, nin$holding);
    }

    @ModifyArg(method = {"upgrade", "handlePacketData"}, at = @At(value = "INVOKE", target = "Lmekanism/api/gas/GasTank;setMaxGas(I)V"))
    private int holdingCapacity(int capacity) {
        return nin$capacity(capacity);
    }

    @ModifyExpressionValue(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/GasTankTier;getOutput()I"))
    private int holdingOutput(int output) {
        return nin$capacity(output);
    }

    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/util/TileUtils;drawGas(Lnet/minecraft/item/ItemStack;Lmekanism/api/gas/GasTank;Z)V"))
    private void holdingFill(ItemStack stack, GasTank tank, boolean doDraw, Operation<Void> original) {
        Holding.atSlotSpeed(nin$holding, () -> original.call(stack, tank, doDraw));
    }

    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/util/TileUtils;receiveGas(Lnet/minecraft/item/ItemStack;Lmekanism/api/gas/GasTank;)Z"))
    private boolean holdingEmpty(ItemStack stack, GasTank tank, Operation<Boolean> original) {
        return Holding.atSlotSpeed(nin$holding, () -> original.call(stack, tank));
    }

}
