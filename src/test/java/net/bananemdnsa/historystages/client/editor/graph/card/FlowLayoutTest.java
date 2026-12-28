package net.bananemdnsa.historystages.client.editor.graph.card;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class FlowLayoutTest {

    @Test
    void chipsWrapWhenTheLineIsFull() {
        List<int[]> p = FlowLayout.place(new int[]{40, 40, 40}, 100, 4);
        assertArrayEquals(new int[]{0, 0}, p.get(0));
        assertArrayEquals(new int[]{44, 0}, p.get(1));
        assertArrayEquals(new int[]{0, 1}, p.get(2));
        assertEquals(2, FlowLayout.lines(new int[]{40, 40, 40}, 100, 4));
    }

    @Test
    void anItemThatExactlyFillsTheLineStaysOnIt() {
        List<int[]> p = FlowLayout.place(new int[]{48, 48}, 100, 4);
        assertArrayEquals(new int[]{52, 0}, p.get(1));
    }

    @Test
    void anOversizedChipGetsItsOwnLine() {
        List<int[]> p = FlowLayout.place(new int[]{30, 150, 30}, 100, 4);
        assertArrayEquals(new int[]{0, 0}, p.get(0));
        assertArrayEquals(new int[]{0, 1}, p.get(1));
        assertArrayEquals(new int[]{0, 2}, p.get(2));
    }

    @Test
    void nothingToPlaceHasNoLines() {
        assertEquals(0, FlowLayout.lines(new int[0], 100, 4));
    }
}
