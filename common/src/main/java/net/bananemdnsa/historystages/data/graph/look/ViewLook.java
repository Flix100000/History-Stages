package net.bananemdnsa.historystages.data.graph.look;

/**
 * How the player's graph screen looks, with the base style already folded in.
 *
 * <p>Only the new keys live here. The graph keys that existed before the look editors (canvas
 * background, lines, title text, sidebar and legend switches) keep their own config entries and
 * are still read where they always were; the graph-view editor merely shows them.
 *
 * @param labelColor   {@code -1} when the node style's own label colour should be used
 * @param bundleLength length of a bundled trunk in pixels at zoom 1
 * @param stubLength   in grid cells; a longer line is drawn as two stubs until hovered, 0 = never
 * @param lodCaptions  zoom in percent below which the captions are hidden
 * @param lodIcons     zoom in percent below which the item icons go too and the lines thin out
 */
public record ViewLook(
        // canvas
        int gridColor, int canvasDarken, Look.Vignette vignette, int lodCaptions, int lodIcons,
        // minimap
        boolean minimap, Look.MapCorner minimapCorner, int minimapSize,
        // lines
        Look.HoverLines hoverLines, boolean lineShadow, Look.LineColors lineColors,
        Look.Bundling bundleLines, int bundleLength, int stubLength,
        // names
        int labelColor, Look.LabelSize labelSize, boolean labelShadow,
        Look.LabelBackground labelBackground, Look.TooltipContent tooltipContent,
        Look.TooltipBox tooltipBox,
        // title bar
        int titleColor, Look.TitleSize titleSize, Look.Align titleAlign,
        Look.BarBackground barBackground, int barColor, Look.Divider divider, int accent,
        Look.Progress progress,
        // buttons
        Look.ButtonKind buttonKind, int buttonColor, Look.ButtonPlacement buttonPlacement,
        boolean zoomButtons,
        // sidebar
        Look.Side sidebarSide, int sidebarWidth, int boxColor, int sidebarOpacity,
        Look.RowStyle rowStyle, Look.Selection selection, Look.SidebarSymbol sidebarSymbol,
        Look.SidebarSort sidebarSort, boolean groupByState, boolean sidebarSearch,
        int textColor, int dimColor,
        // legend
        Look.LegendPos legendPos, Look.LegendSize legendSize, Look.LegendBox legendBox,
        Look.BorderKind borderKind, int borderColor, Look.Corners corners, Look.ShadowKind shadow) {
}
