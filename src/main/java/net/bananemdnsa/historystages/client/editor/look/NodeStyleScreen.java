package net.bananemdnsa.historystages.client.editor.look;

import net.bananemdnsa.historystages.client.editor.ConfigEditorScreen;
import net.bananemdnsa.historystages.client.editor.graph.node.AuraPicker;
import net.bananemdnsa.historystages.client.editor.graph.node.NodeShapes;
import net.bananemdnsa.historystages.data.graph.GraphColors;
import net.bananemdnsa.historystages.data.graph.StyleSections;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The settings of a node's style, the same for all stages, a preset and a single stage. */
abstract class NodeStyleScreen<R extends SettingsPreviewScreen.Row> extends SettingsPreviewScreen<R> {

    static final List<String> STATES = List.of("unlocked", "reachable", "locked", "blocked");
    static final String STYLE_KEY = "editor.historystages.config.graph.style.";
    /** The frame colour of vanilla's own tooltip. */
    private static final String VANILLA_FRAME = "#5000FF";

    protected NodeStyleScreen(Component title, ConfigEditorScreen parent, Screen returnTo) {
        super(title, parent, returnTo);
    }

    /** The value a setting shows, or null where it differs per state. */
    protected abstract String value(String leaf);

    /** The frame the tooltip has as long as no style sets one. */
    protected final String tooltipFrame() {
        return look().view().tooltipBox() == Look.TooltipBox.VANILLA ? VANILLA_FRAME
                : GraphColors.format(look().base().border());
    }

    @Override
    protected String demoKey(R r) {
        return r.leaf;
    }

    @Override
    protected boolean applies(String leaf) {
        return switch (leaf) {
            case "borderWidth", "fill", "fillOpacity" -> !"NONE".equals(value("shape"));
            // The graph view may set one colour for all names.
            case "labelColor" -> !"NONE".equals(value("label")) && look().view().labelColor() < 0;
            case "auraSize", "auraOpacity" -> hasAura();
            case "auraSpin", "auraPulse" -> hasAura() && values(false).animations();
            case "entityAlive" -> values(false).animations();
            case "tooltipBorder" -> look().view().tooltipContent() != Look.TooltipContent.OFF;
            default -> true;
        };
    }

    protected boolean hasAura() {
        String aura = value("aura");
        return aura == null || !aura.isBlank();
    }

    private static boolean dependsOnAura(String leaf) {
        return leaf.startsWith("aura") && !leaf.equals("aura");
    }

    @Override
    protected List<SettingsPanel.Item> items() {
        List<R> here = current();
        List<SettingsPanel.Item> out = new ArrayList<>();
        boolean aura = hasAura();
        for (Map.Entry<String, List<String>> section : StyleSections.group(here.stream().map(r -> r.leaf).toList()).entrySet()) {
            out.add(new SettingsPanel.Item("editor.historystages.graph.style.section." + section.getKey(), null, false));
            for (String leaf : section.getValue()) {
                boolean dependent = dependsOnAura(leaf);
                if (dependent && !aura) continue;
                for (R r : here) if (r.leaf.equals(leaf)) out.add(new SettingsPanel.Item(null, r.shown, dependent));
            }
        }
        return out;
    }

    @Override
    protected boolean tiles(String leaf) {
        return "shape".equals(leaf);
    }

    @Override
    protected void drawTileIcon(GuiGraphics g, String leaf, String constant, int x, int y, int w, int h, int color) {
        int cx = x + w / 2, cy = y + h / 2;
        if ("NONE".equals(constant)) {
            // Just the icon, without anything around it.
            g.fill(cx - 3, cy - 3, cx + 3, cy + 3, color);
            return;
        }
        NodeShapes.draw(g, constant, cx, cy, h / 2, 0xFF1C1C1C, color, 1);
    }

    /** The shipped auras to pick from, any texture of the game, or a path typed by hand. */
    @Override
    protected void openTexture(R r) {
        if (!"aura".equals(r.leaf)) {
            super.openTexture(r);
            return;
        }
        AuraPicker.open(r.shown.value, path -> change(r, path),
                () -> this.minecraft.setScreen(new ConfigEditorScreen.ValueInputScreen(this, r.shown,
                        path -> change(r, path.trim()))),
                this::showPicker, this.width, this.height);
    }
}
