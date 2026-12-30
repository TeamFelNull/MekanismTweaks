package dev.felnull.mekanismtweaks.enchant;

import com.google.common.collect.Iterables;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.MultiblockRooms;
import dev.felnull.mekanismtweaks.misc.ReactorShape;
import dev.felnull.mekanismtweaks.misc.SealedRoom;
import dev.felnull.mekanismtweaks.misc.WorldBlocks;
import mekanism.api.Coord4D;
import mekanism.common.content.boiler.BoilerUpdateProtocol;
import mekanism.common.content.boiler.SynchronizedBoilerData;
import mekanism.common.content.tank.SynchronizedTankData;
import mekanism.common.content.tank.TankUpdateProtocol;
import mekanism.common.multiblock.SynchronizedData;
import mekanism.common.tile.TileEntityStructuralGlass;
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

    // What the factors are of: the whole's walls, the walls around the lower and the upper of its rooms, and its parts.
    public static final int WALLS = 0, LOWER = 1, UPPER = 2, DISPERSERS = 3;

    public interface Structure {

        double[] nin$getFactors();

        void nin$setFactors(double[] factors);

        default double nin$factor(int of) {
            return nin$getFactors()[of];
        }

    }

    /** A Thermal Evaporation Plant, which is only a tile of its own. */
    public interface Plant {

        double nin$averageWalls();

    }

    /** A block whose multiblock looks at it again, though it has in the tick. */
    public interface Member {

        void nin$formAgain();

    }

    public static double factor(Object structure, int of) {
        return ((Structure) structure).nin$factor(of);
    }

    public static int multiply(double amount, double factor) {
        return (int) Math.min(Integer.MAX_VALUE, amount * factor);
    }

    public static int tank(SynchronizedTankData structure) {
        return multiply((double) structure.volume * TankUpdateProtocol.FLUID_PER_TANK, factor(structure, WALLS));
    }

    public static int water(SynchronizedBoilerData structure) {
        return multiply((double) structure.waterVolume * BoilerUpdateProtocol.WATER_PER_TANK, factor(structure, LOWER));
    }

    public static int steam(SynchronizedBoilerData structure) {
        return multiply((double) structure.steamVolume * BoilerUpdateProtocol.STEAM_PER_TANK, factor(structure, UPPER));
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

    /** Around the part of the structure's room between two heights. */
    private static double walls(World world, SynchronizedData<?> structure, int bottom, int top) {
        int[] min = WorldBlocks.of(structure.minLocation), max = WorldBlocks.of(structure.maxLocation);
        return walls(world, new int[]{min[0] + 1, bottom, min[2] + 1}, new int[]{max[0] - 1, top, max[2] - 1});
    }

    /** Around the room of a structure that is a box. */
    public static double walls(World world, SynchronizedData<?> structure) {
        return walls(world, structure, WorldBlocks.y(structure.minLocation) + 1, WorldBlocks.y(structure.maxLocation) - 1);
    }

    public static double walls(World world, ReactorShape shape) {
        return walls(world, new int[]{shape.getMin(0) + 1, shape.getMin(1) + 1, shape.getMin(2) + 1}, new int[]{shape.getMax(0) - 1, shape.getMax(1) - 1, shape.getMax(2) - 1});
    }

    public static void averageWalls(World world, SynchronizedData<?> structure) {
        if (structure instanceof Structure) ((Structure) structure).nin$getFactors()[WALLS] = walls(world, structure);
    }

    /** Those around the rooms under and over the height, whose blocks are the ceiling of the one and the floor of the other. */
    public static void averageRooms(World world, SynchronizedData<?> structure, int between) {
        double[] factors = ((Structure) structure).nin$getFactors();
        factors[LOWER] = walls(world, structure, WorldBlocks.y(structure.minLocation) + 1, between - 1);
        factors[UPPER] = walls(world, structure, between + 1, WorldBlocks.y(structure.maxLocation) - 1);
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

    /** As many of the parts as theirs do the work of. */
    public static double count(World world, Iterable<Coord4D> parts, Class<? extends TileEntity> kind, boolean allowed) {
        double count = 0;
        for (Coord4D part : parts) {
            TileEntity tile = part.getTileEntity(world);
            if (kind.isInstance(tile)) count += Holding.factor(tile, allowed);
        }
        return count;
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
        if (tile instanceof TileEntityStructuralGlass) {
            TileEntityStructuralGlass glass = (TileEntityStructuralGlass) tile;
            if (MultiblockRooms.update(glass, true)) return true;
            tile = glass.master == null ? null : glass.master.getTileEntity(WorldBlocks.world(glass));
        }
        if (tile instanceof Member) ((Member) tile).nin$formAgain();
        return tile instanceof Member;
    }

}
