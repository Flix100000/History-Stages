package net.bananemdnsa.historystages.client.editor;

import net.bananemdnsa.historystages.client.editor.graph.LookPreview;
import net.bananemdnsa.historystages.client.editor.widget.StyledButton;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.bananemdnsa.historystages.data.graph.look.LookKeys;
import net.bananemdnsa.historystages.data.graph.look.LookResolver;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** The graph view players see: canvas, lines, names, title bar, buttons, sidebar and legend. */
public class ViewLookScreen extends LookEditorScreen {

    private final LookPreview preview = new LookPreview();
    private StyledButton nodeStyles;

    public ViewLookScreen(ConfigEditorScreen parent) {
        super(parent, LookKeys.Editor.VIEW);
    }

    @Override
    protected void addExtraButtons(int right, int y) {
        int w = Math.max(80, this.font.width(Component.translatable("editor.historystages.look.node_styles")) + 12);
        // Same parent, so the node style editor's Save still covers everything.
        nodeStyles = this.addRenderableWidget(StyledButton.of(
                Component.translatable("editor.historystages.look.node_styles"),
                btn -> this.minecraft.setScreen(new GraphStyleScreen(parent)), right - w, y, w, 18));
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
            case "canvas.backgroundTexture" -> "TEXTURE".equals(background);
            case "canvas.gridSize", "gridColor" -> "GRID".equals(background);
            case "barColor" -> look.view().barBackground() == Look.BarBackground.BAND;
            case "tooltipBox" -> look.view().tooltipContent() != Look.TooltipContent.OFF;
            case "bundleLength" -> look.view().bundleLines() != Look.Bundling.OFF;
            case "minimapCorner", "minimapSize" -> look.view().minimap();
            case "borderKind", "borderColor", "corners", "shadow" -> look.view().legendBox() == Look.LegendBox.BOX;
            default -> true;
        };
    }

    @Override
    protected void renderPreview(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY, float partialTick) {
        LookResolver.Resolved look = look();
        preview.renderView(g, this.font, look.view(), look.base(), graphTitle(), x, y, w, h,
                mouseX, mouseY, partialTick);
    }
}
