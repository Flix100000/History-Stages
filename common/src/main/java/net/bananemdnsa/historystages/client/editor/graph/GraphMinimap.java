package net.bananemdnsa.historystages.client.editor.graph;

import net.bananemdnsa.historystages.GraphConfig;
import net.bananemdnsa.historystages.client.editor.anim.Anim;
import net.bananemdnsa.historystages.client.editor.anim.Ease;
import net.bananemdnsa.historystages.client.editor.anim.Timing;
import net.bananemdnsa.historystages.data.graph.GraphStageData;
import net.bananemdnsa.historystages.data.graph.ResolvedStyle;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.bananemdnsa.historystages.data.graph.look.ViewLook;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.TreeMap;

/**
 * An overview of the whole map in one corner of the canvas, drawn as a panel like the legend:
 * the same box, border, corners and shadow from the look, a header that folds it away, the
 * number of stages and a button that fits the whole map into view.
 *
 * <p>The map shows the group bands, every line thin and every stage as a dot in its border
 * colour. What the canvas shows right now stays bright inside an accent frame, the rest is
 * darkened. A stage under the mouse gets a ring and its name; clicking or dragging moves the
 * camera there.
 *
 * <p>Whether it shows comes from {@code [look.view] minimap}; the M key overrides that for as
 * long as the graph stays open.
 */
final class GraphMinimap {

    /** Distance from the canvas corner, the same as the legend's. */
    private static final int MARGIN = 4;
    /** Room between the panel edge and the outermost dots. */
    private static final int PAD = 6;
    private static final int HEADER_H = 15;
    private static final int HEADER_BG = 0x18FFFFFF;
    private static final int HEADER_BG_HOVER = 0x28FFFFFF;
    /** Laid over the box colour so the map reads as an inset area under the header. */
    private static final int BODY_SHADE = 0x50000000;
    private static final int FREE_BODY = 0xB0000000;
    private static final int OUTSIDE_DIM = 0x78000000;
    private static final int DOT_OUTLINE = 0xFF0B0B0C;
    private static final int BAND_ALPHA = 0x48;
    private static final int FIT_W = 11;
    private static final int FIT_H = 8;
    /** Above the item icons, which renderItem draws at a raised z. */
    private static final float Z = 400f;

    /** Long-lived like the renderer's batches: they keep their buffer memory between frames. */
    private static final QuadBatch LINES = new QuadBatch();
    private static final QuadBatch DOTS = new QuadBatch();

    private final GraphCamera camera;
    private final GraphRenderer renderer;
    /** Null while the look decides; set by the M key. */
    private Boolean override;
    private boolean expanded = true;
    private final Anim reveal = new Anim(1f);
    private boolean dragging;
    /** Screen box of the legend as last drawn, kept clear of; null when there is none. */
    private int[] avoid;

    // Placement of the last drawn panel, for hit testing.
    private boolean visible;
    private int panelX, panelY, panelW, panelH;
    private int headerY;
    private int bodyY, bodyH;
    private int fitX, fitY;
    private float originX, originY, minGX, minGY, scale;

    GraphMinimap(GraphCamera camera, GraphRenderer renderer) {
        this.camera = camera;
        this.renderer = renderer;
    }

    void toggle(ViewLook look) {
        override = !shown(look);
    }

    /** Off whatever the look says, for a canvas too small to share with it. */
    void hide() {
        override = false;
    }

    boolean shown(ViewLook look) {
        return override != null ? override : look.minimap();
    }

    /** The legend's box as last drawn ({x, y, w, h}), or null; the panel moves out of its way. */
    void avoid(int[] box) {
        this.avoid = box;
    }

