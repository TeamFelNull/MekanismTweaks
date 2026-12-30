package dev.felnull.mekanismtweaks.bugfix.mixin.multiblock;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.BoxSearch;
import dev.felnull.mekanismtweaks.misc.MultiblockRooms;
import dev.felnull.mekanismtweaks.misc.RoomPlace;
import dev.felnull.mekanismtweaks.misc.SPSBlocks;
import dev.felnull.mekanismtweaks.misc.SPSShape;
import dev.felnull.mekanismtweaks.misc.SealedRoom;
import io.netty.buffer.ByteBuf;
import mekanism.api.Coord4D;
import mekanism.api.TileNetworkList;
import mekanism.common.capabilities.tank.ValidatingGasTank;
import mekanism.common.content.sps.SPSUpdateProtocol;
import mekanism.common.content.sps.SynchronizedSPSData;
import mekanism.common.multiblock.SynchronizedData;
import mekanism.common.multiblock.UpdateProtocol;
import mekanism.common.tile.TileEntitySuperchargedCoil;
import mekanism.common.tile.multiblock.TileEntityMultiblock;
import mekanism.common.tile.multiblock.TileEntitySPSCasing;
import mekanism.common.tile.multiblock.TileEntitySPSPort;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.FMLCommonHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Any sealed room whose coils are each at a port, with a cell for the light, makes one, whatever else is inside. */
@Mixin(value = SPSUpdateProtocol.class, remap = false)
abstract class SPSRoom extends UpdateProtocol<SynchronizedSPSData> implements MultiblockRooms.Protocol {

    SPSRoom() {
        super(null);
    }

    @WrapMethod(method = "findStructure")
    private SynchronizedSPSData findRoom(Operation<SynchronizedSPSData> original) {
        return structureFound;
    }

    @Override
    public boolean nin$findsRooms() {
        return true;
    }

    /** As they load, those of all the blocks that touch each other at once. */
    @Override
    public Collection<MultiblockRooms.Room> nin$findRooms(Coord4D wall) {
        SPSBlocks blocks = new SPSBlocks(pointer.getWorld(), wall);
        blocks.refuse(pointer);
        List<MultiblockRooms.Room> rooms = new ArrayList<>();
        for (SealedRoom room : blocks.rooms) if ((BoxSearch.together || room.isWall(wall.x, wall.y, wall.z)) && (nin$isUnlimited() || SPSShape.isMekanisms(room, blocks))) rooms.add(new MultiblockRooms.Room(new RoomPlace(room.min, room.max, room.getShape()), room));
        return rooms;
    }

    @Override
    public boolean nin$isWhole(MultiblockRooms.Room room) {
        if (!room.sealed.isHeld) return false;
        World world = pointer.getWorld();
        for (int[] cell : room.sealed.cells) {
            BlockPos pos = new BlockPos(cell[0], cell[1], cell[2]);
            if (world.getTileEntity(pos) instanceof TileEntitySuperchargedCoil) room.parts.add(new Coord4D(pos, world));
        }
        for (int[] wall : room.sealed.walls) room.walls.add(new Coord4D(new BlockPos(wall[0], wall[1], wall[2]), world));
        for (int[] wall : room.sealed.added) room.walls.add(new Coord4D(new BlockPos(wall[0], wall[1], wall[2]), world));
        return room.parts.size() < room.sealed.cells.size();
    }

    @Override
    public SynchronizedData<?> nin$build(MultiblockRooms.Room room, Set<Coord4D> walls) {
        World world = pointer.getWorld();
        SynchronizedSPSData structure = getNewStructure();
        structure.locations = walls;
        structure.internalLocations.addAll(room.parts);
        List<Coord4D> ports = new ArrayList<>();
        Set<Coord4D> connected = new HashSet<>();
        for (Coord4D wall : walls) if (wall.getTileEntity(world) instanceof TileEntitySPSPort) {
            ports.add(wall);
            for (EnumFacing side : EnumFacing.VALUES) if (room.parts.contains(wall.offset(side))) connected.add(wall.offset(side));
        }
        if (connected.size() < room.parts.size()) return null;

        double holding = 0;
        BlockPos lowest = null, highest = null;
        for (int[] wall : room.sealed.walls) {
            BlockPos pos = new BlockPos(wall[0], wall[1], wall[2]);
            TileEntity tile = world.getTileEntity(pos);
            holding += MultiblockHolding.wall(tile);
            if (!(tile instanceof TileEntitySPSCasing)) continue;
            if (lowest == null || pos.compareTo(lowest) < 0) lowest = pos;
            if (highest == null || pos.compareTo(highest) > 0) highest = pos;
        }
        SealedRoom sealed = room.sealed;
        int dimension = world.provider.getDimension();
        structure.volLength = sealed.max[0] - sealed.min[0] + 1;
        structure.volHeight = sealed.max[1] - sealed.min[1] + 1;
        structure.volWidth = sealed.max[2] - sealed.min[2] + 1;
        structure.volume = structure.volLength * structure.volHeight * structure.volWidth;
        structure.minLocation = new Coord4D(sealed.min[0], sealed.min[1], sealed.min[2], dimension);
        structure.maxLocation = new Coord4D(sealed.max[0], sealed.max[1], sealed.max[2], dimension);
        structure.renderLocation = structure.minLocation.translate(0, 1, 0);
        List<int[]> coils = new ArrayList<>();
        for (Coord4D coil : room.parts) coils.add(new int[]{coil.x, coil.y, coil.z});
        double[] ball = sealed.largestBall(coils);
        SPSShape shape = new SPSShape(ball[0], ball[1], ball[2], ball[3], sealed.walls.size(), holding / sealed.walls.size()).in(sealed.cells, lowest, highest);
        for (Coord4D port : ports) for (EnumFacing side : EnumFacing.VALUES) if (connected.contains(port.offset(side))) shape.connect(world, structure, port, port.offset(side));
        ((SPSShape.Owner) structure).nin$setShape(shape);
        return structure;
    }

}

