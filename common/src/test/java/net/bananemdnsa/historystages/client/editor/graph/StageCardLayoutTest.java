package net.bananemdnsa.historystages.client.editor.graph;

import net.bananemdnsa.historystages.data.graph.look.Look;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
}
