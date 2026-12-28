package net.bananemdnsa.historystages.client.editor.graph.card;

import java.util.ArrayList;
import java.util.List;

/** Left-to-right placement with wrapping, for the stage window's chips and slots. */
public final class FlowLayout {

    private FlowLayout() {}

    /**
     * Places items of the given widths in lines no wider than {@code maxWidth}. An item wider than
     * a whole line still gets one, on its own, rather than being dropped.
     *
     * @return one {@code {x, line}} per item, in input order
     */
    public static List<int[]> place(int[] widths, int maxWidth, int gap) {
        List<int[]> out = new ArrayList<>(widths.length);
        int x = 0;
        int line = 0;
        for (int w : widths) {
            if (x > 0 && x + w > maxWidth) {
                x = 0;
                line++;
            }
            out.add(new int[]{x, line});
            x += w + gap;
        }
        return out;
    }

    public static int lines(int[] widths, int maxWidth, int gap) {
        if (widths.length == 0) return 0;
        List<int[]> placed = place(widths, maxWidth, gap);
        return placed.get(placed.size() - 1)[1] + 1;
    }
}
