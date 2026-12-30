package dev.felnull.mekanismtweaks.module;

import net.minecraft.client.Minecraft;

/** The milliseconds the spheres and outlines go by, standing still while the game is paused, as the scans and the mining do. */
public final class OreVisualClock {

    private static long time;
    private static long read;

    public static long now() {
        long real = System.currentTimeMillis();
        if (!Minecraft.getMinecraft().isGamePaused()) time += real - read;
        read = real;
        return time;
    }

}
