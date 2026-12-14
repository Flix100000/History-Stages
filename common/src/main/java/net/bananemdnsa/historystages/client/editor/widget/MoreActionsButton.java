package net.bananemdnsa.historystages.client.editor.widget;

import net.bananemdnsa.historystages.client.editor.anim.Anim;
import net.bananemdnsa.historystages.client.editor.anim.Ease;
import net.bananemdnsa.historystages.client.editor.anim.Fade;
import net.bananemdnsa.historystages.client.editor.anim.Timing;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * A narrow "more" button with three stacked dots. Opening it widens the button to the right to
 * the width of its widest entry and unfolds the entries upwards above it, so the menu and the
 * button read as one piece. It is drawn over its neighbours instead of pushing them aside.
 *
 * <p>Not a registered widget: the owning screen calls {@link #render}, {@link #mouseClicked} and
 * {@link #keyPressed} itself, after and before its own content, so the open menu sits on top.</p>
 */
public final class MoreActionsButton {

    private static final int CLOSED_W = 10;
    // Same row height and padding as ContextMenu, so it reads as the editor's dropdown.
    private static final int ENTRY_H = 16;
    private static final int PADDING = 3;
    private static final int TEXT_PAD = 10;
    private static final int BORDER = 0xFF4A4A4A;

    private record Entry(Component label, Runnable action) {}

    private final List<Entry> entries = new ArrayList<>();
    private final Anim open = new Anim();
    private final Anim hover = new Anim();
    private final List<Anim> entryHover = new ArrayList<>();
    private int x, y, height = 18;
    private boolean isOpen;

    public MoreActionsButton add(Component label, Runnable action) {
        entries.add(new Entry(label, action));
        entryHover.add(new Anim());
        return this;
    }

    public void setPosition(int x, int y, int height) {
        this.x = x;
        this.y = y;
        this.height = height;
    }

    public boolean isOpen() {
        return isOpen;
    }

    public void close() {
        isOpen = false;
    }

    private int menuHeight() {
        return entries.size() * ENTRY_H + PADDING * 2;
    }

    private int openWidth(Font font) {
        int w = CLOSED_W;
        for (Entry e : entries) w = Math.max(w, font.width(e.label()) + TEXT_PAD * 2);
        return w;
    }

    private int currentWidth(Font font) {
        float t = Ease.outCubic(open.value());
        return CLOSED_W + Math.round((openWidth(font) - CLOSED_W) * t);
    }

    public void render(GuiGraphicsExtractor g, Font font, int mouseX, int mouseY) {
        if (entries.isEmpty()) return;
        float t = Ease.outCubic(open.ramp(isOpen, Timing.POPUP_MS, Timing.POPUP_MS));
        int w = currentWidth(font);
        boolean overButton = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + height;
        // Hover follows the cursor in both states, so the button keeps answering while its menu is open.
        float hp = Ease.outCubic(hover.ramp(overButton, Timing.HOVER_IN_MS, Timing.HOVER_OUT_MS));

        g.pose().pushMatrix();
        // Lifted only while open: closed, it has to stay under the dimming of a dialog opened on
        // top of the screen, like every other button. A new stratum is the only lift this GUI has.
        if (t > 0.001f) g.nextStratum();

        // Face, same recipe as StyledButton so it sits in the button row without standing out.
        int bgAlpha = (int) (0x30 + hp * 0x20);
        int bgG = (int) (0xFF - hp * 0x33);
        int bgB = (int) (0xFF - hp * 0xFF);
        if (t > 0.001f) g.fill(x, y, x + w, y + height, 0xF0101010);
        g.fill(x, y, x + w, y + height, (bgAlpha << 24) | (0xFF << 16) | (bgG << 8) | bgB);
        g.fill(x, y + height - 2, x + w, y + height, ((int) (0x60 + hp * 0x50) << 24) | 0xFFCC00);
        g.fill(x, y, x + w, y + 1, 0x20FFFFFF);
        g.fill(x, y, x + 1, y + height, 0x15FFFFFF);
        g.fill(x + w - 1, y, x + w, y + height, 0x15FFFFFF);

        // Dots: stacked while closed, side by side once open so the state is visible.
        int dot = Fade.grey((int) (0xCC + hp * 0x33));
        int cx = x + w / 2;
        int cy = y + (height - 2) / 2;
        for (int i = -1; i <= 1; i++) {
            int dx = Math.round(i * 4 * t);
            int dy = Math.round(i * 3 * (1 - t));
            g.fill(cx - 1 + dx, cy - 1 + dy, cx + 1 + dx, cy + 1 + dy, dot);
        }

        if (t > 0.001f) {
            int fullH = menuHeight();
            int menuH = Math.round(fullH * t);
            int top = y - menuH;
            g.fill(x, top, x + w, y, Fade.rgba(0x1A1A1A, t));
            g.fill(x, top, x + w, top + 1, Fade.alpha(BORDER, t));
            g.fill(x, top, x + 1, y, Fade.alpha(BORDER, t));
            g.fill(x + w - 1, top, x + w, y, Fade.alpha(BORDER, t));
            g.enableScissor(x, top, x + w, y);
            int ey = y - fullH + PADDING;
            for (int i = 0; i < entries.size(); i++) {
                boolean hot = isOpen && mouseX >= x && mouseX < x + w
                        && mouseY >= ey && mouseY < ey + ENTRY_H && mouseY >= top;
                float eh = Ease.outCubic(entryHover.get(i).ramp(hot, Timing.HOVER_IN_MS, Timing.HOVER_OUT_MS));
                if (eh > 0.001f) {
                    g.fill(x + 1, ey, x + w - 1, ey + ENTRY_H, Fade.rgba(0xFFFFFF, 0.25f * eh * t));
                    g.fill(x + 1, ey, x + 2, ey + ENTRY_H, Fade.rgba(0xFFCC00, eh * t));
                }
                int grey = Math.round(0xCC + eh * 0x33);
                g.text(font, entries.get(i).label(), x + TEXT_PAD + Math.round(eh * 2.0f),
                        ey + (ENTRY_H - 8) / 2, Fade.alpha(Fade.grey(grey), t), false);
                ey += ENTRY_H;
            }
            g.disableScissor();
        }
        g.pose().popMatrix();
    }

    /** Consumes every click while open: a click beside the menu closes it and does nothing else. */
    public boolean mouseClicked(double mx, double my, int button, Font font) {
        if (entries.isEmpty()) return false;
        int w = currentWidth(font);
        boolean onButton = mx >= x && mx < x + w && my >= y && my < y + height;
        if (!isOpen) {
            if (onButton && button == 0) {
                isOpen = true;
                return true;
            }
            return false;
        }
        isOpen = false;
        int ey = y - menuHeight() + PADDING;
        int index = (int) Math.floor((my - ey) / ENTRY_H);
        if (button == 0 && mx >= x && mx < x + w && index >= 0 && index < entries.size()) {
            entries.get(index).action().run();
        }
        return true;
    }

    public boolean keyPressed(int keyCode) {
        if (isOpen && keyCode == 256) {
            isOpen = false;
            return true;
        }
        return false;
    }
}
