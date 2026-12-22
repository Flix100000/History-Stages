package net.bananemdnsa.historystages.client.editor;

import net.bananemdnsa.historystages.client.editor.graph.LookPreview;
import net.bananemdnsa.historystages.data.graph.look.LookKeys;
import net.bananemdnsa.historystages.data.graph.look.LookResolver;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/**
 * The base style: accent, box, border, text and button looks that the graph view and the stage
 * window both fall back to. The preview shows both, so a change here is seen where it lands.
 */
public class BaseLookScreen extends LookEditorScreen {

    private final LookPreview preview = new LookPreview();

    public BaseLookScreen(ConfigEditorScreen parent) {
        this(parent, parent);
    }

    public BaseLookScreen(ConfigEditorScreen parent, Screen returnTo) {
        super(parent, returnTo, LookKeys.Editor.BASE);
    }

    @Override
    protected void renderPreview(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY, float partialTick) {
        LookResolver.Resolved look = look();
        int split = h / 2;
        preview.renderView(g, this.font, look.view(), look.base(), graphTitle(), x, y, w, split - 2,
                mouseX, mouseY, partialTick);
        preview.renderCard(g, this.font, look.window(), x, y + split + 2, w, h - split - 2, mouseX, mouseY);
    }

    @Override
    protected String previewHoveredName() {
        return preview.hoveredName();
    }
}
