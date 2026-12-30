package dev.felnull.mekanismtweaks.misc;

import java.util.Arrays;

/** Where a room and its walls are, by the lowest and the highest corners of the box they take. */
public class RoomPlace {

    public final int[] min, max;
    /** Which one of those that take the box, or 0 for all of it. */
    private final int shape;

    public RoomPlace(int[] min, int[] max, int shape) {
        this.min = min;
        this.max = max;
        this.shape = shape;
    }

    /** Whether one of its walls may be there. */
    public boolean isWall(int x, int y, int z) {
        int[] pos = {x, y, z};
        boolean isOuter = false;
        for (int axis = 0; axis < 3; axis++) {
            if (pos[axis] < min[axis] || pos[axis] > max[axis]) return false;
            isOuter |= pos[axis] == min[axis] || pos[axis] == max[axis];
        }
        return isOuter || shape != 0;
    }

    /** Whether they have space inside in common, and not only walls. */
    public boolean overlaps(RoomPlace other) {
        for (int axis = 0; axis < 3; axis++) if (Math.max(min[axis], other.min[axis]) + 1 >= Math.min(max[axis], other.max[axis])) return false;
        return true;
    }

    /** The box of what they have in common. */
    public RoomPlace meet(RoomPlace other) {
        int[] low = new int[3], high = new int[3];
        for (int axis = 0; axis < 3; axis++) {
            low[axis] = Math.max(min[axis], other.min[axis]);
            high[axis] = Math.min(max[axis], other.max[axis]);
            if (low[axis] > high[axis]) return null;
        }
        return new RoomPlace(low, high, 0);
    }

    /** Of its sides. */
    public int getLongest() {
        return Math.max(max[0] - min[0], Math.max(max[1] - min[1], max[2] - min[2])) + 1;
    }

    /** With its walls. */
    public int getVolume() {
        return (max[0] - min[0] + 1) * (max[1] - min[1] + 1) * (max[2] - min[2] + 1);
    }

    public int[] toArray() {
        return new int[]{min[0], min[1], min[2], max[0], max[1], max[2], shape};
    }

    public static RoomPlace of(int[] array) {
        return array.length < 7 ? null : new RoomPlace(Arrays.copyOf(array, 3), Arrays.copyOfRange(array, 3, 6), array[6]);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof RoomPlace && Arrays.equals(toArray(), ((RoomPlace) other).toArray());
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(toArray());
    }

}
