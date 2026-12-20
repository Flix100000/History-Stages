package net.bananemdnsa.historystages.client.editor.dialog;

import net.bananemdnsa.historystages.api.editor.widget.AbstractModalScreen;
import net.bananemdnsa.historystages.data.graph.GraphStageData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Picks the group for one or more stages: "none" plus every group, each with its band colour.
 * Built like {@link StylePresetPickerScreen}: a click picks and closes, and with no groups yet a
 * second button leads to where they are made.
 */
public class StageGroupPickerScreen extends AbstractModalScreen {

    private static final int ROW_H = 18;
    private static final int MAX_VISIBLE = 9;

    /** Ids in list order; the empty string is "none". */
    private final List<String> options = new ArrayList<>();
    private final Consumer<String> onPick;
    private final Runnable openManager;
    private int scroll;

    /**
     * @param onPick      gets the chosen group id, or null for none; this screen has already
     *                    returned to {@code parent} when it runs
     * @param openManager opens the group manager, for when there is nothing to pick
     */
    public StageGroupPickerScreen(Screen parent, int count, Consumer<String> onPick, Runnable openManager) {
        super(parent, Component.translatable("editor.historystages.graph.group.pick.title", count));
        this.onPick = onPick;
        this.openManager = openManager;
        options.add("");
        for (Map.Entry<String, GraphStageData.Group> e : GraphStageData.get().groupsByName()) options.add(e.getKey());
    }

    private boolean noGroups() {
        return options.size() == 1;
    }

    @Override
    protected int dialogWidth() { return 240; }

    /** Constant on purpose — the box is laid out once, in init(). */
    @Override
    protected int contentHeight() {
        return noGroups() ? 30 : Math.min(options.size(), MAX_VISIBLE) * ROW_H;
    }

    @Override
    protected Component confirmLabel() {
        return noGroups()
                ? Component.translatable("editor.historystages.graph.group.pick.manage")
                : Component.translatable("editor.historystages.cancel");
    }

    @Override
    protected boolean showCancelButton() {
        return noGroups();
    }

    @Override
    protected boolean confirmOnEnter() {
        return false;
    }

    @Override
    protected void onConfirm() {
        if (noGroups()) {
            openManager.run();
            return;
        }
        this.minecraft.setScreen(parent);
    }

    @Override
    protected void renderContent(GuiGraphics g, int x, int y, int w, int mouseX, int mouseY) {
        if (noGroups()) {
            for (var line : this.font.split(Component.translatable("editor.historystages.graph.group.pick.empty"), w)) {
                g.drawCenteredString(this.font, line, x + w / 2, y + 4, 0xFF999999);
                y += 10;
            }
            return;
        }
        int visible = Math.min(options.size(), MAX_VISIBLE);
        for (int i = 0; i < visible; i++) {
            int index = i + scroll;
            if (index >= options.size()) break;
            String id = options.get(index);
            int rowY = y + i * ROW_H;
            boolean hovered = mouseX >= x && mouseX < x + w && mouseY >= rowY && mouseY < rowY + ROW_H;
            if (hovered) {
                g.fill(x, rowY, x + w, rowY + ROW_H, 0x25FFCC00);
                g.fill(x, rowY, x + 1, rowY + ROW_H, 0xFFFFCC00);
            }
            if (id.isEmpty()) {
                g.drawString(this.font, Component.translatable("editor.historystages.graph.group.none"),
                        x + 22, rowY + 5, 0xFF999999, false);
            } else {
                GraphStageData.Group group = GraphStageData.get().groups().get(id);
                swatch(g, group, x + 4, rowY + ROW_H / 2 - 5);
                g.drawString(this.font, group.name,
                        x + 22, rowY + 5, hovered ? 0xFFFFCC00 : 0xFFEEEEEE, false);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!isOpenSettled()) return true;
        if (!noGroups() && button == 0) {
            int x = boxX + PAD;
            int w = boxW - PAD * 2;
            int visible = Math.min(options.size(), MAX_VISIBLE);
            if (mouseX >= x && mouseX < x + w && mouseY >= contentY && mouseY < contentY + visible * ROW_H) {
                int index = (int) ((mouseY - contentY) / ROW_H) + scroll;
                if (index < options.size()) {
                    Minecraft.getInstance().getSoundManager()
                            .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    String id = options.get(index);
                    this.minecraft.setScreen(parent);
                    onPick.accept(id.isEmpty() ? null : id);
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int max = Math.max(0, options.size() - MAX_VISIBLE);
        scroll = (int) Math.max(0, Math.min(max, scroll - Math.signum(scrollY)));
        return true;
    }

    /** A 10px square in the group's band colour, or an empty frame for a group without a band. */
    public static void swatch(GuiGraphics g, GraphStageData.Group group, int x, int y) {
        g.fill(x, y, x + 10, y + 10, 0xFF555555);
        int color = net.bananemdnsa.historystages.data.graph.ResolvedStyle.parseColor(group.color, -1);
        g.fill(x + 1, y + 1, x + 9, y + 9, group.color == null || color == -1 ? 0xFF1A1A1A : 0xFF000000 | color);
    }
}
