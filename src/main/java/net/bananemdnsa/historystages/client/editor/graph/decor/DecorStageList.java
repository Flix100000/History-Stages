package net.bananemdnsa.historystages.client.editor.graph.decor;

import net.bananemdnsa.historystages.client.editor.widget.MarqueeText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Comparator;
import java.util.List;

/** The stages of the player view, each on or off for the imagined player. */
final class DecorStageList extends DecorList {

    private record Row(String key, String label) {}

    private final DecorEditor editor;
    private List<Row> rows = List.of();

    DecorStageList(DecorEditor editor) {
        this.editor = editor;
    }

    /** Built once per player view; the names do not change while it is open. */
    void update() {
        if (!rows.isEmpty()) return;
        rows = editor.allStages().stream().map(key -> new Row(key, editor.stageLabel(key)))
                .sorted(Comparator.comparing(Row::label, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    void clear() {
        rows = List.of();
    }

    @Override
    int size() {
        return rows.size();
    }

    @Override
    void drawRow(GuiGraphics g, Font font, int index, int rowY, int right, boolean hovered, int mx, int my) {
        Row row = rows.get(index);
        boolean on = editor.playerHas(row.key());
        if (hovered) g.fill(x, rowY, right, rowY + ROW_H, 0x18FFFFFF);
        g.renderOutline(x + 2, rowY + 2, 9, 9, hovered ? 0xFFFFFFFF : 0xFF888888);
        if (on) g.fill(x + 4, rowY + 4, x + 9, rowY + 9, 0xFFFFCC00);
        g.drawString(font, MarqueeText.truncate(font, row.label(), right - x - 17), x + 15, rowY + 3,
                on ? 0xFFEEEEEE : 0xFF999999, false);
    }

    @Override
    void clickRow(int index, double mx, double my, int button) {
        if (button == 0) editor.togglePlayerStage(rows.get(index).key());
    }
}
