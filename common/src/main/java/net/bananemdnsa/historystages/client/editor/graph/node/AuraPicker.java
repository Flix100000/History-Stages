package net.bananemdnsa.historystages.client.editor.graph.node;

import net.bananemdnsa.historystages.api.editor.widget.PickerOverlay;
import net.bananemdnsa.historystages.client.editor.widget.SearchPanelChrome;
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableTextureList;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.function.Consumer;

/**
 * A grid of aura tiles: the nine shipped ones, any a pack adds under {@code textures/graph/aura},
 * a tile that opens the block/item texture list, and a last one for a path of one's own. Each tile shows the texture's first frame.
 */
public final class AuraPicker implements PickerOverlay {

    private static final int COLS = 5;
    private static final int TILE = 44;
    private static final int GAP = 4;
    private static final int PAD = 8;
    private static final int TITLE_H = 14;

    private final Consumer<String> onPick;
    private final Runnable onTexture;
    private final Runnable onCustom;
    private final String current;
    private List<String> paths = List.of();
    private boolean visible;
    private int x, y, w, h;

    private AuraPicker(String current, Consumer<String> onPick, Runnable onTexture, Runnable onCustom) {
        this.onTexture = onTexture;
        this.current = current == null ? "" : current.trim();
        this.onPick = onPick;
        this.onCustom = onCustom;
    }

    /**
     * Opens the picker over a screen, with the list of all block and item textures behind its
     * texture tile.
     *
     * @param onTypePath the author wants to type a path instead
     * @param swap       puts the given picker on the screen; null takes it away
     */
    public static void open(String current, Consumer<String> onPick, Runnable onTypePath,
                            Consumer<PickerOverlay> swap, int width, int height) {
        Consumer<String> done = path -> {
            swap.accept(null);
            onPick.accept(path);
        };
        AuraPicker auras = new AuraPicker(current, done, () -> {
            SearchableTextureList list = new SearchableTextureList(done, List.of("textures/block", "textures/item"), List.of(
                    Component.translatable("editor.historystages.graph.aura.tab.blocks").getString(),
                    Component.translatable("editor.historystages.graph.aura.tab.items").getString()));
            swap.accept(list);
            list.show(width / 2, height / 2, width);
        }, () -> {
            swap.accept(null);
            onTypePath.run();
        });
        swap.accept(auras);
        auras.show(width / 2, height / 2, width);
    }

    @Override
    public void show(int centerX, int centerY, int parentWidth) {
        paths = AuraTextures.available();
        int count = paths.size() + 2;
        int rows = (count + COLS - 1) / COLS;
        w = PAD * 2 + COLS * TILE + (COLS - 1) * GAP;
        h = PAD * 2 + TITLE_H + rows * TILE + (rows - 1) * GAP;
        x = centerX - w / 2;
        y = centerY - h / 2;
        visible = true;
    }

    @Override public void hide() { visible = false; }
    @Override public boolean isVisible() { return visible; }
    @Override public void setFilter(String filter) { }

    private int tileX(int i) { return x + PAD + (i % COLS) * (TILE + GAP); }
    private int tileY(int i) { return y + PAD + TITLE_H + (i / COLS) * (TILE + GAP); }

    private int tileAt(double mx, double my) {
        for (int i = 0; i <= paths.size() + 1; i++) {
            int tx = tileX(i), ty = tileY(i);
            if (mx >= tx && mx < tx + TILE && my >= ty && my < ty + TILE) return i;
        }
        return -1;
    }

    @Override
    public void render(GuiGraphics g, Font font, int mouseX, int mouseY) {
        if (!visible) return;
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0x88000000);
        SearchPanelChrome.renderFrame(g, x, y, w, h);
        g.drawString(font, Component.translatable("editor.historystages.graph.aura.picker"), x + PAD, y + PAD, 0xFFFFCC00, false);
        int hovered = tileAt(mouseX, mouseY);
        for (int i = 0; i <= paths.size() + 1; i++) {
            int tx = tileX(i), ty = tileY(i);
            boolean texture = i == paths.size();
            boolean custom = i == paths.size() + 1;
            boolean on = !custom && !texture && paths.get(i).equals(current);
            g.fill(tx, ty, tx + TILE, ty + TILE, 0xFF141218);
            int border = on ? 0xFFC9A0FF : i == hovered ? 0xFF888888 : 0xFF444444;
            g.renderOutline(tx, ty, TILE, TILE, border);
            String label;
            if (texture) {
                label = Component.translatable("editor.historystages.graph.aura.texture").getString();
                var sprite = SearchableTextureList
                        .spriteFor("minecraft:textures/block/magma.png");
                if (sprite != null) g.blit(tx + (TILE - 24) / 2, ty + 6, 0, 24, 24, sprite);
            } else if (custom) {
                label = Component.translatable("editor.historystages.graph.aura.custom").getString();
                g.drawString(font, "+", tx + (TILE - font.width("+")) / 2, ty + 12, 0xFFAAAAAA, false);
            } else {
                AuraTextures.Info info = AuraTextures.get(paths.get(i));
                if (info != AuraTextures.NONE) {
                    g.blit(info.tex(), tx + 6, ty + 2, TILE - 12, TILE - 12, 0, 0,
                            info.size(), info.size(), info.size(), info.size() * info.frameCount());
                }
                label = labelFor(paths.get(i));
            }
            label = font.plainSubstrByWidth(label, TILE - 2);
            g.drawString(font, label, tx + (TILE - font.width(label)) / 2, ty + TILE - 10, 0xFFDDDDDD, false);
        }
    }

    private static String labelFor(String path) {
        ResourceLocation rl = ResourceLocation.tryParse(path);
        String name = rl == null ? path : rl.getPath().replaceFirst(".*/", "").replace(".png", "");
        String key = "editor.historystages.graph.aura." + name;
        return rl != null && "historystages".equals(rl.getNamespace()) && I18n.exists(key) ? I18n.get(key) : name;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY) {
        if (!visible) return false;
        int i = tileAt(mouseX, mouseY);
        if (i >= 0) {
            visible = false;
            if (i == paths.size()) onTexture.run();
            else if (i == paths.size() + 1) onCustom.run();
            else onPick.accept(paths.get(i));
            return true;
        }
        if (mouseX < x || mouseX >= x + w || mouseY < y || mouseY >= y + h) visible = false;
        return true;
    }

    @Override public boolean mouseDragged(double mouseX, double mouseY) { return visible; }
    @Override public boolean mouseReleased() { return false; }
    @Override public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) { return visible; }

    @Override
    public boolean keyPressed(int keyCode) {
        if (keyCode == 256) visible = false;
        return true;
    }

    @Override public boolean charTyped(char c) { return visible; }
}
