package dev.felnull.mekanismtweaks.misc;

import mekanism.api.Coord4D;
import net.minecraft.tileentity.TileEntity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public abstract class ReactorBlocks<C extends TileEntity> extends RoomBlocks {

    public final List<C> controllers = new ArrayList<>();
    private final Class<C> controllerClass;
    private final ReactorShape.Base base;

    protected ReactorBlocks(TileEntity block, Class<C> controllerClass, ReactorShape.Base base) {
        super(WorldBlocks.world(block), Coord4D.get(block));
        this.controllerClass = controllerClass;
        this.base = base;
        for (TileEntity tile : tiles) if (controllerClass.isInstance(tile)) controllers.add(controllerClass.cast(tile));
    }

    /** The one the controller is in the wall of, whatever else is inside, or null. */
    public SealedRoom roomOf(C controller) {
        for (SealedRoom room : rooms) if (room.isHeld && isInWalls(controller, room) && isAlone(controller, room) && (isUnlimited(controller) || isMekanisms(room, controller))) return room;
        return null;
    }

    private boolean isAlone(C controller, SealedRoom room) {
        for (int[] wall : room.walls) {
            TileEntity tile = WorldBlocks.tile(world, wall[0], wall[1], wall[2]);
            if (tile != controller && controllerClass.isInstance(tile)) return false;
        }
        return true;
    }

    private boolean isUnlimited(C controller) {
        return controller instanceof UnlimitedSize && ((UnlimitedSize) controller).nin$isUnlimited();
    }

    /** With the controller in the middle of the top. */
    protected boolean isMekanisms(SealedRoom room, C controller) {
        return base.isOf(room, this) && Arrays.equals(WorldBlocks.of(Coord4D.get(controller)), new int[]{(room.min[0] + room.max[0]) / 2, room.max[1], (room.min[2] + room.max[2]) / 2});
    }

    /** Whichever way it faces. */
    private boolean isInWalls(C controller, SealedRoom room) {
        int[] pos = WorldBlocks.of(Coord4D.get(controller));
        for (int axis = 0; axis < 3; axis++) for (int step = -1; step <= 1; step += 2) {
            int[] beside = pos.clone();
            beside[axis] += step;
            if (room.contains(beside[0], beside[1], beside[2])) return true;
        }
        return false;
    }

}
