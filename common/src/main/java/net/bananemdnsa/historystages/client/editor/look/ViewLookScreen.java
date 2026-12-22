package net.bananemdnsa.historystages.client.editor.look;

import net.bananemdnsa.historystages.client.editor.ConfigEditorScreen;
import net.bananemdnsa.historystages.client.editor.graph.edge.EdgePaths;
import net.bananemdnsa.historystages.client.editor.graph.preview.PreviewPane;
import net.bananemdnsa.historystages.client.editor.graph.preview.ViewScene;
import net.bananemdnsa.historystages.client.editor.widget.StyledButton;
import net.bananemdnsa.historystages.data.graph.ResolvedCanvasBackground;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.bananemdnsa.historystages.data.graph.look.LookKeys;
import net.bananemdnsa.historystages.data.graph.look.LookResolver;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The graph view players see: canvas, lines, names, title bar, buttons, sidebar and legend. */
public class ViewLookScreen extends LookEditorScreen {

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
        boolean legend = "true".equals(value("general.showLegend"));
        return switch (leaf) {
            case "canvas.backgroundColor" -> ResolvedCanvasBackground
                    .resolve(background, value("canvas.backgroundTexture"), null, null).colorShows();
            case "canvas.backgroundTexture" -> "TEXTURE".equals(background) || "IMAGE".equals(background);
            // Without a picture there is nothing to fit.
            case "canvas.backgroundFit" -> "IMAGE".equals(background)
                    && !ResolvedCanvasBackground.DEFAULT_TEXTURE.equals(value("canvas.backgroundTexture").trim())
                    && !value("canvas.backgroundTexture").isBlank();
            case "canvas.pulseReachable" -> "true".equals(value("canvas.animations"));
            case "canvas.backgroundTileSize" -> "TEXTURE".equals(background);
            case "canvas.gridSize", "gridColor" -> "GRID".equals(background)
                    || ("IMAGE".equals(background) && "true".equals(value("canvas.imageGrid")));
            case "canvas.imageGrid" -> "IMAGE".equals(background);
            case "barColor" -> look.view().barBackground() == Look.BarBackground.BAND;
            case "tooltipBox" -> look.view().tooltipContent() != Look.TooltipContent.OFF;
            case "bundleLength" -> look.view().bundleLines() != Look.Bundling.OFF;
            case "edges.colorMet", "edges.colorNext", "edges.colorOpen" -> look.view().lineColors() == Look.LineColors.STATE;
            // The other two kinds bring their own face.
            case "buttonColor" -> look.view().buttonKind() == Look.ButtonKind.BAR;
            case "minimapCorner", "minimapSize" -> look.view().minimap();
            // Side and width are the players' sidebar only; the rest styles the editor's as well.
            case "sidebarSide", "sidebarWidth" -> "true".equals(value("general.showSidebar"));
            case "general.legendOpen", "legendPos", "legendSize" -> legend;
            // The minimap wears the legend's box.
            case "legendBox" -> legend || look.view().minimap();
            case "borderKind", "borderColor", "corners", "shadow" ->
                    look.view().legendBox() == Look.LegendBox.BOX && (legend || look.view().minimap());
            default -> true;
        };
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
        return "edges.routing".equals(leaf) || super.tiles(leaf);
    }

    /** A small drawing of each routing: one line in, two out, the way the map draws them. */
    @Override
    protected void drawTileIcon(GuiGraphics g, String leaf, String constant, int x, int y, int w, int h, int color) {
        if (!"edges.routing".equals(leaf)) {
            super.drawTileIcon(g, leaf, constant, x, y, w, h, color);
            return;
        }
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
    protected PreviewPane.Scene previewScene() {
        ViewScene view = new ViewScene();
        return new ViewPreview(view, null) {
            @Override
            public void render(GuiGraphics g, Font font, boolean saved, int x, int y, int w, int h,
                               int mouseX, int mouseY, float partialTick) {
                PreviewValues v = values(saved);
                view.render(g, font, new ViewScene.Input(v.look().view(), v.look().base(), graphTitle(v), v::value,
                                v.styles(), "lines".equals(currentTab()), "sidebar".equals(currentTab())),
                        x, y, w, h, mouseX, mouseY, partialTick);
            }
        };
    }
}
