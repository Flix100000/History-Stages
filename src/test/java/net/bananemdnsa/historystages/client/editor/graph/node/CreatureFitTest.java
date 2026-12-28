package net.bananemdnsa.historystages.client.editor.graph.node;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CreatureFitTest {

    private static CreatureFit.Bounds bounds(float... xyz) {
        CreatureFit.Collector c = new CreatureFit.Collector();
        for (int i = 0; i < xyz.length; i += 3) c.add(xyz[i], xyz[i + 1], xyz[i + 2]);
        return c.bounds();
    }

    @Test
    void aWideModelIsShrunkUntilItsWingsFit() {
        // 20 wide and 8 high, asked for at a scale that would make it 200 px wide
        CreatureFit fit = CreatureFit.of(bounds(-10, -4, 0, 10, 4, 0), 10f, 56f);
        assertEquals(2.8f, fit.scale(), 1e-4f);
    }

    @Test
    void aModelThatFitsKeepsTheSizeThePackChose() {
        CreatureFit fit = CreatureFit.of(bounds(-1, -1, 0, 1, 1, 0), 10f, 56f);
        assertEquals(10f, fit.scale(), 1e-4f);
    }

    @Test
    void anOffCentreModelIsMovedToTheMiddle() {
        CreatureFit fit = CreatureFit.of(bounds(-1, -3, 0, 3, 1, 0), 10f, 56f);
        assertEquals(-10f, fit.dx(), 1e-4f);
        assertEquals(10f, fit.dy(), 1e-4f);
    }

    @Test
    void theBackIsLiftedClearOfTheCard() {
        assertEquals(20f, CreatureFit.of(bounds(-1, -1, -2, 1, 1, 5), 10f, 56f).lift(), 1e-4f);
        assertEquals(0f, CreatureFit.of(bounds(-1, -1, 1, 1, 1, 5), 10f, 56f).lift(), 1e-4f);
    }

    @Test
    void nothingDrawnMeansNoBounds() {
        assertNull(bounds());
        assertNull(bounds(1, 1, 1));
        assertNull(bounds(Float.NaN, 0, 0, 1, 1, 1));
    }
}
