package net.bananemdnsa.historystages.client.editor.look;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RowNumberTest {

    @Test
    void opacityIsPercent() {
        RowNumber n = RowNumber.of("fillOpacity", 0, 1, true);
        assertEquals(35, n.shown("0.35"));
        assertEquals("0.35", n.stored(35));
        assertEquals("1.0", n.stored(100));
        assertEquals("%", n.unit());
        assertEquals(0, n.min());
        assertEquals(100, n.max());
    }

    @Test
    void sizeRange() {
        RowNumber n = RowNumber.of("size", 0.25, 4.0, true);
        assertEquals(25, n.min());
        assertEquals(400, n.max());
    }

    @Test
    void everyPercentSurvivesTheRoundTrip() {
        RowNumber n = RowNumber.of("size", 0.25, 4.0, true);
        for (int i = 25; i <= 400; i++) assertEquals(i, n.shown(n.stored(i)));
    }

    @Test
    void anglesAreDegrees() {
        RowNumber n = RowNumber.of("entityYaw", -180, 180, true);
        assertEquals(-180, n.min());
        assertEquals(180, n.max());
        assertEquals("°", n.unit());
        assertEquals(30, n.shown("30.0"));
        // Written the way the config writes it, so a round trip is not an unsaved change.
        assertEquals("30.0", n.stored(30));
    }

    @Test
    void integersKeepTheirRange() {
        RowNumber n = RowNumber.of("sidebarWidth", 100, 260, false);
        assertEquals(100, n.min());
        assertEquals(260, n.max());
        assertEquals(165, n.shown("165"));
        assertEquals("165", n.stored(165));
        assertEquals("px", n.unit());
        assertEquals("%", RowNumber.of("lodIcons", 0, 400, false).unit());
    }

    @Test
    void movedKeysAreFoundByTheirLastPart() {
        assertEquals("px", RowNumber.of("edges.width", 1, 6, false).unit());
    }

    @Test
    void lookingDoesNotRewrite() {
        RowNumber n = RowNumber.of("fillOpacity", 0, 1, true);
        assertEquals(36, n.shown("0.355"));
    }

    @Test
    void brokenTextFallsBackToMinimum() {
        RowNumber n = RowNumber.of("sidebarWidth", 100, 260, false);
        assertEquals(100, n.shown("abc"));
        assertEquals(100, n.shown(null));
        assertEquals(100, n.shown("NaN"));
        assertEquals(260, n.shown("9999"));
    }
}
