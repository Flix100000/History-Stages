package net.bananemdnsa.historystages.client.editor.widget.list;

import net.bananemdnsa.historystages.client.editor.anim.Fade;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;

/** Lights up one row for a moment, so a jump from the config search shows where it landed. */
public final class RowFlash {

    private static final long HOLD_MS = 600;
    private static final long FADE_MS = 1200;

    private String key;
    private long startedAt = -1;

    public void start(String key) {
        this.key = key;
        // Counted from the first frame drawn, not from here: opening a screen can take a while.
        this.startedAt = -1;
    }

    /** Call before drawing the row itself, so its text stays on top. */
    public void render(GuiGraphics g, String rowKey, int left, int top, int right, int bottom) {
        if (key == null || !key.equals(rowKey)) return;
        long now = Util.getMillis();
        if (startedAt < 0) startedAt = now;
        long age = now - startedAt;
        if (age >= HOLD_MS + FADE_MS) {
            key = null;
            return;
        }
        float strength = age <= HOLD_MS ? 1.0f : 1.0f - (age - HOLD_MS) / (float) FADE_MS;
        g.fill(left, top, right, bottom, Fade.rgba(0xFFCC00, 0.35f * strength));
    }
}
