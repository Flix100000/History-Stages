package net.bananemdnsa.historystages.client.editor.graph;

import net.bananemdnsa.historystages.data.graph.GraphPos;
import net.bananemdnsa.historystages.data.graph.NodeState;
import net.bananemdnsa.historystages.data.graph.look.BaseLook;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.bananemdnsa.historystages.data.graph.look.ViewLook;
import net.bananemdnsa.historystages.data.graph.look.WindowLook;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The look editors' right-hand side: a small made-up map drawn by the real canvas, sidebar and
 * legend, or the stage card drawn by the real card renderer. Same drawing code as in game, so a
 * preview that disagrees with the game would be a bug in that code, not a second copy of it.
 */
public final class LookPreview {

    private static final int BAR_H = 18;
    private static final int SAMPLE_BUTTON_W = 46;

    private final StageGraphModel model = sampleModel();
    private GraphCanvas canvas;
    private GraphSidebar sidebar;
    private GraphLegend legend;
    private StageCardRenderer card;
    private final StageCardContent sample = StageCardContent.sample();
    private int fitW = -1;
    private int fitH = -1;

    /** Stone, copper and iron age, then steel and machines: every lock state shows once. */
    private static StageGraphModel sampleModel() {
        Map<String, StageGraphModel.Node> nodes = new LinkedHashMap<>();
        node(nodes, "a", 0, 0, NodeState.UNLOCKED, "editor.historystages.look.sample.stage_a");
        node(nodes, "b", 1, 0, NodeState.UNLOCKED, "editor.historystages.look.sample.stage_b");
        node(nodes, "c", 2, 0, NodeState.REACHABLE, "editor.historystages.look.sample.title");
        node(nodes, "d", 3, 0, NodeState.LOCKED, "editor.historystages.look.sample.stage_c");
        node(nodes, "e", 3, 1, NodeState.BLOCKED, "editor.historystages.look.sample.stage_d");
        List<StageGraphModel.Edge> edges = List.of(
                new StageGraphModel.Edge("look_sample:a", "look_sample:b", true, false),
                new StageGraphModel.Edge("look_sample:b", "look_sample:c", true, false),
                new StageGraphModel.Edge("look_sample:c", "look_sample:d", false, false),
                new StageGraphModel.Edge("look_sample:c", "look_sample:e", false, true));
        return StageGraphModel.of(nodes, edges);
    }

    private static void node(Map<String, StageGraphModel.Node> nodes, String id, int x, int y,
                             NodeState state, String labelKey) {
        // Ids no real stage can carry, so no per-stage style or data ever attaches to them.
        String stageId = "look_sample_" + id;
        nodes.put("look_sample:" + id, new StageGraphModel.Node(stageId, false, new GraphPos(x, y), state,
                false, Component.translatable(labelKey).getString(), ""));
    }

    /** The graph view inside {@code x, y, w, h}, with a title bar on top. */
    public void renderView(GuiGraphicsExtractor g, Font font, ViewLook look, BaseLook base, Component title,
                           int x, int y, int w, int h, int mouseX, int mouseY, float partialTick) {
        if (canvas == null) {
            canvas = new GraphCanvas(model, x, y, w, h, false);
            sidebar = new GraphSidebar(canvas, false);
            legend = new GraphLegend();
        }
        canvas.setLook(look);
        sidebar.setLook(look);
        sidebar.setRightSide(look.sidebarSide() == Look.Side.RIGHT);
        legend.setLook(look);

        g.fill(x, y, x + w, y + h, 0xFF101010);
        int top = y + BAR_H;
        int bodyH = h - BAR_H;
        // Scaled down with the panel: the configured 165px would leave no map to see.
        int sideW = Math.max(60, Math.min(look.sidebarWidth(), w * 2 / 5));
        boolean right = look.sidebarSide() == Look.Side.RIGHT;
        sidebar.setBounds(right ? x + w - sideW : x, top, sideW, bodyH);
        sidebar.setModel(model);
        int shownW = sidebar.advanceWidth();
        if (right) sidebar.setX(x + w - shownW);
        int mapX = right ? x : x + shownW;
        int mapW = w - shownW;
        boolean under = look.sidebarOpacity() < 100;
        canvas.setBounds(under ? x : mapX, top, under ? w : mapW, bodyH);
        if (mapW != fitW || bodyH != fitH) {
            canvas.fitToContent();
            fitW = mapW;
            fitH = bodyH;
        }
        legend.setBounds(mapX, top, mapW, bodyH);

        g.enableScissor(x, y, x + w, y + h);
        canvas.render(g, font, mouseX, mouseY, partialTick);
        sidebar.render(g, font, mouseX, mouseY);
        legend.render(g, font, mouseX, mouseY);
        titleBar(g, font, look, title, x, y, w);
        g.disableScissor();
    }

