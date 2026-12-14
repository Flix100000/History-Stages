package net.bananemdnsa.historystages.client.editor.graph;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * Drawing helpers for the graph's outline-ring node shapes. Each shape is rendered from a
 * smooth runtime texture (see {@link NodeTextures}): the {@code border} colour fills the
 * full shape, then the {@code fill} colour is drawn slightly smaller, leaving a clean
 * coloured ring of width {@code bw} around a solid interior. Public signatures are kept so
 * call sites in the graph screen and legend are unchanged.
 */
public final class NodeShapes {

    private NodeShapes() {}

    /**
     * Draws whichever shape {@code shape} names, falling back to {@link #rect} for an unknown
     * one. The single place that maps a style's shape name onto a draw call, so the graph canvas
     * and the editor's style preview cannot end up drawing different things.
     */
    public static void draw(GuiGraphicsExtractor g, String shape, int cx, int cy, int r,
                            int fill, int border, int bw) {
        // Nothing but the icon, which the caller draws on top either way.
        if ("NONE".equals(shape)) return;
        ring(g, texture(shape), cx, cy, r, fill, border, bw);
    }

    /**
     * For previews, swatches and the legend: like {@link #draw}, but an icon-only stage shows as
     * a hollow ring in its border colour, so picking "None" does not leave an empty box.
     */
    public static void drawPreview(GuiGraphicsExtractor g, String shape, int cx, int cy, int r,
                                   int fill, int border, int bw) {
        if ("NONE".equals(shape)) {
            draw(g, NodeShapeGeometry.standInShape(shape), cx, cy, r, 0xFF1A1A1A, border, Math.max(1, bw));
            return;
        }
        draw(g, shape, cx, cy, r, fill, border, bw);
    }

    /**
     * The shape filled with one colour and nothing else, for a stage's shadow. {@link #draw} would
     * lay the fill over the border, which doubles a translucent colour inside the shape.
     */
    static void silhouette(GuiGraphicsExtractor g, String shape, int cx, int cy, int r, int color) {
        if ("NONE".equals(shape) || r <= 0) return;
        box(g, texture(shape), cx - r, cy - r, r * 2, r * 2, color);
    }

    private static Identifier texture(String shape) {
        return switch (shape) {
            case "CIRCLE" -> NodeTextures.circle();
            case "DIAMOND" -> NodeTextures.diamond();
            case "HEXAGON" -> NodeTextures.hexagon();
            case "ROUNDED" -> NodeTextures.rounded();
            case "OCTAGON" -> NodeTextures.octagon();
            case "PENTAGON" -> NodeTextures.pentagon();
            case "SHIELD" -> NodeTextures.shield();
            case "STAR" -> NodeTextures.star();
            default -> NodeTextures.rect(); // RECT, or anything unknown
        };
    }

    /** Small status-tick badge in the node's bottom-right corner. */
    public static void checkmark(GuiGraphicsExtractor g, int cx, int cy, int r, int badgeColor) {
        int br = NodeShapeGeometry.badgeRadius(r);
        if (br == 0) return;
        int bx = cx + r - br / 2;
        int by = cy + r - br / 2;
        badgeDisc(g, bx, by, br, badgeColor);

        // One generated glyph, like every other shape on this canvas. Stroking it at render time
        // meant either a bare corner where the arms meet, or a round cap patching that corner
        // that is wider than the stroke itself — the tick was the only thing here still being
        // drawn by hand instead of blitted, and it looked like it.
        int glyph = Math.max(3, Math.round(br * 1.6f));
        box(g, NodeTextures.check(), bx - glyph / 2, by - glyph / 2, glyph, glyph, 0xFFFFFFFF);
    }

