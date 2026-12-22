package net.bananemdnsa.historystages.client.editor.graph.node;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.bananemdnsa.historystages.util.DebugLogger;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Size and animation of each aura texture, read once per path. A strip with a {@code .mcmeta}
 * is cut into square frames; GUI textures do not tick on their own, so the renderer picks the
 * frame by UV.
 */
public final class AuraTextures {

    /** The nine shipped auras, in picker order. */
    public static final List<String> SHIPPED = List.of("fire", "frost", "void", "nature", "sparks", "storm", "holy", "poison", "smoke");

    /** {@code size}: side of one square frame in pixels. */
    public record Info(ResourceLocation tex, int frameCount, int frametimeTicks, int size) {}

    public static final Info NONE = new Info(null, 0, 0, 0);

    private static final Map<String, Info> CACHE = new HashMap<>();

    private AuraTextures() {}

    public static String shippedPath(String name) {
        return "historystages:textures/graph/aura/" + name + ".png";
    }

    /** Never null; {@link #NONE} for a blank path or a texture that is not there. */
    public static Info get(String path) {
        if (path == null || path.isEmpty()) return NONE;
        Info cached = CACHE.get(path);
        if (cached != null) return cached;
        Info info = load(path);
        CACHE.put(path, info);
        return info;
    }

    /** Shipped auras first, then whatever packs put under {@code textures/graph/aura}. */
    public static List<String> available() {
        List<String> out = new java.util.ArrayList<>();
        for (String name : SHIPPED) out.add(shippedPath(name));
        List<String> extra = new java.util.ArrayList<>();
        for (ResourceLocation rl : Minecraft.getInstance().getResourceManager()
                .listResources("textures/graph/aura", p -> p.getPath().endsWith(".png")).keySet()) {
            String id = rl.toString();
            if (!out.contains(id)) extra.add(id);
        }
        extra.sort(String::compareToIgnoreCase);
        out.addAll(extra);
        return out;
    }

    /** After a resource reload a pack may have added, removed or re-cut textures. */
    public static void clear() {
        CACHE.clear();
    }

    private static Info load(String path) {
        ResourceLocation tex = ResourceLocation.tryParse(path);
        if (tex == null) return missing(path);
        var manager = Minecraft.getInstance().getResourceManager();
        Optional<Resource> png = manager.getResource(tex);
        if (png.isEmpty()) return missing(path);
        int w, h;
        try (InputStream in = png.get().open()) {
            // Width and height sit at fixed offsets in a PNG's IHDR chunk; no need to decode it.
            byte[] head = in.readNBytes(24);
            if (head.length < 24) return missing(path);
            w = readInt(head, 16);
            h = readInt(head, 20);
        } catch (Exception e) {
            return missing(path);
        }
        if (w <= 0 || h <= 0) return missing(path);
        int frames = 1, frametime = 1;
        Optional<Resource> meta = manager.getResource(tex.withPath(tex.getPath() + ".mcmeta"));
        if (meta.isPresent() && h > w && h % w == 0) {
            frames = h / w;
            try (var reader = new InputStreamReader(meta.get().open(), StandardCharsets.UTF_8)) {
                JsonObject anim = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("animation");
                if (anim != null && anim.has("frametime")) frametime = Math.max(1, anim.get("frametime").getAsInt());
            } catch (Exception e) {
                DebugLogger.warn("Stage Graph", "Unreadable aura animation " + path + ".mcmeta: " + e.getMessage());
            }
        }
        return new Info(tex, frames, frametime, w);
    }

    private static Info missing(String path) {
        DebugLogger.warn("Stage Graph", "Aura texture not found: " + path);
        return NONE;
    }

    private static int readInt(byte[] b, int at) {
        return ((b[at] & 0xFF) << 24) | ((b[at + 1] & 0xFF) << 16) | ((b[at + 2] & 0xFF) << 8) | (b[at + 3] & 0xFF);
    }
}