    private static void titleBar(GuiGraphicsExtractor g, Font font, ViewLook l, Component title, int x, int y, int w) {
        if (l.barBackground() == Look.BarBackground.BAND) g.fill(x, y, x + w, y + BAR_H, 0xFF000000 | l.barColor());
        int divider = switch (l.divider()) {
            case ACCENT -> 0xFF000000 | l.accent();
            case SUBTLE -> 0x30FFFFFF;
            default -> 0;
        };
        if (divider != 0) g.fill(x, y + BAR_H - 1, x + w, y + BAR_H, divider);

        int buttonY = y + 2;
        if (l.buttonPlacement() == Look.ButtonPlacement.TITLE_BAR) {
            LookPainter.button(g, font, Component.translatable("editor.historystages.back"),
                    x + 3, buttonY, SAMPLE_BUTTON_W, BAR_H - 4, l.buttonKind(), l.buttonColor(), l.accent(),
                    l.textColor(), 0f, true);
        }
        float scale = l.titleSize() == Look.TitleSize.LARGE ? 1.25f : 1f;
        int titleW = Math.round(font.width(title) * scale);
        int tx = l.titleAlign() == Look.Align.LEFT ? x + SAMPLE_BUTTON_W + 10 : x + w / 2 - titleW / 2;
        int ty = y + Math.round((BAR_H - 8 * scale) / 2f);
        g.pose().pushMatrix();
        g.pose().translate(tx, ty);
        g.pose().scale(scale, scale);
        g.text(font, title, 0, 0, 0xFF000000 | l.titleColor(), true);
        g.pose().popMatrix();

        int px = tx + titleW + 8;
        int mid = y + BAR_H / 2;
        if (l.progress() == Look.Progress.BAR && px + 60 < x + w) {
            g.fill(px, mid - 2, px + 36, mid + 2, 0x40FFFFFF);
            g.fill(px, mid - 2, px + 14, mid + 2, 0xFF000000 | l.accent());
            g.text(font, Component.translatable("editor.historystages.graph.progress_short", 2, 5), px + 40, mid - 4, 0xFF000000 | l.dimColor(), false);
        } else if (l.progress() == Look.Progress.NUMBER) {
            String text = Component.translatable("editor.historystages.graph.progress", 2, 5).getString();
            if (px + font.width(text) < x + w) g.text(font, text, px, mid - 4, 0xFF000000 | l.dimColor(), false);
        }
    }

    /** The stage card for the sample stage, centred in {@code x, y, w, h} and cut to fit. */
    public void renderCard(GuiGraphicsExtractor g, Font font, WindowLook look, int x, int y, int w, int h,
                           int mouseX, int mouseY) {
        if (card == null) card = new StageCardRenderer(font, look);
        card.setLook(look);
        g.fill(x, y, x + w, y + h, 0xFF202024);

        int pad = StageCardRenderer.PAD;
        int cardW = Math.max(120, Math.min(300, w - 16));
        int inner = cardW - pad * 2;
        int headerH = card.headerHeight(sample, inner);
        int bodyH = card.bodyHeight(sample, inner);
        int cardH = Math.min(h - 16, pad + headerH + bodyH + 6 + StageCardRenderer.BUTTON_H + pad);
        int cx = x + (w - cardW) / 2;
        int cy = y + Math.max(8, (h - cardH) / 2);

        g.enableScissor(x, y, x + w, y + h);
        card.frame(g, cx, cy, cardW, cardH, 1f);
        card.headerBackground(g, cx, cy, cardW, pad + headerH - 4);
        card.header(g, sample, cx + pad, cy + pad, inner, mouseX, mouseY);
        int bodyTop = cy + pad + headerH;
        int[] button = card.buttonRect(cx + pad, cx + cardW - pad, cy + cardH - pad);
        int bodyBottom = Math.max(bodyTop, button[1] - 6);
        g.enableScissor(cx + pad, bodyTop, cx + pad + inner, bodyBottom);
        card.body(g, sample, cx + pad, bodyTop, inner, mouseX, mouseY);
        g.disableScissor();
        boolean over = mouseX >= button[0] && mouseX < button[0] + button[2]
                && mouseY >= button[1] && mouseY < button[1] + button[3];
        card.button(g, Component.translatable("editor.historystages.close"), button, over ? 1f : 0f);
        g.disableScissor();
    }

    /** The name the card preview cut short under the cursor, for the screen's tooltip. */
    public String hoveredName() {
        return card == null ? null : card.hoveredName();
    }
}
