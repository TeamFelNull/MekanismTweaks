package dev.felnull.mekanismtweaks.module;

import moremekasuitmodules.client.OreVisualScanClientCache.MiningWave;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL20;

import java.nio.FloatBuffer;
import java.util.ArrayDeque;
import java.util.Deque;

/** The spheres of the scans and of Automatic Ore Mining still growing, where MoreMekaSuitModules has the last of each. */
public final class OreVisualSpheres {

    private static final int MOST = 96; // Those of 2 seconds with a scan and a wave each tick, and some to spare. As in the shader.
    private static final Deque<Sphere> spheres = new ArrayDeque<>();
    private static final FloatBuffer places = BufferUtils.createFloatBuffer(4 * MOST), colors = BufferUtils.createFloatBuffer(4 * MOST);

    public static void addScan(BlockPos center, long start) {
        add(new Sphere(center, start, 2000, null));
    }

    public static void addWave(MiningWave wave) {
        add(new Sphere(wave.getCenter(), wave.getStartTime(), wave.getDurationMs(), wave));
    }

    private static void add(Sphere sphere) {
        spheres.add(sphere);
        if (spheres.size() > MOST) spheres.remove();
    }

    /** Gives them to the shader in use. Those of scans go as far as the world is drawn, in the module's color. */
    public static void prepare(int program, Vec3d camera, double scanRadius, int scanColor) {
        long now = OreVisualClock.now();
        spheres.removeIf(sphere -> now - sphere.start > sphere.duration);
        places.clear();
        colors.clear();
        for (Sphere sphere : spheres) {
            float radius = sphere.radius(now, sphere.wave == null ? scanRadius : sphere.wave.getRadius());
            int color = sphere.wave == null ? scanColor : sphere.wave.getColor();
            places.put((float) (sphere.center.x - camera.x)).put((float) (sphere.center.y - camera.y)).put((float) (sphere.center.z - camera.z)).put(radius);
            colors.put((color >> 16 & 0xFF) / 255F).put((color >> 8 & 0xFF) / 255F).put((color & 0xFF) / 255F).put(color >>> 24 == 0 ? 1 : (color >>> 24) / 255F);
        }
        places.flip();
        colors.flip();
        GL20.glUniform1i(GL20.glGetUniformLocation(program, "count"), spheres.size());
        if (spheres.isEmpty()) return;
        GL20.glUniform4(GL20.glGetUniformLocation(program, "places"), places);
        GL20.glUniform4(GL20.glGetUniformLocation(program, "colors"), colors);
    }

    private static final class Sphere {

        private final Vec3d center;
        private final long start, duration;
        private final MiningWave wave; // Null for a scan's.

        private Sphere(BlockPos center, long start, long duration, MiningWave wave) {
            this.center = new Vec3d(center).add(0.5, 0.5, 0.5);
            this.start = start;
            this.duration = duration;
            this.wave = wave;
        }

        /** As MoreMekaSuitModules': growing faster and faster, as if started 200 ms before. */
        private float radius(long now, double target) {
            double elapsed = Math.max(0, now - start), offset = 200;
            return (float) (Math.max(1, target) * elapsed * (elapsed + 2 * offset) / (duration * (duration + 2 * offset)));
        }

    }

}
