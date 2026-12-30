package dev.felnull.mekanismtweaks.bugfix.mixin.multiblock;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.bugfix.MultiblockContents;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.BoxSearch;
import dev.felnull.mekanismtweaks.misc.MissingChunks;
import dev.felnull.mekanismtweaks.misc.MultiblockRooms;
import dev.felnull.mekanismtweaks.misc.RoomPlace;
import mekanism.api.Coord4D;
import mekanism.common.content.boiler.SynchronizedBoilerData;
import mekanism.common.content.matrix.SynchronizedMatrixData;
import mekanism.common.multiblock.SynchronizedData;
import mekanism.common.multiblock.UpdateProtocol;
import mekanism.common.tile.TileEntityStructuralGlass;
import mekanism.common.tile.multiblock.TileEntityInductionPort;
import mekanism.common.tile.multiblock.TileEntityMultiblock;
import mekanism.generators.common.content.fission.SynchronizedFissionData;
import mekanism.generators.common.content.turbine.SynchronizedTurbineData;
import mekanism.generators.common.tile.turbine.TileEntityTurbineValve;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Set;

/** Looks only at the rooms the block is in the walls of, instead of at every corner among the 2048 walls around it. */
@Mixin(value = UpdateProtocol.class, remap = false)
public abstract class MultiblockBoxes<T extends SynchronizedData<T>> implements MultiblockRooms.Protocol {

    @Shadow public Set<Coord4D> iteratedNodes, innerNodes;
    @Shadow public T structureFound;
    @Shadow public TileEntityMultiblock<T> pointer;
    @Unique private boolean nin$isFound;

    @Shadow public abstract boolean isViableNode(int x, int y, int z);

    @Shadow protected abstract boolean isAreaLoaded(BlockPos min, BlockPos max);

    @Shadow protected abstract boolean isAir(int x, int y, int z);

    @Shadow protected abstract boolean isValidInnerNode(int x, int y, int z);

    @Shadow protected abstract boolean isValidFrame(int x, int y, int z);

    @Shadow protected abstract T getNewStructure();

    @Shadow protected abstract void onStructureCreated(T structure, int origX, int origY, int origZ, int xmin, int xmax, int ymin, int ymax, int zmin, int zmax);

    @Shadow protected abstract boolean canForm(T structure);

    @Shadow public abstract void doUpdate();

    @Override
    public boolean nin$findsRooms() {
        return nin$isUnlimited() || BoxSearch.inherits(((Object) this).getClass(), UpdateProtocol.class, "doUpdate", "loopThrough");
    }

    @Override
    public Collection<MultiblockRooms.Room> nin$findRooms(Coord4D wall) {
        List<MultiblockRooms.Room> rooms = new ArrayList<>();
        for (RoomPlace place : BoxSearch.find(new BoxSearch.Blocks() {
            @Override
            public boolean isWall(int x, int y, int z) {
                return isViableNode(x, y, z);
            }

            @Override
            public boolean isInside(int x, int y, int z) {
                return isValidInnerNode(x, y, z);
            }
        }, wall.x, wall.y, wall.z)) rooms.add(new MultiblockRooms.Room(place, null));
        return rooms;
    }

    @Override
    public boolean nin$isWhole(MultiblockRooms.Room room) {
        if (!nin$isUnlimited() && room.place.getLongest() > 18) return false;
        int[] min = room.place.min, max = room.place.max;
        if (!isAreaLoaded(new BlockPos(min[0], min[1], min[2]), new BlockPos(max[0], max[1], max[2]))) return false;
        int dimension = pointer.getWorld().provider.getDimension();
        for (int x = min[0]; x <= max[0]; x++) for (int y = min[1]; y <= max[1]; y++) for (int z = min[2]; z <= max[2]; z++) {
            int ends = (x == min[0] || x == max[0] ? 1 : 0) + (y == min[1] || y == max[1] ? 1 : 0) + (z == min[2] || z == max[2] ? 1 : 0);
            if (ends > 0) {
                if (!isViableNode(x, y, z) || ends > 1 && !isValidFrame(x, y, z)) return false;
                room.walls.add(new Coord4D(x, y, z, dimension));
            } else {
                if (!isValidInnerNode(x, y, z)) return false;
                if (!isAir(x, y, z)) room.parts.add(new Coord4D(x, y, z, dimension));
            }
        }
        return true;
    }

