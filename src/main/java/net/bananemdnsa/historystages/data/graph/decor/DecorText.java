package net.bananemdnsa.historystages.data.graph.decor;

/** How many lines a text box shows. Lengths are pixels at zoom 1, {@code lineHeight} includes the text size. */
public final class DecorText {

    private DecorText() {}

    /** Lines that fit; half a pixel over still counts, or rounding would hide the last line. */
    public static int rows(double boxHeight, int padding, float lineHeight) {
        return Math.max(0, (int) Math.floor((boxHeight - 2 * padding + 1) / lineHeight + 1e-4));
    }

    /** The smallest box height that shows {@code lines} lines. */
    public static int neededPx(int lines, int padding, float lineHeight) {
        return (int) Math.ceil(lines * lineHeight) + 2 * padding;
    }
}
