package net.bananemdnsa.historystages.client.editor.graph;

/**
 * Rolling CPU time of the graph canvas over the last {@link #WINDOW} frames, for the perf
 * readout (F9 in the graph). A fixed ring, so measuring adds no garbage to the frame it measures.
 */
public final class GraphFrameTimer {

    public static final int WINDOW = 120;

    private final long[] samples = new long[WINDOW];
    private int next;
    private int count;
    private long started;

    public void begin() {
        started = System.nanoTime();
    }

    public void end() {
        record(System.nanoTime() - started);
    }

    void record(long nanos) {
        samples[next] = nanos;
        next = (next + 1) % WINDOW;
        if (count < WINDOW) count++;
    }

    public double averageMs() {
        if (count == 0) return 0.0;
        long sum = 0;
        for (int i = 0; i < count; i++) sum += samples[i];
        return sum / (double) count / 1_000_000.0;
    }

    public double worstMs() {
        long worst = 0;
        for (int i = 0; i < count; i++) worst = Math.max(worst, samples[i]);
        return worst / 1_000_000.0;
    }
}
