package dev.felnull.mekanismtweaks.misc;

import java.util.ArrayList;
import java.util.List;

/** An evaporation plant of any size, found from its controller: a floor, and walls around the open top with solar generators on them. */
public class OpenTower {

    public interface Blocks {

        /** The walls' and the floor's blocks, with this controller and no other. */
        boolean isWall(int x, int y, int z);

        boolean isSolar(int x, int y, int z);

        boolean isAir(int x, int y, int z);

    }

    /** A plant's inside and the water in it, to draw. */
    /** What a plant holds goes by. */
    public interface Floor {

        int nin$getLength();

        int nin$getWidth();

    }

    public interface Sized extends Floor {

        void nin$setSize(int length, int width);

    }

    public interface Plant extends Floor {

        int nin$getWaterHeight();

    }

    // Of the inside, up to where the water would run out over the walls.
    public final int minX, minZ, maxX, maxZ, floor, top;
    public final List<int[]> walls, solars;

    private OpenTower(int minX, int minZ, int maxX, int maxZ, int floor, int top, List<int[]> walls, List<int[]> solars) {
        this.minX = minX;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxZ = maxZ;
        this.floor = floor;
        this.top = top;
        this.walls = walls;
        this.solars = solars;
    }

    public int height() {
        return top - floor + 1;
    }

    /** By the controller, in the floor's edge or a wall, and the way behind it. */
    public static OpenTower find(Blocks blocks, int x, int y, int z, int backX, int backZ) {
        int floor = y;
        while (floor > 0 && blocks.isAir(x + backX, floor, z + backZ)) floor--;
        if (!blocks.isWall(x + backX, floor, z + backZ)) return null;

        int minX = x + backX, maxX = minX, minZ = z + backZ, maxZ = minZ;
        while (isInside(blocks, minX - 1, floor, minZ)) minX--;
        while (isInside(blocks, maxX + 1, floor, minZ)) maxX++;
        while (isInside(blocks, minX, floor, minZ - 1)) minZ--;
        while (isInside(blocks, minX, floor, maxZ + 1)) maxZ++;

        return check(blocks, minX, minZ, maxX, maxZ, floor);
    }

    private static boolean isInside(Blocks blocks, int x, int floor, int z) {
        return blocks.isAir(x, floor + 1, z) && blocks.isWall(x, floor, z);
    }

    /** The walls all go up to the same height, but for those with a solar on them. Water leaks over them, but not over the corners. */
    private static OpenTower check(Blocks blocks, int minX, int minZ, int maxX, int maxZ, int floor) {
        List<int[]> walls = new ArrayList<>(), solars = new ArrayList<>();
        int top = Integer.MAX_VALUE, highest = floor, lowestBare = Integer.MAX_VALUE;
        for (int x = minX - 1; x <= maxX + 1; x++) for (int z = minZ - 1; z <= maxZ + 1; z++) {
            if (!blocks.isWall(x, floor, z)) return null;
            walls.add(new int[]{x, floor, z});
            boolean sideX = x < minX || x > maxX, sideZ = z < minZ || z > maxZ;
            if (!sideX && !sideZ) continue;

            int y = floor;
            while (blocks.isWall(x, y + 1, z)) walls.add(new int[]{x, ++y, z});
            highest = Math.max(highest, y);
            if (blocks.isSolar(x, y + 1, z)) solars.add(new int[]{x, y + 1, z});
            else lowestBare = Math.min(lowestBare, y);
            if (!sideX || !sideZ) top = Math.min(top, y);
        }
        if (top <= floor || lowestBare < highest) return null;
        for (int x = minX; x <= maxX; x++) for (int y = floor + 1; y <= top; y++) for (int z = minZ; z <= maxZ; z++) if (!blocks.isAir(x, y, z)) return null;
        return new OpenTower(minX, minZ, maxX, maxZ, floor, top, walls, solars);
    }

}
