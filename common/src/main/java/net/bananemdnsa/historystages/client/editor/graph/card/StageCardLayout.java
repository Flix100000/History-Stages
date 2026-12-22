package net.bananemdnsa.historystages.client.editor.graph.card;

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

    /** Side of the header's icon tile, and of the one that shows a creature at full size. */
    public static final int LARGE_TILE = 32;
    public static final int CREATURE_TILE = 56;
    /** As {@link #CREATURE_TILE}, with room for the stage's aura around the frame. */
    public static final int AURA_TILE = 72;
    private static final int MIN_AURA_FRAME = 22;
    public static final int COMPACT_TILE = 18;
    /** Below this card width a creature tile would leave nothing of the title. */
    private static final int CREATURE_MIN_WIDTH = 160;
    /** How far an aura may reach past its tile: up to the line below the header. */
    private static final int AURA_REACH = 5;

    private StageCardLayout() {}

    /** Side of the header's icon tile, 0 for none. */
    public static int headerTile(Look.HeaderLayout layout, Look.IconTile tile, Look.CreatureSize creature,
                                 boolean hasCreature, boolean hasAura, int width) {
        if (tile == Look.IconTile.NONE) return 0;
        return switch (layout) {
            case TITLE_ONLY -> 0;
            case COMPACT -> COMPACT_TILE;
            case LARGE -> hasCreature && creature == Look.CreatureSize.LARGE && width >= CREATURE_MIN_WIDTH
                    ? hasAura ? AURA_TILE : CREATURE_TILE
                    : LARGE_TILE;
        };
    }

    /**
     * Radius of the frame inside its tile. Where the tile has room for an aura the frame gives
     * way, so the two keep about the proportion they have on the map.
     */
    public static int frameRadius(int tile, double auraSize) {
        if (tile != AURA_TILE) return tile / 2;
        int beside = (int) Math.floor((tile / 2 + AURA_REACH) / Math.max(1.0, auraSize));
        return Math.max(MIN_AURA_FRAME, Math.min(CREATURE_TILE / 2, beside));
    }

    /** The radius to draw an aura of {@code auraSize} radii with, so it stays inside the card. */
    public static int auraRadius(int tile, double auraSize, int frameRadius) {
        return auraSize <= 0 ? frameRadius
                : Math.min(frameRadius, (int) Math.floor((tile / 2 + AURA_REACH) / auraSize));
    }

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
