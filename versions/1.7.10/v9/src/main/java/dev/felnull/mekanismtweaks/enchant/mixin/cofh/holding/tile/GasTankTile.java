package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.gas.Gas;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.GasTank;
import mekanism.common.Tier.GasTankTier;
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
        gasTank.setMaxGas(nin$capacity(tier.storage));
    }

    @Unique
    private int nin$capacity(int storage) {
        return EnchantmentEffect.holdingCapacity(storage, nin$holding);
    }

    @ModifyArg(method = {"upgrade", "handlePacketData"}, at = @At(value = "INVOKE", target = "Lmekanism/api/gas/GasTank;setMaxGas(I)V"))
    private int holdingCapacity(int capacity) {
        return nin$capacity(capacity);
    }

    @ModifyExpressionValue(method = "onUpdate", at = @At(value = "FIELD", target = "Lmekanism/common/Tier$GasTankTier;output:I"))
    private int holdingOutput(int output) {
        return nin$capacity(output);
    }

    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/api/gas/GasTransmission;addGas(Lnet/minecraft/item/ItemStack;Lmekanism/api/gas/GasStack;)I"))
    private int holdingFill(ItemStack itemStack, GasStack stack, Operation<Integer> original) {
        return Holding.atSlotSpeed(nin$holding, () -> original.call(itemStack, stack));
    }

    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/api/gas/GasTransmission;removeGas(Lnet/minecraft/item/ItemStack;Lmekanism/api/gas/Gas;I)Lmekanism/api/gas/GasStack;"))
    private GasStack holdingEmpty(ItemStack itemStack, Gas type, int amount, Operation<GasStack> original) {
        return Holding.atSlotSpeed(nin$holding, () -> original.call(itemStack, type, amount));
    }

}
