package net.bananemdnsa.historystages.client.editor.look;

/** Where the tiles of a setting go when all its choices are on show: one line for a few, else five to a line. */
final class TileGrid {

    static final int TILE_H = 32;
    static final int GAP = 3;
    private static final int PER_LINE = 5;

    private TileGrid() {}

    private static int perLine(int n) {
        return Math.min(n, PER_LINE);
    }

    static int lines(int n) {
        return n == 0 ? 0 : (n + perLine(n) - 1) / perLine(n);
    }

    static int height(int n) {
        return Math.max(0, lines(n) * (TILE_H + GAP) - GAP);
    }

    /** One {@code {x, y, w, h}} per tile, sharing {@code width} evenly. */
    static int[][] boxes(int n, int x, int y, int width) {
        if (n == 0) return new int[0][];
        int per = perLine(n);
        int w = (width - GAP * (per - 1)) / per;
        int[][] out = new int[n][];
        for (int i = 0; i < n; i++) {
            out[i] = new int[]{x + (i % per) * (w + GAP), y + (i / per) * (TILE_H + GAP), w, TILE_H};
        }
        return out;
    }
}
