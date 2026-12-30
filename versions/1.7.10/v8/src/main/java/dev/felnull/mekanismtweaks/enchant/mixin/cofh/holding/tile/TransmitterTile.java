package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import codechicken.lib.data.MCDataInput;
import codechicken.lib.data.MCDataOutput;
import cofh.core.enchantment.CoFHEnchantment;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.multipart.MultipartHeatTransmitter;
import mekanism.common.multipart.MultipartTransporter;
import mekanism.common.multipart.PartLogisticalTransporter;
import mekanism.common.multipart.PartMechanicalPipe;
import mekanism.common.multipart.PartPressurizedTube;
import mekanism.common.multipart.PartSidedPipe;
import mekanism.common.multipart.PartUniversalCable;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every transmitter's level, read before its own tier, which sizes its buffer. Its drops are what it picks.
 */
@Mixin(value = PartSidedPipe.class, remap = false)
public class TransmitterTile implements Holding.Tile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @Inject(method = "load", at = @At("HEAD"))
    private void readHolding(NBTTagCompound nbtTags, CallbackInfo ci) {
        nin$holding = nbtTags.getInteger(NBT_KEY);
    }

    @Inject(method = "save", at = @At("TAIL"))
    private void writeHolding(NBTTagCompound nbtTags, CallbackInfo ci) {
        nbtTags.setInteger(NBT_KEY, nin$holding);
    }

    @Inject(method = "writeDesc", at = @At("TAIL"))
    private void sendHolding(MCDataOutput packet, CallbackInfo ci) {
        packet.writeInt(nin$holding);
    }

    @Inject(method = "readDesc", at = @At("TAIL"))
    private void receiveHolding(MCDataInput packet, CallbackInfo ci) {
        nin$holding = packet.readInt();
    }

    @ModifyReturnValue(method = "pickItem", at = @At("RETURN"))
    private ItemStack dropHolding(ItemStack original) {
        if (nin$holding > 0) original.addEnchantment(CoFHEnchantment.holding, nin$holding);
        return original;
    }

}

@Mixin(value = PartUniversalCable.class, remap = false)
class UniversalCableTile {

    /** The capacity, which is also the network's throughput, and what the cable draws from a producer. */
    @ModifyExpressionValue(method = "*", at = @At(value = "FIELD", target = "Lmekanism/common/Tier$CableTier;cableCapacity:I"))
    private int holdingCapacity(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) this).nin$getHoldingLevel());
    }

}

@Mixin(value = PartMechanicalPipe.class, remap = false)
class MechanicalPipeTile {

    @ModifyExpressionValue(method = "*", at = {@At(value = "FIELD", target = "Lmekanism/common/Tier$PipeTier;pipeCapacity:I"),
            @At(value = "FIELD", target = "Lmekanism/common/Tier$PipeTier;pipePullAmount:I")})
    private int holdingCapacity(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) this).nin$getHoldingLevel());
    }

}

@Mixin(value = PartPressurizedTube.class, remap = false)
class PressurizedTubeTile {

    @ModifyExpressionValue(method = "*", at = {@At(value = "FIELD", target = "Lmekanism/common/Tier$TubeTier;tubeCapacity:I"),
            @At(value = "FIELD", target = "Lmekanism/common/Tier$TubeTier;tubePullAmount:I")})
    private int holdingCapacity(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) this).nin$getHoldingLevel());
    }

}

@Mixin(value = PartLogisticalTransporter.class, remap = false)
class LogisticalTransporterTile {

    @ModifyExpressionValue(method = "*", at = @At(value = "FIELD", target = "Lmekanism/common/Tier$TransporterTier;pullAmount:I"))
    private int holdingPull(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) this).nin$getHoldingLevel());
    }

}

@Mixin(value = MultipartTransporter.class, remap = false)
class LogisticalTransporterSpeed {

    @ModifyExpressionValue(method = "update", at = @At(value = "FIELD", target = "Lmekanism/common/Tier$TransporterTier;speed:I"))
    private int holdingSpeed(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) ((MultipartTransporter) (Object) this).getPart()).nin$getHoldingLevel());
    }

}

@Mixin(value = MultipartHeatTransmitter.class, remap = false)
class HeatTransmitterTile {

    /** The inverse of the heat capacity, which Holding multiplies. */
    @ModifyExpressionValue(method = "*", at = @At(value = "FIELD", target = "Lmekanism/common/multipart/MultipartHeatTransmitter$HeatMaterial;inverseHeatCapacity:D"))
    private double holdingHeatCapacity(double original) {
        return original / EnchantmentEffect.holdingCapacity(1d, ((Holding.Tile) ((MultipartHeatTransmitter) (Object) this).getPart()).nin$getHoldingLevel());
    }

}
