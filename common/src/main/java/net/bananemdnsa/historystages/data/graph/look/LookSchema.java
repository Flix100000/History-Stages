package net.bananemdnsa.historystages.data.graph.look;

import java.util.List;

/**
 * Every key of {@code [look.base]}, {@code [look.view]} and {@code [look.window]}: its type,
 * default, range, the editor tab it sits on and whether it follows the base style.
 *
 * <p>One table rather than defaults spread over the config spec, the resolver and the editors:
 * those three read it, so a key added here appears everywhere at once.
 */
public final class LookSchema {

    private LookSchema() {}

    public enum Kind { COLOR, ENUM, INT, BOOL, TEXTURE }

    /**
     * @param baseBacked  follows the base style while left empty / {@code INHERIT}
     * @param emptyAllowed an empty colour is a legal stored value (base-backed, or "no override")
     */
    public record Key(String leaf, Kind kind, String def, Class<? extends Enum<?>> enumType,
                      int min, int max, boolean baseBacked, boolean emptyAllowed, String tab) {}

    private static Key color(String tab, String leaf, String def) {
        return new Key(leaf, Kind.COLOR, def, null, 0, 0, false, false, tab);
    }

    /** A colour that may be stored empty without following the base style. */
    private static Key optColor(String tab, String leaf) {
        return new Key(leaf, Kind.COLOR, "", null, 0, 0, false, true, tab);
    }

    private static Key inhColor(String tab, String leaf) {
        return new Key(leaf, Kind.COLOR, "", null, 0, 0, true, true, tab);
    }

    private static Key en(String tab, String leaf, Enum<?> def) {
        return new Key(leaf, Kind.ENUM, def.name(), def.getDeclaringClass(), 0, 0, false, false, tab);
    }

    private static Key inhEnum(String tab, String leaf, Class<? extends Enum<?>> type) {
        return new Key(leaf, Kind.ENUM, Look.INHERIT, type, 0, 0, true, false, tab);
    }

    /** May follow the base, but starts on its own value: the chrome it styles had that look before. */
    private static Key inhEnum(String tab, String leaf, Enum<?> def) {
        return new Key(leaf, Kind.ENUM, def.name(), def.getDeclaringClass(), 0, 0, true, false, tab);
    }

    private static Key num(String tab, String leaf, int def, int min, int max) {
        return new Key(leaf, Kind.INT, String.valueOf(def), null, min, max, false, false, tab);
    }

    private static Key bool(String tab, String leaf, boolean def) {
        return new Key(leaf, Kind.BOOL, String.valueOf(def), null, 0, 0, false, false, tab);
    }

    public static final List<Key> BASE = List.of(
            color("colors", "accentColor", "#FFCC00"),
            color("colors", "boxColor", "#1A1A1A"),
            color("colors", "borderColor", "#3D3D3D"),
            color("colors", "textColor", "#DDDDDD"),
            color("colors", "dimColor", "#7C7C7C"),
            en("form", "borderKind", Look.BorderKind.LINE),
            en("form", "corners", Look.Corners.SQUARE),
            en("form", "shadow", Look.ShadowKind.HARD),
            en("form", "buttonKind", Look.ButtonKind.BAR),
            color("form", "buttonColor", "#4A4126"));

