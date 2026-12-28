package net.bananemdnsa.historystages.client.editor.graph.preview;

import net.bananemdnsa.historystages.data.graph.StageStyleFields;
import net.bananemdnsa.historystages.data.graph.look.LookKeys;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreviewDemoTest {

    /** A new setting fails here until someone has checked how the preview shows it. */
    @Test
    void everySettingIsDecided() {
        for (LookKeys.Editor editor : LookKeys.Editor.values()) {
            for (String path : LookKeys.paths(editor)) assertNotNull(PreviewDemo.of(path), path);
        }
        for (String leaf : StageStyleFields.LEAVES) {
            // Kept for old files only; nothing draws with it and no editor shows it.
            if (leaf.equals("cornerRadius")) continue;
            assertNotNull(PreviewDemo.of(leaf), leaf);
        }
    }

    @Test
    void unknownSettingsAreNotDecided() {
        assertNull(PreviewDemo.of("look.view.somethingNew"));
        assertNull(PreviewDemo.of("cornerRadius"));
    }

    @Test
    void pointerSettingsPointAtAStage() {
        assertEquals(PreviewDemo.POINT_AT_STAGE, PreviewDemo.of("look.view.hoverLines"));
        assertEquals(PreviewDemo.POINT_AT_STAGE, PreviewDemo.of("look.view.tooltipContent"));
        assertEquals(PreviewDemo.POINT_AT_STAGE, PreviewDemo.of("look.view.tooltipBox"));
        assertEquals(PreviewDemo.POINT_AT_STAGE, PreviewDemo.of("tooltipBorder"));
    }

    @Test
    void detailLimitsSweep() {
        assertEquals(PreviewDemo.ZOOM_SWEEP, PreviewDemo.of("look.view.lodCaptions"));
        assertEquals(PreviewDemo.ZOOM_SWEEP, PreviewDemo.of("look.view.lodIcons"));
    }

    @Test
    void sweepCrossesTheThreshold() {
        boolean below = false, above = false;
        for (long t = 0; t < PreviewDemo.SWEEP_MS; t += 50) {
            float zoom = PreviewDemo.sweepZoom(55, t);
            below |= zoom < 0.55f;
            above |= zoom > 0.55f;
        }
        assertTrue(below && above);
    }

    @Test
    void sweepStaysInRange() {
        for (int threshold : new int[]{0, 55, 400}) {
            for (long t = 0; t < PreviewDemo.SWEEP_MS; t += 50) {
                float zoom = PreviewDemo.sweepZoom(threshold, t);
                assertTrue(zoom >= 0.2f && zoom <= 4f, threshold + " at " + t + ": " + zoom);
            }
        }
    }
}
