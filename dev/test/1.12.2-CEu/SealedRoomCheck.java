import dev.felnull.mekanismtweaks.misc.SealedRoom;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Rooms of the shapes reactors are built in, what may be in their walls, and the largest ball in them. */
public class SealedRoomCheck {

    private interface Shape {

        /** By the distances from the middle, in order. */
        boolean has(int a, int b, int c, int r);

    }

    private static final Shape CUBE = (a, b, c, r) -> true, DIAMOND = (a, b, c, r) -> a + b + c <= 2 * r, CIRCLE = (a, b, c, r) -> a * a + b * b + c * c - b < 2 * r * r,
            ROUND = (a, b, c, r) -> Math.pow(a, 1.5) + Math.pow(b, 1.5) + Math.pow(c, 1.5) <= 2 * Math.pow(r, 1.5) + 1e-9;
    private static final Map<List<Integer>, SealedRoom.Kind> blocks = new HashMap<>();
    private static int fails;

    public static void main(String[] args) {
        for (int r : new int[]{1, 2, 3, 4, 5, 9, 12}) {
            for (Shape shape : new Shape[]{CUBE, DIAMOND, CIRCLE, ROUND}) {
                shape(r, shape, 0);
                List<SealedRoom> rooms = find(0, r, 0);
                String name = shape == CUBE ? "cube" : shape == DIAMOND ? "diamond" : shape == CIRCLE ? "circle" : "round";
                check(2 * r + 1 + " " + name + ", " + (rooms.isEmpty() ? "none" : rooms.get(0).cells.size() + " in " + rooms.get(0).walls.size()), rooms.size() == 1 && rooms.get(0).isHeld);
                if (shape == CUBE) check("  its ball", rooms.get(0).largestBall(Collections.emptyList())[3] == r - 0.5 && rooms.get(0).radius(0, 0, 0) == r - 0.5 && rooms.get(0).surface == 6 * (2 * r - 1) * (2 * r - 1));
            }
        }

        shape(2, CUBE, 0);
        put(2, 2, 0, SealedRoom.Kind.PART);
        SealedRoom room = find(0, 2, 0).get(0);
        check("A port on an edge no side needs hangs on", room.isHeld && room.added.size() == 20 + 24);
        put(2, 1, 0, SealedRoom.Kind.PART);
        check("  not where it holds a port", !find(0, 2, 0).get(0).isHeld);
        shape(2, DIAMOND, 0);
        for (int x = 3; x < 9; x++) put(x, 0, 0, SealedRoom.Kind.FRAME);
        check("Frames outside are not of it", find(0, 2, 0).get(0).max[0] == 2);
        shape(5, ROUND, 0);
        put(5, 1, 1, SealedRoom.Kind.NONE);
        check("Not with a hole", find(0, 5, 0).isEmpty());
        shape(3, CUBE, 0);
        for (int x = 1; x < 3; x++) put(x, 0, 0, SealedRoom.Kind.FRAME);
        check("A pillar into it", find(0, 3, 0).get(0).cells.size() == 123);

        shape(3, CIRCLE, 0);
        shape(3, CIRCLE, 6);
        check("Two that share a wall are two", find(0, 3, 0).size() == 2);
        shape(4, DIAMOND, 0);
        Map<List<Integer>, SealedRoom.Kind> first = new HashMap<>(blocks);
        blocks.clear();
        first.forEach((at, kind) -> {
            put(at.get(0), at.get(1), at.get(2), SealedRoom.Kind.PART);
            put(at.get(0) + 6, at.get(1) + 6, at.get(2) + 1, SealedRoom.Kind.PART);
        });
        List<SealedRoom> rooms = find(0, 4, 0);
        check("Two whose boxes overlap have none of each other's walls, " + rooms.size() + ", " + (rooms.get(0).added.size() + rooms.get(0).walls.size()) + " of " + first.size(), rooms.size() >= 2 && rooms.get(0).added.size() + rooms.get(0).walls.size() <= first.size());

        // A room of random pillars, against the ball measured at every half block.
        Random random = new Random(1);
        for (int time = 0; time < 5; time++) {
            shape(4, CUBE, 0);
            for (int pillar = 0; pillar < 6; pillar++) for (int x = -random.nextInt(4), y = random.nextInt(7) - 3, z = random.nextInt(7) - 3; x < 4; x++) put(x, y, z, SealedRoom.Kind.FRAME);
            room = find(0, 4, 0).get(0);
            double largest = 0;
            for (int x = -8; x <= 8; x++) for (int y = -8; y <= 8; y++) for (int z = -8; z <= 8; z++) if (room.contains(x / 2, y / 2, z / 2)) largest = Math.max(largest, room.radius(x / 2.0, y / 2.0, z / 2.0));
            double[] ball = room.largestBall(Collections.emptyList());
            check("The largest ball among pillars, " + ball[3], ball[3] == largest && room.radius(ball[0], ball[1], ball[2]) == largest);
        }

        blocks.clear();
        for (int x = 0; x < 3; x++) for (int y = 0; y < 4; y++) for (int z = 0; z < 3; z++) if (x != 1 || y % 3 == 0 || z != 1) put(x, y, z, SealedRoom.Kind.FRAME);
        double[] ball = find(0, 0, 0).get(0).largestBall(Collections.singletonList(new int[]{1, 1, 1}));
        check("Beside what is in the way", ball[1] == 2 && ball[3] == 0.5);

        shape(20, CUBE, 0);
        find(0, 20, 0);
        long start = System.nanoTime();
        room = find(0, 20, 0).get(0);
        long found = System.nanoTime();
        room.largestBall(Collections.emptyList());
        long ms = (found - start) / 1000000, ballMs = (System.nanoTime() - found) / 1000000;
        check("41 blocks wide in " + ms + " ms, and its ball in " + ballMs, ms < 1500 && ballMs < 1500);
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void shape(int r, Shape shape, int x) {
        if (x == 0) blocks.clear();
        for (int i = -r; i <= r; i++) for (int j = -r; j <= r; j++) for (int k = -r; k <= r; k++) {
            if (!has(shape, i, j, k, r)) continue;
            if (has(shape, i + 1, j, k, r) && has(shape, i - 1, j, k, r) && has(shape, i, j + 1, k, r) && has(shape, i, j - 1, k, r) && has(shape, i, j, k + 1, r) && has(shape, i, j, k - 1, r)) continue;
            put(i + x, j, k, Math.abs(i) + Math.abs(j) + Math.abs(k) == r && (i == 0 ? 0 : 1) + (j == 0 ? 0 : 1) + (k == 0 ? 0 : 1) == 1 ? SealedRoom.Kind.PART : SealedRoom.Kind.FRAME);
        }
    }

    private static boolean has(Shape shape, int i, int j, int k, int r) {
        int[] by = {Math.abs(i), Math.abs(j), Math.abs(k)};
        Arrays.sort(by);
        return by[2] <= r && shape.has(by[0], by[1], by[2], r);
    }

    private static void put(int x, int y, int z, SealedRoom.Kind kind) {
        blocks.put(Arrays.asList(x, y, z), kind);
    }

    private static List<SealedRoom> find(int x, int y, int z) {
        return SealedRoom.find((i, j, k) -> blocks.getOrDefault(Arrays.asList(i, j, k), SealedRoom.Kind.NONE), x, y, z);
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + name);
        if (!ok) fails++;
    }

}
