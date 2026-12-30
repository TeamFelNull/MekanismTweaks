package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.jerry.mekextras.common.tile.transmitter.TileEntityExtraMechanicalPipe;
import com.jerry.mekextras.common.tile.transmitter.TileEntityExtraPressurizedTube;
import com.jerry.mekextras.common.tile.transmitter.TileEntityExtraThermodynamicConductor;
import com.jerry.mekextras.common.tile.transmitter.TileEntityExtraUniversalCable;
import com.jerry.mekextras.common.transmitters.ExtraTransporterImpl;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import io.netty.buffer.ByteBuf;
import mekanism.api.TileNetworkList;
import mekanism.common.block.BlockTileDrops;
import mekanism.common.block.BlockTransmitter;
import mekanism.common.tile.transmitter.TileEntityLogisticalTransporter;
import mekanism.common.tile.transmitter.TileEntityMechanicalPipe;
import mekanism.common.tile.transmitter.TileEntityPressurizedTube;
import mekanism.common.tile.transmitter.TileEntitySidedPipe;
import mekanism.common.tile.transmitter.TileEntityThermodynamicConductor;
import mekanism.common.tile.transmitter.TileEntityUniversalCable;
import mekanism.common.transmitters.TransporterImpl;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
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
        if (((TileEntitySidedPipe) (Object) this).getWorld().isRemote) nin$holding = dataStream.readInt();
    }

}

/** Every transmitter's drop, add-ons' too, which make their own: BlockTileDrops asks the block for it. */
@Mixin(value = BlockTileDrops.class, remap = false)
class TransmitterDrop {

    @WrapOperation(method = {"getDrops", "getPickBlock"}, at = @At(value = "INVOKE", target = "Lmekanism/common/block/BlockTileDrops;getDropItem(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/item/ItemStack;"))
    private ItemStack dropHolding(BlockTileDrops block, IBlockState state, IBlockAccess world, BlockPos pos, Operation<ItemStack> original) {
        ItemStack drop = original.call(block, state, world, pos);
        TileEntity tile = world.getTileEntity(pos);
        if ((tile instanceof TileEntitySidedPipe || block instanceof Holding.TransmitterBlock) && !drop.isEmpty()) Holding.dropHolding(tile, drop);
        return drop;
    }

}

/**
 * Every transmitter placed, add-ons' too, whose tile is made before the item's level is known: the level, and the tile reloaded from its own save, which sizes its
 * buffers by the capacity, as Mekanism's own placing does by setting the tier after the level.
 */
@Mixin(value = BlockTransmitter.class, remap = false)
class TransmitterPlace {

    @Inject(method = "onBlockPlacedBy", remap = true, at = @At(value = "INVOKE", target = "Lmekanism/common/tile/transmitter/TileEntitySidedPipe;onAdded()V", remap = false))
    private void placeHolding(World world, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack, CallbackInfo ci, @Local TileEntitySidedPipe tile) {
        Holding.Tile holding = (Holding.Tile) tile;
        holding.nin$setHoldingLevel(stack);
        if (holding.nin$getHoldingLevel() == 0) return;
        NBTTagCompound saved = new NBTTagCompound();
        tile.writeCustomNBT(saved);
        tile.readCustomNBT(saved);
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

@Mixin(value = TransporterImpl.class, remap = false)
class LogisticalTransporterImpl {

    @ModifyReturnValue(method = {"getPullAmount", "getSpeed"}, at = @At("RETURN"))
    private int holdingRate(int original) {
        TileEntityLogisticalTransporter tile = ((TransporterImpl) (Object) this).getTileEntity();
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) tile).nin$getHoldingLevel());
    }

}

@Mixin(value = TileEntityThermodynamicConductor.class, remap = false)
class ThermodynamicConductorTile {

    @ModifyExpressionValue(method = "*", at = @At(value = "INVOKE", target = "Lmekanism/common/tier/ConductorTier;getHeatCapacity()D"))
    private double holdingHeatCapacity(double original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) this).nin$getHoldingLevel());
    }

}

/** Mekanism Extras' transmitters read their own tiers, beside Mekanism's above. */
@RequiresMod("mekanism_extras")
@Mixin(value = TileEntityExtraUniversalCable.class, remap = false)
class ExtraUniversalCableTile {

    @ModifyExpressionValue(method = "*", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/tier/ExtraCableTier;getCableCapacity()I"))
    private int holdingCapacity(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) this).nin$getHoldingLevel());
    }

    @ModifyExpressionValue(method = "*", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/tier/ExtraCableTier;getCableCapacityAsDouble()D"))
    private double holdingCapacityAsDouble(double original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) this).nin$getHoldingLevel());
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = TileEntityExtraMechanicalPipe.class, remap = false)
class ExtraMechanicalPipeTile {

    @ModifyExpressionValue(method = "*", at = {@At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/tier/ExtraPipeTier;getPipeCapacity()I"),
            @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/tier/ExtraPipeTier;getPipePullAmount()I")})
    private int holdingCapacity(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) this).nin$getHoldingLevel());
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = TileEntityExtraPressurizedTube.class, remap = false)
class ExtraPressurizedTubeTile {

    @ModifyExpressionValue(method = "*", at = {@At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/tier/ExtraTubeTier;getTubeCapacity()I"),
            @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/tier/ExtraTubeTier;getTubePullAmount()I")})
    private int holdingCapacity(int original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) this).nin$getHoldingLevel());
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = ExtraTransporterImpl.class, remap = false)
class ExtraLogisticalTransporterImpl {

    @ModifyReturnValue(method = {"getPullAmount", "getSpeed"}, at = @At("RETURN"))
    private int holdingRate(int original) {
        TileEntityLogisticalTransporter tile = ((TransporterImpl) (Object) this).getTileEntity();
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) tile).nin$getHoldingLevel());
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = TileEntityExtraThermodynamicConductor.class, remap = false)
class ExtraThermodynamicConductorTile {

    @ModifyExpressionValue(method = "*", at = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/tier/ExtraConductorTier;getHeatCapacity()D"))
    private double holdingHeatCapacity(double original) {
        return EnchantmentEffect.holdingCapacity(original, ((Holding.Tile) this).nin$getHoldingLevel());
    }

}
