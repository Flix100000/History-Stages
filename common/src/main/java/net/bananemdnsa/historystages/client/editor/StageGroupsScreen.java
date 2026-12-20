package net.bananemdnsa.historystages.client.editor;

import net.bananemdnsa.historystages.api.editor.TabInputContext;
import net.bananemdnsa.historystages.api.editor.TabRenderContext;
import net.bananemdnsa.historystages.api.editor.widget.EditorRowList;
import net.bananemdnsa.historystages.client.ClientPacketHandler;
import net.bananemdnsa.historystages.client.editor.dialog.StageGroupEditScreen;
import net.bananemdnsa.historystages.client.editor.dialog.StageGroupPickerScreen;
import net.bananemdnsa.historystages.client.editor.dialog.StylePresetPickerScreen;
import net.bananemdnsa.historystages.client.editor.graph.StageGraphConfig;
import net.bananemdnsa.historystages.client.editor.widget.ConfirmDialog;
import net.bananemdnsa.historystages.client.editor.widget.StyledButton;
import net.bananemdnsa.historystages.data.graph.GraphStageData;
import net.bananemdnsa.historystages.network.serverbound.SaveStageGroupPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Map;

/**
 * Every stage group of the pack, with how many stages it holds, and the ways to edit, delete and
 * create one, pick the preset new members get and choose whether it opens folded. Opened from
 * the stage graph's top bar; built like {@link StylePresetsScreen}.
 */
public class StageGroupsScreen extends Screen {

    private static final int MARGIN = 10;
    private static final int LIST_TOP = 28;
    private static final int GREY_TEXT = 0xFF777777;
    private static final int USAGE_COLOR = 0x999999;

    private final Screen parent;
    private final EditorRowList rows = new EditorRowList();
    private double scroll;
    /** Wide enough for the longest member count this frame, so the counts form a column. */
    private int usageColumnW;

    /** Read each frame, so a save or delete shows at once. */
    private List<Map.Entry<String, GraphStageData.Group>> groups = List.of();

    public StageGroupsScreen(Screen parent) {
        super(Component.translatable("editor.historystages.graph.group.manage.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        addRenderableWidget(StyledButton.of(Component.translatable("editor.historystages.back"),
                b -> onClose(), MARGIN, this.height - 30, 60, 20));
        addRenderableWidget(StyledButton.of(Component.translatable("editor.historystages.graph.group.new"),
                b -> this.minecraft.setScreen(new StageGroupEditScreen(this,
                        Component.translatable("editor.historystages.graph.group.new.title"),
                        null, null, this::create)),
                this.width / 2 - 50, this.height - 30, 100, 20));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Drawn in render(); leaving this empty keeps 1.21's blur out of the editor.
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, 0xE0101010);
        g.drawCenteredString(this.font, this.title, this.width / 2, 6, 0xFFFFFF);
        g.fill(MARGIN, 19, this.width - MARGIN, 20, 0x40FFFFFF);

        groups = GraphStageData.get().groupsByName();
        usageColumnW = 0;
        for (Map.Entry<String, GraphStageData.Group> entry : groups) {
            usageColumnW = Math.max(usageColumnW, this.font.width(usageLabel(entry.getKey())) + 6);
        }
        int listBottom = listBottom();
        int maxScroll = Math.max(0, EditorRowList.heightFor(groups.size()) - (listBottom - LIST_TOP));
        scroll = Math.max(0, Math.min(maxScroll, scroll));

