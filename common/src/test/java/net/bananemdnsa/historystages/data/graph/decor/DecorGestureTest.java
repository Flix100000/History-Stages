package net.bananemdnsa.historystages.data.graph.decor;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DecorGestureTest {

    private static DecorObject at(String id, double x) {
        return DecorObject.image(id, x, 0, 1, 1, "minecraft:textures/block/stone.png");
    }

    @Test
    void aSyncDuringTheGestureDoesNotThrowItsResultAway() {
        DecorGesture g = new DecorGesture(at("a", 0));
        g.update(at("a", 5));
        // the sync put the object back to where it was
        assertEquals(List.of(at("a", 5)), g.after(List.of(at("a", 0))));
    }

    @Test
    void whatTheSyncBroughtStays() {
        DecorGesture g = new DecorGesture(at("a", 0));
        g.update(at("a", 5));
        List<DecorObject> current = List.of(at("a", 3), at("other", 9));
        assertEquals(List.of(at("a", 0), at("other", 9)), g.before(current));
        assertEquals(List.of(at("a", 5), at("other", 9)), g.after(current));
    }

    @Test
    void anObjectDeletedMeanwhileIsNotBroughtBack() {
        DecorGesture g = new DecorGesture(at("a", 0));
        g.update(at("a", 5));
        assertEquals(List.of(at("other", 9)), g.after(List.of(at("other", 9))));
    }
}
