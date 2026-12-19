package net.bananemdnsa.historystages.client.editor.widget.popup;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PopupLayoutTest {

    // The lines popup: 34 header + 8 padding + 30 footer around rows of 18.
    private static final int CHROME = 72, ROW = 18, MAX = 10;

    @Test
    void aTallScreenShowsTheUsualNumberOfRows() {
        assertEquals(10, PopupLayout.fitRows(25, MAX, 500, CHROME, ROW));
        assertEquals(3, PopupLayout.fitRows(3, MAX, 500, CHROME, ROW));
    }

    @Test
    void aShortScreenShowsFewerRowsSoTheButtonStaysOnScreen() {
        // GUI scale 4 on a small window: 200 high leaves room for (200 - 8 - 72) / 18 = 6 rows.
        int rows = PopupLayout.fitRows(25, MAX, 200, CHROME, ROW);
        assertEquals(6, rows);
        assertTrue(CHROME + rows * ROW + 8 <= 200);
    }

    @Test
    void neverFewerThanOneRow() {
        assertEquals(1, PopupLayout.fitRows(25, MAX, 50, CHROME, ROW));
    }

    @Test
    void panelIsPushedUpWhenItWouldLeaveTheScreen() {
        assertEquals(4, PopupLayout.clampTop(10, 192, 200));
        assertEquals(50, PopupLayout.clampTop(50, 100, 300), "a panel that fits stays where it is");
        assertEquals(196 - 150, PopupLayout.clampTop(150, 150, 200));
    }
}