    public static final List<Key> VIEW = List.of(
            color("canvas", "gridColor", "#FFFFFF"),
            num("canvas", "canvasDarken", 0, 0, 80),
            en("canvas", "vignette", Look.Vignette.OFF),
            num("canvas", "lodCaptions", 55, 0, 400),
            num("canvas", "lodIcons", 0, 0, 400),
            bool("minimap", "minimap", false),
            en("minimap", "minimapCorner", Look.MapCorner.TOP_RIGHT),
            num("minimap", "minimapSize", 140, 60, 240),
            en("lines", "hoverLines", Look.HoverLines.HIGHLIGHT),
            bool("lines", "lineShadow", false),
            en("lines", "lineColors", Look.LineColors.STATE),
            en("lines", "bundleLines", Look.Bundling.OFF),
            num("lines", "bundleLength", 20, 4, 80),
            num("lines", "stubLength", 0, 0, 60),
            optColor("names", "labelColor"),
            en("names", "labelSize", Look.LabelSize.NORMAL),
            bool("names", "labelShadow", false),
            en("names", "labelBackground", Look.LabelBackground.NONE),
            en("names", "tooltipContent", Look.TooltipContent.OFF),
            en("names", "tooltipBox", Look.TooltipBox.BASE),
            color("titlebar", "titleColor", "#FFFFFF"),
            en("titlebar", "titleSize", Look.TitleSize.NORMAL),
            en("titlebar", "titleAlign", Look.Align.CENTER),
            en("titlebar", "barBackground", Look.BarBackground.NONE),
            color("titlebar", "barColor", "#141416"),
            en("titlebar", "divider", Look.Divider.NONE),
            inhColor("titlebar", "accentColor"),
            en("titlebar", "progress", Look.Progress.BAR),
            inhEnum("buttons", "buttonKind", Look.ButtonKind.class),
            inhColor("buttons", "buttonColor"),
            en("buttons", "buttonPlacement", Look.ButtonPlacement.TITLE_BAR),
            bool("buttons", "zoomButtons", false),
            en("sidebar", "sidebarSide", Look.Side.LEFT),
            num("sidebar", "sidebarWidth", 165, 100, 260),
            inhColor("sidebar", "boxColor"),
            num("sidebar", "sidebarOpacity", 100, 30, 100),
            en("sidebar", "rowStyle", Look.RowStyle.PLAIN),
            en("sidebar", "selection", Look.Selection.BAR),
            en("sidebar", "sidebarSymbol", Look.SidebarSymbol.DIAMOND),
            en("sidebar", "sidebarSort", Look.SidebarSort.NAME),
            bool("sidebar", "groupByState", false),
            bool("sidebar", "sidebarSearch", true),
            inhColor("sidebar", "textColor"),
            inhColor("sidebar", "dimColor"),
            en("legend", "legendPos", Look.LegendPos.BOTTOM_RIGHT),
            en("legend", "legendSize", Look.LegendSize.NORMAL),
            en("legend", "legendBox", Look.LegendBox.BOX),
            inhEnum("legend", "borderKind", Look.BorderKind.class),
            inhColor("legend", "borderColor"),
            inhEnum("legend", "corners", Look.Corners.class),
            inhEnum("legend", "shadow", Look.ShadowKind.NONE));

    public static final List<Key> WINDOW = List.of(
            en("frame", "background", Look.WindowBackground.COLOR),
            inhColor("frame", "boxColor"),
            new Key("texture", Kind.TEXTURE, "minecraft:textures/block/deepslate_tiles.png",
                    null, 0, 0, false, false, "frame"),
            num("frame", "textureDarken", 40, 0, 90),
            en("frame", "tileScale", Look.TileScale.X1),
            num("frame", "opacity", 100, 30, 100),
            inhEnum("frame", "borderKind", Look.BorderKind.class),
            inhColor("frame", "borderColor"),
            num("frame", "borderWidth", 1, 0, 4),
            inhEnum("frame", "corners", Look.Corners.class),
            en("frame", "accentEdge", Look.AccentEdge.TOP),
            inhColor("frame", "accentColor"),
            inhEnum("frame", "shadow", Look.ShadowKind.class),
            en("header", "headerLayout", Look.HeaderLayout.LARGE),
            en("header", "iconTile", Look.IconTile.STAGE_SHAPE),
            en("header", "tilePosition", Look.Align.LEFT),
            en("header", "creature", Look.CreatureSize.LARGE),
            bool("header", "showSubtitle", true),
            en("header", "headerBackground", Look.HeaderBackground.NONE),
            en("header", "stateStyle", Look.StateStyle.OUTLINE),
            bool("header", "showStageId", false),
            en("header", "titleSize", Look.TitleSize.LARGE),
            color("header", "titleColor", "#FFFFFF"),
            inhColor("text", "textColor"),
            inhColor("text", "headingColor"),
            inhColor("text", "dimColor"),
            en("text", "headingKind", Look.HeadingKind.RULE),
            en("text", "headingAlign", Look.Align.LEFT),
            bool("text", "counters", true),
            en("text", "description", Look.Description.BOX),
            en("entries", "stageEntries", Look.StageEntries.CHIPS),
            en("entries", "stateMarker", Look.StateMarker.DIAMOND),
            en("entries", "itemEntries", Look.ItemEntries.SLOTS),
            en("entries", "slotStyle", Look.SlotStyle.VANILLA),
            en("entries", "spacing", Look.Spacing.NORMAL),
            en("entries", "stateColors", Look.StateColors.GRAPH),
            color("entries", "unlockedColor", "#44CC99"),
            color("entries", "reachableColor", "#DDBB44"),
            color("entries", "lockedColor", "#999999"),
            color("entries", "blockedColor", "#FF5555"),
            inhEnum("button", "buttonKind", Look.ButtonKind.class),
            en("button", "buttonPosition", Look.ButtonPosition.CENTER),
            inhColor("button", "buttonColor"),
            inhColor("button", "buttonAccent"));

    /** Tab order per table, as the editors show them. */
    public static final List<String> BASE_TABS = List.of("colors", "form");
    public static final List<String> VIEW_TABS =
            List.of("canvas", "lines", "names", "titlebar", "buttons", "sidebar", "legend", "minimap");
    public static final List<String> WINDOW_TABS = List.of("frame", "header", "text", "entries", "button");
}
