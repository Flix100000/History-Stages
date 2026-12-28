package net.bananemdnsa.historystages.client.editor.widget;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WheelStepsTest {

    /** Whatever another test left over is gone once the direction flips twice. */
    private static void settle() {
        WheelSteps.take(1);
        WheelSteps.take(-1);
        WheelSteps.take(1);
    }

    @Test
    void smallTurnsAddUp() {
        settle();
        int moved = 0;
        for (int i = 0; i < 10; i++) moved += WheelSteps.take(0.1);
        assertEquals(1, moved);
        for (int i = 0; i < 9; i++) moved += WheelSteps.take(0.5);
        assertEquals(5, moved);
    }

    @Test
    void turningBackReactsAtOnce() {
        settle();
        assertEquals(0, WheelSteps.take(0.9));
        assertEquals(-1, WheelSteps.take(-1));
    }

    @Test
    void wholeNotchesPassThrough() {
        settle();
        assertEquals(1, WheelSteps.take(1));
        assertEquals(-3, WheelSteps.take(-3));
    }
}
