package net.bananemdnsa.historystages.client.editor.look;

import net.bananemdnsa.historystages.client.editor.ConfigEditorScreen;
import net.bananemdnsa.historystages.client.editor.graph.style.StyleLevels;
import net.bananemdnsa.historystages.client.editor.graph.style.StyleLevels.Level;
import net.bananemdnsa.historystages.client.editor.graph.style.StyleLevels.Trail;
import net.bananemdnsa.historystages.data.StageEntry;
import net.bananemdnsa.historystages.data.StageManager;
import net.bananemdnsa.historystages.data.graph.GraphStageData;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.EnumMap;
import java.util.Map;

/**
 * "All stages › Preset › This stage" at the top of the node style editors: shows whom the open
 * values apply to and leads to the other levels. The owning screen decides about unsaved edits.
 */
final class StyleLevelBar {

    static final int Y = 21;
    static final int HEIGHT = 14;

    private static final int PAD = 6;
    private static final int COUNT_GAP = 4;
    private static final int MARGIN = 10;
    private static final int MIN_PRESET_NAME_W = 20;
    private static final float SMALL_SCALE = 0.85f;
    private static final String ARROW = "›";

    /** {x, width} per level as last drawn, for the click and hover paths. */
    private final Map<Level, int[]> rects = new EnumMap<>(Level.class);

    /** @param openCount own values of the open level, unsaved ones included; unused on {@code ALL} */
    void render(GuiGraphics g, Font font, Trail trail, Level open, int openCount, int screenW,
                int mouseX, int mouseY) {
        rects.clear();
        Map<Level, String> labels = new EnumMap<>(Level.class);
        Map<Level, String> counts = new EnumMap<>(Level.class);
        int arrowW = font.width(ARROW) + 6;
        int total = -arrowW;
        for (Level level : StyleLevels.levels(trail)) {
            labels.put(level, label(level, trail, presetName(trail)));
            counts.put(level, count(level, trail, open, openCount));
            total += width(font, labels.get(level), counts.get(level)) + arrowW;
        }
        int excess = total - (screenW - MARGIN * 2);
        if (excess > 0 && presetName(trail) != null) {
            // The preset's name is the one part of free length, so it is the one that gives way.
            String name = presetName(trail);
            String shorter = clip(font, name, Math.max(MIN_PRESET_NAME_W, font.width(name) - excess));
            total -= font.width(name) - font.width(shorter);
            labels.put(Level.PRESET, label(Level.PRESET, trail, shorter));
        }

        int x = screenW / 2 - total / 2;
        for (Level level : StyleLevels.levels(trail)) {
            if (!rects.isEmpty()) {
                g.drawString(font, ARROW, x - arrowW + 3, Y + 3, 0xFF777777, false);
            }
            String label = labels.get(level);
            String count = counts.get(level);
            int w = width(font, label, count);
            boolean usable = level == open || clickable(level, trail);
            boolean hovered = usable && level != open && inside(x, w, mouseX, mouseY);
            g.fill(x, Y, x + w, Y + HEIGHT, hovered ? 0xFF777777 : 0xFF333333);
            g.fill(x + 1, Y + 1, x + w - 1, Y + HEIGHT - 1, level == open ? 0xFF262626 : 0xFF1A1A1A);
            if (level == open) g.fill(x, Y, x + w, Y + 2, 0xFFFFCC00);
            g.drawString(font, label, x + PAD, Y + 3,
                    !usable ? 0xFF666666 : level == open || hovered ? 0xFFFFFFFF : 0xFFBBBBBB, false);
            if (count != null) {
                ConfigEditorScreen.drawSmallText(g, count, x + PAD + font.width(label) + COUNT_GAP, Y + 4, 0xFF999999);
            }
            rects.put(level, new int[]{x, w});
            x += w + arrowW;
        }
    }

    private static int width(Font font, String label, String count) {
        int w = font.width(label) + PAD * 2;
        return count == null ? w : w + COUNT_GAP + (int) Math.ceil(font.width(count) * SMALL_SCALE);
    }

