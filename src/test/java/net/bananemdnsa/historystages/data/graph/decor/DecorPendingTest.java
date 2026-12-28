package net.bananemdnsa.historystages.data.graph.decor;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DecorPendingTest {

    private static List<DecorObject> at(double x) {
        return List.of(DecorObject.image("a", x, 0, 1, 1, "minecraft:textures/block/stone.png"));
    }

    @Test
    void answersToOlderSavesAreSkippedAndTheLastIsTaken() {
        DecorPending p = new DecorPending();
        p.sent(at(1));
        p.sent(at(2));
        p.sent(at(3));
        assertFalse(p.accept(at(1)));
        assertFalse(p.accept(at(2)));
        assertTrue(p.accept(at(3)));
    }

    @Test
    void movingBackAndForthMatchesTheOldestSaveFirst() {
        DecorPending p = new DecorPending();
        p.sent(at(1));
        p.sent(at(2));
        p.sent(at(1));
        assertFalse(p.accept(at(1)));
        assertFalse(p.accept(at(2)));
        assertTrue(p.accept(at(1)));
    }

    @Test
    void somebodyElsesChangeIsAlwaysTaken() {
        DecorPending p = new DecorPending();
        assertTrue(p.accept(at(7)));
        p.sent(at(1));
        assertTrue(p.accept(at(7)));
    }

    @Test
    void aListThatWentThroughJsonStillMatches() {
        DecorPending p = new DecorPending();
        List<DecorObject> sent = at(0.1 + 0.2);
        p.sent(sent);
        p.sent(at(2));
        String json = GraphDecorData.toCompactJson(new GraphDecorData.Snapshot(sent));
        assertFalse(p.accept(GraphDecorData.fromJson(json).objects()));
    }
}
