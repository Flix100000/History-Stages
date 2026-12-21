package net.bananemdnsa.historystages.data.graph;

/** Where a background picture's texture coordinates land, and how big a background tile is. */
public final class BackgroundFit {

    private BackgroundFit() {}

    /**
     * The part of the texture shown over a view: all of it when stretching, or a centred crop
     * that keeps the picture's aspect when covering. {@code {u0, v0, u1, v1}}.
     */
    public static float[] uv(float viewW, float viewH, int texW, int texH, boolean cover) {
        if (!cover || viewW <= 0 || viewH <= 0 || texW <= 0 || texH <= 0) return new float[]{0, 0, 1, 1};
        float viewAspect = viewW / viewH;
        float texAspect = texW / (float) texH;
        if (viewAspect > texAspect) {
            // View wider than the picture: use the full width, crop top and bottom.
            float shown = texAspect / viewAspect;
            float m = (1f - shown) / 2f;
            return new float[]{0, m, 1, 1 - m};
        }
        float shown = viewAspect / texAspect;
        float m = (1f - shown) / 2f;
        return new float[]{m, 0, 1 - m, 1};
    }

    /** On-screen size of one tile: the grid cell when {@code tileSize} is 0, else that many pixels, both zoomed. */
    public static float tile(float cellPx, int tileSize, float zoom) {
        return (tileSize <= 0 ? cellPx : tileSize) * zoom;
    }
}
