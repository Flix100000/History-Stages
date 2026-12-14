package net.bananemdnsa.historystages.client.editor.widget.popup;

/**
 * Keeps a list popup on screen. Plain Java so it can be tested; the popups themselves touch
 * Minecraft.
 */
public final class PopupLayout {

    private static final int MARGIN = 4;

    private PopupLayout() {}

    /**
     * How many list rows to show: no more than there are, no more than {@code maxRows}, and no
     * more than fit with the header and footer ({@code chrome}) on a screen this high. At least one.
     */
    public static int fitRows(int items, int maxRows, int screenHeight, int chrome, int rowHeight) {
        int room = (screenHeight - 2 * MARGIN - chrome) / rowHeight;
        return Math.max(1, Math.min(Math.min(items, maxRows), room));
    }

    /** The panel's top edge, moved up if its bottom would leave the screen, never above the margin. */
    public static int clampTop(int top, int height, int screenHeight) {
        return Math.max(MARGIN, Math.min(top, screenHeight - height - MARGIN));
    }
}
