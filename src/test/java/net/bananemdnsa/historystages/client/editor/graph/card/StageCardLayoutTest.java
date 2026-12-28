package net.bananemdnsa.historystages.client.editor.graph.card;

import net.bananemdnsa.historystages.data.graph.look.Look;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StageCardLayoutTest {

    @Test
    void spacingGapsAreThreeFiveEight() {
        assertEquals(3, StageCardLayout.gap(Look.Spacing.TIGHT));
        assertEquals(5, StageCardLayout.gap(Look.Spacing.NORMAL));
        assertEquals(8, StageCardLayout.gap(Look.Spacing.WIDE));
    }

    @Test
    void chipsOnTwoLinesAreTwoChipHeightsAndOneGap() {
        int h = StageCardLayout.stageBlockHeight(new int[]{60, 60, 60}, 130, Look.Spacing.NORMAL, Look.StageEntries.CHIPS);
        assertEquals(2 * StageCardLayout.CHIP_H + 5, h);
    }

    @Test
    void rowsAreOneRowPerStage() {
        int h = StageCardLayout.stageBlockHeight(new int[]{60, 60, 60}, 400, Look.Spacing.TIGHT, Look.StageEntries.ROWS);
        assertEquals(3 * StageCardLayout.ROW_H + 2 * 3, h);
    }

    @Test
    void tilesWrapByTheirFixedWidth() {
        int perLine = (200 + 5) / (StageCardLayout.TILE_W + 5);
        int lines = (7 + perLine - 1) / perLine;
        int h = StageCardLayout.stageBlockHeight(new int[7], 200, Look.Spacing.NORMAL, Look.StageEntries.TILES);
        assertEquals(lines * StageCardLayout.TILE_H + (lines - 1) * 5, h);
    }

    @Test
    void fortySlotsWrapInsideANarrowWindow() {
        int h = StageCardLayout.itemBlockHeight(40, 150, Look.ItemEntries.SLOTS, Look.Spacing.NORMAL);
        int perLine = (150 + 2) / (StageCardLayout.SLOT + 2);
        int lines = (40 + perLine - 1) / perLine;
        assertEquals(lines * StageCardLayout.SLOT + (lines - 1) * 2, h);
    }

    @Test
    void listedItemsTakeOneRowEach() {
        assertEquals(4 * StageCardLayout.ITEM_ROW_H + 3 * 5,
                StageCardLayout.itemBlockHeight(4, 300, Look.ItemEntries.LIST, Look.Spacing.NORMAL));
    }

    @Test
    void anEmptyBlockHasNoHeight() {
        assertEquals(0, StageCardLayout.stageBlockHeight(new int[0], 200, Look.Spacing.NORMAL, Look.StageEntries.CHIPS));
        assertEquals(0, StageCardLayout.itemBlockHeight(0, 200, Look.ItemEntries.SLOTS, Look.Spacing.NORMAL));
    }

    @Test
    void aTileNeverGetsWiderThanTheCard() {
        assertEquals(40, StageCardLayout.tileWidth(40));
        assertEquals(StageCardLayout.TILE_W, StageCardLayout.tileWidth(300));
    }

    @Test
    void aLargeCreatureGetsTheLargeTile() {
        assertEquals(56, StageCardLayout.headerTile(Look.HeaderLayout.LARGE, Look.IconTile.STAGE_SHAPE,
                Look.CreatureSize.LARGE, true, false, 260));
    }

    @Test
    void withoutACreatureTheHeaderKeepsItsSize() {
        assertEquals(32, StageCardLayout.headerTile(Look.HeaderLayout.LARGE, Look.IconTile.STAGE_SHAPE,
                Look.CreatureSize.LARGE, false, false, 260));
        assertEquals(32, StageCardLayout.headerTile(Look.HeaderLayout.LARGE, Look.IconTile.STAGE_SHAPE,
                Look.CreatureSize.SMALL, true, false, 260));
    }

    @Test
    void theCompactHeaderStaysCompact() {
        assertEquals(18, StageCardLayout.headerTile(Look.HeaderLayout.COMPACT, Look.IconTile.STAGE_SHAPE,
                Look.CreatureSize.LARGE, true, false, 260));
    }

    @Test
    void noTileMeansNoCreatureEither() {
        assertEquals(0, StageCardLayout.headerTile(Look.HeaderLayout.LARGE, Look.IconTile.NONE,
                Look.CreatureSize.LARGE, true, false, 260));
        assertEquals(0, StageCardLayout.headerTile(Look.HeaderLayout.TITLE_ONLY, Look.IconTile.STAGE_SHAPE,
                Look.CreatureSize.LARGE, true, false, 260));
    }

    @Test
    void aNarrowCardLeavesRoomForTheTitle() {
        assertEquals(32, StageCardLayout.headerTile(Look.HeaderLayout.LARGE, Look.IconTile.STAGE_SHAPE,
                Look.CreatureSize.LARGE, true, false, 120));
    }

    @Test
    void anAuraGetsRoomAroundTheTile() {
        assertEquals(72, StageCardLayout.headerTile(Look.HeaderLayout.LARGE, Look.IconTile.STAGE_SHAPE,
                Look.CreatureSize.LARGE, true, true, 260));
        assertEquals(32, StageCardLayout.headerTile(Look.HeaderLayout.LARGE, Look.IconTile.STAGE_SHAPE,
                Look.CreatureSize.SMALL, true, true, 260));
    }

    @Test
    void theFrameLeavesTheBrightPartOfTheAuraVisible() {
        // the bundled auras are brightest from 0.6 of their reach outwards
        int frame = StageCardLayout.frameRadius(72, 2.0);
        assertTrue(frame <= 0.6 * StageCardLayout.auraRadius(72, 2.0, frame) * 2.0, "frame " + frame);
    }

    @Test
    void theFrameNeverGetsTiny() {
        assertEquals(22, StageCardLayout.frameRadius(72, 6.0));
        assertEquals(28, StageCardLayout.frameRadius(72, 1.1));
        assertEquals(28, StageCardLayout.frameRadius(56, 2.0));
        assertEquals(16, StageCardLayout.frameRadius(32, 2.0));
    }

    @Test
    void aHugeAuraStaysAboveTheHeaderLine() {
        for (double size : new double[]{1.0, 2.0, 2.5, 4.0, 6.0}) {
            int frame = StageCardLayout.frameRadius(72, size);
            assertTrue(StageCardLayout.auraRadius(72, size, frame) * size <= 36 + 5, "size " + size);
        }
    }
}
