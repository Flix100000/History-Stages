package net.bananemdnsa.historystages.client.editor.graph;

import net.bananemdnsa.historystages.data.graph.look.Look;

/**
 * Sizes of the stage window's entry blocks. Kept apart from the drawing so the wrapping maths,
 * the part that decides whether 40 items still fit a narrow window, can be tested on its own.
 */
public final class StageCardLayout {

    public static final int CHIP_H = 14;
    public static final int ROW_H = 11;
    public static final int TILE_W = 56;
    public static final int TILE_H = 38;
    public static final int SLOT = 18;
    public static final int GRID_SLOT = 22;
    public static final int SLOT_GAP = 2;
    public static final int ITEM_ROW_H = 18;

    private StageCardLayout() {}

    public static int gap(Look.Spacing spacing) {
        return switch (spacing) {
            case TIGHT -> 3;
            case NORMAL -> 5;
            case WIDE -> 8;
        };
    }

    /** Height of a block of stage entries; {@code chipWidths} only matter for chips. */
    public static int stageBlockHeight(int[] chipWidths, int width, Look.Spacing spacing, Look.StageEntries kind) {
        int n = chipWidths.length;
        if (n == 0) return 0;
        int gap = gap(spacing);
        return switch (kind) {
            case CHIPS -> stack(FlowLayout.lines(chipWidths, width, gap), CHIP_H, gap);
            case ROWS -> stack(n, ROW_H, gap);
            case TILES -> stack(fixedLines(n, TILE_W, width, gap), TILE_H, gap);
        };
    }

    public static int itemBlockHeight(int count, int width, Look.ItemEntries kind, Look.Spacing spacing) {
        if (count == 0) return 0;
        return switch (kind) {
            case SLOTS -> stack(fixedLines(count, SLOT, width, SLOT_GAP), SLOT, SLOT_GAP);
            case GRID -> stack(fixedLines(count, GRID_SLOT, width, SLOT_GAP), GRID_SLOT, SLOT_GAP);
            case LIST -> stack(count, ITEM_ROW_H, gap(spacing));
        };
    }

    /** A tile is cut to the card in a card narrower than one tile, so it never pokes out. */
    public static int tileWidth(int width) {
        return Math.min(TILE_W, Math.max(1, width));
    }

    /** Items of one fixed width per line, never fewer than one. */
    public static int perLine(int itemW, int width, int gap) {
        return Math.max(1, (width + gap) / (itemW + gap));
    }

    private static int fixedLines(int count, int itemW, int width, int gap) {
        int per = perLine(itemW, width, gap);
        return (count + per - 1) / per;
    }

    private static int stack(int lines, int lineH, int gap) {
        return lines == 0 ? 0 : lines * lineH + (lines - 1) * gap;
    }
}
