package net.bananemdnsa.historystages.client.editor.look;

import net.bananemdnsa.historystages.client.editor.ConfigEditorScreen;
import net.bananemdnsa.historystages.client.editor.graph.preview.LookPreview;
import net.bananemdnsa.historystages.client.editor.graph.preview.PreviewPane;
import net.bananemdnsa.historystages.client.editor.graph.preview.ViewScene;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.bananemdnsa.historystages.data.graph.look.LookKeys;
import net.bananemdnsa.historystages.data.graph.look.WindowLook;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

/** The stage window: the card a player opens from a stage on the map. */
public class WindowLookScreen extends LookEditorScreen {

    private static final int MARGIN = 8;
    private static final int MIN_CARD_W = 160;
    /** Keeps some of the map in view around the card, for the shadow and the opacity. */
    private static final float CARD_SHARE = 0.85f;
    /** Lighter than in the game, where the map is almost black: opacity and shadow have to show here. */
    private static final int BACKDROP = 0x60000000;

    private String shownTab;
    private String block;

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
            // Under a texture the colour is only a stand-in for a missing one.
            case "boxColor" -> w.background() == Look.WindowBackground.COLOR;
            case "iconTile", "stateStyle" -> w.headerLayout() != Look.HeaderLayout.TITLE_ONLY;
            case "tilePosition", "showStageId" -> w.headerLayout() == Look.HeaderLayout.LARGE;
            case "creature" -> w.headerLayout() != Look.HeaderLayout.TITLE_ONLY && w.iconTile() != Look.IconTile.NONE;
            case "slotStyle" -> w.itemEntries() != Look.ItemEntries.LIST;
            case "unlockedColor", "reachableColor", "lockedColor", "blockedColor" ->
                    w.stateColors() == Look.StateColors.OWN;
            case "borderColor" -> w.borderKind() != Look.BorderKind.NONE;
            case "borderWidth" -> w.borderKind() == Look.BorderKind.LINE;
            // The other kinds bring their own face, the vanilla one its edge as well.
            case "buttonColor" -> w.buttonKind() == Look.ButtonKind.BAR;
            case "buttonAccent" -> w.buttonKind() != Look.ButtonKind.VANILLA;
            default -> true;
        };
    }

    @Override
    protected boolean dependent(String leaf) {
        return switch (leaf) {
            case "slotStyle", "unlockedColor", "reachableColor", "lockedColor", "blockedColor" -> true;
            default -> false;
        };
    }

    @Override
    protected PreviewPane.Scene previewScene() {
        ViewScene map = new ViewScene();
        return new ViewPreview(map, preview) {
            @Override
            public void render(GuiGraphics g, Font font, boolean saved, int x, int y, int w, int h,
                               int mouseX, int mouseY, float partialTick) {
                PreviewValues v = values(saved);
                map.render(g, font, new ViewScene.Input(v.look().view(), v.look().base(), graphTitle(v), v::value,
                        v.styles(), true, false), x, y, w, h, -1, -1, partialTick);
                g.enableScissor(x, y, x + w, y + h);
                PreviewPane.forgetDepth(g);
                g.fill(x, y, x + w, y + h, BACKDROP);
                followSetting();
                int cardW = Math.min(w - MARGIN * 2, Math.max(MIN_CARD_W, Math.round(w * CARD_SHARE)));
                preview.renderCard(g, font, v.look().window(), v.styles(), !"false".equals(v.value("canvas.animations")),
                        x + (w - cardW) / 2, y + MARGIN, cardW, h - MARGIN * 2, mouseX, mouseY);
                g.disableScissor();
            }
        };
    }

    /** Scrolls the card to what the setting under the mouse changes. */
    private void followSetting() {
        if (!currentTab().equals(shownTab)) {
            shownTab = currentTab();
            block = switch (shownTab) {
                case "text" -> "description";
                case "entries" -> "stages";
                default -> null;
            };
        }
        String leaf = actedLeaf();
        if (leaf != null) {
            block = switch (leaf) {
                case "description" -> "description";
                case "headingKind", "headingAlign", "headingColor", "counters", "dimColor" -> "heading";
                case "stageEntries", "unlockedColor" -> "stages";
                case "itemEntries", "slotStyle" -> "items";
                case "stateMarker" -> "other";
                case "lockedColor", "blockedColor" -> "unlocks";
                default -> block;
            };
        }
        preview.showBlock(block);
    }

    @Override
    protected String previewHoveredName() {
        return preview.hoveredName();
    }
}