    void render(GuiGraphics g, Font font, StageGraphModel model, ViewLook look, int mouseX, int mouseY) {
        visible = false;
        if (!shown(look) || model == null || model.nodes().isEmpty()) return;

        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        for (StageGraphModel.Node node : model.nodes().values()) {
            minX = Math.min(minX, node.pos().x());
            maxX = Math.max(maxX, node.pos().x());
            minY = Math.min(minY, node.pos().y());
            maxY = Math.max(maxY, node.pos().y());
        }
        // Half a cell around the outermost stages, so their dots do not sit on the edge.
        minGX = minX - 0.5f;
        minGY = minY - 0.5f;
        float spanX = maxX - minX + 1f;
        float spanY = maxY - minY + 1f;

        int left = camera.viewX();
        int right = Math.min(camera.viewX() + camera.viewW(), camera.clipRight());
        int top = camera.viewY();
        int bottom = camera.viewY() + camera.viewH();
        int roomW = right - left - 2 * MARGIN;
        int roomH = bottom - top - 2 * MARGIN - HEADER_H;
        int w = Math.min(look.minimapSize(), roomW);
        if (w < 40 || roomH < 30) return;
        // The height follows the map's shape, within reason: a long chain would otherwise give a
        // sliver, a tall column a tower.
        float fit = (w - 2f * PAD) / spanX;
        int fullBody = Math.round(spanY * fit) + 2 * PAD;
        fullBody = Math.max(Math.round(w * 0.35f), Math.min(Math.min(Math.round(w * 1.2f), roomH), fullBody));

        boolean animate = GraphConfig.GRAPH.animations.get();
        float t = animate ? Ease.outCubic(reveal.ramp(expanded, Timing.REVEAL_MS, Timing.REVEAL_MS))
                : (expanded ? 1f : 0f);
        int body = Math.round(fullBody * t);

        boolean rightSide = switch (look.minimapCorner()) {
            case TOP_RIGHT, BOTTOM_RIGHT -> true;
            default -> false;
        };
        boolean atTop = switch (look.minimapCorner()) {
            case TOP_LEFT, TOP_RIGHT -> true;
            default -> false;
        };
        panelW = w;
        panelH = HEADER_H + body;
        panelX = rightSide ? right - MARGIN - w : left + MARGIN;
        panelY = atTop ? top + MARGIN : bottom - MARGIN - panelH;
        // Sharing a corner with the legend: stack beside it instead of on top of it.
        if (avoid != null && overlaps(avoid)) {
            panelY = atTop ? avoid[1] + avoid[3] + MARGIN : avoid[1] - MARGIN - panelH;
        }
        // Like the legend, the header sits on the edge the panel hangs from.
        headerY = atTop ? panelY : panelY + body;
        bodyY = atTop ? panelY + HEADER_H : panelY;
        bodyH = body;

        scale = Math.min((w - 2f * PAD) / spanX, (fullBody - 2f * PAD) / spanY);
        // Content centred in the full body; while it unfolds the scissor reveals it.
        int fullBodyY = atTop ? bodyY : headerY - fullBody;
        originX = panelX + (w - spanX * scale) / 2f;
        originY = fullBodyY + (fullBody - spanY * scale) / 2f;
        visible = true;

        boolean free = look.legendBox() == Look.LegendBox.FREE;
        int accent = 0xFF000000 | look.accent();

        g.pose().pushPose();
        g.pose().translate(0, 0, Z);
        if (!free) {
            LookPainter.box(g, panelX, panelY, panelW, panelH, 0xFF000000 | look.boxColor(),
                    look.borderKind(), look.borderColor(), 1, look.corners(), look.shadow());
        }

        if (body > 1) {
            g.fill(panelX + 1, bodyY, panelX + panelW - 1, bodyY + body, free ? FREE_BODY : BODY_SHADE);
            g.enableScissor(panelX + 1, bodyY, panelX + panelW - 1, bodyY + body);
            renderMap(g, font, model, look, mouseX, mouseY);
            g.disableScissor();
        }

        renderHeader(g, font, model, look, mouseX, mouseY, atTop, body, free, accent);
        g.pose().popPose();
    }

    private boolean overlaps(int[] box) {
        return panelX < box[0] + box[2] && box[0] < panelX + panelW
                && panelY < box[1] + box[3] && box[1] < panelY + panelH;
    }

    private void renderHeader(GuiGraphics g, Font font, StageGraphModel model, ViewLook look,
                              int mouseX, int mouseY, boolean atTop, int body, boolean free, int accent) {
        boolean overHeader = inside(mouseX, mouseY, panelX, headerY, panelW, HEADER_H);
        if (!free) {
            int inset = look.corners() == Look.Corners.BEVELED ? 1 : 0;
            g.fill(panelX + 1 + inset, headerY + 1, panelX + panelW - 1 - inset, headerY + HEADER_H - 1,
                    overHeader ? HEADER_BG_HOVER : HEADER_BG);
            int lineY = atTop ? headerY + HEADER_H - 1 : headerY;
            if (body > 1) g.fill(panelX + 1, lineY, panelX + panelW - 1, lineY + 1, accent);
        } else if (overHeader) {
            g.fill(panelX, headerY, panelX + panelW, headerY + HEADER_H, 0x30000000);
        }

        fitX = panelX + panelW - 5 - FIT_W;
        fitY = headerY + (HEADER_H - FIT_H) / 2;
        boolean overFit = inside(mouseX, mouseY, fitX - 2, headerY, FIT_W + 4, HEADER_H);
        int iconColor = 0xFF000000 | (overFit ? look.accent() : look.textColor());
        g.fill(fitX, fitY, fitX + FIT_W, fitY + 1, iconColor);
        g.fill(fitX, fitY + FIT_H - 1, fitX + FIT_W, fitY + FIT_H, iconColor);
        g.fill(fitX, fitY, fitX + 1, fitY + FIT_H, iconColor);
        g.fill(fitX + FIT_W - 1, fitY, fitX + FIT_W, fitY + FIT_H, iconColor);
        g.fill(fitX + 3, fitY + 2, fitX + FIT_W - 3, fitY + FIT_H - 2, iconColor);

        String title = (expanded ? "▼ " : "▶ ") + Component.translatable("editor.historystages.graph.minimap.title").getString();
        String count = Component.translatable("editor.historystages.graph.minimap.count", model.nodes().size()).getString();
        int textY = headerY + 4;
        g.drawString(font, title, panelX + 5, textY, accent, free);
        int countX = fitX - 4 - font.width(count);
        // Dropped rather than drawn over the title when the panel is narrow.
        if (countX >= panelX + 5 + font.width(title) + 3) {
            g.drawString(font, count, countX, textY, 0xFF000000 | look.dimColor(), free);
        }
        if (overFit) {
            g.renderTooltip(font, Component.translatable("editor.historystages.graph.minimap.fit"), mouseX, mouseY);
        }
    }

