package net.bananemdnsa.historystages.client.editor.graph.card;

import net.bananemdnsa.historystages.client.editor.graph.GraphCanvas;
import net.bananemdnsa.historystages.client.editor.graph.GraphText;
import net.bananemdnsa.historystages.client.editor.graph.StageGraphModel;
import net.bananemdnsa.historystages.client.editor.graph.style.LookPainter;
import net.bananemdnsa.historystages.data.graph.look.BaseLook;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.bananemdnsa.historystages.data.graph.look.ViewLook;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The tooltip of a stage on the map, as the player view and the look editors' preview show it. */
public final class StageTooltipRenderer {

    private static final int MAX_W = 170;
    /** Most prerequisites the tooltip lists before it sums up the rest. */
    private static final int MAX_PREREQS = 4;
    private static final int EDGE = 4;

    private StageTooltipRenderer() {}

    /**
     * Draws the tooltip of the stage {@code key} beside it, kept inside {@code x0, y0, x1, y1}.
     *
     * @param subtitle    the stage's raw subtitle, or null
     * @param description the stage's raw description, or null
     */
    public static void render(GuiGraphics g, Font font, GraphCanvas canvas, String key, ViewLook l, BaseLook base,
                              String subtitle, String description, int mouseX, int mouseY,
                              int x0, int y0, int x1, int y1) {
        StageGraphModel.Node node = canvas.model().nodes().get(key);
        if (node == null || l.tooltipContent() == Look.TooltipContent.OFF) return;

        // Wrapped like the description, so a very long name cannot push the box off screen.
        List<FormattedCharSequence> lines = new ArrayList<>(font.split(Component.literal(name(node)), MAX_W));
        int nameLines = lines.size();
        if (subtitle != null) {
            Component sub = GraphText.packText(subtitle).copy().withStyle(ChatFormatting.ITALIC);
            lines.add(font.split(sub, MAX_W).get(0));
        }
        if (l.tooltipContent() != Look.TooltipContent.NAME) {
            lines.add(Component.translatable("editor.historystages.graph.state." + node.state().name().toLowerCase(Locale.ROOT))
                    .withStyle(ChatFormatting.GRAY).getVisualOrderText());
            lines.addAll(prerequisites(font, canvas.model(), key));
        }
        if (l.tooltipContent() == Look.TooltipContent.NAME_STATE_DESCRIPTION
                && description != null && !description.isBlank()) {
            List<FormattedCharSequence> desc = font.split(GraphText.packText(description), MAX_W);
            lines.addAll(desc.subList(0, Math.min(3, desc.size())));
        }
        int w = 0;
        for (FormattedCharSequence line : lines) w = Math.max(w, font.width(line));
        w += 8;
        int h = lines.size() * 10 + 6;
        // Under the stage and its caption, so neither it nor its lines are covered; above it
        // where there is no room below.
        int[] anchor = canvas.tooltipAnchor(key);
        int x = anchor != null ? anchor[0] - w / 2 : mouseX + 12;
        int y = anchor == null ? mouseY + 12 : anchor[2] + h <= y1 - EDGE ? anchor[2] : anchor[1] - h;
        x = Math.max(x0 + EDGE, Math.min(x, x1 - w - EDGE));
        y = Math.max(y0 + EDGE, Math.min(y, y1 - h - EDGE));

        g.pose().pushPose();
        g.pose().translate(0, 0, 450);
        var style = canvas.styleFor(key);
        int frame = style == null ? -1 : style.extras().tooltipBorder();
        int textColor;
        if (l.tooltipBox() == Look.TooltipBox.VANILLA) {
            TooltipRenderUtil.renderTooltipBackground(g, x, y, w, h, 0);
            if (frame >= 0) {
                // Over vanilla's purple gradient frame, on the same one-pixel ring.
                int c = 0xFF000000 | frame;
                g.fill(x - 3, y - 2, x + w + 3, y - 1, c);
                g.fill(x - 3, y + h + 1, x + w + 3, y + h + 2, c);
                g.fill(x - 3, y - 2, x - 2, y + h + 2, c);
                g.fill(x + w + 2, y - 2, x + w + 3, y + h + 2, c);
            }
            textColor = 0xFFFFFFFF;
        } else {
            // A stage frame colour needs a line to show on, even where the house box has none.
            Look.BorderKind kind = frame >= 0 ? Look.BorderKind.LINE : base.borderKind();
            LookPainter.box(g, x, y, w, h, 0xF0000000 | base.box(), kind, frame >= 0 ? frame : base.border(), 1,
                    base.corners(), Look.ShadowKind.NONE);
            textColor = 0xFF000000 | base.text();
        }
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(font, lines.get(i), x + 4, y + 4 + i * 10, i < nameLines ? 0xFF000000 | l.accent() : textColor, false);
        }
        g.pose().popPose();
    }

    private static String name(StageGraphModel.Node node) {
        return node.label() == null || node.label().isEmpty() ? node.stageId() : node.label();
    }

    /**
     * What the stage needs, one line each: ✔ held, ✘ still open. The alternatives of an OR
     * group share a line, held as soon as one of them is.
     */
    private static List<FormattedCharSequence> prerequisites(Font font, StageGraphModel model, String key) {
        List<String> texts = new ArrayList<>();
        List<Boolean> met = new ArrayList<>();
        List<String> or = new ArrayList<>();
        boolean orMet = false;
        for (StageGraphModel.Edge edge : model.edges()) {
            if (!edge.toKey().equals(key)) continue;
            StageGraphModel.Node from = model.nodes().get(edge.fromKey());
            if (from == null) continue;
            if (edge.orGroup()) {
                or.add(name(from));
                orMet |= edge.satisfied();
            } else {
                texts.add(name(from));
                met.add(edge.satisfied());
            }
        }
        if (!or.isEmpty()) {
            texts.add(String.join(" " + Component.translatable("editor.historystages.graph.tooltip.or").getString() + " ", or));
            met.add(orMet);
        }
        List<FormattedCharSequence> out = new ArrayList<>();
        for (int i = 0; i < Math.min(texts.size(), MAX_PREREQS); i++) {
            boolean ok = met.get(i);
            Component line = Component.literal(ok ? "\u2714 " : "\u2718 ").withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY)
                    .append(Component.literal(texts.get(i)).withStyle(ok ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
            out.add(font.split(line, MAX_W).get(0));
        }
        if (texts.size() > MAX_PREREQS) {
            out.add(Component.translatable("editor.historystages.graph.tooltip.more", texts.size() - MAX_PREREQS)
                    .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
        }
        return out;
    }
}
