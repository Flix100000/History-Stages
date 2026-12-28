package net.bananemdnsa.historystages.client.editor.widget;

import net.bananemdnsa.historystages.client.editor.anim.Anim;
import net.bananemdnsa.historystages.client.editor.anim.Ease;
import net.bananemdnsa.historystages.client.editor.anim.Fade;
import net.bananemdnsa.historystages.client.editor.anim.Timing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;

/**
 * A right-click context menu overlay rendered on top of a screen. Entries can carry a colour
 * swatch, a tick, a hint on the right, a red "danger" look, or open a submenu beside them;
 * separators split the list into parts.
 */
public class ContextMenu {
    private static final int ITEM_HEIGHT = 16;
    private static final int SEPARATOR_HEIGHT = 5;
    private static final int PADDING = 4;
    private static final int MIN_WIDTH = 80;
    private static final int SWATCH = 7;
    private static final int DANGER = 0xFF7A70;
    private static final int HINT = 0x9A9A9A;
    private static final int TICK = 0x6FD29A;

    /** How far the menu drops into place while fading in. */
    private static final int SLIDE_PX = 4;

    private final List<Entry> entries = new ArrayList<>();
    private int x, y;
    private int menuWidth;
    private int menuHeight;
    private boolean visible = false;
    /** Fade/slide progress of the whole menu, reset each time it is shown. */
    private final Anim open = new Anim();
    /** Per-entry hover progress, indexed the same way {@link #entries} is. */
    private final List<Anim> entryHover = new ArrayList<>();
    /** Index of the entry whose submenu is open, or -1. */
    private int openSub = -1;

    public void addEntry(String label, Runnable action) {
        add(new Entry(label, action, -1, false, null, false, null, false));
    }

    /** An entry in red, for what removes or breaks something. */
    public void addDangerEntry(String label, Runnable action) {
        add(new Entry(label, action, -1, false, null, true, null, false));
    }

    /** Swatch for "nothing": a dashed empty box. */
    public static final int NO_COLOR = -2;

    /** An entry with a colour swatch before it ({@code rgb}, or {@link #NO_COLOR}) and a tick when {@code checked}. */
    public void addSwatchEntry(String label, int rgb, boolean checked, Runnable action) {
        add(new Entry(label, action, rgb, checked, null, false, null, false));
    }

    /** An entry that opens {@code submenu} beside it; {@code hint} (may be null) shows greyed on the right. */
    public void addSubmenu(String label, String hint, ContextMenu submenu) {
        add(new Entry(label, null, -1, false, hint, false, submenu, false));
    }

    public void addSeparator() {
        if (entries.isEmpty() || entries.get(entries.size() - 1).separator) return;
        add(new Entry("", null, -1, false, null, false, null, true));
    }

    private void add(Entry entry) {
        entries.add(entry);
        entryHover.add(new Anim());
    }

    public void show(int x, int y, Font font) {
        this.x = x;
        this.y = y;
        this.visible = true;
        this.openSub = -1;
        open.set(0.0f);
        for (Anim a : entryHover) {
            a.set(0.0f);
        }

        // Calculate width based on longest entry
        menuWidth = MIN_WIDTH;
        menuHeight = PADDING * 2;
        for (Entry e : entries) {
            int w = font.width(e.label) + PADDING * 2 + 4;
            if (hasSwatches()) w += SWATCH + 5;
            if (e.checked) w += 10;
            if (e.hint != null) w += font.width(e.hint) + 8;
            if (e.submenu != null) w += 10;
            menuWidth = Math.max(menuWidth, w);
            menuHeight += e.separator ? SEPARATOR_HEIGHT : ITEM_HEIGHT;
        }

        // Opened near the bottom of a long list, the menu used to hang off screen and take
        // "Remove", always the last entry, with it (#142).
        var window = Minecraft.getInstance().getWindow();
        this.x = MenuPlacement.fit(x, menuWidth, window.getGuiScaledWidth());
        this.y = MenuPlacement.fit(y, menuHeight, window.getGuiScaledHeight());
    }

    /** Whether any entry has a swatch, so every label in the menu starts at the same x. */
    private boolean hasSwatches() {
        for (Entry e : entries) if (e.swatch != -1) return true;
        return false;
    }

