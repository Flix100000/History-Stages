package net.bananemdnsa.historystages.data.graph;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuraMotionTest {

    @Test
    void rotationOffIsZero() {
        assertEquals(0f, AuraMotion.rotationDeg(3000, false));
    }

    @Test
    void rotationIsAQuarterAfterThreeSeconds() {
        assertEquals(90f, AuraMotion.rotationDeg(3000, true), 1e-4);
        assertEquals(0f, AuraMotion.rotationDeg(12000, true), 1e-4, "one turn per 12 s");
    }

    @Test
    void scaleOffIsOne() {
        assertEquals(1f, AuraMotion.scale(1234, false));
    }

    @Test
    void scaleStaysInItsBandAndActuallyMoves() {
        float min = 2, max = 0;
        for (long t = 0; t <= 5000; t += 20) {
            float s = AuraMotion.scale(t, true);
            min = Math.min(min, s);
            max = Math.max(max, s);
        }
        assertTrue(min >= 0.94f - 1e-4 && max <= 1.06f + 1e-4, min + ".." + max);
        assertTrue(max - min > 0.1f, "a pulse that never changes is no pulse");
    }

    @Test
    void frameIndexAdvancesAndWraps() {
        assertEquals(0, AuraMotion.frameIndex(0, 8, 2, true));
        assertEquals(1, AuraMotion.frameIndex(100, 8, 2, true));
        assertEquals(0, AuraMotion.frameIndex(800, 8, 2, true));
    }

    @Test
    void frameIndexNotAnimatedIsZero() {
        assertEquals(0, AuraMotion.frameIndex(350, 8, 2, false));
    }

    @Test
    void frameIndexSingleFrameIsZero() {
        assertEquals(0, AuraMotion.frameIndex(350, 1, 2, true));
        assertEquals(0, AuraMotion.frameIndex(350, 8, 0, true), "a broken frametime must not divide by zero");
    }
}
