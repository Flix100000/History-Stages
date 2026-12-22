package net.bananemdnsa.historystages.client.editor.look;

import net.bananemdnsa.historystages.client.editor.ConfigEditorScreen;
import net.bananemdnsa.historystages.client.editor.graph.preview.LookPreview;
import net.bananemdnsa.historystages.client.editor.graph.preview.PreviewPane;
import net.bananemdnsa.historystages.client.editor.graph.preview.ViewScene;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.bananemdnsa.historystages.data.graph.look.LookKeys;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/**
 * The base style: accent, box, border, text and button looks that the graph view and the stage
 * window both fall back to. The preview shows both, so a change here is seen where it lands.
 */
public class BaseLookScreen extends LookEditorScreen {

    private static final int MARGIN = 6;
    /** Leaves a strip of the map in view between the sidebar and the window. */
    private static final float CARD_SHARE = 0.45f;

    private final LookPreview card = new LookPreview();

    public BaseLookScreen(ConfigEditorScreen parent) {
        this(parent, parent);
    }

    public BaseLookScreen(ConfigEditorScreen parent, Screen returnTo) {
        super(parent, returnTo, LookKeys.Editor.BASE);
    }

    @Override
    protected PreviewPane.Scene previewScene() {
        ViewScene view = new ViewScene();
        return new ViewPreview(view, card) {
            @Override
            public void render(GuiGraphics g, Font font, boolean saved, int x, int y, int w, int h,
                               int mouseX, int mouseY, float partialTick) {
                PreviewValues v = values(saved);
                boolean over = card.contains(mouseX, mouseY);
                view.render(g, font, new ViewScene.Input(v.look().view(), v.look().base(), graphTitle(v), v::value,
                        v.styles(), false, false), x, y, w, h, over ? -1 : mouseX, over ? -1 : mouseY, partialTick);

                // On the side away from the sidebar, so both can be compared.
                int[] map = view.mapRect();
                int cardW = Math.min(map[2] - MARGIN * 2, Math.round(w * CARD_SHARE));
                boolean left = v.look().view().sidebarSide() == Look.Side.RIGHT;
                g.enableScissor(x, y, x + w, y + h);
                PreviewPane.forgetDepth(g);
                card.renderCard(g, font, v.look().window(), v.styles(), !"false".equals(v.value("canvas.animations")),
                        left ? map[0] + MARGIN : map[0] + map[2] - MARGIN - cardW, map[1] + MARGIN,
                        cardW, map[3] - MARGIN * 2, mouseX, mouseY);
                g.disableScissor();
            }
        };
    }

    @Override
    protected String previewHoveredName() {
        return card.hoveredName();
    }
}