    /**
     * Opens the menu with its right edge at {@code rightX}. Used for a trigger button in
     * a screen's top-right corner, where anchoring by the left edge would push the menu
     * off screen — the width is only known once {@link #show} has measured the entries.
     */
    public void showRightAligned(int rightX, int y, Font font) {
        show(rightX, y, font);
        this.x = MenuPlacement.clamp(rightX - menuWidth, menuWidth,
                Minecraft.getInstance().getWindow().getGuiScaledWidth());
    }

    public void hide() {
        this.visible = false;
        if (openSub >= 0) entries.get(openSub).submenu.hide();
        openSub = -1;
    }

    public boolean isVisible() {
        return visible;
    }

    private int entryY(int index) {
        int ey = y + PADDING;
        for (int i = 0; i < index; i++) ey += entries.get(i).separator ? SEPARATOR_HEIGHT : ITEM_HEIGHT;
        return ey;
    }

    private int entryAt(double mouseX, double mouseY) {
        if (mouseX < x || mouseX > x + menuWidth) return -1;
        int ey = y + PADDING;
        for (int i = 0; i < entries.size(); i++) {
            int h = entries.get(i).separator ? SEPARATOR_HEIGHT : ITEM_HEIGHT;
            if (mouseY >= ey && mouseY < ey + h) return entries.get(i).separator ? -1 : i;
            ey += h;
        }
        return -1;
    }

    private boolean overSub(double mouseX, double mouseY) {
        return openSub >= 0 && entries.get(openSub).submenu.contains(mouseX, mouseY);
    }

    /** Whether the point lies on this menu or on its open submenu. */
    public boolean contains(double mouseX, double mouseY) {
        if (!visible) return false;
        return mouseX >= x && mouseX <= x + menuWidth && mouseY >= y && mouseY <= y + menuHeight
                || overSub(mouseX, mouseY);
    }

    private void openSubmenu(int index, Font font) {
        if (openSub == index) return;
        if (openSub >= 0) entries.get(openSub).submenu.hide();
        openSub = index;
        ContextMenu sub = entries.get(index).submenu;
        int ey = entryY(index) - PADDING;
        sub.show(x + menuWidth - 2, ey, font);
        // Pushed up only as far as needed. Flipped above its entry, as show() does for a menu at
        // the cursor, it could only be reached across the other entries, which close it.
        sub.y = MenuPlacement.clamp(ey, sub.menuHeight, Minecraft.getInstance().getWindow().getGuiScaledHeight());
        // No room on the right: open to the left instead.
        int screenW = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        if (x + menuWidth - 2 + sub.menuWidth > screenW) sub.x = Math.max(0, x - sub.menuWidth + 2);
        sub.open.set(1.0f);
    }

    public void render(GuiGraphics guiGraphics, Font font, int mouseX, int mouseY) {
        if (!visible) return;

        float fade = Ease.outCubic(open.ramp(1.0f, Timing.POPUP_MS));
        if (fade < 0.02f) return;

        // A submenu opens while its entry is pointed at and stays while the pointer is on it.
        // Where the two overlap the submenu wins, since it is drawn on top.
        int hoveredIndex = overSub(mouseX, mouseY) ? openSub : entryAt(mouseX, mouseY);
        if (hoveredIndex >= 0 && entries.get(hoveredIndex).submenu != null) {
            openSubmenu(hoveredIndex, font);
        } else if (openSub >= 0 && hoveredIndex >= 0 && !overSub(mouseX, mouseY)) {
            entries.get(openSub).submenu.hide();
            openSub = -1;
        }

        // Drop the last few pixels into place while fading, so the menu reads as arriving
        // from the click rather than blinking into existence.
        int slide = Math.round((1.0f - fade) * SLIDE_PX);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0f, slide, 0.0f);

        guiGraphics.fill(x, y, x + menuWidth, y + menuHeight, Fade.rgba(0x1A1A1A, fade));

        // Gold top accent line
        guiGraphics.fill(x, y, x + menuWidth, y + 2, Fade.rgba(0xFFCC00, fade));

        // Borders
        int borderColor = Fade.alpha(0x4A4A4A4A, fade);
        guiGraphics.fill(x, y + menuHeight - 1, x + menuWidth, y + menuHeight, borderColor);
        guiGraphics.fill(x, y, x + 1, y + menuHeight, borderColor);
        guiGraphics.fill(x + menuWidth - 1, y, x + menuWidth, y + menuHeight, borderColor);

