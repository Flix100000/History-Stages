package net.bananemdnsa.historystages.data.graph;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static net.bananemdnsa.historystages.data.graph.EntityIconLod.Choice.*;

/** What a stage's icon slot shows, given its size and whether its creature can be drawn. */
class EntityIconChoiceTest {

    @Test
    void aBrokenCreatureFallsBackToTheItemIconAtEveryZoom() {
        assertEquals(ITEM, EntityIconLod.choose(30f, true, true, false));
        assertEquals(ITEM, EntityIconLod.choose(10f, true, true, false), "zoomed out it used to draw nothing at all");
    }

    @Test
    void aWorkingCreatureIsModelUpCloseAndStillPictureFurtherOut() {
        assertEquals(MODEL, EntityIconLod.choose(30f, true, false, false));
        assertEquals(STILL, EntityIconLod.choose(10f, true, false, true));
    }

    @Test
    void whileThePictureIsBeingTakenTheSlotStaysEmptyRatherThanFlickering() {
        assertEquals(WAIT, EntityIconLod.choose(10f, true, false, false));
    }

    @Test
    void noCreatureMeansTheItemIconAndTooSmallMeansNothing() {
        assertEquals(ITEM, EntityIconLod.choose(10f, false, false, false));
        assertEquals(NONE, EntityIconLod.choose(4f, true, false, true));
    }

    @Test
    void theStillPictureCoversAZoomedInCreatureWhole() {
        assertEquals(2f, EntityIconLod.stillCover(1.0), 1e-6);
        assertEquals(2f, EntityIconLod.stillCover(2.0), 1e-6);
        assertEquals(4f, EntityIconLod.stillCover(4.0), 1e-6, "zoom 4 used to be cut at the picture's edge");
    }
}
