package dev.felnull.mekanismtweaks.misc;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A room of any shape shut in by a multiblock's blocks: in, around and on it, in positions of the world. */
public class SealedRoom {

    private static final int MAX_GRID = 1 << 26;
    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    // Of the grid. Rooms count from 1.
    private static final int OPEN = 0, OUTSIDE = -1, FRAME = -2, PART = -3, FACE = -4;

    public enum Kind {
        NONE, FRAME, PART, FACE
    }

    public interface Blocks {

        /** A frame goes anywhere; other parts of a flat wall need what touches the room, or frames, on all four sides. A face goes only in those. */
        Kind kind(int x, int y, int z);

    }

    public final List<int[]> cells = new ArrayList<>(), walls = new ArrayList<>();
    /** What else hangs on the walls by its faces, in the box the room and its walls take. */
    public final List<int[]> added = new ArrayList<>();
    /** Sides of the cells against walls. */
    public int surface;
    public final int[] min = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE}, max = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE}; // With the walls.
    /** Whether each part of a flat wall is held. */
    public boolean isHeld = true;
    private final Set<Long> packed = new HashSet<>();

    /** The rooms in the blocks that touch each other from this one on, by their corners too. */
    public static List<SealedRoom> find(Blocks blocks, int x, int y, int z) {
        Map<Long, Kind> kinds = new HashMap<>();
        List<int[]> found = new ArrayList<>();
        int[] low = {x, y, z}, high = {x, y, z};
        Kind first = blocks.kind(x, y, z);
        if (first == Kind.NONE) return new ArrayList<>(); // As it is being broken.
        kinds.put(pack(x, y, z), first);
        found.add(new int[]{x, y, z});
        for (int at = 0; at < found.size(); at++) {
            int[] block = found.get(at);
            for (int axis = 0; axis < 3; axis++) {
                low[axis] = Math.min(low[axis], block[axis]);
                high[axis] = Math.max(high[axis], block[axis]);
            }
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                int[] next = {block[0] + dx, block[1] + dy, block[2] + dz};
                long key = pack(next[0], next[1], next[2]);
                if (kinds.containsKey(key)) continue;
                Kind kind = blocks.kind(next[0], next[1], next[2]);
                kinds.put(key, kind);
                if (kind != Kind.NONE) found.add(next);
            }
        }

        Grid grid = Grid.of(low, high);
        if (grid == null) return new ArrayList<>();
        for (int[] block : found) {
            Kind kind = kinds.get(pack(block[0], block[1], block[2]));
            grid.set(block, kind == Kind.FRAME ? FRAME : kind == Kind.FACE ? FACE : PART);
        }
        grid.fill(low[0] - 1, low[1] - 1, low[2] - 1, OUTSIDE, null);

        List<SealedRoom> rooms = new ArrayList<>();
        for (int i = low[0]; i <= high[0]; i++) for (int j = low[1]; j <= high[1]; j++) for (int k = low[2]; k <= high[2]; k++)
            if (grid.get(i, j, k) == OPEN) {
                SealedRoom room = new SealedRoom();
                rooms.add(room);
                grid.fill(i, j, k, rooms.size(), room.cells);
            }
        for (int room = 1; room <= rooms.size(); room++) rooms.get(room - 1).look(grid, room);
        return rooms;
    }

    public static long pack(int x, int y, int z) {
        return (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | y & 0xFFFL;
    }

    private void look(Grid grid, int room) {
        Map<Long, int[]> touching = new HashMap<>(); // To how many sides, with the last.
        for (int[] cell : cells) for (int side = 0; side < 6; side++) {
            int[] wall = {cell[0] + SIDES[side][0], cell[1] + SIDES[side][1], cell[2] + SIDES[side][2]};
            if (grid.get(wall) > OPEN) continue;
            surface++;
            int[] sides = touching.get(pack(wall[0], wall[1], wall[2]));
            if (sides == null) {
                touching.put(pack(wall[0], wall[1], wall[2]), sides = new int[2]);
                walls.add(wall);
                for (int axis = 0; axis < 3; axis++) {
                    min[axis] = Math.min(min[axis], wall[axis]);
                    max[axis] = Math.max(max[axis], wall[axis]);
                }
            }
            sides[0]++;
            sides[1] = side;
        }

        for (int[] wall : walls) {
            int[] sides = touching.get(pack(wall[0], wall[1], wall[2]));
            if (sides[0] > 1 && grid.get(wall) == FACE) isHeld = false;
            if (grid.get(wall) == FRAME || sides[0] > 1) continue;
            for (int side = 0; side < 6; side++) {
                if (side / 2 == sides[1] / 2) continue;
                int[] beside = {wall[0] + SIDES[side][0], wall[1] + SIDES[side][1], wall[2] + SIDES[side][2]};
                if (!touching.containsKey(pack(beside[0], beside[1], beside[2])) && grid.get(beside) != FRAME) isHeld = false;
            }
        }

        List<int[]> reached = new ArrayList<>(walls);
        for (int at = 0; at < reached.size(); at++) for (int[] side : SIDES) {
            int[] next = {reached.get(at)[0] + side[0], reached.get(at)[1] + side[1], reached.get(at)[2] + side[2]};
            if (!isInBox(next) || grid.get(next) >= OUTSIDE || grid.get(next) == FACE || touching.containsKey(pack(next[0], next[1], next[2])) || touchesAnother(grid, next, room)) continue;
            touching.put(pack(next[0], next[1], next[2]), SIDES[0]);
            reached.add(next);
            added.add(next);
        }
    }

    private boolean isInBox(int[] block) {
        for (int axis = 0; axis < 3; axis++) if (block[axis] < min[axis] || block[axis] > max[axis]) return false;
        return true;
    }

    /** A wall of another room is only its own. */
    private static boolean touchesAnother(Grid grid, int[] block, int room) {
        for (int[] side : SIDES) {
            int beside = grid.get(block[0] + side[0], block[1] + side[1], block[2] + side[2]);
            if (beside > OPEN && beside != room) return true;
        }
        return false;
    }

    /** Whether it is one of the walls, or hangs on them. */
    public boolean isWall(int x, int y, int z) {
        for (int[] wall : walls) if (wall[0] == x && wall[1] == y && wall[2] == z) return true;
        for (int[] wall : added) if (wall[0] == x && wall[1] == y && wall[2] == z) return true;
        return false;
    }

    /** Whether the walls are a cube whose sides, by the distances from their middles, are 2 for any part, 1 for a frame and 0 for nothing. */
    public boolean isCube(Blocks blocks, String... side) {
        int half = side.length - 1, inside = 2 * half - 1;
        for (int axis = 0; axis < 3; axis++) if (max[axis] - min[axis] != 2 * half) return false;
        if (cells.size() != inside * inside * inside) return false;
        for (int axis = 0; axis < 3; axis++) for (int end = 0; end <= 2 * half; end += 2 * half) for (int i = 0; i <= 2 * half; i++) for (int j = 0; j <= 2 * half; j++) {
            if (side[Math.abs(i - half)].charAt(Math.abs(j - half)) != '1') continue;
            int[] frame = min.clone();
            frame[axis] += end;
            frame[(axis + 1) % 3] += i;
            frame[(axis + 2) % 3] += j;
            if (blocks.kind(frame[0], frame[1], frame[2]) != Kind.FRAME) return false;
        }
        return true;
    }

    /** Which of the rooms that take the box, never 0. */
    public int getShape() {
        int shape = 0;
        for (int[] cell : cells) shape += Long.hashCode(pack(cell[0], cell[1], cell[2]) * 0x9E3779B97F4A7C15L);
        return shape == 0 ? 1 : shape;
    }

    public boolean contains(int x, int y, int z) {
        if (packed.isEmpty()) for (int[] cell : cells) packed.add(pack(cell[0], cell[1], cell[2]));
        return packed.contains(pack(x, y, z));
    }

    /** From a point, in coordinates a block's middle has the block's own of, to the nearest wall. */
    public double radius(double x, double y, double z) {
        double nearest = Double.MAX_VALUE;
        for (int[] wall : walls) {
            double dx = Math.max(0, Math.abs(wall[0] - x) - 0.5), dy = Math.max(0, Math.abs(wall[1] - y) - 0.5), dz = Math.max(0, Math.abs(wall[2] - z) - 0.5);
            nearest = Math.min(nearest, dx * dx + dy * dy + dz * dz);
        }
        return Math.sqrt(nearest);
    }

    /** The middle and the radius of the largest ball in the room, clear of the obstacles, near the middle of the box and far from the obstacles among those as large. */
    public double[] largestBall(List<int[]> obstacles) {
        // By half blocks, on which the ends and the middles of the blocks are, and so the nearest point of any.
        int[] size = {(max[0] - min[0]) * 2 + 1, (max[1] - min[1]) * 2 + 1, (max[2] - min[2]) * 2 + 1};
        int[] distances = new int[size[0] * size[1] * size[2]];
        Arrays.fill(distances, 1 << 28);
        for (int[] wall : walls)
            for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) for (int k = -1; k <= 1; k++) {
                int a = (wall[0] - min[0]) * 2 + i, b = (wall[1] - min[1]) * 2 + j, c = (wall[2] - min[2]) * 2 + k;
                if (a >= 0 && b >= 0 && c >= 0 && a < size[0] && b < size[1] && c < size[2]) distances[(a * size[1] + b) * size[2] + c] = 0;
            }
        spread(distances, size[2], 1);
        spread(distances, size[1], size[2]);
        spread(distances, size[0], size[1] * size[2]);

        double[] best = null;
        double[] ranks = null;
        for (int[] cell : cells)
            for (int i = 0; i <= 1; i++) for (int j = 0; j <= 1; j++) for (int k = 0; k <= 1; k++) {
                int a = (cell[0] - min[0]) * 2 + i, b = (cell[1] - min[1]) * 2 + j, c = (cell[2] - min[2]) * 2 + k;
                int distance = distances[(a * size[1] + b) * size[2] + c];
                if (ranks != null && distance < ranks[0]) continue;
                double x = min[0] + a / 2.0, y = min[1] + b / 2.0, z = min[2] + c / 2.0, clear = 1 << 28;
                for (int[] obstacle : obstacles) clear = Math.min(clear, squared(Math.max(0, Math.abs(obstacle[0] - x) - 0.5), Math.max(0, Math.abs(obstacle[1] - y) - 0.5), Math.max(0, Math.abs(obstacle[2] - z) - 0.5)));
                double[] now = {distance, clear > 0 ? 1 : 0, -squared(x - (min[0] + max[0]) / 2.0, y - (min[1] + max[1]) / 2.0, z - (min[2] + max[2]) / 2.0), clear};
                int compared = 0;
                for (int rank = 0; ranks != null && rank < 4 && compared == 0; rank++) compared = Double.compare(now[rank], ranks[rank]);
                if (ranks != null && compared <= 0) continue;
                ranks = now;
                best = new double[]{x, y, z, Math.sqrt(distance) / 2};
            }
        return best;
    }

    private static double squared(double x, double y, double z) {
        return x * x + y * y + z * z;
    }

    /** Makes the squares of the distances count along another axis too, each line's by the lowest of the parabolas over it. */
    private static void spread(int[] distances, int length, int step) {
        int[] line = new int[length], from = new int[length];
        double[] ends = new double[length + 1];
        for (int start = 0; start < distances.length; start++) {
            if (start / step % length != 0) continue;
            for (int at = 0; at < length; at++) line[at] = distances[start + at * step];
            int count = 0;
            from[0] = 0;
            ends[0] = Double.NEGATIVE_INFINITY;
            for (int at = 1; at < length; at++) {
                double end;
                while ((end = (line[at] - line[from[count]] + (double) at * at - (double) from[count] * from[count]) / (2.0 * (at - from[count]))) <= ends[count]) count--;
                from[++count] = at;
                ends[count] = end;
            }
            for (int at = 0, over = 0; at < length; at++) {
                while (over < count && ends[over + 1] < at) over++;
                distances[start + at * step] = line[from[over]] + (at - from[over]) * (at - from[over]);
            }
        }
    }

    private static class Grid {

        private final int[] low, size;
        private final int[] marks;

        private Grid(int[] low, int[] size) {
            this.low = low;
            this.size = size;
            marks = new int[size[0] * size[1] * size[2]];
        }

        /** With a layer around, for the outside. */
        static Grid of(int[] low, int[] high) {
            int[] size = {high[0] - low[0] + 3, high[1] - low[1] + 3, high[2] - low[2] + 3};
            return (long) size[0] * size[1] * size[2] > MAX_GRID ? null : new Grid(new int[]{low[0] - 1, low[1] - 1, low[2] - 1}, size);
        }

        private int index(int x, int y, int z) {
            int i = x - low[0], j = y - low[1], k = z - low[2];
            return i < 0 || j < 0 || k < 0 || i >= size[0] || j >= size[1] || k >= size[2] ? -1 : (i * size[1] + j) * size[2] + k;
        }

        int get(int x, int y, int z) {
            int index = index(x, y, z);
            return index < 0 ? OUTSIDE : marks[index];
        }

        int get(int[] block) {
            return get(block[0], block[1], block[2]);
        }

        void set(int[] block, int mark) {
            marks[index(block[0], block[1], block[2])] = mark;
        }

        void fill(int x, int y, int z, int mark, List<int[]> filled) {
            ArrayDeque<int[]> next = new ArrayDeque<>();
            next.add(new int[]{x, y, z});
            marks[index(x, y, z)] = mark;
            while (!next.isEmpty()) {
                int[] cell = next.poll();
                if (filled != null) filled.add(cell);
                for (int[] side : SIDES) {
                    int index = index(cell[0] + side[0], cell[1] + side[1], cell[2] + side[2]);
                    if (index < 0 || marks[index] != OPEN) continue;
                    marks[index] = mark;
                    next.add(new int[]{cell[0] + side[0], cell[1] + side[1], cell[2] + side[2]});
                }
            }
        }

    }

}
