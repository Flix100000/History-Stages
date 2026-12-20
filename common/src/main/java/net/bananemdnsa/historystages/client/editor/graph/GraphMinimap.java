package net.bananemdnsa.historystages.client.editor.graph;

import net.bananemdnsa.historystages.data.graph.look.ViewLook;
import net.minecraft.client.gui.GuiGraphics;

/**
 * A small overview of the whole map in one corner of the canvas: every stage as a dot in its
 * state colour, the visible area as a frame. Clicking or dragging inside it moves the camera there.
 *
 * <p>Whether it shows comes from {@code [look.view] minimap}; the M key overrides that for as
 * long as the graph stays open.
 */
final class GraphMinimap {

    /** Distance from the canvas corner. */
    private static final int MARGIN = 6;
    /** Room between the frame and the outermost dots. */
    private static final int PAD = 4;
    private static final int BACKGROUND = 0xD0101012;
    /** Above the item icons, which renderItem draws at a raised z. */
    private static final float Z = 400f;
    /** Long-lived like the renderer's batches: it keeps its buffer memory between frames. */
    private static final QuadBatch DOTS = new QuadBatch();

    private final GraphCamera camera;
    private final GraphRenderer renderer;
    /** Null while the look decides; set by the M key. */
    private Boolean override;
    private boolean dragging;

    // Placement of the last drawn frame, for hit testing.
    private boolean visible;
    private int boxX, boxY, boxW, boxH;
    private float originX, originY, minGX, minGY, scale;

    GraphMinimap(GraphCamera camera, GraphRenderer renderer) {
        this.camera = camera;
        this.renderer = renderer;
    }

    void toggle(ViewLook look) {
        override = !shown(look);
    }

    boolean shown(ViewLook look) {
        return override != null ? override : look.minimap();
    }