    private static boolean inside(int x, int w, double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + w && mouseY >= Y && mouseY < Y + HEIGHT;
    }

    /** The level under the cursor, or null. */
    Level at(double mouseX, double mouseY) {
        for (Map.Entry<Level, int[]> e : rects.entrySet()) {
            if (inside(e.getValue()[0], e.getValue()[1], mouseX, mouseY)) return e.getKey();
        }
        return null;
    }

    static boolean clickable(Level level, Trail trail) {
        return StyleLevels.clickable(level, trail, GraphStageData.get().presets().keySet());
    }

    static String tooltip(Level level, Trail trail) {
        return switch (level) {
            case ALL -> Component.translatable("editor.historystages.graph.level.all.tooltip").getString();
            case PRESET -> {
                String name = presetName(trail);
                if (name == null) {
                    yield Component.translatable("editor.historystages.graph.level.no_preset.tooltip").getString();
                }
                int uses = GraphStageData.get().usageCount(trail.presetId());
                Component used = uses == 0 ? Component.translatable("editor.historystages.graph.preset.unused")
                        : Component.translatable(uses == 1 ? "editor.historystages.graph.preset.used.one"
                                : "editor.historystages.graph.preset.used.many", uses);
                yield Component.translatable("editor.historystages.graph.level.preset.tooltip", name, used).getString();
            }
            case STAGE -> Component.translatable("editor.historystages.graph.level.stage.tooltip", trail.stageId()).getString();
        };
    }

    private static String label(Level level, Trail trail, String presetName) {
        return switch (level) {
            case ALL -> Component.translatable("editor.historystages.config.graph.style").getString();
            case PRESET -> presetName == null
                    ? Component.translatable("editor.historystages.graph.level.no_preset").getString()
                    : Component.translatable("editor.historystages.graph.level.preset", presetName).getString();
            case STAGE -> Component.translatable("editor.historystages.graph.level.stage").getString();
        };
    }

    private static String count(Level level, Trail trail, Level open, int openCount) {
        if (level == Level.ALL || level == Level.PRESET && presetName(trail) == null) return null;
        int n = level == open ? openCount : savedCount(level, trail);
        return Component.translatable(n == 1 ? "editor.historystages.graph.level.values.one"
                : "editor.historystages.graph.level.values.many", n).getString();
    }

    private static int savedCount(Level level, Trail trail) {
        GraphStageData.Snapshot data = GraphStageData.get();
        if (level == Level.PRESET) {
            GraphStageData.Preset preset = data.presets().get(trail.presetId());
            return preset == null ? 0 : StyleLevels.ownValues(preset.style, preset.styles, null);
        }
        GraphStageData.Entry entry = data.tree(trail.individual()).get(trail.stageId());
        return entry == null ? 0 : StyleLevels.ownValues(entry.style, entry.styles, entry.background);
    }

    /** Null without a preset, and for one that no longer exists. */
    private static String presetName(Trail trail) {
        GraphStageData.Preset preset = trail.presetId() == null ? null
                : GraphStageData.get().presets().get(trail.presetId());
        if (preset == null) return null;
        return preset.name == null ? trail.presetId() : preset.name;
    }

    static String stageName(String stageId, boolean individual) {
        StageEntry entry = (individual ? StageManager.getIndividualStages() : StageManager.getStages()).get(stageId);
        return entry == null ? stageId : entry.getDisplayName();
    }

    static String clip(Font font, String text, int maxW) {
        if (font.width(text) <= maxW) return text;
        return font.plainSubstrByWidth(text, Math.max(0, maxW - font.width("…"))) + "…";
    }

    /** The editor for a level, on the tab closest to {@code tab}. Back leads to {@code returnTo}. */
    static Screen open(Level level, Trail trail, String tab, Screen returnTo) {
        return switch (level) {
            case ALL -> new GraphStyleScreen(ConfigEditorScreen.detached(returnTo), returnTo, trail, StyleLevels.stateFor(tab));
            case PRESET -> StageStyleScreen.forPreset(returnTo, trail, tab);
            case STAGE -> StageStyleScreen.forStage(returnTo, trail, tab);
        };
    }
}
