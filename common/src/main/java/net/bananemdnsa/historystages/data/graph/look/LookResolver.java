package net.bananemdnsa.historystages.data.graph.look;

import net.bananemdnsa.historystages.data.graph.GraphColors;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Turns the stored text of the three look tables into resolved looks, folding the base style into
 * every area value left to follow it.
 *
 * <p>Takes a plain {@code path -> text} map so the real screens (synced config) and the editors
 * (entries being edited) resolve through the same code and cannot drift apart.
 */
public final class LookResolver {

    public static final String BASE = "look.base.";
    public static final String VIEW = "look.view.";
    public static final String WINDOW = "look.window.";

    public record Resolved(BaseLook base, ViewLook view, WindowLook window) {}

    private LookResolver() {}

    /** Every area leaf that follows the base style while left empty. */
    public static Set<String> baseBackedLeaves() {
        Set<String> out = new LinkedHashSet<>();
        for (List<LookSchema.Key> table : List.of(LookSchema.VIEW, LookSchema.WINDOW)) {
            for (LookSchema.Key k : table) if (k.baseBacked()) out.add(k.leaf());
        }
        return out;
    }

    public static Resolved resolve(Map<String, String> values) {
        Reader b = new Reader(values, BASE, LookSchema.BASE, null);
        BaseLook base = new BaseLook(b.color("accentColor"), b.color("boxColor"),
                b.color("borderColor"), b.color("textColor"), b.color("dimColor"),
                b.en("borderKind", Look.BorderKind.class), b.en("corners", Look.Corners.class),
                b.en("shadow", Look.ShadowKind.class), b.en("buttonKind", Look.ButtonKind.class),
                b.color("buttonColor"));

        Reader v = new Reader(values, VIEW, LookSchema.VIEW, b);
        ViewLook view = new ViewLook(
                v.color("gridColor"), v.num("canvasDarken"), v.en("vignette", Look.Vignette.class),
                v.num("lodCaptions"), v.num("lodIcons"),
                v.bool("minimap"), v.en("minimapCorner", Look.MapCorner.class), v.num("minimapSize"),
                v.en("hoverLines", Look.HoverLines.class), v.bool("lineShadow"),
                v.en("lineColors", Look.LineColors.class), v.en("bundleLines", Look.Bundling.class),
                v.num("bundleLength"), v.num("stubLength"),
                v.optColor("labelColor"), v.en("labelSize", Look.LabelSize.class),
                v.bool("labelShadow"), v.en("labelBackground", Look.LabelBackground.class),
                v.en("tooltipContent", Look.TooltipContent.class),
                v.en("tooltipBox", Look.TooltipBox.class),
                v.color("titleColor"), v.en("titleSize", Look.TitleSize.class),
                v.en("titleAlign", Look.Align.class), v.en("barBackground", Look.BarBackground.class),
                v.color("barColor"), v.en("divider", Look.Divider.class), v.color("accentColor"),
                v.en("progress", Look.Progress.class),
                v.en("buttonKind", Look.ButtonKind.class), v.color("buttonColor"),
                v.en("buttonPlacement", Look.ButtonPlacement.class), v.bool("zoomButtons"),
                v.en("sidebarSide", Look.Side.class), v.num("sidebarWidth"), v.color("boxColor"),
                v.num("sidebarOpacity"), v.en("rowStyle", Look.RowStyle.class),
                v.en("selection", Look.Selection.class), v.en("sidebarSymbol", Look.SidebarSymbol.class),
                v.en("sidebarSort", Look.SidebarSort.class), v.bool("groupByState"),
                v.bool("sidebarSearch"), v.color("textColor"), v.color("dimColor"),
                v.en("legendPos", Look.LegendPos.class), v.en("legendSize", Look.LegendSize.class),
                v.en("legendBox", Look.LegendBox.class), v.en("borderKind", Look.BorderKind.class),
                v.color("borderColor"), v.en("corners", Look.Corners.class),
                v.en("shadow", Look.ShadowKind.class));

        Reader w = new Reader(values, WINDOW, LookSchema.WINDOW, b);
        int accent = w.color("accentColor");
        WindowLook window = new WindowLook(
                w.en("background", Look.WindowBackground.class), w.color("boxColor"),
                w.text("texture"), w.num("textureDarken"), w.en("tileScale", Look.TileScale.class),
                w.num("opacity"), w.en("borderKind", Look.BorderKind.class), w.color("borderColor"),
                w.num("borderWidth"), w.en("corners", Look.Corners.class),
                w.en("accentEdge", Look.AccentEdge.class), accent, w.en("shadow", Look.ShadowKind.class),
                w.en("headerLayout", Look.HeaderLayout.class), w.en("iconTile", Look.IconTile.class),
                w.en("tilePosition", Look.Align.class),
                w.en("creature", Look.CreatureSize.class), w.bool("showSubtitle"),
                w.en("headerBackground", Look.HeaderBackground.class),
                w.en("stateStyle", Look.StateStyle.class), w.bool("showStageId"),
                w.en("titleSize", Look.TitleSize.class), w.color("titleColor"),
                w.color("textColor"), w.colorOr("headingColor", accent), w.color("dimColor"),
                w.en("headingKind", Look.HeadingKind.class), w.en("headingAlign", Look.Align.class),
                w.bool("counters"), w.en("description", Look.Description.class),
                w.en("stageEntries", Look.StageEntries.class), w.en("stateMarker", Look.StateMarker.class),
                w.en("itemEntries", Look.ItemEntries.class), w.en("slotStyle", Look.SlotStyle.class),
                w.en("spacing", Look.Spacing.class), w.en("stateColors", Look.StateColors.class),
                new int[]{w.color("unlockedColor"), w.color("reachableColor"),
                        w.color("lockedColor"), w.color("blockedColor")},
                w.en("buttonKind", Look.ButtonKind.class),
                w.en("buttonPosition", Look.ButtonPosition.class), w.color("buttonColor"),
                w.colorOr("buttonAccent", accent));
        return new Resolved(base, view, window);
    }

