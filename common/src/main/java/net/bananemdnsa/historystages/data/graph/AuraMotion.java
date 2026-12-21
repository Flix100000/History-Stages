package net.bananemdnsa.historystages.data.graph;

/**
 * How an aura moves at a given moment: spin, pulse and which frame of an animated strip shows.
 * Plain clock math, so every node and the editor preview agree without keeping state.
 */
public final class AuraMotion {

    private static final long SPIN_PERIOD_MS = 12_000;
    private static final long PULSE_PERIOD_MS = 2_400;
    private static final float PULSE_AMPLITUDE = 0.06f;
    private static final long MS_PER_TICK = 50;

    private AuraMotion() {}

    public static float rotationDeg(long millis, boolean spin) {
        if (!spin) return 0f;
        return (Math.floorMod(millis, SPIN_PERIOD_MS)) * 360f / SPIN_PERIOD_MS;
    }

    public static float scale(long millis, boolean pulse) {
        if (!pulse) return 1f;
        double phase = Math.floorMod(millis, PULSE_PERIOD_MS) / (double) PULSE_PERIOD_MS;
        return 1f + PULSE_AMPLITUDE * (float) Math.sin(phase * Math.PI * 2);
    }

    /**
     * Frame of a vertical strip. GUI textures outside the atlas never tick on their own, so the
     * renderer picks the frame itself; with animations off it stays on the first one.
     */
    public static int frameIndex(long millis, int frameCount, int frametimeTicks, boolean animate) {
        if (!animate || frameCount <= 1 || frametimeTicks <= 0) return 0;
        long frameMs = frametimeTicks * MS_PER_TICK;
        return (int) (Math.floorMod(millis / frameMs, (long) frameCount));
    }
}