    void render(GuiGraphics g, StageGraphModel model, ViewLook look) {
        visible = false;
        if (!shown(look) || model == null || model.nodes().isEmpty()) return;

        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        for (StageGraphModel.Node node : model.nodes().values()) {
            minX = Math.min(minX, node.pos().x());
            maxX = Math.max(maxX, node.pos().x());
            minY = Math.min(minY, node.pos().y());
            maxY = Math.max(maxY, node.pos().y());
        }
        // Half a cell around the outermost stages, so their dots do not sit on the frame.
        minGX = minX - 0.5f;
        minGY = minY - 0.5f;
        float spanX = maxX - minX + 1f;
        float spanY = maxY - minY + 1f;

        int left = camera.viewX();
        int right = Math.min(camera.viewX() + camera.viewW(), camera.clipRight());
        int top = camera.viewY();
        int bottom = camera.viewY() + camera.viewH();
        int roomW = right - left - 2 * MARGIN;
        int roomH = bottom - top - 2 * MARGIN;
        int w = Math.min(look.minimapSize(), roomW);
        if (w < 30 || roomH < 30) return;
        // The height follows the map's shape, within reason: a long chain would otherwise give a
        // sliver, a tall column a tower.
        float fit = (w - 2f * PAD) / spanX;
        int h = Math.round(spanY * fit) + 2 * PAD;
        h = Math.max(Math.round(w * 0.35f), Math.min(Math.min(Math.round(w * 1.2f), roomH), h));
        scale = Math.min((w - 2f * PAD) / spanX, (h - 2f * PAD) / spanY);

        boolean rightSide = switch (look.minimapCorner()) {
            case TOP_RIGHT, BOTTOM_RIGHT -> true;
            default -> false;
        };
        boolean bottomSide = switch (look.minimapCorner()) {
            case BOTTOM_LEFT, BOTTOM_RIGHT -> true;
            default -> false;
        };
        boxW = w;
        boxH = h;
        boxX = rightSide ? right - MARGIN - w : left + MARGIN;
        boxY = bottomSide ? bottom - MARGIN - h : top + MARGIN;
        // Content centred in the box when the shape clamp left room on one axis.
        originX = boxX + (w - spanX * scale) / 2f;
        originY = boxY + (h - spanY * scale) / 2f;
        visible = true;

        g.pose().pushPose();
        g.pose().translate(0, 0, Z);
        int border = 0xFF000000 | look.borderColor();
        g.fill(boxX, boxY, boxX + w, boxY + h, BACKGROUND);
        g.fill(boxX, boxY, boxX + w, boxY + 1, border);
        g.fill(boxX, boxY + h - 1, boxX + w, boxY + h, border);
        g.fill(boxX, boxY, boxX + 1, boxY + h, border);
        g.fill(boxX + w - 1, boxY, boxX + w, boxY + h, border);

        g.enableScissor(boxX + 1, boxY + 1, boxX + w - 1, boxY + h - 1);
        int dot = Math.max(2, Math.min(5, Math.round(scale * 0.45f)));
        // One draw for all dots: a g.fill each would be a draw call per stage.
        g.flush(); // the background first, so the dots land on top of it
        org.joml.Matrix4f matrix = g.pose().last().pose();
        net.minecraft.resources.ResourceLocation solid = NodeTextures.rect();
        for (StageGraphModel.Node node : model.nodes().values()) {
            int px = Math.round(originX + (node.pos().x() - minGX) * scale) - dot / 2;
            int py = Math.round(originY + (node.pos().y() - minGY) * scale) - dot / 2;
            DOTS.rect(solid, matrix, px, py, px + dot, py + dot, renderer.minimapColor(node));
        }
        DOTS.flush();

        // The part of the map the canvas shows right now.
        float unit = camera.cellSize() * camera.zoom();
        float gx0 = (left - camera.panX()) / unit, gx1 = (right - camera.panX()) / unit;
        float gy0 = (top - camera.panY()) / unit, gy1 = (bottom - camera.panY()) / unit;
        int fx0 = Math.max(boxX, Math.round(toBoxX(gx0)));
        int fx1 = Math.min(boxX + w, Math.round(toBoxX(gx1)));
        int fy0 = Math.max(boxY, Math.round(toBoxY(gy0)));
        int fy1 = Math.min(boxY + h, Math.round(toBoxY(gy1)));
        if (fx1 > fx0 && fy1 > fy0) {
            int accent = 0xFF000000 | look.accent();
            g.fill(fx0, fy0, fx1, fy0 + 1, accent);
            g.fill(fx0, fy1 - 1, fx1, fy1, accent);
            g.fill(fx0, fy0, fx0 + 1, fy1, accent);
            g.fill(fx1 - 1, fy0, fx1, fy1, accent);
        }
        g.disableScissor();
        g.pose().popPose();
    }

    private float toBoxX(float gx) {
        return originX + (gx - minGX) * scale;
    }

    private float toBoxY(float gy) {
        return originY + (gy - minGY) * scale;
    }

    /** Whether the point lies on the minimap drawn last frame. */
    boolean contains(double mx, double my) {
        return visible && mx >= boxX && mx < boxX + boxW && my >= boxY && my < boxY + boxH;
    }

    boolean mouseClicked(double mx, double my, int button, StageGraphModel model) {
        if (button != 0 || !contains(mx, my)) return false;
        dragging = true;
        jump(mx, my, model);
        return true;
    }

    boolean mouseDragged(double mx, double my, StageGraphModel model) {
        if (!dragging) return false;
        jump(mx, my, model);
        return true;
    }

    boolean mouseReleased() {
        if (!dragging) return false;
        dragging = false;
        return true;
    }

    private void jump(double mx, double my, StageGraphModel model) {
        if (scale <= 0f) return;
        float gx = minGX + (float) (mx - originX) / scale;
        float gy = minGY + (float) (my - originY) / scale;
        camera.centerOnGrid(gx, gy, model);
    }
}
