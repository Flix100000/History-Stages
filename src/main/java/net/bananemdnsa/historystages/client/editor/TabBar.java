package net.bananemdnsa.historystages.client.editor;

import net.bananemdnsa.historystages.client.editor.anim.Anim;
import net.bananemdnsa.historystages.client.editor.anim.Ease;
import net.bananemdnsa.historystages.client.editor.anim.Fade;
import net.bananemdnsa.historystages.client.editor.anim.Timing;
import net.bananemdnsa.historystages.client.editor.graph.card.FlowLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** A row of tabs above a settings list, wrapping where the list is too narrow for all of them. */
public final class TabBar {

    private static final int TAB_H = 16;
    private static final int GAP = 2;

    private final List<String> tabs;
    private final Function<String, Component> label;
    /** {x, y, width} per tab. */
    private final Map<String, int[]> rects = new LinkedHashMap<>();
    private final Map<String, Anim> hover = new HashMap<>();

    public TabBar(List<String> tabs, Function<String, Component> label) {
        this.tabs = tabs;
        this.label = label;
    }

    /** @return where the next thing below the bar can start */
    public int layout(Font font, int left, int maxWidth, int y) {
        rects.clear();
        int[] widths = new int[tabs.size()];
        for (int i = 0; i < widths.length; i++) widths[i] = font.width(label.apply(tabs.get(i))) + 12;
        List<int[]> placed = FlowLayout.place(widths, maxWidth, GAP);
        int lines = 1;
        for (int i = 0; i < widths.length; i++) {
            int[] p = placed.get(i);
            rects.put(tabs.get(i), new int[]{left + p[0], y + p[1] * (TAB_H + GAP), widths[i]});
            lines = Math.max(lines, p[1] + 1);
        }
        return y + lines * (TAB_H + GAP);
    }

    public void render(GuiGraphics g, Font font, String open, int mouseX, int mouseY) {
        String over = at(mouseX, mouseY);
        rects.forEach((tab, r) -> {
            boolean active = tab.equals(open);
            float hp = Ease.outCubic(hover.computeIfAbsent(tab, k -> new Anim())
                    .ramp(tab.equals(over) && !active, Timing.HOVER_IN_MS, Timing.HOVER_OUT_MS));
            g.fill(r[0], r[1], r[0] + r[2], r[1] + TAB_H, active ? 0x40FFCC00 : Fade.mix(0x15FFFFFF, 0x25FFFFFF, hp));
            if (active) g.fill(r[0], r[1] + TAB_H - 2, r[0] + r[2], r[1] + TAB_H, 0xFFFFCC00);
            g.drawCenteredString(font, label.apply(tab), r[0] + r[2] / 2, r[1] + 4,
                    active ? 0xFFFFFF : Fade.mix(0xFF999999, 0xFFDDDDDD, hp));
        });
    }

    /** The tab under the point, or null. */
    public String at(double mx, double my) {
        for (Map.Entry<String, int[]> e : rects.entrySet()) {
            int[] r = e.getValue();
            if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + TAB_H) return e.getKey();
        }
        return null;
    }
}
