package net.bananemdnsa.historystages.client.editor.graph.card;

/**
 * How the stage card fits a preview: the size it is laid out at, and the scale it is drawn with.
 * Cutting it off instead would leave a small preview with a header and none of the entries.
 *
 * @param width       layout width, before scaling; so are the heights
 * @param bodyVisible the part of the body in view; the rest scrolls
 */
public record CardFit(int width, int headerH, int bodyH, int bodyVisible, int height, float scale) {

    /** The window's widest in the game. */
    static final int MAX_WIDTH = 420;
    /** Below this the header alone breaks into more lines than there is room for. */
    static final int MIN_WIDTH = 240;
    /** Body worth showing at once: a heading and two rows of entries. */
    static final int MIN_BODY = 90;
    /** At GUI scale 2 this is one screen pixel per font pixel. */
    static final float MIN_SCALE = 0.5f;

    static final int BUTTON_GAP = 8;
    private static final int CHROME = StageCardRenderer.PAD * 2 + BUTTON_GAP + StageCardRenderer.BUTTON_H;

    public interface Measure {
        /** Header and body height at a layout width. */
        int[] heights(int width);
    }

    /** @param w,h the room on screen */
    public static CardFit of(int w, int h, Measure measure) {
        float scale = Math.max(MIN_SCALE, Math.min(1f, w / (float) MIN_WIDTH));
        int width = layoutWidth(w, scale);
        int[] heights = measure.heights(width);
        // Smaller makes it wider, which may change the line breaks: once more is close enough.
        for (int i = 0; i < 2; i++) {
            int wanted = CHROME + heights[0] + Math.min(heights[1], MIN_BODY);
            float next = Math.max(MIN_SCALE, Math.min(scale, h / (float) wanted));
            if (next >= scale) break;
            scale = next;
            width = layoutWidth(w, scale);
            heights = measure.heights(width);
        }
        int chrome = CHROME + heights[0];
        int body = Math.max(0, Math.min(heights[1], (int) (h / scale) - chrome));
        return new CardFit(width, heights[0], heights[1], body, chrome + body, scale);
    }

    private static int layoutWidth(int w, float scale) {
        return Math.min(MAX_WIDTH, (int) (w / scale + 0.01f));
    }
}
