package dev.felnull.mekanismtweaks.bugfix.mixin.multiblock;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.BoxSearch;
import dev.felnull.mekanismtweaks.misc.MultiblockRooms;
import dev.felnull.mekanismtweaks.misc.RoomPlace;
import mekanism.api.Coord4D;
import mekanism.common.content.boiler.SynchronizedBoilerData;
import mekanism.common.content.matrix.SynchronizedMatrixData;
import mekanism.common.multiblock.MultiblockCache;
import mekanism.common.multiblock.SynchronizedData;
import mekanism.common.multiblock.UpdateProtocol;
import mekanism.common.tile.TileEntityBoilerCasing;
import mekanism.common.tile.TileEntityInductionPort;
import mekanism.common.tile.TileEntityMultiblock;
import mekanism.common.tile.TileEntityStructuralGlass;
import mekanism.generators.common.content.turbine.SynchronizedTurbineData;
import mekanism.generators.common.tile.turbine.TileEntityTurbineValve;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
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

    @Shadow public Set<TileEntity> iteratedNodes;
    @Shadow public Set<Coord4D> innerNodes;
    @Shadow public T structureFound;
    @Shadow public TileEntityMultiblock<T> pointer;
    @Unique private boolean nin$isFound;

    @Shadow public abstract boolean isViableNode(int x, int y, int z);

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
        }, wall.xCoord, wall.yCoord, wall.zCoord)) rooms.add(new MultiblockRooms.Room(place, null));
        return rooms;
    }

    @Override
    public boolean nin$isWhole(MultiblockRooms.Room room) {
        if (!nin$isUnlimited() && room.place.getLongest() > 18) return false;
        int[] min = room.place.min, max = room.place.max;
        if (!pointer.getWorldObj().checkChunksExist(min[0], min[1], min[2], max[0], max[1], max[2])) return false;
        int dimension = pointer.getWorldObj().provider.dimensionId;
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
        structure.minLocation = new Coord4D(min[0], min[1], min[2], pointer.getWorldObj().provider.dimensionId);
        structure.maxLocation = new Coord4D(max[0], max[1], max[2], pointer.getWorldObj().provider.dimensionId);
        structure.renderLocation = structure.minLocation.clone().translate(0, 1, 0);
        onStructureCreated(structure, min[0], min[1], min[2], 0, max[0] - min[0], 0, max[1] - min[1], 0, max[2] - min[2]);
        innerNodes = room.parts;
        if (!canForm(structure)) return null;
        MultiblockHolding.averageWalls(pointer.getWorldObj(), structure);
        return structure;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void nin$form(SynchronizedData<?> structure) {
        nin$isFound = true;
        structureFound = (T) structure;
        if (structure == null) for (Coord4D location : pointer.structure.locations) iteratedNodes.add(location.getTileEntity(pointer.getWorldObj()));
        doUpdate();
        if (structure != null) nin$store();
    }

    /** What its walls do on their next update, for one that forms again before it. */
    @Unique
    @SuppressWarnings("unchecked")
    private void nin$store() {
        for (Coord4D location : structureFound.locations) {
            TileEntity tile = location.getTileEntity(pointer.getWorldObj());
            if (!(tile instanceof TileEntityMultiblock) || ((TileEntityMultiblock<?>) tile).structure != structureFound || structureFound.inventoryID == null) continue;
            TileEntityMultiblock<T> wall = (TileEntityMultiblock<T>) tile;
            wall.cachedData.sync(structureFound);
            wall.cachedID = structureFound.inventoryID;
            wall.getManager().updateCache(wall);
        }
    }

    @WrapWithCondition(method = "doUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/multiblock/UpdateProtocol;loopThrough(Lnet/minecraft/tileentity/TileEntity;)V"))
    private boolean takeFound(UpdateProtocol<T> protocol, TileEntity tile) {
        return !nin$isFound;
    }

}

/** Knows whose wall it is, or two that load together would not know their contents apart. */
@Mixin(value = TileEntityMultiblock.class, remap = false)
abstract class MultiblockWall extends TileEntity implements MultiblockRooms.Wall {

    @Unique private RoomPlace nin$room;

    @Shadow public MultiblockCache<?> cachedData;
    @Shadow public String cachedID;

    @Shadow protected abstract UpdateProtocol<?> getProtocol();