@Mixin(value = SynchronizedSPSData.class, remap = false)
abstract class SPSContents implements SPSShape.Owner {

    @Shadow @Final public ValidatingGasTank inputTank, outputTank;
    @Shadow @Final public Map<Coord4D, Coord4D> portToCoilMap;
    @Unique private SPSShape nin$shape;

    @Override
    public SPSShape nin$getShape() {
        return nin$shape;
    }

    @Override
    public void nin$setShape(SPSShape shape) {
        nin$shape = shape;
        inputTank.setMaxGas(MultiblockHolding.multiply(SynchronizedSPSData.INPUT_CAPACITY, shape.getVolume()));
        outputTank.setMaxGas(MultiblockHolding.multiply(SynchronizedSPSData.OUTPUT_CAPACITY, shape.getWalls()));
    }

    /** Of which the input for the rest is still an int. */
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lmekanism/common/capabilities/tank/ValidatingGasTank;getNeeded()I"))
    private int limitNeeded(int needed) {
        return Math.min(needed, Integer.MAX_VALUE / SynchronizedSPSData.INPUT_PER_ANTIMATTER);
    }

    /** Through each of the port's coils, by what it lets through yet. */
    @WrapMethod(method = "addEnergy")
    private void addThroughCoils(Coord4D portPos, double energy, Operation<Void> original) {
        double left = nin$shape == null ? 0 : nin$shape.getLeftAt(portPos);
        if (left <= 0) {
            original.call(portPos, energy);
            return;
        }
        for (Coord4D coil : nin$shape.getCoils().get(portPos)) {
            double part = energy * nin$shape.getLeft(coil) / left;
            portToCoilMap.put(portPos, coil);
            original.call(portPos, part);
            nin$shape.take(coil, part);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void letThroughAgain(World world, CallbackInfo ci) {
        if (nin$shape != null) nin$shape.endTick();
    }

}

@Mixin(value = TileEntitySPSPort.class, remap = false)
abstract class SPSPortHolding extends TileEntitySPSCasing {

    @ModifyReturnValue(method = "getMaxEnergy", at = @At("RETURN"))
    private double holdByCoil(double maxEnergy) {
        SPSShape shape = structure == null ? null : ((SPSShape.Owner) structure).nin$getShape();
        return shape == null ? maxEnergy : maxEnergy * shape.getFactor(Coord4D.get(this));
    }

    @ModifyVariable(method = "onUpdateServer", at = @At("STORE"))
    private double giveCoils(double toSupply) {
        SPSShape shape = ((SPSShape.Owner) structure).nin$getShape();
        return shape == null ? toSupply : Math.min(toSupply, shape.getLeftAt(Coord4D.get(this)));
    }

    @ModifyArg(method = "onUpdateServer", at = @At(value = "INVOKE", target = "Lmekanism/common/util/GasUtils;emit(Ljava/util/Set;Lmekanism/api/gas/IExtendedGasTank;Lnet/minecraft/tileentity/TileEntity;I)V"), index = 3)
    private int emitByWalls(int amount) {
        SPSShape shape = ((SPSShape.Owner) structure).nin$getShape();
        return shape == null ? amount : MultiblockHolding.multiply(amount, shape.getHolding());
    }

}

/** Tells the client where the light and the coils are, of which it knew only a box to look through. */
@Mixin(value = TileEntitySPSCasing.class, remap = false)
abstract class SPSShapeSync extends TileEntityMultiblock<SynchronizedSPSData> {

    SPSShapeSync() {
        super(null);
    }

    @Inject(method = "getNetworkedData", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/multiblock/TileEntityMultiblock;getNetworkedData(Lmekanism/api/TileNetworkList;)Lmekanism/api/TileNetworkList;", shift = At.Shift.AFTER))
    private void sendShape(TileNetworkList data, CallbackInfoReturnable<TileNetworkList> cir) {
        if (structure == null) return;
        SPSShape shape = ((SPSShape.Owner) structure).nin$getShape();
        data.add(shape != null);
        if (shape == null) return;
        for (double value : shape.toValues()) data.add(value);
        structure.minLocation.write(data);
        structure.maxLocation.write(data);
        data.add(shape.getCoils().size());
        shape.getCoils().forEach((port, coils) -> {
            port.write(data);
            data.add(coils.size());
            for (Coord4D coil : coils) coil.write(data);
        });
    }

    @Inject(method = "handlePacketData", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/multiblock/TileEntityMultiblock;handlePacketData(Lio/netty/buffer/ByteBuf;)V", shift = At.Shift.AFTER))
    private void receiveShape(ByteBuf dataStream, CallbackInfo ci) {
        if (!FMLCommonHandler.instance().getEffectiveSide().isClient() || !clientHasStructure || structure == null || !dataStream.readBoolean()) return;
        SPSShape shape = SPSShape.read(dataStream::readDouble);
        ((SPSShape.Owner) structure).nin$setShape(shape);
        structure.minLocation = Coord4D.read(dataStream);
        structure.maxLocation = Coord4D.read(dataStream);
        structure.portToCoilMap.clear();
        for (int ports = dataStream.readInt(); ports > 0; ports--) {
            Coord4D port = Coord4D.read(dataStream);
            for (int coils = dataStream.readInt(); coils > 0; coils--) {
                Coord4D coil = Coord4D.read(dataStream);
                structure.portToCoilMap.put(port, coil);
                shape.connect(port, coil, 1);
            }
        }
    }

}
