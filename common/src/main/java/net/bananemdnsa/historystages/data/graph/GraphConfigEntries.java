package net.bananemdnsa.historystages.data.graph;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import net.bananemdnsa.historystages.GraphConfig;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.bananemdnsa.historystages.data.graph.look.LookKeys;
import net.bananemdnsa.historystages.data.graph.look.LookSchema;
import net.bananemdnsa.historystages.platform.ModConfigSpec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Turns {@link GraphConfig#GRAPH_SPEC} into the list of rows the editor draws.
 *
 * <p>Generated rather than hand-written: a hand-written entry per key would be a fourth place
 * where the graph's defaults live, and a key added later would silently never appear.
 */
public final class GraphConfigEntries {

    /** Top-level table that gets its own screen instead of rows in the tab. */
    public static final String STYLE = "style";

    /** Top-level table edited only through the three look editors. */
    public static final String LOOK = "look";

    /** Colour keys. String-typed, so nothing in the spec distinguishes them from text. */
    private static final Set<String> COLOR_PATHS = Set.of("edges.colorMet", "edges.colorNext", "edges.colorOpen", "canvas.backgroundColor");
    private static final Set<String> COLOR_LEAVES = Set.of("border", "fill", "labelColor", "tooltipBorder");

    /** Keys holding a texture path, likewise indistinguishable from plain text in the spec. */
    private static final Set<String> TEXTURE_PATHS = Set.of("canvas.backgroundTexture");

    /**
     * Keys edited with the rich text dialog rather than a one-line input: display strings that
     * may carry {@code &} colour codes, or a lang key instead of literal text. A plain input
     * shows neither what the codes do nor what the key resolves to.
     */
    private static final Set<String> RICH_TEXT_PATHS = Set.of("general.title");

    /**
     * Leaves the editor does not offer, even though they are in the spec.
     *
     * <p>Only {@code cornerRadius} so far, and only because nothing draws with it: the rounded
     * shape's corners are baked into a texture generated once at a fixed relative radius, which
     * {@code NodeShapes.rounded} documents. The value is carried all the way through
     * {@code ResolvedStyle} and never read. Leaving it in a toml nobody reads is one thing;
     * giving it a control with a live preview next to it would promise an effect that does not
     * exist. Delete this entry the day the shape stops coming from a fixed texture.
     */
    private static final Set<String> HIDDEN_LEAVES = Set.of("cornerRadius");

    private GraphConfigEntries() {}

    /**
     * The tables shown as sections in the tab, in declaration order, without {@link #STYLE}.
     * Keyed by table name (e.g. {@code canvas}).
     */
    public static Map<String, List<GraphKey>> sections() {
        Map<String, List<GraphKey>> out = new LinkedHashMap<>();
        UnmodifiableConfig spec = GraphConfig.GRAPH_SPEC.getSpec();
        for (UnmodifiableConfig.Entry entry : spec.entrySet()) {
            String table = entry.getKey();
            if (STYLE.equals(table) || LOOK.equals(table)) continue;
            if (!(entry.getRawValue() instanceof UnmodifiableConfig nested)) continue;
            List<GraphKey> keys = new ArrayList<>();
            collect(nested, table, keys);
            // Keys a look editor owns are shown there, not here as well.
            keys.removeIf(k -> LookKeys.ownedByEditor(k.path()).isPresent());
            if (!keys.isEmpty()) out.put(table, keys);
        }
        return out;
    }

    /**
     * The ten keys of one style block.
     *
     * @param collection {@code global} or {@code individual}
     * @param state      {@code unlocked}, {@code reachable} or {@code locked}
     */
    public static List<GraphKey> styleKeys(String collection, String state) {
        List<GraphKey> keys = new ArrayList<>();
        String prefix = STYLE + "." + collection + "." + state;
        Object raw = GraphConfig.GRAPH_SPEC.getSpec().getRaw(Arrays.asList(prefix.split("\\.")));
        if (raw instanceof UnmodifiableConfig nested) collect(nested, prefix, keys);
        return keys;
    }

    /** The keys one look editor shows, in its tab order. */
    public static List<GraphKey> lookKeys(LookKeys.Editor editor) {
        UnmodifiableConfig spec = GraphConfig.GRAPH_SPEC.getSpec();
        List<GraphKey> out = new ArrayList<>();
        for (String path : LookKeys.paths(editor)) {
            if (spec.getRaw(Arrays.asList(path.split("\\."))) instanceof ModConfigSpec.ValueSpec vs) {
                out.add(describe(path, vs));
            }
        }
        return out;
    }

    private static void collect(UnmodifiableConfig table, String prefix, List<GraphKey> out) {
        for (UnmodifiableConfig.Entry entry : table.entrySet()) {
            String path = prefix + "." + entry.getKey();
            Object raw = entry.getRawValue();
            if (raw instanceof UnmodifiableConfig nested) {
                collect(nested, path, out);
            } else if (raw instanceof ModConfigSpec.ValueSpec valueSpec) {
                if (HIDDEN_LEAVES.contains(entry.getKey())) continue;
                out.add(describe(path, valueSpec));
            }
        }
    }

    private static GraphKey describe(String path, ModConfigSpec.ValueSpec spec) {
        Object def = spec.getDefault();
        GraphKey.Kind kind = kindOf(path, def);

        Double min = null;
        Double max = null;
        ModConfigSpec.Range<?> range = spec.getRange();
        if (range != null && range.getMin() instanceof Number lo && range.getMax() instanceof Number hi) {
            min = lo.doubleValue();
            max = hi.doubleValue();
        }

        List<String> constants = List.of();
        String enumType = null;
        if (kind == GraphKey.Kind.ENUM) {
            Class<?> declaring = ((Enum<?>) def).getDeclaringClass();
            // INHERIT is reached through a row's clear button, never picked from the list.
            constants = Arrays.stream(declaring.getEnumConstants())
                    .map(c -> ((Enum<?>) c).name())
                    .filter(n -> !Look.INHERIT.equals(n))
                    .toList();
            enumType = declaring.getSimpleName();
        }

        return new GraphKey(path, kind, String.valueOf(def), min, max, constants, enumType);
    }

    /**
     * Derived from the default value's runtime class, not from {@code ValueSpec.getClazz()} —
     * that only gets set by defineEnum and defineInRange and reports Object for everything
     * declared with a plain define(...).
     */
    private static GraphKey.Kind kindOf(String path, Object def) {
        if (def instanceof Boolean) return GraphKey.Kind.BOOLEAN;
        if (def instanceof Integer || def instanceof Long) return GraphKey.Kind.INTEGER;
        if (def instanceof Double || def instanceof Float) return GraphKey.Kind.DOUBLE;
        if (def instanceof Enum<?>) return GraphKey.Kind.ENUM;

        if (isColorPath(path)) return GraphKey.Kind.COLOR;
        if (TEXTURE_PATHS.contains(path)) return GraphKey.Kind.TEXTURE;
        if (path.startsWith(STYLE + ".") && path.endsWith(".aura")) return GraphKey.Kind.TEXTURE;
        LookSchema.Key look = LookKeys.schemaKey(path);
        if (look != null && look.kind() == LookSchema.Kind.TEXTURE) return GraphKey.Kind.TEXTURE;
        if (RICH_TEXT_PATHS.contains(path)) return GraphKey.Kind.RICH_TEXT;
        return GraphKey.Kind.STRING;
    }

    /**
     * Whether a path holds a {@code #RRGGBB} colour. Public because the codec needs it too:
     * colours are String-typed, and a plain {@code define(...)} installs a validator that only
     * checks assignability, so {@code ValueSpec.test} passes any string at all.
     */
    public static boolean isColorPath(String path) {
        String leaf = path.substring(path.lastIndexOf('.') + 1);
        LookSchema.Key look = LookKeys.schemaKey(path);
        return COLOR_PATHS.contains(path)
                || (path.startsWith(STYLE + ".") && COLOR_LEAVES.contains(leaf))
                || (look != null && look.kind() == LookSchema.Kind.COLOR);
    }
}
