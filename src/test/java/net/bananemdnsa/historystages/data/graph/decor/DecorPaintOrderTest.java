package net.bananemdnsa.historystages.data.graph.decor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DecorPaintOrderTest {

    private static final double[] HERE = {0, 0, 10, 10};
    private static final double[] OVER_HERE = {5, 5, 15, 15};
    private static final double[] ELSEWHERE = {50, 50, 60, 60};

    @Test
    void aThirdPictureOverASecondOneMustNotSlipUnderIt() {
        DecorPaintOrder order = new DecorPaintOrder();
        order.add("one", HERE);
        order.add("two", HERE);
        assertTrue(order.needsFlush("one", OVER_HERE));
    }

    @Test
    void picturesApartFromEachOtherStayInOneBatch() {
        DecorPaintOrder order = new DecorPaintOrder();
        order.add("one", HERE);
        order.add("two", HERE);
        assertFalse(order.needsFlush("one", ELSEWHERE));
    }

    @Test
    void aNewTextureOrTheLastOneNeverNeedsAFlush() {
        DecorPaintOrder order = new DecorPaintOrder();
        order.add("one", HERE);
        order.add("two", HERE);
        assertFalse(order.needsFlush("two", OVER_HERE));
        assertFalse(order.needsFlush("three", OVER_HERE));
    }

    @Test
    void afterAFlushTheOrderStartsOver() {
        DecorPaintOrder order = new DecorPaintOrder();
        order.add("one", HERE);
        order.add("two", HERE);
        order.clear();
        assertFalse(order.needsFlush("one", OVER_HERE));
    }
}
