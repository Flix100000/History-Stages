package net.bananemdnsa.historystages.data.graph.look;

/**
 * The choices of the three look editors, kept free of Minecraft types so the resolver runs under
 * plain JUnit.
 *
 * <p>The four enums the base style shares with the two areas end in {@code INHERIT}. That constant
 * only ever appears in the {@code view} and {@code window} tables, where it means "take the base
 * style's value"; the base table rejects it, and a resolved look never carries it.
 */
public final class Look {

    private Look() {}

    public static final String INHERIT = "INHERIT";

    /** Stored text meaning "follow the base style": an empty colour or the INHERIT constant. */
    public static boolean isInherit(String text) {
        return text == null || text.isEmpty() || INHERIT.equals(text);
    }

    // Shared with the base style.
    public enum BorderKind { LINE, VANILLA, NONE, INHERIT }
    public enum Corners { SQUARE, BEVELED, INHERIT }
    public enum ShadowKind { HARD, SOFT, NONE, INHERIT }
    public enum ButtonKind { BAR, VANILLA, OUTLINE, INHERIT }

    // Graph view.
    public enum Vignette { OFF, LIGHT, STRONG }
    public enum HoverLines { HIGHLIGHT, NOTHING, ONLY_ON_HOVER, CHAIN }
    public enum LineColors { STATE, SOURCE, GRADIENT }
    public enum Bundling { OFF, TARGETS, SOURCES, BOTH }
    public enum MapCorner { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }
    public enum LabelSize { SMALL, NORMAL, LARGE }
    public enum LabelBackground { NONE, BAND }
    public enum TooltipContent { OFF, NAME, NAME_STATE, NAME_STATE_DESCRIPTION }
    public enum TooltipBox { BASE, VANILLA }
    public enum TitleSize { NORMAL, LARGE }
    public enum Align { LEFT, CENTER }
    public enum BarBackground { NONE, BAND }
    public enum Divider { NONE, ACCENT, SUBTLE }
    public enum Progress { BAR, NUMBER, OFF }
    public enum ButtonPlacement { TITLE_BAR, BOTTOM }
    public enum Side { LEFT, RIGHT }
    public enum RowStyle { PLAIN, STRIPED, CARDS }
    public enum Selection { BAR, FILL }
    public enum SidebarSymbol { DIAMOND, STAGE_ICON, NONE }
    public enum SidebarSort { NAME, GRAPH, STATE }
    public enum LegendPos { BOTTOM_RIGHT, BOTTOM_LEFT, TOP_RIGHT }
    public enum LegendSize { NORMAL, SMALL }
    public enum LegendBox { BOX, FREE }

    // Stage window.
    public enum WindowBackground { COLOR, TEXTURE }
    public enum TileScale { X1, X2, X4 }
    public enum AccentEdge { TOP, LEFT, NONE }
    public enum HeaderLayout { LARGE, COMPACT, TITLE_ONLY }
    public enum IconTile { STAGE_SHAPE, SQUARE, ICON_ONLY, NONE }
    public enum CreatureSize { OFF, SMALL, LARGE }
    public enum HeaderBackground { NONE, BAND, TEXTURE }
    public enum StateStyle { OUTLINE, FILLED, TEXT }
    public enum HeadingKind { RULE, BAR, BAND, PLAIN }
    public enum Description { BOX, INDENT, QUOTE, PLAIN }
    public enum StageEntries { CHIPS, ROWS, TILES }
    public enum StateMarker { DIAMOND, DOT, STRIPE }
    public enum ItemEntries { SLOTS, LIST, GRID }
    public enum SlotStyle { VANILLA, DARK, BORDERLESS }
    public enum Spacing { NORMAL, TIGHT, WIDE }
    public enum StateColors { GRAPH, OWN }
    public enum ButtonPosition { CENTER, RIGHT, FULL }
}