    /** Reads one table; {@code base} is where its base-backed keys fall back to, null for the base itself. */
    private static final class Reader {
        private final Map<String, String> values;
        private final String prefix;
        private final Map<String, LookSchema.Key> keys = new java.util.HashMap<>();
        private final Reader base;

        Reader(Map<String, String> values, String prefix, List<LookSchema.Key> schema, Reader base) {
            this.values = values;
            this.prefix = prefix;
            this.base = base;
            for (LookSchema.Key k : schema) keys.put(k.leaf(), k);
        }

        private LookSchema.Key key(String leaf) {
            LookSchema.Key k = keys.get(leaf);
            if (k == null) throw new IllegalArgumentException("No look key " + prefix + leaf);
            return k;
        }

        private String raw(String leaf) {
            return values.get(prefix + leaf);
        }

        private boolean inherits(String leaf) {
            return key(leaf).baseBacked() && Look.isInherit(raw(leaf));
        }

        int color(String leaf) {
            if (inherits(leaf)) return base.color(leaf);
            int def = GraphColors.parse(key(leaf).def(), 0);
            return GraphColors.parse(raw(leaf), def);
        }

        /** A base-backed colour whose fallback is another resolved value rather than a base key. */
        int colorOr(String leaf, int fallback) {
            String text = raw(leaf);
            if (Look.isInherit(text)) return fallback;
            return GraphColors.parse(text, fallback);
        }

        /** -1 when left empty, which callers read as "no override". */
        int optColor(String leaf) {
            String text = raw(leaf);
            if (text == null || text.isEmpty()) return -1;
            return GraphColors.parse(text, -1);
        }

        <E extends Enum<E>> E en(String leaf, Class<E> type) {
            LookSchema.Key k = key(leaf);
            // A missing key takes the schema default, which for most area keys is INHERIT.
            String text = raw(leaf);
            if (text == null) text = k.def();
            if (k.baseBacked() && Look.isInherit(text)) return base.en(leaf, type);
            E fallback = Enum.valueOf(type, Look.isInherit(k.def()) ? base.key(leaf).def() : k.def());
            if (Look.INHERIT.equals(text)) return fallback;
            try {
                return Enum.valueOf(type, text);
            } catch (IllegalArgumentException e) {
                return fallback;
            }
        }

        int num(String leaf) {
            LookSchema.Key k = key(leaf);
            int def = Integer.parseInt(k.def());
            String text = raw(leaf);
            if (text == null) return def;
            try {
                int v = Integer.parseInt(text.trim());
                return v < k.min() || v > k.max() ? def : v;
            } catch (NumberFormatException e) {
                return def;
            }
        }

        boolean bool(String leaf) {
            String text = raw(leaf);
            if ("true".equals(text)) return true;
            if ("false".equals(text)) return false;
            return Boolean.parseBoolean(key(leaf).def());
        }

        String text(String leaf) {
            String text = raw(leaf);
            return text == null || text.isBlank() ? key(leaf).def() : text;
        }
    }
}
