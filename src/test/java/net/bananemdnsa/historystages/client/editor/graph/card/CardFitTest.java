package net.bananemdnsa.historystages.client.editor.graph.card;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CardFitTest {

    /** Header 90 and body 200, whatever the width. */
    private static CardFit fit(int w, int h) {
        return CardFit.of(w, h, width -> new int[]{90, 200});
    }

    @Test
    void plentyOfRoomIsRealSize() {
        CardFit f = fit(420, 500);
        assertEquals(1f, f.scale());
        assertEquals(420, f.width());
        assertEquals(200, f.bodyVisible());
    }

    @Test
    void neverWiderThanInTheGame() {
        assertEquals(CardFit.MAX_WIDTH, fit(900, 500).width());
    }

    @Test
    void lowPreviewShrinksUntilEntriesShow() {
        CardFit f = fit(300, 170);
        assertTrue(f.scale() < 1f);
        assertTrue(f.bodyVisible() >= CardFit.MIN_BODY - 1, "body " + f.bodyVisible());
        assertTrue(f.height() * f.scale() <= 170.5f);
    }

    @Test
    void narrowPreviewKeepsAReadableLayoutWidth() {
        CardFit f = fit(160, 500);
        assertTrue(f.width() >= CardFit.MIN_WIDTH, "width " + f.width());
        assertTrue(f.width() * f.scale() <= 160.5f);
    }

    @Test
    void shortBodyIsNotPadded() {
        CardFit f = CardFit.of(300, 500, width -> new int[]{40, 30});
        assertEquals(30, f.bodyVisible());
        assertEquals(1f, f.scale());
    }

    @Test
    void neverSmallerThanLegible() {
        CardFit f = fit(60, 40);
        assertEquals(CardFit.MIN_SCALE, f.scale());
        assertTrue(f.bodyVisible() >= 0);
    }
}
