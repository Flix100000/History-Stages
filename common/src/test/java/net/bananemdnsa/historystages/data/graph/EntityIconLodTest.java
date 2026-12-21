package net.bananemdnsa.historystages.data.graph;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EntityIconLodTest {

    @Test
    void aDefaultStageAtNormalZoomGetsTheLiveModel() {
        // Radius 15 × 1.25 = 18.75 px: the size most stages have at zoom 1.
        assertTrue(EntityIconLod.useModel(18.75f));
    }

    @Test
    void zoomedOutTheStillPictureStandsIn() {
        assertFalse(EntityIconLod.useModel(17.9f));
        assertTrue(EntityIconLod.useSnapshot(17.9f));
        assertTrue(EntityIconLod.useSnapshot(6f));
    }

    @Test
    void tooSmallForAnythingDrawsNothing() {
        assertFalse(EntityIconLod.useSnapshot(5.9f));
        assertFalse(EntityIconLod.useModel(5.9f));
    }

    @Test
    void theModelRangeNeverAlsoAsksForASnapshot() {
        assertFalse(EntityIconLod.useSnapshot(18f));
    }
}
