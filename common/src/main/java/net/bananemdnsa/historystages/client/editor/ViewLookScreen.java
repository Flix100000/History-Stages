package net.bananemdnsa.historystages.client.editor;

import net.bananemdnsa.historystages.client.editor.graph.EdgePaths;
import net.bananemdnsa.historystages.client.editor.graph.EdgeSettings;
import net.bananemdnsa.historystages.client.editor.graph.LookPreview;
import net.bananemdnsa.historystages.client.editor.widget.StyledButton;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.bananemdnsa.historystages.data.graph.look.LookKeys;
import net.bananemdnsa.historystages.data.graph.look.LookResolver;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The graph view players see: canvas, lines, names, title bar, buttons, sidebar and legend. */
public class ViewLookScreen extends LookEditorScreen {

    private final LookPreview preview = new LookPreview();
    private StyledButton nodeStyles;

    public ViewLookScreen(ConfigEditorScreen parent) {
        this(parent, parent);
    }

    public ViewLookScreen(ConfigEditorScreen parent, Screen returnTo) {
        super(parent, returnTo, LookKeys.Editor.VIEW);
    }

    @Override
    protected void addExtraButtons(int right, int y) {
        int w = Math.max(80, this.font.width(Component.translatable("editor.historystages.look.node_styles")) + 12);
        // Same parent, so the node style editor's Save still covers everything.
        nodeStyles = this.addRenderableWidget(StyledButton.of(
                Component.translatable("editor.historystages.look.node_styles"),
                btn -> this.minecraft.setScreen(new GraphStyleScreen(parent, this)), right - w, y, w, 18));
    }

    @Override
    protected String extraButtonTooltip(int mouseX, int mouseY) {
        return over(nodeStyles, mouseX, mouseY)
                ? Component.translatable("editor.historystages.look.node_styles.tooltip").getString() : null;
    }

    @Override
    protected boolean applies(String leaf) {
        LookResolver.Resolved look = look();
        String background = value("canvas.background");
        return switch (leaf) {
            case "canvas.backgroundColor" -> "SOLID".equals(background);
            case "canvas.backgroundTexture" -> "TEXTURE".equals(background) || "IMAGE".equals(background);
            case "canvas.backgroundFit" -> "IMAGE".equals(background);
            case "canvas.backgroundTileSize" -> "TEXTURE".equals(background);
            case "canvas.gridSize", "gridColor" -> "GRID".equals(background)
                    || ("IMAGE".equals(background) && "true".equals(value("canvas.imageGrid")));
            case "canvas.imageGrid" -> "IMAGE".equals(background);
            case "barColor" -> look.view().barBackground() == Look.BarBackground.BAND;
            case "tooltipBox" -> look.view().tooltipContent() != Look.TooltipContent.OFF;
            case "bundleLength" -> look.view().bundleLines() != Look.Bundling.OFF;
            case "edges.colorMet", "edges.colorNext", "edges.colorOpen" -> look.view().lineColors() == Look.LineColors.STATE;
            case "minimapCorner", "minimapSize" -> look.view().minimap();
            case "borderKind", "borderColor", "corners", "shadow" -> look.view().legendBox() == Look.LegendBox.BOX;
            default -> true;
        };
    }

    /** The lines tab in four parts, the way a pack author thinks about a line. */
    private static final java.util.List<java.util.List<String>> LINE_SECTIONS = java.util.List.of(
            java.util.List.of("editor.historystages.look.section.form", "edges.routing", "edges.width", "edges.arrowheads"),
            java.util.List.of("editor.historystages.look.section.color", "lineColors",
                    "edges.colorMet", "edges.colorNext", "edges.colorOpen"),
            java.util.List.of("editor.historystages.look.section.stroke", "edges.styleMet", "edges.styleOpen",
                    "edges.orGroupStyle"),
            java.util.List.of("editor.historystages.look.section.behaviour", "hoverLines", "bundleLines", "bundleLength",
                    "stubLength", "lineShadow"));

    @Override
    protected java.util.List<java.util.List<String>> sections(String tab) {
        return "lines".equals(tab) ? LINE_SECTIONS : null;
    }

    @Override
    protected boolean dependent(String leaf) {
        return switch (leaf) {
            case "edges.colorMet", "edges.colorNext", "edges.colorOpen", "bundleLength" -> true;
            default -> false;
        };
    }

    @Override
    protected boolean tiles(String leaf) {
        return "edges.routing".equals(leaf);
    }

    @Override
    protected boolean segmented(String leaf) {
        return switch (leaf) {
            case "lineColors", "bundleLines", "hoverLines", "edges.styleMet", "edges.styleOpen", "edges.orGroupStyle" -> true;
            default -> false;
        };
    }

    /** A small drawing of each routing: one line in, two out, the way the map draws them. */
    @Override
    protected void drawTileIcon(GuiGraphics g, String leaf, String constant, int x, int y, int w, int h, int color) {
        net.bananemdnsa.historystages.GraphConfig.EdgeRouting routing;
        try {
            routing = net.bananemdnsa.historystages.GraphConfig.EdgeRouting.valueOf(constant);
        } catch (IllegalArgumentException e) {
            return;
        }
        float fx = x + 3, fy = y + 3, tx = x + w - 3;
        plot(g, path(routing, fx, fy, tx, fy, w), color);
        plot(g, path(routing, fx, fy, tx, y + h - 3, w), color);
        g.fill(x + 1, y + 1, x + 5, y + 5, color);
        g.fill((int) tx - 1, y + 1, (int) tx + 3, y + 5, color);
        g.fill((int) tx - 1, y + h - 5, (int) tx + 3, y + h - 1, color);
    }

    private static EdgePaths.Path path(net.bananemdnsa.historystages.GraphConfig.EdgeRouting routing,
                                       float fx, float fy, float tx, float ty, int w) {
        return switch (routing) {
            case ORTHOGONAL -> EdgePaths.orthogonal(fx, fy, tx, ty);
            case ORTHOGONAL_ROUNDED -> EdgePaths.orthogonalRounded(fx, fy, tx, ty, 4f);
            case METRO -> EdgePaths.metro(fx, fy, tx, ty);
            case CURVED -> EdgePaths.curved(fx, fy, tx, ty);
            default -> EdgePaths.straight(fx, fy, tx, ty);
        };
    }

    /** One pixel at every half pixel along the path: enough for a line a few dozen pixels long. */
    private static void plot(GuiGraphics g, EdgePaths.Path p, int color) {
        float[] xs = p.xs(), ys = p.ys();
        for (int i = 0; i < xs.length - 1; i++) {
            float dx = xs[i + 1] - xs[i], dy = ys[i + 1] - ys[i];
            int steps = Math.max(1, Math.round(Math.max(Math.abs(dx), Math.abs(dy)) * 2));
            for (int k = 0; k <= steps; k++) {
                int px = Math.round(xs[i] + dx * k / steps), py = Math.round(ys[i] + dy * k / steps);
                g.fill(px, py, px + 1, py + 1, color);
            }
        }
    }

    @Override
    protected void renderPreview(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY, float partialTick) {
        LookResolver.Resolved look = look();
        if ("lines".equals(currentTab())) {
            // The lines get the whole panel and the values being edited, saved or not.
            preview.renderLines(g, this.font, look.view(), EdgeSettings.from(this::value), x, y, w, h,
                    mouseX, mouseY, partialTick);
            return;
        }
        preview.renderView(g, this.font, look.view(), look.base(), graphTitle(), x, y, w, h,
                mouseX, mouseY, partialTick);
    }
}