        boolean swatchColumn = hasSwatches();
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            int entryY = entryY(i);
            if (entry.separator) {
                guiGraphics.fill(x + 4, entryY + 2, x + menuWidth - 4, entryY + 3, Fade.rgba(0x333333, fade));
                continue;
            }
            boolean hovered = i == hoveredIndex || i == openSub;
            float hp = Ease.outCubic(entryHover.get(i)
                    .ramp(hovered, Timing.HOVER_IN_MS, Timing.HOVER_OUT_MS));

            if (hp > 0.001f) {
                guiGraphics.fill(x + 1, entryY, x + menuWidth - 1, entryY + ITEM_HEIGHT,
                        Fade.rgba(0xFFFFFF, 0.25f * hp * fade));
                // Gold bar on the left edge — tells you which row will fire without relying
                // on the fill alone, which is easy to miss on a dark menu.
                guiGraphics.fill(x + 1, entryY, x + 2, entryY + ITEM_HEIGHT,
                        Fade.rgba(0xFFCC00, hp * fade));
            }

            // Hovered entries nudge right, following the highlight bar.
            int textX = x + PADDING + 2 + Math.round(hp * 2.0f);
            if (swatchColumn) {
                int sy = entryY + (ITEM_HEIGHT - SWATCH) / 2;
                if (entry.swatch >= 0) {
                    guiGraphics.fill(textX - 1, sy - 1, textX + SWATCH + 1, sy + SWATCH + 1, Fade.rgba(0x0B0B0B, fade));
                    guiGraphics.fill(textX, sy, textX + SWATCH, sy + SWATCH, Fade.rgba(entry.swatch, fade));
                } else if (entry.swatch == NO_COLOR) {
                    for (int d = 0; d < SWATCH; d += 2) {
                        int c = Fade.rgba(0x777777, fade);
                        guiGraphics.fill(textX + d, sy, textX + d + 1, sy + 1, c);
                        guiGraphics.fill(textX + d, sy + SWATCH - 1, textX + d + 1, sy + SWATCH, c);
                        guiGraphics.fill(textX, sy + d, textX + 1, sy + d + 1, c);
                        guiGraphics.fill(textX + SWATCH - 1, sy + d, textX + SWATCH, sy + d + 1, c);
                    }
                }
                textX += SWATCH + 5;
            }
            int textGrey = Math.round(0xCC + hp * 0x33);
            int textColor = entry.danger ? Fade.rgba(DANGER, fade) : Fade.alpha(Fade.grey(textGrey), fade);
            guiGraphics.drawString(font, entry.label, textX, entryY + 4, textColor, false);

            int right = x + menuWidth - PADDING - 2;
            if (entry.submenu != null) {
                guiGraphics.drawString(font, "\u25B8", right - font.width("\u25B8"), entryY + 4,
                        Fade.alpha(Fade.grey(textGrey), fade), false);
                right -= font.width("\u25B8") + 5;
            }
            if (entry.checked) {
                guiGraphics.drawString(font, "\u2714", right - font.width("\u2714"), entryY + 4, Fade.rgba(TICK, fade), false);
                right -= font.width("\u2714") + 5;
            }
            if (entry.hint != null) {
                guiGraphics.drawString(font, entry.hint, right - font.width(entry.hint), entryY + 4,
                        Fade.rgba(HINT, fade), false);
            }
        }

        guiGraphics.pose().popPose();

        if (openSub >= 0) {
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0, 0, 10);
            entries.get(openSub).submenu.render(guiGraphics, font, mouseX, mouseY);
            guiGraphics.pose().popPose();
        }
    }

    /**
     * @return true if the click was consumed by the context menu
     */
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!visible) return false;

        if (overSub(mouseX, mouseY)) {
            entries.get(openSub).submenu.mouseClicked(mouseX, mouseY, button);
            hide();
            return true;
        }
        if (mouseX >= x && mouseX <= x + menuWidth && mouseY >= y && mouseY <= y + menuHeight) {
            int index = entryAt(mouseX, mouseY);
            if (index < 0) return true;
            Entry entry = entries.get(index);
            if (entry.submenu != null) {
                // Opens on hover already; a click keeps it open.
                return true;
            }
            if (entry.action != null) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                hide();
                entry.action.run();
                return true;
            }
            hide();
            return true;
        }

        // Clicked outside — close menu
        hide();
        return true;
    }

    private record Entry(String label, Runnable action, int swatch, boolean checked, String hint, boolean danger,
                         ContextMenu submenu, boolean separator) {}
}
