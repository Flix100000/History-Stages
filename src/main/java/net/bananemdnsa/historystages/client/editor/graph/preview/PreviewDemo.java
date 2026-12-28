package net.bananemdnsa.historystages.client.editor.graph.preview;

import java.util.HashMap;
import java.util.Map;

/**
 * What a preview acts out for a setting that a still picture cannot show: what happens under the
 * mouse, and what happens while zooming.
 *
 * <p>Every setting is listed, the plain ones too. A setting added later is unknown here and fails
 * a test, so somebody has to look at whether the sample shows it at all.
 */
public enum PreviewDemo {
    /** Shows in the picture as it is. */
    NONE,
    /** A mouse pointer rests on one of the sample's stages. */
    POINT_AT_STAGE,
    /** The map zooms slowly out and in across the setting's limit. */
    ZOOM_SWEEP;

    /** One zoom out and back in. */
    public static final long SWEEP_MS = 4000;

    private static final float MIN_ZOOM = 0.2f;
    private static final float MAX_ZOOM = 4f;

    private static final Map<String, PreviewDemo> DEMOS = new HashMap<>();
    static {
        decide(NONE, "look.base.", "accentColor", "boxColor", "borderColor", "textColor", "dimColor",
                "borderKind", "corners", "shadow", "buttonKind", "buttonColor");

        decide(NONE, "canvas.", "background", "backgroundColor", "backgroundTexture", "backgroundFit",
                "backgroundTileSize", "imageGrid", "gridSize", "animations", "pulseReachable");
        decide(NONE, "edges.", "colorMet", "colorNext", "colorOpen", "width", "styleMet", "styleOpen",
                "routing", "arrowheads", "orGroupStyle");
        decide(NONE, "general.", "title", "showSidebar", "sidebarOpen", "showLegend", "legendOpen");
        decide(ZOOM_SWEEP, "look.view.", "lodCaptions", "lodIcons");
        decide(POINT_AT_STAGE, "look.view.", "hoverLines", "tooltipContent", "tooltipBox");
        decide(NONE, "look.view.", "gridColor", "canvasDarken", "vignette",
                "minimap", "minimapCorner", "minimapSize",
                "lineShadow", "lineColors", "bundleLines", "bundleLength", "stubLength",
                "labelColor", "labelSize", "labelShadow", "labelBackground",
                "titleColor", "titleSize", "titleAlign", "barBackground", "barColor", "divider", "accentColor", "progress",
                "buttonKind", "buttonColor", "buttonPlacement", "zoomButtons",
                "sidebarSide", "sidebarWidth", "boxColor", "sidebarOpacity", "rowStyle", "selection", "sidebarSymbol",
                "sidebarSort", "groupByState", "sidebarSearch", "textColor", "dimColor",
                "legendPos", "legendSize", "legendBox", "borderKind", "borderColor", "corners", "shadow");

        decide(NONE, "look.window.", "background", "boxColor", "texture", "textureDarken", "tileScale", "opacity",
                "borderKind", "borderColor", "borderWidth", "corners", "accentEdge", "accentColor", "shadow",
                "headerLayout", "iconTile", "tilePosition", "creature", "showSubtitle", "headerBackground",
                "stateStyle", "showStageId", "titleSize", "titleColor",
                "textColor", "headingColor", "dimColor", "headingKind", "headingAlign", "counters", "description",
                "stageEntries", "stateMarker", "itemEntries", "slotStyle", "spacing", "stateColors",
                "unlockedColor", "reachableColor", "lockedColor", "blockedColor",
                "buttonKind", "buttonPosition", "buttonColor", "buttonAccent");

        // Node style leaves; the same in every collection, state and preset.
        decide(POINT_AT_STAGE, "", "tooltipBorder");
        decide(NONE, "", "shape", "size", "border", "borderWidth", "fill", "fillOpacity", "label", "labelColor",
                "checkmark", "iconSize", "aura", "auraSize", "auraOpacity", "auraSpin", "auraPulse",
                "entityYaw", "entityPitch", "entityZoom", "entityAlive");
    }

    private static void decide(PreviewDemo demo, String prefix, String... leaves) {
        for (String leaf : leaves) DEMOS.put(prefix + leaf, demo);
    }

    /** The demo for a setting's path (a node style's leaf), or null for one nobody has looked at yet. */
    public static PreviewDemo of(String path) {
        return DEMOS.get(path);
    }

    /**
     * The zoom {@code millis} into a {@link #ZOOM_SWEEP}: from above the limit down below it and
     * back, evenly eased. A limit of 0 is never crossed, which is what it means on the real map.
     */
    public static float sweepZoom(int thresholdPercent, long millis) {
        float limit = thresholdPercent / 100f;
        float low = clamp(limit * 0.7f);
        float high = clamp(Math.max(limit * 1.3f, low + 0.4f));
        double phase = 2 * Math.PI * (millis % SWEEP_MS) / SWEEP_MS;
        return low + (high - low) * (float) (0.5 + 0.5 * Math.cos(phase));
    }

    private static float clamp(float zoom) {
        return Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom));
    }
}