    /**
     * The status badge a style's {@code checkmark} switch turns on: a tick in general, the
     * no-entry sign for a blocked stage. One switch, so the node style screens need no second one.
     */
    public static void statusBadge(GuiGraphicsExtractor g, net.bananemdnsa.historystages.data.graph.NodeState state,
                                   int cx, int cy, int r, int badgeColor) {
        if (state == net.bananemdnsa.historystages.data.graph.NodeState.BLOCKED) {
            blockedBadge(g, cx, cy, r);
        } else {
            checkmark(g, cx, cy, r, badgeColor);
        }
    }

    /**
     * The "blocked" badge: a red disc with a white bar, top right, where the tick sits bottom
     * right. Drawn from shapes rather than a font glyph, which the default font may not have.
     */
    public static void blockedBadge(GuiGraphicsExtractor g, int cx, int cy, int r) {
        int br = NodeShapeGeometry.badgeRadius(r);
        if (br == 0) return;
        int bx = cx + r - br / 2;
        int by = cy - r + br / 2;
        badgeDisc(g, bx, by, br, 0xFFCC2222);
        int half = Math.max(2, Math.round(br * 0.55f));
        int barH = Math.max(1, Math.round(br * 0.28f));
        g.fill(bx - half, by - barH / 2 - barH % 2 + 1, bx + half, by + barH / 2 + 1, 0xFFFFFFFF);
    }

    /** Half-transparent black: darkens whatever canvas lies under the badge instead of covering it. */
    private static final int BADGE_SHADOW_COLOR = 0x73000000;

    /** A badge's disc on a soft shadow, which suits every canvas background. */
    private static void badgeDisc(GuiGraphicsExtractor g, int bx, int by, int br, int color) {
        int off = NodeShapeGeometry.badgeShadowOffset(br);
        box(g, NodeTextures.circle(), bx - br + off, by - br + off, br * 2 + 1, br * 2 + 1, BADGE_SHADOW_COLOR);
        box(g, NodeTextures.circle(), bx - br, by - br, br * 2, br * 2, color);
    }

    public static void circle(GuiGraphicsExtractor g, int cx, int cy, int r, int fill, int border, int bw) {
        ring(g, NodeTextures.circle(), cx, cy, r, fill, border, bw);
    }

    public static void diamond(GuiGraphicsExtractor g, int cx, int cy, int r, int fill, int border, int bw) {
        ring(g, NodeTextures.diamond(), cx, cy, r, fill, border, bw);
    }

    public static void hexagon(GuiGraphicsExtractor g, int cx, int cy, int r, int fill, int border, int bw) {
        ring(g, NodeTextures.hexagon(), cx, cy, r, fill, border, bw);
    }

    public static void rect(GuiGraphicsExtractor g, int cx, int cy, int r, int fill, int border, int bw) {
        ring(g, NodeTextures.rect(), cx, cy, r, fill, border, bw);
    }

    /**
     * The corner radius is baked into {@link NodeTextures#rounded()} at a fixed relative value
     * (0.18 of the texture's side) and cannot change per draw call — a texture generated once
     * cannot change shape at runtime. The config's {@code cornerRadius} therefore does NOT scale
     * the corner geometry; only {@code r} (the drawn size of the whole shape) is under caller
     * control here.
     */
    public static void rounded(GuiGraphicsExtractor g, int cx, int cy, int r, int fill, int border, int bw) {
        ring(g, NodeTextures.rounded(), cx, cy, r, fill, border, bw);
    }

    private static void ring(GuiGraphicsExtractor g, Identifier tex, int cx, int cy, int r,
                             int fill, int border, int bw) {
        if (r <= 0) return;
        box(g, tex, cx - r, cy - r, r * 2, r * 2, border);
        int inner = r - Math.max(1, bw);
        if (inner > 0) box(g, tex, cx - inner, cy - inner, inner * 2, inner * 2, fill);
    }

    /** The whole of {@code tex} in a {@code w x h} box at (x,y), tinted {@code color}. */
    private static void box(GuiGraphicsExtractor g, Identifier tex, int x, int y, int w, int h, int color) {
        NodeTextures.blit(g, tex, x, y, w, h, NodeTextures.SIZE, NodeTextures.SIZE, color);
    }
}
