package net.bananemdnsa.historystages.client.editor.graph;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GraphFrameTimerTest {

    private static final long MS = 1_000_000L;

    @Test
    void averageMs_overWindow() {
        GraphFrameTimer timer = new GraphFrameTimer();
        for (int i = 0; i < GraphFrameTimer.WINDOW; i++) timer.record(2 * MS);
        for (int i = 0; i < GraphFrameTimer.WINDOW; i++) timer.record(4 * MS);
        assertEquals(4.0, timer.averageMs(), 1e-9);
        assertEquals(4.0, timer.worstMs(), 1e-9);
    }

    @Test
    void averageMs_partialWindowCountsOnlyRecordedFrames() {
        GraphFrameTimer timer = new GraphFrameTimer();
        timer.record(2 * MS);
        timer.record(6 * MS);
        assertEquals(4.0, timer.averageMs(), 1e-9);
        assertEquals(6.0, timer.worstMs(), 1e-9);
    }

    @Test
    void emptyTimer_reportsZero() {
        GraphFrameTimer timer = new GraphFrameTimer();
        assertEquals(0.0, timer.averageMs());
        assertEquals(0.0, timer.worstMs());
    }
}
