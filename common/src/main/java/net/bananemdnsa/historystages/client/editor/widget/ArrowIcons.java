package net.bananemdnsa.historystages.client.editor.widget;

import net.minecraft.client.gui.GuiGraphics;

import java.util.Map;

/**
 * The arrows for undo, redo and reset, drawn pixel by pixel. Minecraft's own font does not have
 * them, and its fallback draws them at half the size of the text around them.
 */
public final class ArrowIcons {

    public static final String RESET = "\u21BA";

    private static final Map<String, String[]> ICONS = Map.of(
            RESET, new String[]{
                    "#..####..",
                    "#.#....#.",
                    "##......#",
                    "####....#",
                    "........#",
                    "........#",
                    "#.......#",
                    ".#.....#.",
                    "..#####.."},
            "\u21B6", new String[]{
                    "..#......",
                    ".##......",
                    "#######..",
                    ".##....#.",
                    "..#.....#",
                    "........#",
                    ".......#.",
                    "...####.."},
            "\u21B7", new String[]{
                    "......#..",
                    "......##.",
                    "..#######",
                    ".#....##.",
                    "#.....#..",
                    "#........",
                    ".#.......",
                    "..####..."});

    private ArrowIcons() {}

    /** @return false, with nothing drawn, for a text that is none of the arrows */
    public static boolean draw(GuiGraphics g, String arrow, int centerX, int centerY, int color) {
        String[] rows = ICONS.get(arrow);
        if (rows == null) return false;
        int top = centerY - rows.length / 2;
        for (int i = 0; i < rows.length; i++) {
            String row = rows[i];
            int left = centerX - row.length() / 2;
            for (int from = row.indexOf('#'); from >= 0; ) {
                int to = row.indexOf('.', from);
                if (to < 0) to = row.length();
                g.fill(left + from, top + i, left + to, top + i + 1, color);
                from = row.indexOf('#', to);
            }
        }
        return true;
    }
}