        if (groups.isEmpty()) {
            int y = LIST_TOP + 20;
            for (var line : this.font.split(Component.translatable("editor.historystages.graph.group.manage.empty"),
                    Math.min(360, this.width - MARGIN * 4))) {
                g.drawCenteredString(this.font, line, this.width / 2, y, GREY_TEXT);
                y += 11;
            }
        } else {
            g.enableScissor(0, LIST_TOP, this.width, listBottom);
            rows.render(new TabRenderContext(g, this.font, MARGIN, LIST_TOP - (int) scroll,
                            this.width - MARGIN * 2, LIST_TOP, listBottom,
                            mouseX, mouseY, false, (a, b) -> {}),
                    groups.size(), (row, i) -> describe(row, groups.get(i)));
            g.disableScissor();
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    private void describe(EditorRowList.Row row, Map.Entry<String, GraphStageData.Group> entry) {
        String id = entry.getKey();
        GraphStageData.Group group = entry.getValue();
        row.leading(16, (g, x, y, w, h) -> StageGroupPickerScreen.swatch(g, group, x + 2, y + h / 2 - 5));
        row.text(group.name);

        String deleteLabel = Component.translatable("editor.historystages.graph.group.action.delete").getString();
        String foldLabel = Component.translatable(group.startsCollapsed()
                ? "editor.historystages.graph.group.action.folded"
                : "editor.historystages.graph.group.action.unfolded").getString();
        String presetLabel = Component.translatable("editor.historystages.graph.group.action.preset").getString();
        String editLabel = Component.translatable("editor.historystages.graph.group.action.edit").getString();
        int buttonW = Math.max(Math.max(font.width(deleteLabel), font.width(editLabel)),
                Math.max(font.width(presetLabel), Math.max(
                        font.width(Component.translatable("editor.historystages.graph.group.action.folded")),
                        font.width(Component.translatable("editor.historystages.graph.group.action.unfolded"))))) + 12;
        row.button(deleteLabel, null, buttonW, () -> confirmDelete(id, group));
        row.button(foldLabel, null, buttonW, () -> {
            GraphStageData.Group changed = group.copy();
            changed.collapsed = group.startsCollapsed() ? null : Boolean.TRUE;
            save(id, changed);
        });
        GraphStageData.Preset preset = group.preset == null ? null : GraphStageData.get().presets().get(group.preset);
        String presetTip = Component.translatable("editor.historystages.graph.group.action.preset.tooltip",
                preset == null ? Component.translatable("editor.historystages.graph.preset.none").getString() : preset.name)
                .getString();
        row.button(presetLabel, presetTip, buttonW, () -> this.minecraft.setScreen(new StylePresetPickerScreen(this,
                Component.translatable("editor.historystages.graph.group.preset.title", group.name),
                presetId -> {
                    GraphStageData.Group changed = group.copy();
                    changed.preset = presetId;
                    save(id, changed);
                },
                () -> this.minecraft.setScreen(new StylePresetsScreen(this)))));
        row.button(editLabel, null, buttonW, () -> edit(id, group));

        row.badge(usageLabel(id), USAGE_COLOR, usageColumnW);
    }

    private String usageLabel(String id) {
        int members = GraphStageData.get().memberCount(id);
        return members == 0
                ? Component.translatable("editor.historystages.graph.group.members.none").getString()
                : Component.translatable(members == 1 ? "editor.historystages.graph.group.members.one"
                        : "editor.historystages.graph.group.members.many", members).getString();
    }

    private int listBottom() {
        return this.height - 36;
    }

    // --- actions ---

    private void create(String name, String color) {
        GraphStageData.Snapshot data = GraphStageData.get();
        // The server derives the id from the same name and list, so this is the id it stores.
        String id = GraphStageData.newGroupId(name, data.groups().keySet());
        GraphStageData.Group group = new GraphStageData.Group();
        group.name = name;
        group.color = color;
        save(id, group);
    }

    private void edit(String id, GraphStageData.Group group) {
        this.minecraft.setScreen(new StageGroupEditScreen(this,
                Component.translatable("editor.historystages.graph.group.edit.title"), id, group,
                (name, color) -> {
                    GraphStageData.Group changed = group.copy();
                    changed.name = name;
                    changed.color = color;
                    save(id, changed);
                }));
    }

    /** Sent to the server and applied here at once, so the list does not wait for the sync. */
    private void save(String id, GraphStageData.Group group) {
        ClientPacketHandler.sendToServer(SaveStageGroupPacket.save(id, group));
        GraphStageData.set(GraphStageData.get().withGroup(id, group));
    }

    private void confirmDelete(String id, GraphStageData.Group group) {
        this.minecraft.setScreen(new ConfirmDialog(this,
                Component.translatable("editor.historystages.graph.group.delete.title"),
                Component.translatable("editor.historystages.graph.group.delete.confirm", group.name,
                        GraphStageData.get().memberCount(id)),
                () -> {
                    ClientPacketHandler.sendToServer(SaveStageGroupPacket.delete(id));
                    GraphStageData.set(GraphStageData.get().withoutGroup(id));
                    this.minecraft.setScreen(this);
                }));
    }

    // --- input ---

    private TabInputContext input(double mouseX, double mouseY) {
        return new TabInputContext(MARGIN, LIST_TOP - (int) scroll, this.width - MARGIN * 2,
                LIST_TOP, listBottom(), mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (button != 0) return false;
        TabInputContext ctx = input(mouseX, mouseY);
        if (rows.mouseClicked(ctx)) return true;
        // A click on the row itself, beside the buttons, edits.
        int index = rows.rowAt(ctx, groups.size());
        if (index < 0) return false;
        edit(groups.get(index).getKey(), groups.get(index).getValue());
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll -= scrollY * (EditorRowList.CARD_HEIGHT + EditorRowList.CARD_GAP);
        return true;
    }

    @Override
    public void onClose() {
        StageGraphConfig.invalidateCache();
        this.minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }
}
