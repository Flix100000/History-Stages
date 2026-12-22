package net.bananemdnsa.historystages.client.editor.graph.style;

import net.bananemdnsa.historystages.client.editor.anim.Fade;
import net.bananemdnsa.historystages.client.editor.graph.node.NodeTextures;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/**
 * Boxes, buttons and headings drawn from look values. Shared by the graph screen, the stage
 * window and the look editors' previews, so a preview is the real drawing and not a copy of it.
 *
 * <p>Colours passed as {@code rgb} are {@code 0xRRGGBB}; a fill passed as {@code argb} already
 * carries its opacity.
 */
public final class LookPainter {

    private LookPainter() {}

    private static final ResourceLocation VANILLA_BUTTON = ResourceLocation.withDefaultNamespace("widget/button");
    private static final ResourceLocation VANILLA_BUTTON_HOVER = ResourceLocation.withDefaultNamespace("widget/button_highlighted");
    private static final ResourceLocation VANILLA_BUTTON_OFF = ResourceLocation.withDefaultNamespace("widget/button_disabled");

    /** How far {@link #box} reaches outside its rect for the given shadow; callers keep this free. */
    public static int shadowReach(Look.ShadowKind shadow) {
        return switch (shadow) {
            case HARD -> 4;
            case SOFT -> 3;
            default -> 0;
        };
    }

    /** Shadow, fill and border of one box. The fill is skipped when its alpha is zero. */
    public static void box(GuiGraphics g, int x, int y, int w, int h, int argbFill,
                           Look.BorderKind kind, int borderRgb, int borderWidth,
                           Look.Corners corners, Look.ShadowKind shadow) {
        if (w <= 0 || h <= 0) return;
        boolean bevel = corners == Look.Corners.BEVELED && w >= 6 && h >= 6;
        shadow(g, x, y, w, h, shadow, bevel);
        if ((argbFill >>> 24) != 0) shape(g, x, y, w, h, bevel, argbFill);
        border(g, x, y, w, h, kind, borderRgb, borderWidth, bevel);
    }

    public static void shadow(GuiGraphics g, int x, int y, int w, int h, Look.ShadowKind shadow, boolean bevel) {
        switch (shadow) {
            case HARD -> shape(g, x + 4, y + 4, w, h, bevel, 0x73000000);
            case SOFT -> {
                // Three widening rings, each fainter: reads as a blur without a blur pass.
                for (int i = 3; i >= 1; i--) {
                    shape(g, x - i + 1, y - i + 3, w + 2 * i - 2, h + 2 * i - 2, bevel, (0x30 - i * 8) << 24);
                }
            }
            default -> { }
        }
    }