    @Override
    public SynchronizedData<?> nin$build(MultiblockRooms.Room room, Set<Coord4D> walls) {
        int[] min = room.place.min, max = room.place.max;
        T structure = getNewStructure();
        structure.locations = walls;
        structure.volLength = max[0] - min[0] + 1;
        structure.volHeight = max[1] - min[1] + 1;
        structure.volWidth = max[2] - min[2] + 1;
        structure.volume = structure.volLength * structure.volHeight * structure.volWidth;
        structure.minLocation = new Coord4D(min[0], min[1], min[2], pointer.getWorld().provider.getDimension());
        structure.maxLocation = new Coord4D(max[0], max[1], max[2], pointer.getWorld().provider.getDimension());
        structure.renderLocation = structure.minLocation.translate(0, 1, 0);
        onStructureCreated(structure, min[0], min[1], min[2], 0, max[0] - min[0], 0, max[1] - min[1], 0, max[2] - min[2]);
        innerNodes = room.parts;
        if (!canForm(structure)) return null;
        MultiblockHolding.averageWalls(pointer.getWorld(), structure);
        return structure;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void nin$form(SynchronizedData<?> structure) {
        nin$isFound = true;
        structureFound = (T) structure;
        if (structure == null) iteratedNodes.addAll(pointer.structure.locations);
        doUpdate();
    }

    @WrapMethod(method = "loopThrough")
    private void takeFound(Coord4D coord, Deque<Coord4D> queue, Operation<Void> original) {
        if (!nin$isFound) original.call(coord, queue);
    }

    @WrapOperation(method = "isLoaded", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/multiblock/TileEntityMultiblock;requestCacheRetry()V"))
    private void awaitChunk(TileEntityMultiblock<?> pointer, Operation<Void> original, @Local(argsOnly = true) BlockPos pos) {
        if (nin$findsRooms()) MissingChunks.await(pointer, pos);
        else original.call(pointer);
    }

    @WrapOperation(method = "isAreaLoaded", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/multiblock/TileEntityMultiblock;requestCacheRetry()V"))
    private void awaitChunks(TileEntityMultiblock<?> pointer, Operation<Void> original, @Local(argsOnly = true, ordinal = 0) BlockPos min, @Local(argsOnly = true, ordinal = 1) BlockPos max) {
        if (!nin$findsRooms()) {
            original.call(pointer);
            return;
        }
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) {
            BlockPos chunk = new BlockPos(x << 4, 0, z << 4);
            if (!pointer.getWorld().isBlockLoaded(chunk, false)) MissingChunks.await(pointer, chunk);
        }
    }

}

/** Knows whose wall it is, or two that load together would not know their contents apart. */
@Mixin(value = TileEntityMultiblock.class, remap = false)
abstract class MultiblockWall extends TileEntity implements MultiblockRooms.Wall {

    @Unique private RoomPlace nin$room;

    @Shadow protected abstract UpdateProtocol<?> getProtocol();

    @Override
    public RoomPlace nin$getRoom() {
        return nin$room;
    }

    @Override
    public void nin$setRoom(RoomPlace room) {
        nin$room = room;
    }

    @Override
    public void nin$forget() {
        MultiblockContents.forget((TileEntityMultiblock<?>) (Object) this);
    }

    @Override
    public void nin$retry() {
        ((TileEntityMultiblock<?>) (Object) this).requestCacheRetry();
    }

    @Override
    public MultiblockRooms.Protocol nin$getProtocol() {
        MultiblockRooms.Protocol protocol = (MultiblockRooms.Protocol) getProtocol();
        return protocol.nin$findsRooms() ? protocol : null;
    }

    @WrapMethod(method = "doUpdate")
    private void updateRooms(Operation<Void> original) {
        if (world.isRemote || !MultiblockRooms.update((TileEntityMultiblock<?>) (Object) this, false)) original.call();
    }

    /** Blocks of one room look for it together as they load, and need only one to. */
    @WrapOperation(method = "onUpdateServer", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/multiblock/TileEntityMultiblock;doUpdate()V"))
    private void lookTogether(TileEntityMultiblock<?> tile, Operation<Void> original) {
        BoxSearch.together = true;
        try {
            original.call(tile);
        } finally {
            BoxSearch.together = false;
        }
    }

    @Inject(method = "readCustomNBT", at = @At("HEAD"))
    private void readRoom(NBTTagCompound nbtTags, CallbackInfo ci) {
        nin$room = RoomPlace.of(nbtTags.getIntArray("mekanismtweaksRoom"));
    }

    @Inject(method = "writeCustomNBT", at = @At("HEAD"))
    private void writeRoom(NBTTagCompound nbtTags, CallbackInfo ci) {
        if (nin$room != null) nbtTags.setIntArray("mekanismtweaksRoom", nin$room.toArray());
    }

    /** As its own does. */
    @Inject(method = "onChunkUnload", at = @At("HEAD"))
    private void detachOthers(CallbackInfo ci) {
        if (world == null || world.isRemote) return;
        for (TileEntityMultiblock<?> other : MultiblockRooms.getOthers((TileEntityMultiblock<?>) (Object) this)) ((MultiblockWall) (Object) other).getProtocol().detachCurrentStructure();
    }

}

@Mixin(value = TileEntityStructuralGlass.class, remap = false)
abstract class MultiblockGlass extends TileEntity {

    @WrapMethod(method = "doUpdate")
    private void updateRooms(Operation<Void> original) {
        if (world.isRemote || !MultiblockRooms.update((TileEntityStructuralGlass) (Object) this, false)) original.call();
    }

}

/** Gives nothing to the blocks beside it in its own walls, though they are another's. */
@Mixin(value = TileEntityInductionPort.class, remap = false)
abstract class InductionPortOutput extends TileEntityMultiblock<SynchronizedMatrixData> {

    InductionPortOutput() {
        super(null);
    }

    @ModifyExpressionValue(method = "sideIsOutput", at = @At(value = "INVOKE", target = "Ljava/util/Set;contains(Ljava/lang/Object;)Z"))
    private boolean isOwnWall(boolean isOwn, EnumFacing side) {
        return isOwn || MultiblockRooms.isWall(structure, Coord4D.get(this).offset(side));
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = TileEntityTurbineValve.class, remap = false)
abstract class TurbineValveOutput extends TileEntityMultiblock<SynchronizedTurbineData> {

    TurbineValveOutput() {
        super(null);
    }

    @ModifyExpressionValue(method = "sideIsOutput", at = @At(value = "INVOKE", target = "Ljava/util/Set;contains(Ljava/lang/Object;)Z"))
    private boolean isOwnWall(boolean isOwn, EnumFacing side) {
        return isOwn || MultiblockRooms.isWall(structure, Coord4D.get(this).offset(side));
    }

}

/** Another's walls hold heat, too. */
@Mixin(value = SynchronizedBoilerData.class, remap = false)
abstract class BoilerWalls extends SynchronizedData<SynchronizedBoilerData> {

    @ModifyExpressionValue(method = "updateHeatCapacity", at = @At(value = "INVOKE", target = "Ljava/util/Set;size()I"))
    private int countAll(int walls) {
        return volume - (volLength - 2) * (volHeight - 2) * (volWidth - 2);
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = SynchronizedFissionData.class, remap = false)
abstract class FissionReactorWalls extends SynchronizedData<SynchronizedFissionData> {

    @ModifyExpressionValue(method = "updateHeatCapacity", at = @At(value = "INVOKE", target = "Ljava/util/Set;size()I"))
    private int countAll(int walls) {
        return volume - (volLength - 2) * (volHeight - 2) * (volWidth - 2);
    }

}

/** Counts without going a call deeper at each block. */
@Mixin(value = UpdateProtocol.NodeCounter.class, remap = false)
class MultiblockNodeCount {

    @Shadow public Set<Coord4D> iterated;
    @Shadow public UpdateProtocol.NodeChecker checker;

    @WrapMethod(method = "loop")
    private void loopInPlace(Coord4D pos, Operation<Void> original) {
        Deque<Coord4D> queue = new ArrayDeque<>();
        iterated.add(pos);
        queue.add(pos);
        while (!queue.isEmpty() && checker.shouldContinue(iterated.size())) {
            Coord4D next = queue.poll();
            for (EnumFacing side : EnumFacing.VALUES) {
                Coord4D coord = next.offset(side);
                if (!iterated.contains(coord) && checker.isValid(coord)) {
                    iterated.add(coord);
                    queue.add(coord);
                }
            }
        }
    }

}
