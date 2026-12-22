package net.bananemdnsa.historystages.data.graph.decor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.bananemdnsa.historystages.data.graph.GraphSettingsPaths;
import net.bananemdnsa.historystages.util.DebugLogger;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reads and writes {@code settings/graph_decor.json}: the pictures, text boxes and icons a pack
 * author placed on the stage map. Kept apart from the layout and stage files so a broken
 * decoration file can only ever cost the decoration.
 */
public final class GraphDecorData {

    /** Characters of compact JSON for one save or sync; see the packet size note on DecorValidator's limits. */
    public static final int MAX_JSON_BYTES = 512 * 1024;

    private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Gson COMPACT = new GsonBuilder().disableHtmlEscaping().create();

    private static Snapshot current = Snapshot.empty();

    private GraphDecorData() {}

    /** Objects in draw order (later ones on top within their layer). */
    public record Snapshot(List<DecorObject> objects) {
        public Snapshot {
            objects = List.copyOf(objects);
        }

        public static Snapshot empty() {
            return new Snapshot(List.of());
        }
    }

    // --- JSON ---

    public static String toJson(Snapshot snapshot) {
        return PRETTY.toJson(tree(snapshot));
    }

    public static String toCompactJson(Snapshot snapshot) {
        return COMPACT.toJson(tree(snapshot));
    }

    private static JsonObject tree(Snapshot snapshot) {
        JsonArray list = new JsonArray();
        for (DecorObject o : snapshot.objects()) list.add(write(o));
        JsonObject root = new JsonObject();
        root.add("objects", list);
        return root;
    }

    private static JsonObject write(DecorObject o) {
        JsonObject j = new JsonObject();
        j.addProperty("id", o.id());
        j.addProperty("kind", o.kind().name().toLowerCase(Locale.ROOT));
        j.addProperty("x", o.x());
        j.addProperty("y", o.y());
        j.addProperty("w", o.w());
        j.addProperty("h", o.h());
        j.addProperty("rotation", o.rotation());
        j.addProperty("opacity", o.opacity());
        j.addProperty("layer", o.layer().name().toLowerCase(Locale.ROOT));
        if (o.pin() != null) j.addProperty("pin", o.pin());
        if (o.visibility().type() != DecorVisibility.Type.ALWAYS) {
            JsonObject v = new JsonObject();
            v.addProperty("show", o.visibility().type().name().toLowerCase(Locale.ROOT));
            v.addProperty("stage", o.visibility().stage());
            j.add("visibility", v);
        }
        DecorObject.Extra extra = o.extra(), def = DecorObject.Extra.DEFAULT;
        if (extra.locked()) j.addProperty("locked", true);
        switch (o.kind()) {
            case IMAGE -> {
                j.addProperty("texture", o.texture());
                if (extra.freeSize()) j.addProperty("freeSize", true);
            }
            case TEXT -> {
                j.addProperty("text", o.text());
                j.addProperty("textColor", o.textColor());
                j.addProperty("frameColor", o.frameColor());
                j.addProperty("backColor", o.backColor());
                j.addProperty("backOpacity", o.backOpacity());
                j.addProperty("padding", o.padding());
                if (extra.textSize() != def.textSize()) j.addProperty("textSize", extra.textSize());
                if (extra.align() != def.align()) j.addProperty("align", extra.align().name().toLowerCase(Locale.ROOT));
            }
            case ITEM -> j.addProperty("icon", o.iconId());
            case ENTITY -> {
                j.addProperty("icon", o.iconId());
                if (extra.yaw() != def.yaw()) j.addProperty("yaw", extra.yaw());
                if (extra.zoom() != def.zoom()) j.addProperty("zoom", extra.zoom());
            }
        }
        return j;
    }

    /** Never throws: a broken file or entry is logged and left out. */
    public static Snapshot fromJson(String json) {
        if (json == null || json.isBlank()) return Snapshot.empty();
        List<DecorObject> objects = new ArrayList<>();
        try {
            JsonElement root = JsonParser.parseString(json);
            if (root == null || !root.isJsonObject()) return Snapshot.empty();
            JsonElement list = root.getAsJsonObject().get("objects");
            if (list == null || !list.isJsonArray()) return Snapshot.empty();
            for (JsonElement e : list.getAsJsonArray()) {
                DecorObject o = e.isJsonObject() ? read(e.getAsJsonObject()) : null;
                if (o != null) objects.add(o);
            }
        } catch (Exception e) {
            DebugLogger.error("Stage Graph", "Could not parse graph_decor.json: " + e.getMessage());
            return Snapshot.empty();
        }
        return new Snapshot(DecorValidator.sanitize(objects));
    }

