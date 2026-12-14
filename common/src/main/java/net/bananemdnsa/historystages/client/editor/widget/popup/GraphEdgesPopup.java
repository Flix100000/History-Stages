package net.bananemdnsa.historystages.client.editor.widget.popup;

import net.bananemdnsa.historystages.client.editor.anim.Anim;
import net.bananemdnsa.historystages.client.editor.anim.Ease;
import net.bananemdnsa.historystages.client.editor.anim.Timing;
import net.bananemdnsa.historystages.client.editor.graph.EdgeToggleState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * The graph's "Lines" popup: every line into and out of one stage, a tick each for "drawn".
 * Built like {@link ModEntrySelectionPopup}; the state behind it is {@link EdgeToggleState}.
 *
 * <p>Nothing is saved until "Done". Esc or a click outside closes without saving, the same as
 * the other popups in the editor.
 */
public class GraphEdgesPopup {
    private static final int ROW_HEIGHT = 18;
    private static final int VISIBLE_ROWS = 10;
    private static final int PADDING = 8;
    private static final int PANEL_WIDTH = 260;
    private static final int CHECKBOX_SIZE = 12;
    private static final int DOT_SIZE = 8;
    /** Title line plus the gap above the hint; the hint's own lines are added per show. */
    private static final int TITLE_HEIGHT = 19;
    private static final int FOOTER_HEIGHT = 30;
    private static final int BUTTON_W = 80;
    private static final int BUTTON_H = 20;

    /** One line of the list: a group header, a line with its tick, or the "no lines" hint. */
    private record Item(Kind kind, boolean incoming, int row) {}

    private enum Kind { HEADER, ROW, HINT }

    private EdgeToggleState state;
    private Function<String, String> labels;
    private ToIntFunction<String> dotColors;
    private Consumer<EdgeToggleState> onDone;
    private final List<Item> items = new ArrayList<>();
    private String title = "";

    private int panelX, panelY, panelW, panelH;
    private boolean visible = false;
    private int scrollRow = 0;
    private int fittedRows = 1;
    private int headerHeight = TITLE_HEIGHT;
    private List<net.minecraft.util.FormattedCharSequence> hintLines = List.of();
    private int maxScrollRow = 0;
    private boolean draggingScrollbar = false;

    private final Anim doneHover = new Anim();
    private final Map<String, Anim> checkboxHover = new HashMap<>();

    /**
     * @param labels    graph key → name to show
     * @param dotColors graph key → ARGB of that stage's current state, for the dot in front
     * @param onDone    runs on "Done"; works out what changed from the state itself
     */
    public void show(String stageLabel, EdgeToggleState state, Function<String, String> labels,
                     ToIntFunction<String> dotColors, Consumer<EdgeToggleState> onDone,
                     int centerX, int centerY, int screenHeight) {
        this.state = state;
        this.labels = labels;
        this.dotColors = dotColors;
        this.onDone = onDone;
        this.title = Component.translatable("editor.historystages.graph.edges.title", stageLabel).getString();
        // The hint wraps instead of being cut off; the header grows with it.
        Font font = Minecraft.getInstance().font;
        hintLines = font.split(Component.translatable("editor.historystages.graph.edges.hint"), PANEL_WIDTH - PADDING * 2);
        headerHeight = TITLE_HEIGHT + hintLines.size() * 10 + 5;
        checkboxHover.clear();
        doneHover.set(0.0f);

        items.clear();
        List<EdgeToggleState.Row> rows = state.rows();
        boolean anyIn = false, anyOut = false;
        for (EdgeToggleState.Row row : rows) {
            if (row.incoming()) anyIn = true; else anyOut = true;
        }
        if (anyIn) {
            items.add(new Item(Kind.HEADER, true, -1));
            for (int i = 0; i < rows.size(); i++) if (rows.get(i).incoming()) items.add(new Item(Kind.ROW, true, i));
        }
        if (anyOut) {
            items.add(new Item(Kind.HEADER, false, -1));
            for (int i = 0; i < rows.size(); i++) if (!rows.get(i).incoming()) items.add(new Item(Kind.ROW, false, i));
        }
        if (items.isEmpty()) items.add(new Item(Kind.HINT, false, -1));

        // Fewer rows on a short screen, so the Done button never ends up below the window.
        fittedRows = PopupLayout.fitRows(items.size(), VISIBLE_ROWS, screenHeight,
                headerHeight + PADDING + FOOTER_HEIGHT, ROW_HEIGHT);
        panelW = PANEL_WIDTH;
        panelH = headerHeight + fittedRows * ROW_HEIGHT + PADDING + FOOTER_HEIGHT;
        panelX = Math.max(4, centerX - panelW / 2);
        panelY = PopupLayout.clampTop(centerY - panelH / 2, panelH, screenHeight);
        scrollRow = 0;
        maxScrollRow = Math.max(0, items.size() - fittedRows);
        visible = true;
    }

