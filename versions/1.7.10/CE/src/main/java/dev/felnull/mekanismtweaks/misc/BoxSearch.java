package dev.felnull.mekanismtweaks.misc;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Finds the boxes of walls a block is in, by walking along their insides instead of through every wall there is. */
public class BoxSearch {

    public interface Blocks {

        boolean isWall(int x, int y, int z);

        boolean isInside(int x, int y, int z);

    }

    /** The lowest and the highest corners of the boxes around the block, which has at most a room at each of its corners. Only their edges are known to be there. */
    public static Set<RoomPlace> find(Blocks blocks, int x, int y, int z) {
        Set<RoomPlace> found = new HashSet<>();
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
            int[] side = {dx, dy, dz}, cell = {x + dx, y + dy, z + dz};
            int walled = -1;
            boolean isBeside = true;
            for (int axis = 0; axis < 3 && isBeside; axis++) {
                if (side[axis] == 0) continue;
                walled = axis;
                isBeside = isWallBeside(blocks, cell, axis, -side[axis]);
            }
            if (walled < 0 || !isBeside || !blocks.isInside(cell[0], cell[1], cell[2])) continue;
            RoomPlace box = findBox(blocks, cell, walled, -side[walled]);
            if (box != null) found.add(box);
        }
        return found;
    }

    /** Along the wall on that side of the cell to the four around it, then up one of those. */
    private static RoomPlace findBox(Blocks blocks, int[] cell, int axis, int wall) {
        int[] min = cell.clone(), max = cell.clone();
        int along = axis;
        for (int other = 0; other < 3; other++) {
            if (other == axis) continue;
            along = other;
            for (int step = -1; step <= 1; step += 2) {
                int[] end = walk(blocks, cell, other, step, axis, wall);
                if (end == null) return null;
                (step < 0 ? min : max)[other] = end[other];
            }
        }
        int[] edge = cell.clone();
        edge[along] = min[along] + 1;
        int[] end = walk(blocks, edge, axis, -wall, along, -1);
        if (end == null) return null;
        min[axis] = Math.min(cell[axis] + wall, end[axis]);
        max[axis] = Math.max(cell[axis] + wall, end[axis]);
        return new RoomPlace(min, max, 0);
    }

    /** To the wall at the end of the one beside. */
    private static int[] walk(Blocks blocks, int[] from, int axis, int step, int beside, int wall) {
        int[] at = from.clone();
        do {
            if (!isWallBeside(blocks, at, beside, wall)) return null;
            at[axis] += step;
        } while (blocks.isInside(at[0], at[1], at[2]));
        return blocks.isWall(at[0], at[1], at[2]) ? at : null;
    }

    private static boolean isWallBeside(Blocks blocks, int[] cell, int axis, int step) {
        int[] beside = cell.clone();
        beside[axis] += step;
        return blocks.isWall(beside[0], beside[1], beside[2]);
    }

    private static final Map<Class<?>, Boolean> inheriting = new HashMap<>();

    /** Whether the kind searches as the one it is of, with none of the methods for it its own. */
    public static boolean inherits(Class<?> kind, Class<?> from, String... methods) {
        return inheriting.computeIfAbsent(kind, key -> {
            for (Class<?> type = kind; type != from; type = type.getSuperclass()) for (Method method : type.getDeclaredMethods()) if (Arrays.asList(methods).contains(method.getName())) return false;
            return true;
        });
    }

    /** While the blocks of a chunk each look for their rooms as they load, of which one look at each will do. */
    public static boolean together;

    private static final Set<Object> looked = new HashSet<>();
    private static Object world;
    private static long tick;

    public static boolean isLooked(Object world, long tick, Object room) {
        return BoxSearch.world == world && BoxSearch.tick == tick && looked.contains(room);
    }

    public static void setLooked(Object world, long tick, Object room) {
        if (BoxSearch.world != world || BoxSearch.tick != tick) looked.clear();
        BoxSearch.world = world;
        BoxSearch.tick = tick;
        looked.add(room);
    }

}
