package net.bananemdnsa.historystages.client.editor.graph.decor;

import net.bananemdnsa.historystages.client.editor.widget.Scrollbar;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** A scrolling list of equal rows inside the decoration mode's left panel. */
abstract class DecorList {

    static final int ROW_H = 13;

    private final Scrollbar bar = new Scrollbar();
    protected int x, y, w, h;
    private float scroll;

    void setBounds(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    abstract int size();

    abstract void drawRow(GuiGraphics g, Font font, int index, int rowY, int right, boolean hovered, int mx, int my);

    abstract void clickRow(int index, double mx, double my, int button);

    boolean contains(double mx, double my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private float maxScroll() {
        return Math.max(0, size() * ROW_H - h);
    }

    /** Right edge of the rows, clear of the scroll bar. */
    protected int right() {
        return x + w - (maxScroll() > 0 ? Scrollbar.WIDTH + 2 : 0);
    }

    /** The row under the mouse, or -1. */
    int rowAt(double mx, double my) {
        if (!contains(mx, my) || mx >= right()) return -1;
        int row = (int) Math.floor((my - y + Math.round(scroll)) / ROW_H);
        return row >= 0 && row < size() ? row : -1;
    }

    void reveal(int index) {
        if (index * ROW_H < scroll) scroll = index * ROW_H;
        else if ((index + 1) * ROW_H > scroll + h) scroll = (index + 1) * ROW_H - h;
    }

    void render(GuiGraphics g, Font font, int mx, int my) {
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
        int offset = Math.round(scroll);
        int hovered = bar.isDragging() ? -1 : rowAt(mx, my);
        g.enableScissor(x, y, x + w, y + h);
        int last = Math.min(size() - 1, (offset + h) / ROW_H);
        for (int i = offset / ROW_H; i <= last; i++) {
            drawRow(g, font, i, y + i * ROW_H - offset, right(), i == hovered, mx, my);
        }
        g.disableScissor();
        bar.render(g, x + w - Scrollbar.WIDTH, y, y + h, scroll, maxScroll(), mx, my);
    }

    boolean mouseClicked(double mx, double my, int button) {
        if (!contains(mx, my)) return false;
        if (button == 0 && bar.mouseClicked(mx, my)) {
            scroll = bar.scrollFor(my);
            return true;
        }
        int row = rowAt(mx, my);
        if (row >= 0) clickRow(row, mx, my, button);
        return true;
    }

    boolean mouseDragged(double my) {
        if (!bar.isDragging()) return false;
        scroll = bar.scrollFor(my);
        return true;
    }

    boolean mouseReleased() {
        if (!bar.isDragging()) return false;
        bar.mouseReleased();
        return true;
    }

    boolean mouseScrolled(double mx, double my, double delta) {
        if (!contains(mx, my)) return false;
        scroll = (float) Math.max(0, Math.min(maxScroll(), scroll - delta * ROW_H * 2));
        return true;
    }
}