    /** A filled rect, or with 2 px cut corners. */
    public static void shape(GuiGraphics g, int x, int y, int w, int h, boolean bevel, int argb) {
        if (!bevel) {
            g.fill(x, y, x + w, y + h, argb);
            return;
        }
        g.fill(x + 2, y, x + w - 2, y + 1, argb);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, argb);
        g.fill(x, y + 2, x + w, y + h - 2, argb);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, argb);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, argb);
    }

    public static void border(GuiGraphics g, int x, int y, int w, int h, Look.BorderKind kind,
                              int borderRgb, int borderWidth, boolean bevel) {
        switch (kind) {
            case LINE -> {
                int c = 0xFF000000 | borderRgb;
                for (int i = 0; i < borderWidth; i++) {
                    ring(g, x + i, y + i, w - 2 * i, h - 2 * i, bevel && i == 0, c);
                }
            }
            case VANILLA -> {
                // The inventory panel's bevel: dark outline, light top-left, shade bottom-right.
                ring(g, x, y, w, h, bevel, 0xFF000000 | borderRgb);
                g.fill(x + 1, y + 1, x + w - 2, y + 2, 0x50FFFFFF);
                g.fill(x + 1, y + 2, x + 2, y + h - 2, 0x50FFFFFF);
                g.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, 0x60000000);
                g.fill(x + w - 2, y + 1, x + w - 1, y + h - 2, 0x60000000);
            }
            default -> { }
        }
    }

    private static void ring(GuiGraphics g, int x, int y, int w, int h, boolean bevel, int argb) {
        if (w <= 1 || h <= 1) return;
        if (!bevel) {
            g.fill(x, y, x + w, y + 1, argb);
            g.fill(x, y + h - 1, x + w, y + h, argb);
            g.fill(x, y + 1, x + 1, y + h - 1, argb);
            g.fill(x + w - 1, y + 1, x + w, y + h - 1, argb);
            return;
        }
        g.fill(x + 2, y, x + w - 2, y + 1, argb);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, argb);
        g.fill(x, y + 2, x + 1, y + h - 2, argb);
        g.fill(x + w - 1, y + 2, x + w, y + h - 2, argb);
        // The diagonal of each cut corner.
        g.fill(x + 1, y + 1, x + 2, y + 2, argb);
        g.fill(x + w - 2, y + 1, x + w - 1, y + 2, argb);
        g.fill(x + 1, y + h - 2, x + 2, y + h - 1, argb);
        g.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, argb);
    }

    /**
     * Tiles a texture over the rect as one quad, darkened and at {@code alpha} 0..255, so a lower
     * opacity shows the screen behind rather than just going darker.
     *
     * @return false when the pack does not ship the texture and nothing was drawn
     */
    public static boolean textureFill(GuiGraphics g, int x, int y, int w, int h, String texture,
                                      int tilePx, int darkenPercent, int alpha) {
        ResourceLocation tex = ResourceLocation.tryParse(texture);
        if (tex == null || w <= 0 || h <= 0 || tilePx <= 0 || !shipped(tex)) return false;
        float shade = 1f - Math.max(0, Math.min(100, darkenPercent)) / 100f;
        NodeTextures.repeatingQuad(g, tex, x, y, x + w, y + h, 0, 0, (float) w / tilePx, (float) h / tilePx,
                shade, alpha / 255f);
        return true;
    }

    /** Asked once per texture: a look editor redraws its preview every frame. */
    private static final Map<ResourceLocation, Boolean> SHIPPED = new HashMap<>();

    /** After a resource reload: a pack switched on or off may add or remove textures. */
    public static void forgetTextures() {
        SHIPPED.clear();
    }

    private static boolean shipped(ResourceLocation tex) {
        return SHIPPED.computeIfAbsent(tex, t ->
                Minecraft.getInstance().getResourceManager().getResource(t).isPresent());
    }

    /** Texture tile size in pixels for a tile-scale setting. */
    public static int tilePx(Look.TileScale scale) {
        return switch (scale) {
            case X1 -> 16;
            case X2 -> 32;
            case X4 -> 64;
        };
    }

    /**
     * One button face plus centred label.
     *
     * @param hover 0..1, already eased
     */
    public static void button(GuiGraphics g, Font font, Component text, int x, int y, int w, int h,
                              Look.ButtonKind kind, int colorRgb, int accentRgb, int textRgb,
                              float hover, boolean active) {
        switch (kind) {
            case VANILLA -> {
                ResourceLocation sprite = !active ? VANILLA_BUTTON_OFF : hover > 0.5f ? VANILLA_BUTTON_HOVER : VANILLA_BUTTON;
                g.blitSprite(sprite, x, y, w, h);
                int tc = active ? 0xFFFFFFFF : 0xFFA0A0A0;
                g.drawCenteredString(font, text, x + w / 2, y + (h - 8) / 2, tc);
                return;
            }
            case OUTLINE -> {
                if (hover > 0.001f) g.fill(x, y, x + w, y + h, Fade.rgba(accentRgb, hover * 0.15f));
                ring(g, x, y, w, h, false, active ? Fade.rgba(accentRgb, 0.6f + hover * 0.4f) : 0x40FFFFFF);
            }
            default -> {
                // BAR: the editor's own button, coloured by the look.
                int face = active ? (int) (0xB0 + hover * 0x40) : 0x50;
                g.fill(x, y, x + w, y + h, (face << 24) | colorRgb);
                g.fill(x, y + h - 2, x + w, y + h, active ? Fade.rgba(accentRgb, 0.55f + hover * 0.45f) : 0x40FFFFFF);
                g.fill(x, y, x + w, y + 1, 0x20FFFFFF);
            }
        }
        int tc = active ? 0xFF000000 | textRgb : 0xFF666666;
        g.drawCenteredString(font, text, x + w / 2, y + (h - 8) / 2, tc);
    }

    /**
     * A section heading across {@code left..right}, with an optional counter at the far end.
     *
     * @return the heading's height, so callers can step past it
     */
    public static int heading(GuiGraphics g, Font font, Component text, String counter, int left, int right,
                              int top, Look.HeadingKind kind, Look.Align align, int colorRgb, int dimRgb) {
        int c = 0xFF000000 | colorRgb;
        int textW = font.width(text);
        int counterW = counter == null ? 0 : font.width(counter);
        int pad = kind == Look.HeadingKind.BAR ? 6 : kind == Look.HeadingKind.BAND ? 4 : 0;
        int tx = align == Look.Align.CENTER ? (left + right - textW) / 2 : left + pad;
        int h = kind == Look.HeadingKind.BAND ? 13 : 11;
        int ty = top + (h - 8) / 2;
        switch (kind) {
            case BAND -> g.fill(left, top, right, top + h, Fade.rgba(colorRgb, 0.18f));
            case BAR -> g.fill(left, top + 1, left + 2, top + h - 1, c);
            case RULE -> {
                int ly = top + h / 2;
                int lineEnd = counter == null ? right : right - counterW - 4;
                if (align == Look.Align.CENTER) {
                    g.fill(left, ly, tx - 4, ly + 1, Fade.rgba(colorRgb, 0.35f));
                    g.fill(tx + textW + 4, ly, lineEnd, ly + 1, Fade.rgba(colorRgb, 0.35f));
                } else {
                    g.fill(tx + textW + 4, ly, lineEnd, ly + 1, Fade.rgba(colorRgb, 0.35f));
                }
            }
            default -> { }
        }
        g.drawString(font, text, tx, ty, c, false);
        if (counter != null) g.drawString(font, counter, right - counterW - pad, ty, 0xFF000000 | dimRgb, false);
        return h;
    }
}
