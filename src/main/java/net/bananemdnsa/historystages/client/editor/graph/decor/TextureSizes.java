package net.bananemdnsa.historystages.client.editor.graph.decor;

import net.bananemdnsa.historystages.util.DebugLogger;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Pixel size of a texture file, read from its PNG header once per path. A missing file answers
 * null, so the caller can skip drawing rather than show the missing-texture checkerboard.
 */
public final class TextureSizes {

    public record Size(ResourceLocation tex, int width, int height) {}

    private static final Size MISSING = new Size(null, 0, 0);
    private static final Map<String, Size> CACHE = new HashMap<>();
    /** Never cleared: the cache is, on every screen open, and the warning should say it once. */
    private static final java.util.Set<String> WARNED = new java.util.HashSet<>();

    private TextureSizes() {}

    public static Size get(String path) {
        if (path == null || path.isBlank()) return null;
        Size size = CACHE.computeIfAbsent(path, TextureSizes::read);
        return size == MISSING ? null : size;
    }

    public static void clear() {
        DecorRenderer.clearTextureCache();
        CACHE.clear();
    }

    private static Size read(String path) {
        ResourceLocation tex = ResourceLocation.tryParse(path.trim());
        if (tex != null) {
            var resource = Minecraft.getInstance().getResourceManager().getResource(tex);
            if (resource.isPresent()) {
                try (InputStream in = resource.get().open()) {
                    int[] size = net.bananemdnsa.historystages.data.graph.PngHeader.size(in.readNBytes(24));
                    if (size != null) return new Size(tex, size[0], size[1]);
                } catch (Exception ignored) {
                    // Falls through to the warning below.
                }
            }
        }
        if (WARNED.add(path)) DebugLogger.warn("Stage Graph", "Background picture not found: " + path);
        return MISSING;
    }
}
