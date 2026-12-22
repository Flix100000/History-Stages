package net.bananemdnsa.historystages.client.editor.look;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TileGridTest {

    @Test
    void fewChoicesShareOneLine() {
        int[][] r = TileGrid.boxes(5, 10, 100, 200);
        assertEquals(1, TileGrid.lines(5));
        for (int[] b : r) assertEquals(100, b[1]);
    }

    @Test
    void manyChoicesWrapAfterFive() {
        int[][] r = TileGrid.boxes(10, 10, 100, 200);
        assertEquals(2, TileGrid.lines(10));
        assertEquals(r[0][0], r[5][0]);
        assertEquals(r[0][1] + TileGrid.TILE_H + TileGrid.GAP, r[5][1]);
    }

    @Test
    void aShortLastLineKeepsTheTileWidth() {
        int[][] r = TileGrid.boxes(7, 0, 0, 200);
        assertEquals(r[0][2], r[6][2]);
    }

    @Test
    void neverWiderThanTheRow() {
        for (int n = 1; n <= 12; n++) {
            for (int[] b : TileGrid.boxes(n, 10, 0, 183)) {
                assertTrue(b[0] >= 10 && b[0] + b[2] <= 193, n + " tiles");
            }
        }
    }

    @Test
    void heightHoldsEveryLine() {
        for (int n : new int[]{2, 5, 10}) {
            int[][] r = TileGrid.boxes(n, 0, 0, 200);
            assertEquals(r[n - 1][1] + TileGrid.TILE_H, TileGrid.height(n));
        }
    }
}
