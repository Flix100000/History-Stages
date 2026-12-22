package net.bananemdnsa.historystages.data.graph.look;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Which {@code graph.toml} paths each look editor owns, and on which tab.
 *
 * <p>Besides the three {@code look} tables the graph-view editor takes over the graph's older
 * look keys. They keep their paths, so existing packs keep their values; they only stop being
 * rows in the Graph config tab.
 */
public final class LookKeys {

    public enum Editor { BASE, VIEW, WINDOW }

    /** The pre-existing keys the graph-view editor shows, in mockup order, with their tab. */
    private static final Map<String, String> MOVED = new LinkedHashMap<>();
    static {
        MOVED.put("canvas.background", "canvas");
        MOVED.put("canvas.backgroundColor", "canvas");
        MOVED.put("canvas.backgroundTexture", "canvas");
        MOVED.put("canvas.backgroundFit", "canvas");
        MOVED.put("canvas.backgroundTileSize", "canvas");
        MOVED.put("canvas.imageGrid", "canvas");
        MOVED.put("canvas.gridSize", "canvas");
        MOVED.put("canvas.animations", "canvas");
        MOVED.put("canvas.pulseReachable", "canvas");
        MOVED.put("edges.colorMet", "lines");
        MOVED.put("edges.colorNext", "lines");
        MOVED.put("edges.colorOpen", "lines");
        MOVED.put("edges.width", "lines");
        MOVED.put("edges.styleMet", "lines");
        MOVED.put("edges.styleOpen", "lines");
        MOVED.put("edges.routing", "lines");
        MOVED.put("edges.arrowheads", "lines");
        MOVED.put("edges.orGroupStyle", "lines");
        MOVED.put("general.title", "titlebar");
        MOVED.put("general.showSidebar", "sidebar");
        MOVED.put("general.sidebarOpen", "sidebar");
        MOVED.put("general.showLegend", "legend");
        MOVED.put("general.legendOpen", "legend");
    }

    private LookKeys() {}

    public static Optional<Editor> ownedByEditor(String path) {
        if (path.startsWith(LookResolver.BASE)) return Optional.of(Editor.BASE);
        if (path.startsWith(LookResolver.VIEW)) return Optional.of(Editor.VIEW);
        if (path.startsWith(LookResolver.WINDOW)) return Optional.of(Editor.WINDOW);
        if (MOVED.containsKey(path)) return Optional.of(Editor.VIEW);
        return Optional.empty();
    }

    /** True for an area key that may be left to follow the base style. */
    public static boolean inheritable(String path) {
        LookSchema.Key k = schemaKey(path);
        return k != null && k.baseBacked();
    }

    /** True for a row that may be sent back to empty or inherit with a clear ×. */
    public static boolean clearable(String path) {
        return inheritable(path) || emptyColorAllowed(path);
    }

    /** True where an empty colour is a legal stored value. */
    public static boolean emptyColorAllowed(String path) {
        // The one colour of a node style that ships empty.
        if (path.startsWith("style.") && path.endsWith(".tooltipBorder")) return true;
        LookSchema.Key k = schemaKey(path);
        return k != null && k.kind() == LookSchema.Kind.COLOR && k.emptyAllowed();
    }

    /** The schema entry for a {@code look.*} path, or null for any other path. */
    public static LookSchema.Key schemaKey(String path) {
        for (Editor e : Editor.values()) {
            String prefix = prefix(e);
            if (!path.startsWith(prefix)) continue;
            String leaf = path.substring(prefix.length());
            for (LookSchema.Key k : schema(e)) if (k.leaf().equals(leaf)) return k;
        }
        return null;
    }

    public static String tab(String path) {
        String moved = MOVED.get(path);
        if (moved != null) return moved;
        LookSchema.Key k = schemaKey(path);
        return k == null ? null : k.tab();
    }

    public static List<String> tabs(Editor editor) {
        return switch (editor) {
            case BASE -> LookSchema.BASE_TABS;
            case VIEW -> LookSchema.VIEW_TABS;
            case WINDOW -> LookSchema.WINDOW_TABS;
        };
    }

    /**
     * Every path the editor shows, tab by tab in tab order; within a tab the moved keys come
     * first, as the mockup has them above the new ones.
     */
    public static List<String> paths(Editor editor) {
        List<String> out = new ArrayList<>();
        for (String tab : tabs(editor)) {
            if (editor == Editor.VIEW) {
                MOVED.forEach((path, t) -> { if (t.equals(tab)) out.add(path); });
            }
            for (LookSchema.Key k : schema(editor)) {
                if (k.tab().equals(tab)) out.add(prefix(editor) + k.leaf());
            }
        }
        return out;
    }

    public static String prefix(Editor editor) {
        return switch (editor) {
            case BASE -> LookResolver.BASE;
            case VIEW -> LookResolver.VIEW;
            case WINDOW -> LookResolver.WINDOW;
        };
    }

    public static List<LookSchema.Key> schema(Editor editor) {
        return switch (editor) {
            case BASE -> LookSchema.BASE;
            case VIEW -> LookSchema.VIEW;
            case WINDOW -> LookSchema.WINDOW;
        };
    }
}
