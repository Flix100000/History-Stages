package net.bananemdnsa.historystages.data.graph.look;

import java.util.List;

/** How the look editors group the settings of a tab under headings. */
public final class LookSections {

    /** @param leaves in the order shown; moved keys by their full path */
    public record Section(String titleKey, List<String> leaves) {}

    private LookSections() {}

    private static Section section(String name, String... leaves) {
        return new Section("editor.historystages.look.section." + name, List.of(leaves));
    }

    /** The sections of one tab, in the order shown. */
    public static List<Section> of(LookKeys.Editor editor, String tab) {
        return switch (editor) {
            case BASE -> base(tab);
            case VIEW -> view(tab);
            case WINDOW -> window(tab);
        };
    }

    private static List<Section> base(String tab) {
        return switch (tab) {
            case "colors" -> List.of(
                    section("accent", "accentColor"),
                    section("box", "boxColor", "borderColor"),
                    section("text", "textColor", "dimColor"));
            case "form" -> List.of(
                    section("box", "borderKind", "corners", "shadow"),
                    section("button", "buttonKind", "buttonColor"));
            default -> List.of();
        };
    }

    private static List<Section> window(String tab) {
        return switch (tab) {
            case "frame" -> List.of(
                    section("background", "background", "boxColor", "texture", "textureDarken", "tileScale", "opacity"),
                    section("border", "borderKind", "borderColor", "borderWidth", "corners", "shadow"),
                    section("accent", "accentEdge", "accentColor"));
            case "header" -> List.of(
                    section("arrangement", "headerLayout", "iconTile", "tilePosition", "creature", "headerBackground"),
                    section("title", "titleSize", "titleColor", "showSubtitle", "showStageId"),
                    section("state", "stateStyle"));
            case "text" -> List.of(
                    section("text", "textColor", "dimColor", "description"),
                    section("headings", "headingKind", "headingAlign", "headingColor", "counters"));
            case "entries" -> List.of(
                    section("display", "stageEntries", "itemEntries", "slotStyle", "stateMarker", "spacing"),
                    section("state", "stateColors", "unlockedColor", "reachableColor", "lockedColor", "blockedColor"));
            case "button" -> List.of(
                    section("look", "buttonKind", "buttonColor", "buttonAccent"),
                    section("position", "buttonPosition"));
            default -> List.of();
        };
    }

    private static List<Section> view(String tab) {
        return switch (tab) {
            case "canvas" -> List.of(
                    section("background", "canvas.background", "canvas.backgroundColor", "canvas.backgroundTexture",
                            "canvas.backgroundFit", "canvas.backgroundTileSize", "canvasDarken", "vignette"),
                    section("grid", "canvas.gridSize", "gridColor", "canvas.imageGrid"),
                    section("detail", "lodCaptions", "lodIcons"),
                    section("motion", "canvas.animations", "canvas.pulseReachable"));
            // In four parts, the way a pack author thinks about a line.
            case "lines" -> List.of(
                    section("form", "edges.routing", "edges.width", "edges.arrowheads"),
                    section("color", "lineColors", "edges.colorMet", "edges.colorNext", "edges.colorOpen"),
                    section("stroke", "edges.styleMet", "edges.styleOpen", "edges.orGroupStyle"),
                    section("behaviour", "hoverLines", "bundleLines", "bundleLength", "stubLength", "lineShadow"));
            case "names" -> List.of(
                    section("caption", "labelColor", "labelSize", "labelShadow", "labelBackground"),
                    section("tooltip", "tooltipContent", "tooltipBox"));
            case "titlebar" -> List.of(
                    section("title", "general.title", "titleColor", "titleSize", "titleAlign"),
                    section("bar", "barBackground", "barColor", "divider"),
                    section("progress", "progress", "accentColor"));
            case "buttons" -> List.of(
                    section("look", "buttonKind", "buttonColor"),
                    section("position", "buttonPlacement", "zoomButtons"));
            case "sidebar" -> List.of(
                    section("display", "general.showSidebar", "general.sidebarOpen", "sidebarSide", "sidebarWidth"),
                    section("list", "rowStyle", "selection", "sidebarSymbol", "sidebarSort", "groupByState", "sidebarSearch"),
                    section("color", "boxColor", "sidebarOpacity", "textColor", "dimColor"));
            case "legend" -> List.of(
                    section("display", "general.showLegend", "general.legendOpen", "legendPos", "legendSize"),
                    section("box", "legendBox", "borderKind", "borderColor", "corners", "shadow"));
            case "minimap" -> List.of(
                    section("display", "minimap", "minimapCorner", "minimapSize"));
            default -> List.of();
        };
    }
}
