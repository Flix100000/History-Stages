package net.bananemdnsa.historystages.data.graph;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BackgroundFitTest {

    private static void assertUv(float[] expected, float[] actual) {
        assertArrayEquals(expected, actual, 1e-6f);
    }

    @Test
    void stretchIsTheWholeTexture() {
        assertUv(new float[]{0, 0, 1, 1}, BackgroundFit.uv(200, 100, 64, 64, false));
    }

    @Test
    void coverOnAWideViewCropsTopAndBottom() {
        assertUv(new float[]{0, 0.25f, 1, 0.75f}, BackgroundFit.uv(200, 100, 100, 100, true));
    }

    @Test
    void coverOnATallViewCropsTheSides() {
        assertUv(new float[]{0.25f, 0, 0.75f, 1}, BackgroundFit.uv(100, 200, 100, 100, true));
    }

    @Test
    void coverWithTheSameAspectIsWhole() {
        assertUv(new float[]{0, 0, 1, 1}, BackgroundFit.uv(320, 180, 1920, 1080, true));
    }

    @Test
    void coverWithZeroSizesIsWholeRatherThanNaN() {
        assertUv(new float[]{0, 0, 1, 1}, BackgroundFit.uv(0, 100, 64, 64, true));
        assertUv(new float[]{0, 0, 1, 1}, BackgroundFit.uv(100, 100, 0, 64, true));
    }

    @Test
    void tileSizeZeroFollowsTheGrid() {
        assertEquals(72f, BackgroundFit.tile(48, 0, 1.5f), 1e-6f);
    }

    @Test
    void ownTileSizeScalesWithZoom() {
        assertEquals(64f, BackgroundFit.tile(48, 32, 2f), 1e-6f);
    }
}
