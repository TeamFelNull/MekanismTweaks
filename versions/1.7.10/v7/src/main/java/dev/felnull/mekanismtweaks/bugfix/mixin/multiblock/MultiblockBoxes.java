package dev.felnull.mekanismtweaks.bugfix.mixin.multiblock;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.BoxSearch;
import dev.felnull.mekanismtweaks.misc.MultiblockRooms;
import dev.felnull.mekanismtweaks.misc.RoomPlace;
import mekanism.api.Coord4D;
import mekanism.common.tank.DynamicTankCache;
import mekanism.common.tank.SynchronizedTankData;
import mekanism.common.tank.TankUpdateProtocol;
import mekanism.common.tile.TileEntityDynamicTank;
import mekanism.common.tile.TileEntityDynamicValve;
import mekanism.common.util.MekanismUtils;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/** Looks only at the rooms the block is in the walls of, instead of at every corner among all the walls around it. */
@Mixin(value = TankUpdateProtocol.class, remap = false)
public abstract class MultiblockBoxes implements MultiblockRooms.Protocol {

    @Shadow public Set<TileEntityDynamicTank> iteratedNodes;
    @Shadow public SynchronizedTankData structureFound;
    @Shadow public TileEntity pointer;
    @Unique private boolean nin$isFound;

    @Shadow protected abstract boolean isViableNode(int x, int y, int z);

    @Shadow protected abstract boolean isAir(int x, int y, int z);

    @Shadow protected abstract boolean isValidFrame(int x, int y, int z);

    @Shadow public abstract ForgeDirection getSide(Coord4D obj, int xmin, int xmax, int ymin, int ymax, int zmin, int zmax);

    @Shadow public abstract void updateTanks();

    // Mekanism's own are private, out of reach of the class within.

    @Unique
    public boolean nin$isWall(int x, int y, int z) {
        return isViableNode(x, y, z);
    }

    @Unique
    public boolean nin$isInside(int x, int y, int z) {
        return isAir(x, y, z);
    }

    @Override
    public Collection<MultiblockRooms.Room> nin$findRooms(Coord4D wall) {
        List<MultiblockRooms.Room> rooms = new ArrayList<>();
        for (RoomPlace place : BoxSearch.find(new BoxSearch.Blocks() {
            @Override
            public boolean isWall(int x, int y, int z) {
                return nin$isWall(x, y, z);
            }

            @Override
            public boolean isInside(int x, int y, int z) {
                return nin$isInside(x, y, z);
            }
        }, wall.xCoord, wall.yCoord, wall.zCoord)) rooms.add(new MultiblockRooms.Room(place, null));
        return rooms;
    }

    @Override
    public boolean nin$isWhole(MultiblockRooms.Room room) {
        if (!nin$isUnlimited() && room.place.getVolume() > 5832) return false;
        int[] min = room.place.min, max = room.place.max;
        if (!pointer.getWorldObj().checkChunksExist(min[0], min[1], min[2], max[0], max[1], max[2])) return false;
        int dimension = pointer.getWorldObj().provider.dimensionId;
        for (int x = min[0]; x <= max[0]; x++) for (int y = min[1]; y <= max[1]; y++) for (int z = min[2]; z <= max[2]; z++) {
            int ends = (x == min[0] || x == max[0] ? 1 : 0) + (y == min[1] || y == max[1] ? 1 : 0) + (z == min[2] || z == max[2] ? 1 : 0);
            if (ends > 0) {
                if (!isViableNode(x, y, z) || ends > 1 && !isValidFrame(x, y, z)) return false;
                room.walls.add(new Coord4D(x, y, z, dimension));
            } else if (!isAir(x, y, z)) return false;
        }
        return true;
    }

    @Override
    public SynchronizedTankData nin$build(MultiblockRooms.Room room, Set<Coord4D> walls) {
        int[] min = room.place.min, max = room.place.max;
        SynchronizedTankData structure = new SynchronizedTankData();
        structure.locations = walls;
        structure.volLength = max[0] - min[0] + 1;
        structure.volHeight = max[1] - min[1] + 1;
        structure.volWidth = max[2] - min[2] + 1;
        structure.volume = structure.volLength * structure.volHeight * structure.volWidth;
        structure.renderLocation = new Coord4D(min[0], min[1] + 1, min[2], pointer.getWorldObj().provider.dimensionId);
        for (Coord4D wall : walls) {
            if (!(wall.getTileEntity(pointer.getWorldObj()) instanceof TileEntityDynamicValve)) continue;
            SynchronizedTankData.ValveData valve = new SynchronizedTankData.ValveData();
            valve.location = wall;
            valve.side = getSide(wall, min[0], max[0], min[1], max[1], min[2], max[2]);
            structure.valves.add(valve);
        }
        MultiblockHolding.averageWalls(pointer.getWorldObj(), structure);
        return structure;
    }

    @Override
    public void nin$form(SynchronizedTankData structure) {
        nin$isFound = true;
        structureFound = structure;
        if (structure == null) for (Coord4D location : ((TileEntityDynamicTank) pointer).structure.locations) {
            TileEntity tile = location.getTileEntity(pointer.getWorldObj());
            if (tile instanceof TileEntityDynamicTank) iteratedNodes.add((TileEntityDynamicTank) tile);
        }
        updateTanks();
        if (structure != null) nin$store();
    }

    /** What its walls do on their next update, for one that forms again before it. */
    @Unique
    private void nin$store() {
        for (Coord4D location : structureFound.locations) {
            TileEntityDynamicTank wall = (TileEntityDynamicTank) location.getTileEntity(pointer.getWorldObj());
            if (wall.structure == structureFound) MekanismUtils.updateCache(wall.inventoryID, wall.cachedData, wall);
        }
    }

    @WrapWithCondition(method = "updateTanks", at = @At(value = "INVOKE", target = "Lmekanism/common/tank/TankUpdateProtocol;loopThrough(Lnet/minecraft/tileentity/TileEntity;)V"))
    private boolean takeFound(TankUpdateProtocol protocol, TileEntity tile) {
        return !nin$isFound;
    }

}

/** Knows whose wall it is, or two that load together would not know their contents apart. */
@Mixin(value = TileEntityDynamicTank.class, remap = false)
abstract class MultiblockWall extends TileEntity implements MultiblockRooms.Wall {

    @Unique private RoomPlace nin$room;

    @Shadow public DynamicTankCache cachedData;
    @Shadow public int inventoryID;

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
        inventoryID = -1;
        cachedData = new DynamicTankCache();
        markDirty();
    }

    @Override
    public void nin$retry() { // Contents are there as it forms.
    }

    @Override
    public MultiblockRooms.Protocol nin$getProtocol() {
        return (MultiblockRooms.Protocol) new TankUpdateProtocol(this);
    }

    @WrapMethod(method = "update")
    private void updateRooms(Operation<Void> original) {
        if (worldObj.isRemote || !MultiblockRooms.update((TileEntityDynamicTank) (Object) this, false)) original.call();
    }

    /** Blocks of one room look for it together as they load, and need only one to. */
    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/tile/TileEntityDynamicTank;update()V"))
    private void lookTogether(TileEntityDynamicTank tile, Operation<Void> original) {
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
