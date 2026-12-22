package net.bananemdnsa.historystages.data.graph;

import java.util.List;
import java.util.Locale;

/**
 * The canvas background as it gets drawn: graph.toml's three values with a stage's own block
 * laid over them field by field.
 *
 * <p>Modes are strings rather than {@code GraphConfig.CanvasBackground} because that enum lives
 * in a class that loads NeoForge's config types, and this has to stay reachable from JUnit.
 */
public record ResolvedCanvasBackground(String mode, String texture, int rgb) {

    public static final int DEFAULT_RGB = 0x17171A;
    /** graph.toml's stock backgroundTexture: a 16-pixel block made for tiling. */
    public static final String DEFAULT_TEXTURE = "minecraft:textures/block/polished_andesite.png";
    public static final List<String> MODES = List.of("GRID", "SOLID", "TEXTURE", "IMAGE");

    /**
     * The texture to show as one still picture, or "" for none. The stock tile texture counts as
     * none: blown up to the whole canvas it is one blurred block, and it is only there because
     * nobody picked a picture yet.
     */
    public String picture() {
        return DEFAULT_TEXTURE.equals(texture) ? "" : texture;
    }

    /** False where a texture covers the whole canvas, and the colour under it. */
    public boolean colorShows() {
        return switch (mode) {
            case "TEXTURE" -> texture.isEmpty();
            case "IMAGE" -> picture().isEmpty();
            default -> true;
        };
    }

    public static ResolvedCanvasBackground resolve(String baseMode, String baseTexture,
                                                   String baseColor, CanvasBackgroundStyle override) {
        String mode = override != null && override.mode != null ? override.mode : baseMode;
        String texture = override != null && override.texture != null ? override.texture : baseTexture;
        String color = override != null && override.color != null ? override.color : baseColor;

        String upper = mode == null ? "" : mode.trim().toUpperCase(Locale.ROOT);
        return new ResolvedCanvasBackground(
                MODES.contains(upper) ? upper : "GRID",
                texture == null ? "" : texture.trim(),
                GraphColors.parse(color, DEFAULT_RGB));
    }
}
