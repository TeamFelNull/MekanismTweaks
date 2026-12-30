package dev.felnull.mekanismtweaks.misc;

/** Keeps the aim at the last submitted sample while the next break accrues. */
public final class MiningAim {

    private static final int SWEEP_TRACE_LIMIT = 256;
    private static final int DEGREES_PER_TRACE = 3;

    private double credit;
    private float yaw, pitch;

    public void reset(float yaw, float pitch) {
        credit = 0;
        submitted(yaw, pitch);
    }

    public int request(long elapsed, int limit) {
        credit += limit * (elapsed / 50_000_000D);
        int count = (int) credit;
        credit -= count;
        return Math.min(65_535, count);
    }

    public void submitted(float yaw, float pitch) {
        this.yaw = yaw;
        this.pitch = pitch;
    }

    public float yaw() {
        return yaw;
    }

    public float pitch() {
        return pitch;
    }

    public static float turn(float start, float end) {
        float angle = end - start;
        if (angle >= 180) return angle - 360;
        if (angle < -180) return angle + 360;
        return angle;
    }

    public static int samples(float turn, float tilt, int requested, int limit, int traced) {
        return samples(turn, tilt, 0, requested, limit, traced);
    }

    public static int samples(float turn, float tilt, double distance, int requested, int limit, int traced) {
        int sweep = (int) Math.ceil((Math.abs(turn) + Math.abs(tilt)) / DEGREES_PER_TRACE);
        sweep = Math.max(sweep, (int) Math.ceil(distance * 4));
        return Math.max(0, Math.min(Math.max(sweep, requested), Math.max(SWEEP_TRACE_LIMIT, limit) - traced));
    }

}