    private static DecorObject read(JsonObject j) {
        DecorObject.Kind kind = enumOf(DecorObject.Kind.class, str(j, "kind", null));
        String id = str(j, "id", null);
        if (kind == null) {
            DebugLogger.error("Stage Graph", "Dropped decoration " + id + ": unknown kind");
            return null;
        }
        DecorObject.Layer layer = enumOf(DecorObject.Layer.class, str(j, "layer", "below_lines"));
        DecorVisibility visibility = DecorVisibility.ALWAYS;
        if (j.has("visibility") && j.get("visibility").isJsonObject()) {
            JsonObject v = j.getAsJsonObject("visibility");
            DecorVisibility.Type type = enumOf(DecorVisibility.Type.class, str(v, "show", "always"));
            visibility = type == null || type == DecorVisibility.Type.ALWAYS
                    ? (type == null ? new DecorVisibility(null, null) : DecorVisibility.ALWAYS)
                    : new DecorVisibility(type, str(v, "stage", null));
        }
        return new DecorObject(id, kind, num(j, "x", Double.NaN), num(j, "y", Double.NaN),
                num(j, "w", 1), num(j, "h", 1), num(j, "rotation", 0), num(j, "opacity", 1),
                layer, str(j, "pin", null), visibility,
                str(j, "texture", ""), str(j, "text", ""),
                str(j, "textColor", DecorObject.DEFAULT_TEXT_COLOR), str(j, "frameColor", ""),
                str(j, "backColor", DecorObject.DEFAULT_BACK_COLOR),
                num(j, "backOpacity", DecorObject.DEFAULT_BACK_OPACITY),
                (int) num(j, "padding", DecorObject.DEFAULT_PADDING), str(j, "icon", ""), readExtra(j));
    }

    private static DecorObject.Extra readExtra(JsonObject j) {
        DecorObject.Extra def = DecorObject.Extra.DEFAULT;
        DecorObject.Align align = enumOf(DecorObject.Align.class, str(j, "align", null));
        return new DecorObject.Extra(bool(j, "locked"), bool(j, "freeSize"),
                (int) num(j, "textSize", def.textSize()), align == null ? def.align() : align,
                (int) num(j, "yaw", def.yaw()), (int) num(j, "zoom", def.zoom()));
    }

    private static boolean bool(JsonObject j, String key) {
        JsonElement e = j.get(key);
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() && e.getAsBoolean();
    }

    private static String str(JsonObject j, String key, String def) {
        JsonElement e = j.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsString() : def;
    }

    private static double num(JsonObject j, String key, double def) {
        JsonElement e = j.get(key);
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) return def;
        return e.getAsDouble();
    }

    private static <E extends Enum<E>> E enumOf(Class<E> type, String name) {
        if (name == null) return null;
        try {
            return Enum.valueOf(type, name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // --- file access + in-memory state ---

    public static Snapshot get() {
        return current;
    }

    public static void set(Snapshot snapshot) {
        current = snapshot == null ? Snapshot.empty() : snapshot;
    }

    public static void load() {
        File file = GraphSettingsPaths.file(GraphSettingsPaths.DECOR_FILE);
        if (!file.exists()) {
            current = Snapshot.empty();
            return;
        }
        try {
            current = fromJson(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
        } catch (Exception e) {
            DebugLogger.error("Stage Graph", "Could not read graph_decor.json: " + e.getMessage());
            current = Snapshot.empty();
        }
    }

    /** Writes the file; an empty decoration removes it, so packs that never used it stay clean. */
    public static void save() {
        File file = GraphSettingsPaths.file(GraphSettingsPaths.DECOR_FILE);
        try {
            if (current.objects().isEmpty()) {
                Files.deleteIfExists(file.toPath());
            } else {
                Files.write(file.toPath(), toJson(current).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception e) {
            DebugLogger.error("Stage Graph", "Could not write graph_decor.json: " + e.getMessage());
        }
    }
}