    @Shadow public abstract MultiblockCache<?> getNewCache();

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
        cachedID = null;
        cachedData = getNewCache();
        markDirty();
    }

    @Override
    public void nin$retry() { // Contents are there as it forms.
    }

    @Override
    public MultiblockRooms.Protocol nin$getProtocol() {
        MultiblockRooms.Protocol protocol = (MultiblockRooms.Protocol) getProtocol();
        return protocol.nin$findsRooms() ? protocol : null;
    }

    @WrapMethod(method = "update")
    private void updateRooms(Operation<Void> original) {
        if (worldObj.isRemote || !MultiblockRooms.update((TileEntityMultiblock<?>) (Object) this, false)) original.call();
    }

    /** Blocks of one room look for it together as they load, and need only one to. */
    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityMultiblock;update()V"))
    private void lookTogether(TileEntityMultiblock<?> tile, Operation<Void> original) {
        BoxSearch.together = true;
        try {
            original.call(tile);
        } finally {
            BoxSearch.together = false;
        }
    }

    @Inject(method = "readFromNBT", at = @At("HEAD"), remap = true)
    private void readRoom(NBTTagCompound nbtTags, CallbackInfo ci) {
        nin$room = RoomPlace.of(nbtTags.getIntArray("mekanismtweaksRoom"));
    }

    @Inject(method = "writeToNBT", at = @At("HEAD"), remap = true)
    private void writeRoom(NBTTagCompound nbtTags, CallbackInfo ci) {
        if (nin$room != null) nbtTags.setIntArray("mekanismtweaksRoom", nin$room.toArray());
    }

}

@Mixin(value = TileEntityStructuralGlass.class, remap = false)
abstract class MultiblockGlass extends TileEntity {

    @WrapMethod(method = "update")
    private void updateRooms(Operation<Void> original) {
        if (worldObj.isRemote || !MultiblockRooms.update((TileEntityStructuralGlass) (Object) this, false)) original.call();
    }

}

/** Gives nothing to the blocks beside it in its own walls, though they are another's. */
@Mixin(value = TileEntityInductionPort.class, remap = false)
abstract class InductionPortOutput extends TileEntityMultiblock<SynchronizedMatrixData> {

    InductionPortOutput() {
        super(null);
    }

    @ModifyExpressionValue(method = "getOutputtingSides", at = @At(value = "INVOKE", target = "Ljava/util/Set;contains(Ljava/lang/Object;)Z"))
    private boolean isOwnWall(boolean isOwn, @Local ForgeDirection side) {
        return isOwn || MultiblockRooms.isWall(structure, Coord4D.get(this).getFromSide(side));
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = TileEntityTurbineValve.class, remap = false)
abstract class TurbineValveOutput extends TileEntityMultiblock<SynchronizedTurbineData> {

    TurbineValveOutput() {
        super(null);
    }

    @ModifyExpressionValue(method = "getOutputtingSides", at = @At(value = "INVOKE", target = "Ljava/util/Set;contains(Ljava/lang/Object;)Z"))
    private boolean isOwnWall(boolean isOwn, @Local ForgeDirection side) {
        return isOwn || MultiblockRooms.isWall(structure, Coord4D.get(this).getFromSide(side));
    }

}

/** Another's walls hold and lose heat, too. */
@Mixin(value = SynchronizedBoilerData.class, remap = false)
abstract class BoilerWalls extends SynchronizedData<SynchronizedBoilerData> {

    @ModifyExpressionValue(method = {"getHeatAvailable", "getInverseConductionCoefficient", "getInsulationCoefficient", "simulateHeat", "applyTemperatureChange"}, at = @At(value = "INVOKE", target = "Ljava/util/Set;size()I"))
    private int countAll(int walls) {
        return MultiblockRooms.countWalls(this);
    }

}

@Mixin(value = TileEntityBoilerCasing.class, remap = false)
abstract class BoilerWallsBoil extends TileEntityMultiblock<SynchronizedBoilerData> {

    BoilerWallsBoil() {
        super(null);
    }

    @ModifyExpressionValue(method = "onUpdate", at = @At(value = "INVOKE", target = "Ljava/util/Set;size()I"))
    private int countAll(int walls) {
        return MultiblockRooms.countWalls(structure);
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
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
                Coord4D coord = next.getFromSide(side);
                if (!iterated.contains(coord) && checker.isValid(coord)) {
                    iterated.add(coord);
                    queue.add(coord);
                }
            }
        }
    }

}