    private void renderMap(GuiGraphics g, Font font, StageGraphModel model, ViewLook look, int mouseX, int mouseY) {
        int bx0 = panelX + 1, bx1 = panelX + panelW - 1;
        int by0 = bodyY, by1 = bodyY + bodyH;

        // Group bands, one per group across the whole width, like the canvas draws them.
        Map<String, float[]> rows = new TreeMap<>();
        for (Map.Entry<String, StageGraphModel.Node> e : model.nodes().entrySet()) {
            String group = renderer.groupOf(e.getKey());
            if (group == null) continue;
            int y = e.getValue().pos().y();
            float[] r = rows.computeIfAbsent(group, k -> new float[]{y, y});
            r[0] = Math.min(r[0], y);
            r[1] = Math.max(r[1], y);
        }
        if (!rows.isEmpty()) {
            var groups = GraphStageData.get().groups();
            for (Map.Entry<String, float[]> e : rows.entrySet()) {
                var group = groups.get(e.getKey());
                if (group == null || group.color == null) continue;
                int color = ResolvedStyle.parseColor(group.color, -1);
                if (color == -1) continue;
                int t = Math.round(toBoxY(e.getValue()[0] - 0.5f));
                int b = Math.round(toBoxY(e.getValue()[1] + 0.5f));
                g.fill(bx0, t, bx1, b, (BAND_ALPHA << 24) | (color & 0xFFFFFF));
                g.fill(bx0, t, bx0 + 2, b, 0xE0000000 | (color & 0xFFFFFF));
            }
        }
        g.flush(); // bands first, so the lines and dots land on top

        Matrix4f matrix = g.pose().last().pose();
        GraphStageData.Snapshot data = GraphStageData.get();
        GraphConfig.Graph cfg = GraphConfig.GRAPH;
        int met = 0xC0000000 | (ResolvedStyle.parseColor(cfg.edgeColorMet.get(), 0x44CC99) & 0xFFFFFF);
        int open = 0x80000000 | (ResolvedStyle.parseColor(cfg.edgeColorOpen.get(), 0x999999) & 0xFFFFFF);
        float thickness = Math.max(1f, Math.min(1.6f, scale * 0.12f));
        for (StageGraphModel.Edge edge : model.edges()) {
            StageGraphModel.Node from = model.nodes().get(edge.fromKey());
            StageGraphModel.Node to = model.nodes().get(edge.toKey());
            if (from == null || to == null) continue;
            if (data.isEdgeHidden(edge.fromKey(), to.stageId(), to.individual())) continue;
            line(matrix, dotX(from), dotY(from), dotX(to), dotY(to), thickness, edge.satisfied() ? met : open);
        }
        LINES.flush();

        float r = Math.max(1.5f, Math.min(3.5f, scale * 0.28f));
        StageGraphModel.Node hovered = dragging ? null : nodeAt(model, mouseX, mouseY, r + 3f);
        for (StageGraphModel.Node node : model.nodes().values()) {
            float x = dotX(node), y = dotY(node);
            if (node == hovered) dot(matrix, x, y, r + 2.5f, 0xFFFFFFFF);
            dot(matrix, x, y, r + 1f, DOT_OUTLINE);
            dot(matrix, x, y, r, renderer.minimapColor(node));
        }
        DOTS.flush();

        // What the canvas shows right now: bright inside the frame, darkened around it.
        float unit = camera.cellSize() * camera.zoom();
        int cl = camera.viewX();
        int cr = Math.min(camera.viewX() + camera.viewW(), camera.clipRight());
        int ct = camera.viewY();
        int cb = camera.viewY() + camera.viewH();
        int fx0 = clamp(Math.round(toBoxX((cl - camera.panX()) / unit)), bx0, bx1);
        int fx1 = clamp(Math.round(toBoxX((cr - camera.panX()) / unit)), bx0, bx1);
        int fy0 = clamp(Math.round(toBoxY((ct - camera.panY()) / unit)), by0, by1);
        int fy1 = clamp(Math.round(toBoxY((cb - camera.panY()) / unit)), by0, by1);
        if (fx1 > fx0 && fy1 > fy0) {
            g.fill(bx0, by0, bx1, fy0, OUTSIDE_DIM);
            g.fill(bx0, fy1, bx1, by1, OUTSIDE_DIM);
            g.fill(bx0, fy0, fx0, fy1, OUTSIDE_DIM);
            g.fill(fx1, fy0, bx1, fy1, OUTSIDE_DIM);
            int accent = 0xFF000000 | look.accent();
            g.fill(fx0, fy0, fx1, fy0 + 1, accent);
            g.fill(fx0, fy1 - 1, fx1, fy1, accent);
            g.fill(fx0, fy0, fx0 + 1, fy1, accent);
            g.fill(fx1 - 1, fy0, fx1, fy1, accent);
        } else {
            // The view is somewhere off the map entirely: the whole map is outside it.
            g.fill(bx0, by0, bx1, by1, OUTSIDE_DIM);
        }

        if (hovered != null) nameTag(g, font, look, hovered, r, bx0, bx1, by0);
    }

