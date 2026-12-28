package net.bananemdnsa.historystages.data.graph.decor;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DecorLayoutTest {

    private static final Set<String> UNLOCKED = Set.of("g:stone_age");

    @Test
    void alwaysIsAlwaysShown() {
        assertTrue(DecorLayout.visible(DecorVisibility.ALWAYS, UNLOCKED::contains));
    }

    @Test
    void fromShowsOnceTheStageIsUnlocked() {
        assertTrue(DecorLayout.visible(new DecorVisibility(DecorVisibility.Type.FROM, "g:stone_age"), UNLOCKED::contains));
        assertFalse(DecorLayout.visible(new DecorVisibility(DecorVisibility.Type.FROM, "g:iron_age"), UNLOCKED::contains));
    }

    @Test
    void untilHidesOnceTheStageIsUnlocked() {
        assertFalse(DecorLayout.visible(new DecorVisibility(DecorVisibility.Type.UNTIL, "g:stone_age"), UNLOCKED::contains));
        assertTrue(DecorLayout.visible(new DecorVisibility(DecorVisibility.Type.UNTIL, "g:iron_age"), UNLOCKED::contains));
    }

    @Test
    void anUnknownStageCountsAsNotUnlocked() {
        assertFalse(DecorLayout.visible(new DecorVisibility(DecorVisibility.Type.FROM, "g:gone"), UNLOCKED::contains));
        assertTrue(DecorLayout.visible(new DecorVisibility(DecorVisibility.Type.UNTIL, "g:gone"), UNLOCKED::contains));
    }

    @Test
    void anUnpinnedObjectKeepsItsOwnPosition() {
        DecorObject o = DecorObject.image("a", 3.5, -1, 2, 2, "minecraft:textures/block/stone.png");
        assertArrayEquals(new double[]{3.5, -1}, DecorLayout.position(o, k -> null), 1e-9);
    }

    @Test
    void aPinnedObjectFollowsItsStage() {
        DecorObject o = DecorObject.image("a", 1, -2, 2, 2, "minecraft:textures/block/stone.png").withPin("g:stone_age");
        Map<String, double[]> stages = Map.of("g:stone_age", new double[]{10, 4});
        assertArrayEquals(new double[]{11, 2}, DecorLayout.position(o, stages::get), 1e-9);
    }

    @Test
    void aPinnedObjectWithoutItsStageIsAnOrphan() {
        DecorObject o = DecorObject.image("a", 1, -2, 2, 2, "minecraft:textures/block/stone.png").withPin("g:gone");
        assertNull(DecorLayout.position(o, k -> null));
    }

    @Test
    void pinningAndUnpinningKeepTheObjectWhereItIs() {
        DecorObject o = DecorObject.image("a", 12, 5, 2, 2, "minecraft:textures/block/stone.png");
        double[] stage = {10, 4};
        DecorObject pinned = DecorLayout.pinKeepingPlace(o, "g:stone_age", stage);
        assertEquals("g:stone_age", pinned.pin());
        assertEquals(2.0, pinned.x(), 1e-9);
        assertEquals(1.0, pinned.y(), 1e-9);
        DecorObject back = DecorLayout.unpinKeepingPlace(pinned, stage);
        assertNull(back.pin());
        assertEquals(12.0, back.x(), 1e-9);
        assertEquals(5.0, back.y(), 1e-9);
    }

    @Test
    void boundsOfARectangleTurnedAQuarter() {
        assertArrayEquals(new double[]{-1, -5, 1, 5}, DecorLayout.bounds(0, 0, 10, 2, 90), 1e-9);
    }

    @Test
    void boundsOfASquareTurnedAnEighthGrowBySqrtTwo() {
        double half = Math.sqrt(2);
        assertArrayEquals(new double[]{-half, -half, half, half}, DecorLayout.bounds(0, 0, 2, 2, 45), 1e-9);
    }
}
