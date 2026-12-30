package dev.felnull.mekanismtweaks.enchant;

import com.google.common.collect.Iterables;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.SealedRoom;
import dev.felnull.mekanismtweaks.misc.WorldBlocks;
import mekanism.api.Coord4D;
import mekanism.common.tank.SynchronizedTankData;
import mekanism.common.tank.TankUpdateProtocol;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** What the Holding of a multiblock's blocks multiplies, worked out as it forms. */
public class MultiblockHolding {

    public interface Structure {

        double nin$getWalls();

        void nin$setWalls(double factor);

    }

    /** A Thermal Evaporation Plant, which is only a tile of its own. */
    public interface Plant {

        double nin$averageWalls();

    }

    /** A block whose multiblock looks at it again, though it has in the tick. */
    public interface Member {

        void nin$formAgain();

    }

    public static int multiply(double amount, double factor) {
        return (int) Math.min(Integer.MAX_VALUE, amount * factor);
    }

    public static int tank(SynchronizedTankData structure) {
        return multiply((double) structure.volume * TankUpdateProtocol.FLUID_PER_TANK, ((Structure) structure).nin$getWalls());
    }

    /** The walls' average around the room between two of its corners. */
    public static double walls(World world, int[] min, int[] max) {
        double sum = 0;
        int count = 0;
        for (int axis = 0; axis < 3; axis++) for (int end = 0; end < 2; end++) {
            int[] first = min.clone(), last = max.clone();
            first[axis] = last[axis] = end == 0 ? min[axis] - 1 : max[axis] + 1;
            for (int x = first[0]; x <= last[0]; x++) for (int y = first[1]; y <= last[1]; y++) for (int z = first[2]; z <= last[2]; z++) {
                sum += wall(WorldBlocks.tile(world, x, y, z));
                count++;
            }
        }
        return count == 0 ? 1 : sum / count;
    }

    /** Around the tank's room. */
    public static double walls(World world, SynchronizedTankData structure) {
        int[] floor = WorldBlocks.of(structure.renderLocation);
        return walls(world, new int[]{floor[0] + 1, floor[1], floor[2] + 1}, new int[]{floor[0] + structure.volLength - 2, floor[1] + structure.volHeight - 3, floor[2] + structure.volWidth - 2});
    }

    public static void averageWalls(World world, SynchronizedTankData structure) {
        if (structure instanceof Structure) ((Structure) structure).nin$setWalls(walls(world, structure));
    }

    /** The average around the inside of a tower open at its top, up to its lowest wall, by its controller and its other walls. */
    public static double openWalls(World world, Coord4D controller, Set<Coord4D> others) {
        Iterable<Coord4D> walls = Iterables.concat(Collections.singleton(controller), others);
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = minX, maxZ = maxX, floor = minX;
        for (Coord4D wall : walls) {
            minX = Math.min(minX, WorldBlocks.x(wall));
            maxX = Math.max(maxX, WorldBlocks.x(wall));
            minZ = Math.min(minZ, WorldBlocks.z(wall));
            maxZ = Math.max(maxZ, WorldBlocks.z(wall));
            floor = Math.min(floor, WorldBlocks.y(wall));
        }

        List<Coord4D> around = new ArrayList<>();
        Map<Long, Integer> tops = new HashMap<>();
        for (Coord4D wall : walls) {
            int x = WorldBlocks.x(wall), z = WorldBlocks.z(wall);
            boolean sideX = x == minX || x == maxX, sideZ = z == minZ || z == maxZ;
            if (WorldBlocks.y(wall) == floor ? sideX || sideZ : sideX && sideZ) continue;
            around.add(wall);
            if (sideX || sideZ) tops.merge(SealedRoom.pack(x, 0, z), WorldBlocks.y(wall), Math::max);
        }
        int top = tops.isEmpty() ? floor : Collections.min(tops.values());

        double sum = 0;
        int count = 0;
        for (Coord4D wall : around) if (WorldBlocks.y(wall) <= top) {
            sum += wall(wall.getTileEntity(world));
            count++;
        }
        return count == 0 ? 1 : sum / count;
    }

    public static double wall(TileEntity tile) {
        return Holding.factor(tile, MekanismTweaks.allowHoldingMultiblockHousing);
    }

    /** The structures the block is a wall of, or in beside the walls, form again, as the level comes after the block. */
    public static void placed(TileEntity tile) {
        if (reform(tile)) return;
        int[] pos = WorldBlocks.of(Coord4D.get(tile));
        for (int axis = 0; axis < 3; axis++) for (int step = -1; step <= 1; step += 2) {
            int[] beside = pos.clone();
            beside[axis] += step;
            reform(WorldBlocks.tile(WorldBlocks.world(tile), beside[0], beside[1], beside[2]));
        }
    }

    private static boolean reform(TileEntity tile) {
        if (tile instanceof Member) ((Member) tile).nin$formAgain();
        return tile instanceof Member;
    }

}