    public void hide() { visible = false; }
    public boolean isVisible() { return visible; }

    private int listY() { return panelY + headerHeight; }
    private int listX() { return panelX + PADDING; }
    private int listW() { return panelW - PADDING * 2 - 8; }
    private int visibleRows() { return fittedRows; }
    private int doneX() { return panelX + (panelW - BUTTON_W) / 2; }
    private int doneY() { return panelY + panelH - FOOTER_HEIGHT + 5; }

    public void render(GuiGraphicsExtractor g, Font font, int mouseX, int mouseY) {
        if (!visible) return;

        g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0x88000000);
        g.fill(panelX - 1, panelY - 1, panelX + panelW + 1, panelY + panelH + 1, 0xFF333333);
        g.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xFF1A1A1A);
        g.fill(panelX, panelY, panelX + panelW, panelY + 2, 0xFFFFCC00);

        String shownTitle = title;
        if (font.width(shownTitle) > panelW - PADDING * 2) {
            shownTitle = font.plainSubstrByWidth(shownTitle, panelW - PADDING * 2 - 6) + "...";
        }
        g.text(font, shownTitle, panelX + (panelW - font.width(shownTitle)) / 2, panelY + 7, 0xFFFFFFFF, false);
        for (int i = 0; i < hintLines.size(); i++) {
            net.minecraft.util.FormattedCharSequence line = hintLines.get(i);
            g.text(font, line, panelX + (panelW - font.width(line)) / 2, panelY + TITLE_HEIGHT + i * 10,
                    0xFF888888, false);
        }

        List<EdgeToggleState.Row> rows = state.rows();
        for (int i = 0; i < visibleRows(); i++) {
            int index = scrollRow + i;
            if (index >= items.size()) break;
            Item item = items.get(index);
            int rowY = listY() + i * ROW_HEIGHT;
            int textY = rowY + (ROW_HEIGHT - 8) / 2;
            switch (item.kind()) {
                case HEADER -> {
                    String key = item.incoming() ? "editor.historystages.graph.edges.incoming"
                            : "editor.historystages.graph.edges.outgoing";
                    // Same select-all checkbox as the other popups: ticked while every line of
                    // the group is drawn.
                    int cbX = listX() + 6;
                    renderCheckbox(g, cbX, rowY + (ROW_HEIGHT - CHECKBOX_SIZE) / 2, groupAllVisible(item.incoming()),
                            mouseX, mouseY, item.incoming() ? "all_in" : "all_out");
                    g.text(font, Component.translatable(key).getString(), cbX + CHECKBOX_SIZE + 6, textY,
                            0xFF999999, false);
                    g.fill(listX(), rowY + ROW_HEIGHT - 1, listX() + listW(), rowY + ROW_HEIGHT, 0xFF333333);
                }
                case ROW -> {
                    EdgeToggleState.Row row = rows.get(item.row());
                    boolean hovered = mouseX >= listX() && mouseX < listX() + listW()
                            && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT;
                    g.fill(listX(), rowY, listX() + listW(), rowY + ROW_HEIGHT, hovered ? 0xFF353535 : 0xFF252525);
                    if (hovered) g.fill(listX(), rowY, listX() + 2, rowY + ROW_HEIGHT, 0xFFFFCC00);
                    int cbX = listX() + 6;
                    renderCheckbox(g, cbX, rowY + (ROW_HEIGHT - CHECKBOX_SIZE) / 2, row.visible(),
                            mouseX, mouseY, String.valueOf(item.row()));
                    int dotX = cbX + CHECKBOX_SIZE + 6;
                    int dotY = rowY + (ROW_HEIGHT - DOT_SIZE) / 2;
                    g.fill(dotX, dotY, dotX + DOT_SIZE, dotY + DOT_SIZE, 0xFF000000 | dotColors.applyAsInt(row.otherKey()));
                    int textX = dotX + DOT_SIZE + 6;
                    int textW = listX() + listW() - textX - 4;
                    String label = labels.apply(row.otherKey());
                    if (font.width(label) > textW) label = font.plainSubstrByWidth(label, textW - 6) + "...";
                    int color = row.visible() ? (hovered ? 0xFFFFFFFF : 0xFFCCCCCC) : 0xFF777777;
                    g.text(font, label, textX, textY, color, false);
                }
                case HINT -> g.text(font,
                        Component.translatable("editor.historystages.graph.edges.none").getString(),
                        listX() + 2, textY, 0xFF999999, false);
            }
        }

        if (maxScrollRow > 0) {
            int barX = listX() + listW() + 2;
            int barH = visibleRows() * ROW_HEIGHT;
            g.fill(barX, listY(), barX + 4, listY() + barH, 0xFF252525);
            int thumbH = Math.max(10, (int) ((float) visibleRows() / items.size() * barH));
            int thumbY = listY() + (int) ((float) scrollRow / maxScrollRow * (barH - thumbH));
            g.fill(barX, thumbY, barX + 4, thumbY + thumbH, 0xFF888888);
        }

        boolean doneHovered = overDone(mouseX, mouseY);
        float hp = Ease.outCubic(doneHover.ramp(doneHovered, Timing.HOVER_IN_MS, Timing.HOVER_OUT_MS));
        renderButton(g, font, Component.translatable("editor.historystages.graph.edges.done").getString(),
                doneX(), doneY(), hp);
    }

    private boolean overDone(double mx, double my) {
        return mx >= doneX() && mx < doneX() + BUTTON_W && my >= doneY() && my < doneY() + BUTTON_H;
    }

    private boolean groupAllVisible(boolean incoming) {
        for (EdgeToggleState.Row row : state.rows()) {
            if (row.incoming() == incoming && !row.visible()) return false;
        }
        return true;
    }

    // Same checkbox and button as ModEntrySelectionPopup, so the two popups look alike.
    private void renderCheckbox(GuiGraphicsExtractor g, int x, int y, boolean checked, int mx, int my, String hoverKey) {
        boolean hovered = mx >= x && mx < x + CHECKBOX_SIZE && my >= y && my < y + CHECKBOX_SIZE;
        float hp = Ease.outCubic(checkboxHover.computeIfAbsent(hoverKey, k -> new Anim())
                .ramp(hovered, Timing.HOVER_IN_MS, Timing.HOVER_OUT_MS));
        float progress = checked ? 1.0f : hp;
        int bgAlpha = (int) (0x30 + progress * 0x20);
        int bgG = (int) (0xFF - progress * 0x33);
        int bgB = (int) (0xFF - progress * 0xFF);
        g.fill(x, y, x + CHECKBOX_SIZE, y + CHECKBOX_SIZE, (bgAlpha << 24) | (0xFF << 16) | (bgG << 8) | bgB);
        int accentAlpha = (int) (0x60 + progress * 0x9F);
        g.fill(x, y + CHECKBOX_SIZE - 1, x + CHECKBOX_SIZE, y + CHECKBOX_SIZE, (accentAlpha << 24) | 0xFFCC00);
        g.fill(x, y, x + CHECKBOX_SIZE, y + 1, 0x20FFFFFF);
        g.fill(x, y, x + 1, y + CHECKBOX_SIZE, 0x15FFFFFF);
        g.fill(x + CHECKBOX_SIZE - 1, y, x + CHECKBOX_SIZE, y + CHECKBOX_SIZE, 0x15FFFFFF);
        if (checked) {
            int color = 0xFFDDDDDD;
            g.fill(x + 2, y + 5, x + 4, y + 7, color);
            g.fill(x + 3, y + 6, x + 5, y + 8, color);
            g.fill(x + 4, y + 7, x + 6, y + 9, color);
            g.fill(x + 5, y + 6, x + 7, y + 8, color);
            g.fill(x + 6, y + 5, x + 8, y + 7, color);
            g.fill(x + 7, y + 4, x + 9, y + 6, color);
            g.fill(x + 8, y + 3, x + 10, y + 5, color);
        }
    }

    private void renderButton(GuiGraphicsExtractor g, Font font, String text, int x, int y, float hp) {
        int w = BUTTON_W, h = BUTTON_H;
        int bgAlpha = (int) (0x30 + hp * 0x20);
        int bgG = (int) (0xFF - hp * 0x33);
        int bgB = (int) (0xFF - hp * 0xFF);
        g.fill(x, y, x + w, y + h, (bgAlpha << 24) | (0xFF << 16) | (bgG << 8) | bgB);
        int accentAlpha = (int) (0x60 + hp * 0x9F);
        g.fill(x, y + h - 2, x + w, y + h, (accentAlpha << 24) | 0xFFCC00);
        g.fill(x, y, x + w, y + 1, 0x20FFFFFF);
        g.fill(x, y, x + 1, y + h, 0x15FFFFFF);
        g.fill(x + w - 1, y, x + w, y + h, 0x15FFFFFF);
        int gray = (int) (0xCC + hp * 0x33);
        g.text(font, text, x + (w - font.width(text)) / 2, y + (h - 8) / 2,
                0xFF000000 | (gray << 16) | (gray << 8) | gray, false);
    }

    private static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!visible) return false;
        if (mouseX < panelX || mouseX > panelX + panelW || mouseY < panelY || mouseY > panelY + panelH) {
            hide();
            return true;
        }
        // Inside the panel only the left button acts; a stray right click must not press Done.
        if (button != 0) return true;
        if (overDone(mouseX, mouseY)) {
            click();
            hide();
            onDone.accept(state);
            return true;
        }
        if (maxScrollRow > 0) {
            int barX = listX() + listW() + 2;
            if (mouseX >= barX - 2 && mouseX <= barX + 6
                    && mouseY >= listY() && mouseY < listY() + visibleRows() * ROW_HEIGHT) {
                draggingScrollbar = true;
                scrollTo(mouseY);
                return true;
            }
        }
        for (int i = 0; i < visibleRows(); i++) {
            int index = scrollRow + i;
            if (index >= items.size()) break;
            Item item = items.get(index);
            int rowY = listY() + i * ROW_HEIGHT;
            boolean inRow = mouseX >= listX() && mouseX < listX() + listW()
                    && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT;
            if (item.kind() == Kind.HEADER && inRow) {
                click();
                state.setGroup(item.incoming(), !groupAllVisible(item.incoming()));
                return true;
            }
            if (item.kind() == Kind.ROW && mouseX >= listX() && mouseX < listX() + listW()
                    && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT) {
                click();
                state.toggle(item.row());
                return true;
            }
        }
        return true;
    }

    public boolean mouseDragged(double mouseX, double mouseY) {
        if (!visible || !draggingScrollbar) return false;
        scrollTo(mouseY);
        return true;
    }

    public boolean mouseReleased() {
        if (draggingScrollbar) { draggingScrollbar = false; return true; }
        return false;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        if (!visible) return false;
        scrollRow = Math.max(0, Math.min(maxScrollRow, scrollRow - (int) Math.signum(scrollY)));
        return true;
    }

    public boolean keyPressed(int keyCode) {
        if (!visible) return false;
        if (keyCode == 256) hide(); // ESC: close without saving
        return true;
    }

    private void scrollTo(double mouseY) {
        int listH = visibleRows() * ROW_HEIGHT;
        int thumbH = Math.max(10, (int) ((float) visibleRows() / items.size() * listH));
        float usable = listH - thumbH;
        if (usable <= 0) return;
        float ratio = (float) Math.max(0, Math.min(1, (mouseY - listY() - thumbH / 2.0) / usable));
        scrollRow = Math.round(ratio * maxScrollRow);
    }
}
