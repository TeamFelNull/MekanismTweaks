package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import aeternal.ecoenergistics.common.tile.transmitter.TileEntityEcoMechanicalPipe;
import aeternal.ecoenergistics.common.tile.transmitter.TileEntityEcoPressurizedTube;
import aeternal.ecoenergistics.common.tile.transmitter.TileEntityEcoSidedPipe;
import aeternal.ecoenergistics.common.tile.transmitter.TileEntityEcoUniversalCable;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import io.netty.buffer.ByteBuf;
import mekanism.api.TileNetworkList;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** As TransmitterTile for Mekanism's: the level, saved and sent to the client after the pipe's own data. */
@RequiresMod("mekanismecoenergistics")
@Mixin(value = TileEntityEcoSidedPipe.class, remap = false)
class EcoTransmitterTile implements Holding.Tile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @Inject(method = "readCustomNBT", at = @At("HEAD"))
    private void readHolding(NBTTagCompound nbtTags, CallbackInfo ci) {
        nin$holding = nbtTags.getInteger(NBT_KEY);
    }

    @Inject(method = "writeCustomNBT", at = @At("TAIL"))
    private void writeHolding(NBTTagCompound nbtTags, CallbackInfo ci) {
        nbtTags.setInteger(NBT_KEY, nin$holding);
    }

    @Inject(method = "getNetworkedData", at = @At("RETURN"))
    private void sendHolding(TileNetworkList data, CallbackInfoReturnable<TileNetworkList> cir) {
        data.add(nin$holding);
    }

    @Inject(method = "handlePacketData", at = @At("TAIL"))
    private void receiveHolding(ByteBuf dataStream, CallbackInfo ci) {
        if (((TileEntityEcoSidedPipe) (Object) this).getWorld().isRemote) nin$holding = dataStream.readInt();
    }

}

@RequiresMod("mekanismecoenergistics")
@Mixin(value = TileEntityEcoUniversalCable.class, remap = false)
class EcoUniversalCableTile {

    /** The capacity, which is also the network's throughput, and what the cable draws from a producer. */
    @ModifyExpressionValue(method = "*", at = @At(value = "INVOKE", target = "Laeternal/ecoenergistics/common/tier/EcoCableTier;getCableCapacity()I"))
    private int holdingCapacity(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) this).nin$getHoldingLevel());
    }

}

@RequiresMod("mekanismecoenergistics")
@Mixin(value = TileEntityEcoMechanicalPipe.class, remap = false)
class EcoMechanicalPipeTile {

    @ModifyExpressionValue(method = "*", at = {@At(value = "INVOKE", target = "Laeternal/ecoenergistics/common/tier/EcoPipeTier;getPipeCapacity()I"),
            @At(value = "INVOKE", target = "Laeternal/ecoenergistics/common/tier/EcoPipeTier;getPipePullAmount()I")})
    private int holdingCapacity(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) this).nin$getHoldingLevel());
    }

}

@RequiresMod("mekanismecoenergistics")
@Mixin(value = TileEntityEcoPressurizedTube.class, remap = false)
class EcoPressurizedTubeTile {

    @ModifyExpressionValue(method = "*", at = {@At(value = "INVOKE", target = "Laeternal/ecoenergistics/common/tier/EcoTubeTier;getTubeCapacity()I"),
            @At(value = "INVOKE", target = "Laeternal/ecoenergistics/common/tier/EcoTubeTier;getTubePullAmount()I")})
    private int holdingCapacity(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) this).nin$getHoldingLevel());
    }

}
