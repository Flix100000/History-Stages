package net.bananemdnsa.historystages.client.editor;

import net.bananemdnsa.historystages.client.editor.graph.LookPreview;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.bananemdnsa.historystages.data.graph.look.LookKeys;
import net.bananemdnsa.historystages.data.graph.look.WindowLook;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/** The stage window: the card a player opens from a stage on the map. */
public class WindowLookScreen extends LookEditorScreen {

    private final LookPreview preview = new LookPreview();

    public WindowLookScreen(ConfigEditorScreen parent) {
        this(parent, parent);
    }

    public WindowLookScreen(ConfigEditorScreen parent, Screen returnTo) {
        super(parent, returnTo, LookKeys.Editor.WINDOW);
    }

    @Override
    protected boolean applies(String leaf) {
        WindowLook w = look().window();
        boolean texture = w.background() == Look.WindowBackground.TEXTURE
                || w.headerBackground() == Look.HeaderBackground.TEXTURE;
        return switch (leaf) {
            case "texture", "textureDarken", "tileScale" -> texture;
            case "iconTile", "tilePosition" -> w.headerLayout() == Look.HeaderLayout.LARGE;
            case "creature" -> w.headerLayout() != Look.HeaderLayout.TITLE_ONLY && w.iconTile() != Look.IconTile.NONE;
            case "slotStyle" -> w.itemEntries() == Look.ItemEntries.SLOTS;
            case "unlockedColor", "reachableColor", "lockedColor", "blockedColor" ->
                    w.stateColors() == Look.StateColors.OWN;
            case "borderColor" -> w.borderKind() != Look.BorderKind.NONE;
            default -> true;
        };
    }

    @Override
    protected void renderPreview(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY, float partialTick) {
        preview.renderCard(g, this.font, look().window(), x, y, w, h, mouseX, mouseY);
    }

    @Override
    protected String previewHoveredName() {
        return preview.hoveredName();
    }
}