    /** The stage's name above its dot, kept inside the panel. */
    private void nameTag(GuiGraphics g, Font font, ViewLook look, StageGraphModel.Node node, float r,
                         int bx0, int bx1, int by0) {
        String name = node.label();
        if (name == null || name.isEmpty()) return;
        int tw = font.width(name) + 6;
        int th = font.lineHeight + 3;
        int x = Math.round(dotX(node)) - tw / 2;
        x = Math.max(bx0 + 1, Math.min(bx1 - 1 - tw, x));
        int y = Math.round(dotY(node) - r) - 4 - th;
        if (y < by0 + 1) y = Math.round(dotY(node) + r) + 4;
        int border = renderer.minimapColor(node);
        g.fill(x, y, x + tw, y + th, 0xF00B0B0C);
        g.fill(x, y, x + tw, y + 1, border);
        g.fill(x, y + th - 1, x + tw, y + th, border);
        g.fill(x, y, x + 1, y + th, border);
        g.fill(x + tw - 1, y, x + tw, y + th, border);
        g.drawString(font, name, x + 3, y + 2, 0xFF000000 | look.textColor(), false);
    }

    private StageGraphModel.Node nodeAt(StageGraphModel model, int mx, int my, float reach) {
        if (!inside(mx, my, panelX, bodyY, panelW, bodyH)) return null;
        StageGraphModel.Node best = null;
        float bestD = reach * reach;
        for (StageGraphModel.Node node : model.nodes().values()) {
            float dx = dotX(node) - mx, dy = dotY(node) - my;
            float d = dx * dx + dy * dy;
            if (d <= bestD) {
                bestD = d;
                best = node;
            }
        }
        return best;
    }

    private static void dot(Matrix4f matrix, float x, float y, float r, int color) {
        DOTS.rect(NodeTextures.circle(), matrix, x - r, y - r, x + r, y + r, color);
    }

    private static void line(Matrix4f matrix, float x1, float y1, float x2, float y2, float h, int color) {
        float dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.5f) return;
        float nx = -dy / len * h / 2f, ny = dx / len * h / 2f;
        LINES.quad(NodeTextures.line(), matrix,
                x1 + nx, y1 + ny, x2 + nx, y2 + ny, x2 - nx, y2 - ny, x1 - nx, y1 - ny, color);
    }

    private float dotX(StageGraphModel.Node node) {
        return toBoxX(node.pos().x());
    }

    private float dotY(StageGraphModel.Node node) {
        return toBoxY(node.pos().y());
    }

    private float toBoxX(float gx) {
        return originX + (gx - minGX) * scale;
    }

    private float toBoxY(float gy) {
        return originY + (gy - minGY) * scale;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Whether the point lies on the panel drawn last frame, header included. */
    boolean contains(double mx, double my) {
        return visible && inside(mx, my, panelX, panelY, panelW, panelH);
    }

    boolean mouseClicked(double mx, double my, int button, StageGraphModel model) {
        if (button != 0 || !contains(mx, my)) return false;
        if (inside(mx, my, panelX, headerY, panelW, HEADER_H)) {
            if (inside(mx, my, fitX - 2, headerY, FIT_W + 4, HEADER_H)) {
                camera.fitToContent(model);
            } else {
                expanded = !expanded;
            }
            return true;
        }
        if (expanded && bodyH > 0) {
            dragging = true;
            jump(mx, my, model);
        }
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
