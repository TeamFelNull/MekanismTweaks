package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import io.netty.buffer.ByteBuf;
import mekanism.api.TileNetworkList;
import mekanism.common.block.BlockTransmitter;
import mekanism.common.tile.transmitter.TileEntityLogisticalTransporter;
import mekanism.common.tile.transmitter.TileEntityMechanicalPipe;
import mekanism.common.tile.transmitter.TileEntityPressurizedTube;
import mekanism.common.tile.transmitter.TileEntitySidedPipe;
import mekanism.common.tile.transmitter.TileEntityThermodynamicConductor;
import mekanism.common.tile.transmitter.TileEntityUniversalCable;
import mekanism.common.transmitters.TransporterImpl;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every transmitter's level, read before its own tier, which sizes its buffer.
 */
@Mixin(value = TileEntitySidedPipe.class, remap = false)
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

    @Inject(method = "readFromNBT", at = @At("HEAD"), remap = true)
    private void readHolding(NBTTagCompound nbtTags, CallbackInfo ci) {
        nin$holding = nbtTags.getInteger(NBT_KEY);
    }

    @Inject(method = "writeToNBT", at = @At("TAIL"), remap = true)
    private void writeHolding(NBTTagCompound nbtTags, CallbackInfoReturnable<NBTTagCompound> cir) {
        nbtTags.setInteger(NBT_KEY, nin$holding);
    }

    @Inject(method = "getNetworkedData", at = @At("RETURN"))
    private void sendHolding(TileNetworkList data, CallbackInfoReturnable<TileNetworkList> cir) {
        data.add(nin$holding);
    }

    @Inject(method = "handlePacketData", at = @At("TAIL"))
    private void receiveHolding(ByteBuf dataStream, CallbackInfo ci) {
        if (((TileEntitySidedPipe) (Object) this).getWorld().isRemote) nin$holding = dataStream.readInt();
    }

}

@Mixin(value = BlockTransmitter.class, remap = false)
class TransmitterDrop {

    @ModifyReturnValue(method = "getDropItem", at = @At("RETURN"))
    private ItemStack dropHolding(ItemStack original, IBlockState state, IBlockAccess world, BlockPos pos) {
        if (!original.isEmpty()) Holding.dropHolding(world.getTileEntity(pos), original);
        return original;
    }

}

@Mixin(value = TileEntityUniversalCable.class, remap = false)
class UniversalCableTile {

    /** The capacity, which is also the network's throughput, and what the cable draws from a producer. */
    @ModifyExpressionValue(method = "*", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/CableTier;getCableCapacity()I"))
    private int holdingCapacity(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) this).nin$getHoldingLevel());
    }

}

@Mixin(value = TileEntityMechanicalPipe.class, remap = false)
class MechanicalPipeTile {

    @ModifyExpressionValue(method = "*", at = {@At(value = "INVOKE", target = "Lmekanism/common/tier/PipeTier;getPipeCapacity()I"),
            @At(value = "INVOKE", target = "Lmekanism/common/tier/PipeTier;getPipePullAmount()I")})
    private int holdingCapacity(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) this).nin$getHoldingLevel());
    }

}

@Mixin(value = TileEntityPressurizedTube.class, remap = false)
class PressurizedTubeTile {

    @ModifyExpressionValue(method = "*", at = {@At(value = "INVOKE", target = "Lmekanism/common/tier/TubeTier;getTubeCapacity()I"),
            @At(value = "INVOKE", target = "Lmekanism/common/tier/TubeTier;getTubePullAmount()I")})
    private int holdingCapacity(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) this).nin$getHoldingLevel());
    }

}

@Mixin(value = TileEntityLogisticalTransporter.class, remap = false)
class LogisticalTransporterTile {

    @ModifyExpressionValue(method = "pullItems", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/TransporterTier;getPullAmount()I"))
    private int holdingPull(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) this).nin$getHoldingLevel());
    }

}

@Mixin(value = TransporterImpl.class, remap = false)
class LogisticalTransporterImpl {

    @ModifyExpressionValue(method = "update", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/TransporterTier;getSpeed()I"))
    private int holdingSpeed(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) ((TransporterImpl) (Object) this).getTileEntity()).nin$getHoldingLevel());
    }

}

@Mixin(value = TileEntityThermodynamicConductor.class, remap = false)
class ThermodynamicConductorTile {

    /** The inverse of the heat capacity, which Holding multiplies. */
    @ModifyExpressionValue(method = "*", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/ConductorTier;getInverseHeatCapacity()D"))
    private double holdingHeatCapacity(double original) {
        return original / EnchantmentEffect.holdingCapacity(1d, ((Holding.Tile) this).nin$getHoldingLevel());
    }

}
