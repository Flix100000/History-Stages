package net.bananemdnsa.historystages.client.editor;

import net.bananemdnsa.historystages.client.cache.ClientIndividualStageCache;
import net.bananemdnsa.historystages.client.cache.ClientStageCache;
import net.bananemdnsa.historystages.client.editor.dialog.ColorInputScreen;
import net.bananemdnsa.historystages.client.editor.dialog.StageGroupEditScreen;
import net.bananemdnsa.historystages.client.editor.graph.PresetSwatch;
import net.bananemdnsa.historystages.client.editor.graph.StageGraphConfig;
import net.bananemdnsa.historystages.client.editor.group.StageGroups;
import net.bananemdnsa.historystages.client.editor.widget.ContextMenu;
import net.bananemdnsa.historystages.client.editor.widget.EditorTooltip;
import net.bananemdnsa.historystages.client.editor.widget.StyledButton;
import net.bananemdnsa.historystages.client.editor.widget.dropdown.EnumDropdown;
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableStageList;
import net.bananemdnsa.historystages.data.StageEntry;
import net.bananemdnsa.historystages.data.StageManager;
import net.bananemdnsa.historystages.data.graph.GraphStageData;
import net.bananemdnsa.historystages.network.serverbound.AssignStageGroupPacket;
import net.bananemdnsa.historystages.network.serverbound.SaveStageGroupPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Every stage group of the pack in one place: on the left the groups in the order of their lanes
 * on the map, which the arrows change; on the right everything about the one picked — its name,
 * band colour (through the colour picker), the preset new members get, whether it opens folded,
 * and its members. Every change is saved as it is made. Opened from the stage graph's top bar
 * and from a lane's menu.
 */
public class StageGroupsScreen extends Screen {

    private static final int MARGIN = 10;
    private static final int TOP = 26;
    private static final int ROW_H = 18;
    private static final int FIELD_ROW_H = 24;
    private static final int LABEL_W = 116;

    private static final int PANEL_BG = 0xFF1B1B1B;
    private static final int PANEL_BORDER = 0xFF3A3A3A;
    private static final int SELECTED_BG = 0xFF2E2E2E;
    private static final int ACCENT = 0xFFF2C230;
    private static final int LABEL = 0xFFA8A8A8;
    private static final int MUTED = 0xFF888888;
    private static final int TEXT = 0xFFDDDDDD;
    private static final int DANGER = 0xFF8A80;

    private final Screen parent;
    private String selected;

    private EditBox search;
    private EditBox nameField;
    private EnumDropdown presetDropdown;
    private StyledButton deleteButton;
    private StyledButton presetEditButton;
    private ContextMenu contextMenu;
    private final EditorTooltip tooltip = new EditorTooltip();
    private SearchableStageList picker;
    /** Stages the picker handed over; it calls once per pick, and they are sent together. */
    private final List<AssignStageGroupPacket.Target> picked = new ArrayList<>();
    private boolean pickingIndividual;

    private double listScroll;
    /** Hit boxes of the last frame, rebuilt every render: kind, id, x0, y0, x1, y1. */
    private final List<Object[]> hits = new ArrayList<>();
    private String nameError;

    public StageGroupsScreen(Screen parent) {
        this(parent, null);
    }

    /** Opens with {@code groupId} picked. */
    public StageGroupsScreen(Screen parent, String groupId) {
        super(Component.translatable("editor.historystages.graph.group.manage.title"));
        this.parent = parent;
        this.selected = groupId;
    }

    // --- layout ---

    private int listW() {
        return Math.max(150, Math.min(210, this.width / 3 - 20));
    }

    private int bottom() {
        return this.height - 34;
    }

    private int detailX() {
        return MARGIN + listW() + 8;
    }

    private int detailW() {
        return this.width - MARGIN - detailX();
    }

    private int valueX() {
        return detailX() + 10 + LABEL_W;
    }

    private int rowY(int row) {
        return TOP + 30 + row * FIELD_ROW_H;
    }

    private List<String> order() {
        List<String> out = new ArrayList<>();
        var groups = GraphStageData.get().groups();
        String q = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
        for (String id : StageGroups.laneOrder()) {
            GraphStageData.Group g = groups.get(id);
            if (g == null) continue;
            if (!q.isEmpty() && (g.name == null || !g.name.toLowerCase(Locale.ROOT).contains(q))) continue;
            out.add(id);
        }
        return out;
    }

    private GraphStageData.Group current() {
        return selected == null ? null : GraphStageData.get().groups().get(selected);
    }

    @Override
    protected void init() {
        var groups = GraphStageData.get().groups();
        if (selected == null || !groups.containsKey(selected)) {
            List<String> all = StageGroups.laneOrder();
            selected = all.isEmpty() ? null : all.get(0);
        }
        String query = search == null ? "" : search.getValue();
        search = new EditBox(this.font, MARGIN + 5, TOP + 5, listW() - 10, 14, Component.empty());
        search.setHint(Component.translatable("editor.historystages.graph.group.search"));
        search.setValue(query);
        addRenderableWidget(search);

        addRenderableWidget(StyledButton.of(Component.translatable("editor.historystages.graph.group.new"),
                b -> this.minecraft.setScreen(new StageGroupEditScreen(this,
                        Component.translatable("editor.historystages.graph.group.new.title"), null, null,
                        name -> {
                            selected = StageGroups.create(name);
                            rebuild();
                        })),
                MARGIN + 5, bottom() - 23, listW() - 10, 18));

        addRenderableWidget(StyledButton.of(Component.translatable("editor.historystages.back"),
                b -> onClose(), MARGIN, this.height - 28, 70, 20));
        deleteButton = addRenderableWidget(StyledButton.of(
                Component.translatable("editor.historystages.graph.group.delete.button").withColor(DANGER),
                b -> {
                    if (selected != null) StageGroups.confirmDelete(this, selected, () -> selected = null);
                },
                this.width - MARGIN - 120, this.height - 28, 120, 20));

        nameField = null;
        presetDropdown = null;
        presetEditButton = null;
        GraphStageData.Group group = current();
        deleteButton.visible = group != null;
        if (group == null) return;

        nameField = new EditBox(this.font, valueX(), rowY(0) + 4, Math.min(200, detailX() + detailW() - valueX() - 12), 16,
                Component.empty());
        nameField.setMaxLength(SaveStageGroupPacket.MAX_NAME_LENGTH);
        nameField.setValue(group.name == null ? "" : group.name);
        nameField.setResponder(v -> nameError = checkName(v));
        addRenderableWidget(nameField);
        nameError = null;

        List<String> options = new ArrayList<>();
        options.add("");
        for (Map.Entry<String, GraphStageData.Preset> e : GraphStageData.get().presetsByName()) options.add(e.getKey());
        String preset = group.preset != null && options.contains(group.preset) ? group.preset : "";
        presetDropdown = new EnumDropdown(options, preset, 110, this::presetLabel, choice -> {
            GraphStageData.Group now = current();
            if (now == null) return;
            GraphStageData.Group changed = now.copy();
            changed.preset = choice.isEmpty() ? null : choice;
            StageGroups.save(selected, changed);
            refreshPresetEdit();
        });
        presetDropdown.setPosition(valueX(), rowY(2) + 3);
        int editX = valueX() + presetDropdown.getWidth() + 18;
        presetEditButton = addRenderableWidget(StyledButton.of(Component.translatable("editor.historystages.graph.preset.edit"),
                b -> {
                    GraphStageData.Group g = current();
                    if (g != null && g.preset != null) {
                        this.minecraft.setScreen(StageStyleScreen.forPreset(this, g.preset));
                    } else {
                        this.minecraft.setScreen(new StylePresetsScreen(this));
                    }
                }, editX, rowY(2) + 3, 96, EnumDropdown.BUTTON_HEIGHT));
        refreshPresetEdit();
    }

    private void refreshPresetEdit() {
        GraphStageData.Group g = current();
        if (presetEditButton != null) {
            presetEditButton.setMessage(Component.translatable(g != null && g.preset != null
                    ? "editor.historystages.graph.preset.edit" : "editor.historystages.graph.group.presets"));
        }
    }

    private Component presetLabel(String id) {
        if (id.isEmpty()) return Component.translatable("editor.historystages.graph.preset.none");
        GraphStageData.Preset p = GraphStageData.get().presets().get(id);
        return Component.literal(p == null ? id : p.name);
    }

    private void rebuild() {
        clearWidgets();
        init();
    }

    private void select(String id) {
        commitName();
        if (id.equals(selected)) return;
        selected = id;
        rebuild();
    }

    // --- render ---

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Drawn in render(); leaving this empty keeps 1.21's blur out of the editor.
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        flushPicked();
        if (selected != null && current() == null) rebuild();
        g.fill(0, 0, this.width, this.height, 0xE0101010);
        g.drawCenteredString(this.font, this.title, this.width / 2, 6, 0xFFFFFF);
        g.fill(MARGIN, 19, this.width - MARGIN, 20, 0x40FFFFFF);
        hits.clear();

        boolean overlay = picker != null && picker.isVisible();
        boolean menu = contextMenu != null && contextMenu.isVisible();
        int mx = overlay || menu ? -1 : mouseX, my = overlay || menu ? -1 : mouseY;
        renderList(g, mx, my);
        renderDetail(g, mx, my);

        super.render(g, mx, my, partialTick);
        if (presetDropdown != null) {
            presetDropdown.renderButton(g, this.font, mx, my);
            presetDropdown.renderPopup(g, this.font, mx, my);
        }
        if (overlay) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            picker.render(g, this.font, mouseX, mouseY);
            g.pose().popPose();
        } else if (menu) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            contextMenu.render(g, this.font, mouseX, mouseY);
            g.pose().popPose();
        } else if (presetDropdown == null || !presetDropdown.isShowing()) {
            renderTooltips(g, mouseX, mouseY);
        }
    }

    private void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, PANEL_BORDER);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, PANEL_BG);
    }

    private static void swatch(GuiGraphics g, int x, int y, int size, int rgb) {
        g.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF0B0B0B);
        if (rgb == -1) {
            g.fill(x, y, x + size, y + size, 0xFF2A2A2A);
            g.fill(x, y + size - 1, x + size, y + size, 0xFF666666);
        } else {
            g.fill(x, y, x + size, y + size, 0xFF000000 | rgb);
        }
    }

    private void renderList(GuiGraphics g, int mouseX, int mouseY) {
        int x = MARGIN, w = listW();
        panel(g, x, TOP, w, bottom() - TOP);
        Snapshot data = Snapshot.now();

        int headY = TOP + 24;
        g.drawString(this.font, Component.translatable("editor.historystages.graph.group.order"), x + 6, headY, MUTED, false);
        if (data.byHand) {
            String auto = Component.translatable("editor.historystages.graph.group.order.auto").getString();
            int ax = x + w - 6 - this.font.width(auto);
            boolean over = inside(mouseX, mouseY, ax - 2, headY - 2, ax + this.font.width(auto) + 2, headY + 10);
            g.drawString(this.font, auto, ax, headY, over ? ACCENT : 0xFFB0B0B0, false);
            if (over) g.fill(ax, headY + 9, ax + this.font.width(auto), headY + 10, ACCENT);
            hits.add(new Object[]{"auto", "", ax - 2, headY - 2, ax + this.font.width(auto) + 2, headY + 10});
        }

        int listTop = headY + 13;
        int listBottom = bottom() - 28;
        List<String> ids = order();
        int content = ids.size() * ROW_H + 30;
        int maxScroll = Math.max(0, content - (listBottom - listTop));
        listScroll = Math.max(0, Math.min(maxScroll, listScroll));
        g.enableScissor(x + 1, listTop, x + w - 1, listBottom);
        int y = listTop - (int) listScroll;
        List<String> lane = StageGroups.laneOrder();
        boolean inList = mouseY >= listTop && mouseY < listBottom;
        for (String id : ids) {
            GraphStageData.Group group = data.groups.get(id);
            boolean sel = id.equals(selected);
            boolean hover = inList && inside(mouseX, mouseY, x + 1, y, x + w - 1, y + ROW_H);
            if (sel) {
                g.fill(x + 1, y, x + w - 1, y + ROW_H, SELECTED_BG);
                g.fill(x + 1, y, x + 3, y + ROW_H, ACCENT);
            } else if (hover) {
                g.fill(x + 1, y, x + w - 1, y + ROW_H, 0xFF242424);
            }
            swatch(g, x + 8, y + 5, 8, StageGroups.rgb(group));
            String count = String.valueOf(data.memberCount(id));
            int right = x + w - 8;
            int countX = right - this.font.width(count);
            int nameRight = countX - 4;
            if (sel || hover) {
                // Lane arrows; greyed where the lane cannot move further.
                int index = lane.indexOf(id);
                int upX = countX - 22, downX = countX - 12;
                boolean free = search.getValue().isBlank();
                boolean canUp = free && index > 0;
                boolean canDown = free && index >= 0 && index < lane.size() - 1;
                drawArrow(g, "\u25B2", upX, y + 5, canUp, inside(mouseX, mouseY, upX - 1, y + 2, upX + 9, y + ROW_H - 2));
                drawArrow(g, "\u25BC", downX, y + 5, canDown, inside(mouseX, mouseY, downX - 1, y + 2, downX + 9, y + ROW_H - 2));
                if (inList) {
                    hits.add(new Object[]{"row", id, x + 1, y, x + w - 1, y + ROW_H});
                    if (canUp) hits.add(new Object[]{"up", id, upX - 1, y + 2, upX + 9, y + ROW_H - 2});
                    if (canDown) hits.add(new Object[]{"down", id, downX - 1, y + 2, downX + 9, y + ROW_H - 2});
                }
                nameRight = upX - 4;
            } else if (inList) {
                hits.add(new Object[]{"row", id, x + 1, y, x + w - 1, y + ROW_H});
            }
            String name = this.font.plainSubstrByWidth(group.name == null ? id : group.name, nameRight - (x + 22));
            g.drawString(this.font, name, x + 22, y + 5, sel ? 0xFFFFFFFF : TEXT, false);
            g.drawString(this.font, count, countX, y + 5, sel ? 0xFFAAAAAA : MUTED, false);
            y += ROW_H;
        }
        if (ids.isEmpty() && !data.groups.isEmpty()) {
            g.drawString(this.font, Component.translatable("editor.historystages.graph.group.search.none"), x + 8, y + 5, MUTED, false);
            y += ROW_H;
        }
        if (search.getValue().isBlank()) {
            y += 4;
            g.fill(x + 8, y, x + w - 8, y + 1, 0xFF333333);
            y += 5;
            int bx = x + 8, by = y + 5;
            for (int d = 0; d < 8; d += 2) {
                g.fill(bx + d, by, bx + d + 1, by + 1, 0xFF666666);
                g.fill(bx + d, by + 7, bx + d + 1, by + 8, 0xFF666666);
                g.fill(bx, by + d, bx + 1, by + d + 1, 0xFF666666);
                g.fill(bx + 7, by + d, bx + 8, by + d + 1, 0xFF666666);
            }
            g.drawString(this.font, Component.translatable("editor.historystages.graph.group.ungrouped.row"), x + 22, y + 5, 0xFF777777, false);
            String n = String.valueOf(data.ungrouped);
            g.drawString(this.font, n, x + w - 8 - this.font.width(n), y + 5, 0xFF777777, false);
        }
        g.disableScissor();
    }

    private void drawArrow(GuiGraphics g, String arrow, int x, int y, boolean enabled, boolean hover) {
        g.drawString(this.font, arrow, x, y, !enabled ? 0xFF444444 : hover ? ACCENT : 0xFFBBBBBB, false);
    }

    private void renderDetail(GuiGraphics g, int mouseX, int mouseY) {
        int x = detailX(), w = detailW();
        panel(g, x, TOP, w, bottom() - TOP);
        GraphStageData.Group group = current();
        if (group == null) {
            int y = TOP + 30;
            for (var line : this.font.split(Component.translatable("editor.historystages.graph.group.manage.empty"), w - 40)) {
                g.drawCenteredString(this.font, line, x + w / 2, y, 0xFF777777);
                y += 11;
            }
            return;
        }
        Snapshot data = Snapshot.now();
        int rgb = StageGroups.rgb(group);

        // Header: colour, name, size and progress.
        swatch(g, x + 10, TOP + 8, 10, rgb);
        g.drawString(this.font, group.name, x + 27, TOP + 9, ACCENT, false);
        int members = data.memberCount(selected);
        int done = data.unlocked(selected);
        g.drawString(this.font, Component.translatable("editor.historystages.graph.group.detail.summary", members, done),
                x + 27 + this.font.width(group.name) + 6, TOP + 9, MUTED, false);
        g.fill(x + 1, TOP + 24, x + w - 1, TOP + 25, 0xFF333333);

        String[] labels = {"name", "color", "preset", "folded", "members"};
        for (int i = 0; i < labels.length; i++) {
            int y = rowY(i);
            boolean hover = i != 4 && inside(mouseX, mouseY, x + 1, y, x + w - 1, y + FIELD_ROW_H);
            if (hover) g.fill(x + 1, y, x + w - 1, y + FIELD_ROW_H, 0xFF202020);
            g.drawString(this.font, Component.translatable("editor.historystages.graph.group.field." + labels[i]),
                    x + 12, y + 8, LABEL, false);
        }

        // Name: the field is a widget; only its error is drawn here.
        if (nameError != null && nameField != null) {
            g.fill(nameField.getX() - 1, nameField.getY() - 1, nameField.getX() + nameField.getWidth() + 1,
                    nameField.getY() + nameField.getHeight() + 1, 0xFFC0392B);
        }

        // Band colour: swatch and hex both open the colour picker; × takes the band away.
        int cy = rowY(1);
        int vx = valueX();
        swatch(g, vx + 1, cy + 7, 10, rgb);
        String hex = group.color == null
                ? Component.translatable("editor.historystages.graph.group.color.none").getString() : group.color;
        boolean overColor = inside(mouseX, mouseY, vx - 2, cy + 3, vx + 20 + this.font.width(hex), cy + 21);
        g.drawString(this.font, hex, vx + 18, cy + 8, overColor ? 0xFFFFFFFF : 0xFFCCCCCC, false);
        if (overColor) g.fill(vx + 18, cy + 17, vx + 18 + this.font.width(hex), cy + 18, 0xFFCCCCCC);
        hits.add(new Object[]{"color", "", vx - 2, cy + 3, vx + 20 + this.font.width(hex), cy + 21});
        int hintX = vx + 28 + this.font.width(hex);
        if (group.color != null) {
            boolean overClear = inside(mouseX, mouseY, hintX - 3, cy + 4, hintX + 9, cy + 20);
            g.drawString(this.font, "\u00D7", hintX, cy + 8, overClear ? 0xFF000000 | DANGER : 0xFF888888, false);
            hits.add(new Object[]{"clear_color", "", hintX - 3, cy + 4, hintX + 9, cy + 20});
            hintX += 14;
        }
        g.drawString(this.font, Component.translatable("editor.historystages.graph.group.color.hint.click"), hintX, cy + 8,
                0xFF666666, false);

        // The preset's own swatch between the dropdown and its button.
        if (group.preset != null && presetDropdown != null) {
            PresetSwatch.draw(g, group.preset, valueX() + presetDropdown.getWidth() + 9, rowY(2) + 12, 5);
        }

        // Opens folded: two halves, the active one lit.
        int fy = rowY(3) + 4;
        String on = Component.translatable("editor.historystages.graph.group.folded.on").getString();
        String off = Component.translatable("editor.historystages.graph.group.folded.off").getString();
        int segW = Math.max(this.font.width(on), this.font.width(off)) + 16;
        boolean folded = group.startsCollapsed();
        drawSegment(g, vx, fy, segW, on, folded, inside(mouseX, mouseY, vx, fy, vx + segW, fy + 16));
        drawSegment(g, vx + segW, fy, segW, off, !folded, inside(mouseX, mouseY, vx + segW, fy, vx + 2 * segW, fy + 16));
        hits.add(new Object[]{"fold_on", "", vx, fy, vx + segW, fy + 16});
        hits.add(new Object[]{"fold_off", "", vx + segW, fy, vx + 2 * segW, fy + 16});

        renderMembers(g, mouseX, mouseY, data);
        renderPreview(g, group, members, done);
    }

    private void drawSegment(GuiGraphics g, int x, int y, int w, String label, boolean active, boolean hover) {
        g.fill(x, y, x + w, y + 16, 0xFF555555);
        g.fill(x + 1, y + 1, x + w - 1, y + 15, active ? 0xFF4A4A4A : hover ? 0xFF333333 : 0xFF262626);
        if (active) g.fill(x + 1, y + 14, x + w - 1, y + 15, ACCENT);
        g.drawCenteredString(this.font, label, x + w / 2, y + 4, active ? 0xFFFFFFFF : 0xFF888888);
    }

    /** Members as chips that wrap; × takes one out, the last chip adds more. */
    private void renderMembers(GuiGraphics g, int mouseX, int mouseY, Snapshot data) {
        int x0 = valueX();
        int x1 = detailX() + detailW() - 10;
        int y = rowY(4) + 4;
        int limit = previewTop() - 16;
        int x = x0;
        List<Member> list = data.members(selected);
        int shown = 0;
        for (Member m : list) {
            String label = this.font.plainSubstrByWidth(m.name, 110);
            int cw = this.font.width(label) + 28;
            if (x + cw > x1 && x > x0) {
                x = x0;
                y += 18;
            }
            // Keep the last line for the "+n" note and the add chip.
            if (y + 34 > limit) break;
            boolean over = inside(mouseX, mouseY, x, y, x + cw, y + 15);
            g.fill(x, y, x + cw, y + 15, over ? 0xFF555555 : 0xFF444444);
            g.fill(x + 1, y + 1, x + cw - 1, y + 14, 0xFF262626);
            g.fill(x + 5, y + 5, x + 10, y + 10, m.unlocked ? 0xFF6FD29A : 0xFF7C7C7C);
            g.drawString(this.font, label, x + 13, y + 4, 0xFFDDDDDD, false);
            int cx = x + cw - 10;
            boolean overX = inside(mouseX, mouseY, cx - 2, y, cx + 8, y + 15);
            g.drawString(this.font, "\u00D7", cx, y + 4, overX ? 0xFF000000 | DANGER : 0xFF888888, false);
            hits.add(new Object[]{"remove", m.graphKey, cx - 2, y, cx + 8, y + 15});
            x += cw + 4;
            shown++;
        }
        if (shown < list.size()) {
            String more = Component.translatable("editor.historystages.graph.group.members.more", list.size() - shown).getString();
            if (x + this.font.width(more) > x1) {
                x = x0;
                y += 18;
            }
            g.drawString(this.font, more, x, y + 4, MUTED, false);
            x += this.font.width(more) + 8;
        }
        String label = Component.translatable("editor.historystages.graph.group.members.add").getString();
        int cw = this.font.width(label) + 12;
        if (x + cw > x1 && x > x0) {
            x = x0;
            y += 18;
        }
        boolean over = inside(mouseX, mouseY, x, y, x + cw, y + 15);
        g.fill(x, y, x + cw, y + 15, over ? 0xFF5A5A5A : 0xFF4A4A4A);
        g.fill(x + 1, y + 1, x + cw - 1, y + 13, over ? 0xFF444444 : 0xFF363636);
        g.fill(x + 1, y + 13, x + cw - 1, y + 14, 0xFFD8A82A);
        g.drawString(this.font, label, x + 6, y + 4, 0xFFE6E6E6, false);
        hits.add(new Object[]{"add", "", x, y, x + cw, y + 15});
    }

    private int previewTop() {
        return bottom() - 36;
    }

    /** The lane's strip as the graph draws it, so a colour can be judged in place. */
    private void renderPreview(GuiGraphics g, GraphStageData.Group group, int members, int done) {
        int x = detailX() + 10, w = detailW() - 20;
        int top = previewTop();
        g.drawString(this.font, Component.translatable("editor.historystages.graph.group.preview"), x, top - 11, 0xFF666666, false);
        int rgb = StageGroups.rgb(group);
        g.fill(x, top, x + w, top + 30, 0xFF151617);
        if (rgb != -1) {
            g.fill(x, top + 12, x + w, top + 30, 0x2C000000 | rgb);
            g.fill(x, top, x + w, top + 12, 0x58000000 | rgb);
            g.fill(x, top, x + 2, top + 12, 0xFF000000 | rgb);
        } else {
            g.fill(x, top, x + w, top + 12, 0x30FFFFFF);
        }
        int nameColor = rgb == -1 ? 0xFFDDDDDD : 0xFF000000 | brighten(rgb);
        String name = (group.startsCollapsed() ? "\u25B8 " : "\u25BE ") + group.name;
        g.drawString(this.font, name, x + 5, top + 2, nameColor, false);
        int tx = x + 5 + this.font.width(name);
        String count = " \u00B7 " + members;
        g.drawString(this.font, count, tx, top + 2, 0xFFB4B4B4, false);
        tx += this.font.width(count) + 6;
        g.fill(tx, top + 5, tx + 30, top + 8, 0xFF111111);
        if (members > 0) g.fill(tx, top + 5, tx + Math.round(30f * done / members), top + 8, 0xFF6FD29A);
        g.drawString(this.font, done + "/" + members, tx + 34, top + 2, 0xFFB4B4B4, false);
        for (int i = 0; i < 3; i++) {
            int nx = x + 30 + i * 40;
            g.fill(nx, top + 16, nx + 12, top + 28, 0xFF8A8A8A);
            g.fill(nx + 1, top + 17, nx + 11, top + 27, 0xFF555555);
            if (i < 2) g.fill(nx + 13, top + 21, nx + 39, top + 22, 0xFF8A8A8A);
        }
    }

    private static int brighten(int rgb) {
        int r = (rgb >> 16) & 0xFF, gr = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        return ((r + 255) / 2 << 16) | ((gr + 255) / 2 << 8) | ((b + 255) / 2);
    }

    private void renderTooltips(GuiGraphics g, int mouseX, int mouseY) {
        String key = null, text = null;
        Object[] hit = hitAt(mouseX, mouseY);
        if (hit != null) {
            switch ((String) hit[0]) {
                case "up", "down" -> {
                    key = (String) hit[0];
                    text = Component.translatable("editor.historystages.graph.group.order." + hit[0]).getString();
                }
                case "auto" -> {
                    key = "auto";
                    text = Component.translatable("editor.historystages.graph.group.order.auto.tooltip").getString();
                }
                case "clear_color" -> {
                    key = "clear";
                    text = Component.translatable("editor.historystages.graph.group.color.clear").getString();
                }
                default -> { }
            }
        } else if (nameError != null && nameField != null && nameField.isMouseOver(mouseX, mouseY)) {
            key = "name";
            text = "§c" + nameError;
        }
        tooltip.render(g, this.font, key, text, mouseX, mouseY, this.width, this.height);
    }

    // --- actions ---

    private String checkName(String name) {
        if (name.trim().isEmpty()) return Component.translatable("editor.historystages.input.empty").getString();
        if (GraphStageData.get().groupNameTaken(name, selected)) {
            return Component.translatable("editor.historystages.graph.group.name_exists").getString();
        }
        return null;
    }

    /** Saves the name field when it holds a new, valid name. */
    private void commitName() {
        GraphStageData.Group group = current();
        if (group == null || nameField == null) return;
        String name = nameField.getValue().trim();
        if (name.equals(group.name) || checkName(name) != null) return;
        GraphStageData.Group changed = group.copy();
        changed.name = name;
        StageGroups.save(selected, changed);
    }

    private void pickColor() {
        GraphStageData.Group group = current();
        if (group == null) return;
        String id = selected;
        this.minecraft.setScreen(new ColorInputScreen(this,
                Component.translatable("editor.historystages.graph.group.color.title", group.name),
                group.color == null ? StageGroups.freshColor() : group.color, StageGroups.freshColor(),
                choice -> {
                    GraphStageData.Group now = GraphStageData.get().groups().get(id);
                    String clean = SaveStageGroupPacket.cleanColor(choice);
                    if (now == null || clean == null || clean.equals(now.color)) return;
                    GraphStageData.Group changed = now.copy();
                    changed.color = clean;
                    StageGroups.save(id, changed);
                }));
    }

    private void setFolded(boolean folded) {
        GraphStageData.Group group = current();
        if (group == null || group.startsCollapsed() == folded) return;
        GraphStageData.Group changed = group.copy();
        changed.collapsed = folded ? Boolean.TRUE : null;
        StageGroups.save(selected, changed);
    }

    private void openPicker(boolean individual) {
        Snapshot data = Snapshot.now();
        List<String> inGroup = new ArrayList<>();
        for (Member m : data.members(selected)) if (m.individual == individual) inGroup.add(m.stageId);
        pickingIndividual = individual;
        picker = new SearchableStageList(id -> picked.add(new AssignStageGroupPacket.Target(id, pickingIndividual)),
                individual, () -> inGroup);
        picker.setIncludeTemporary(true);
        picker.setMultiSelect(true);
        picker.show(this.width / 2, this.height / 2, this.width);
    }

    private void flushPicked() {
        if (picked.isEmpty() || selected == null) return;
        StageGroups.assign(new ArrayList<>(picked), selected);
        picked.clear();
    }

    private void play() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    // --- input ---

    private static boolean inside(double mx, double my, int x0, int y0, int x1, int y1) {
        return mx >= x0 && mx < x1 && my >= y0 && my < y1;
    }

    private Object[] hitAt(double mx, double my) {
        // Last added first: the arrows lie on top of their row.
        for (int i = hits.size() - 1; i >= 0; i--) {
            Object[] h = hits.get(i);
            if (inside(mx, my, (int) h[2], (int) h[3], (int) h[4], (int) h[5])) return h;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (picker != null && picker.isVisible()) {
            picker.mouseClicked(mouseX, mouseY);
            return true;
        }
        if (contextMenu != null && contextMenu.isVisible()) {
            contextMenu.mouseClicked(mouseX, mouseY, button);
            return true;
        }
        if (presetDropdown != null) {
            boolean wasExpanded = presetDropdown.isExpanded();
            if (presetDropdown.mouseClicked(mouseX, mouseY)) return true;
            if (wasExpanded) return true;
        }
        if (nameField != null && nameField.isFocused() && !nameField.isMouseOver(mouseX, mouseY)) {
            commitName();
            nameField.setFocused(false);
        }
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (button != 0) return false;
        Object[] hit = hitAt(mouseX, mouseY);
        if (hit == null) return false;
        String id = (String) hit[1];
        switch ((String) hit[0]) {
            case "row" -> select(id);
            case "up" -> StageGroups.move(id, -1);
            case "down" -> StageGroups.move(id, 1);
            case "auto" -> StageGroups.reorder(List.of());
            case "color" -> pickColor();
            case "clear_color" -> {
                GraphStageData.Group group = current();
                if (group == null) return true;
                GraphStageData.Group changed = group.copy();
                changed.color = null;
                StageGroups.save(selected, changed);
            }
            case "fold_on" -> setFolded(true);
            case "fold_off" -> setFolded(false);
            case "remove" -> {
                boolean individual = id.startsWith("i:");
                StageGroups.assign(List.of(new AssignStageGroupPacket.Target(id.substring(2), individual)), null);
            }
            case "add" -> {
                if (StageManager.getIndividualStages().isEmpty()) {
                    openPicker(false);
                } else {
                    contextMenu = new ContextMenu();
                    contextMenu.addEntry(Component.translatable("editor.historystages.graph.group.members.add.global").getString(),
                            () -> openPicker(false));
                    contextMenu.addEntry(Component.translatable("editor.historystages.graph.group.members.add.individual").getString(),
                            () -> openPicker(true));
                    contextMenu.show((int) mouseX, (int) mouseY, this.font);
                }
            }
            default -> {
                return false;
            }
        }
        play();
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (picker != null && picker.isVisible() && picker.mouseDragged(mouseX, mouseY)) return true;
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (picker != null && picker.isVisible() && picker.mouseReleased()) return true;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (picker != null && picker.isVisible()) return picker.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        if (mouseX < detailX()) {
            listScroll -= scrollY * ROW_H;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (picker != null && picker.isVisible()) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                picker.hide();
                return true;
            }
            picker.keyPressed(keyCode);
            return true;
        }
        if (contextMenu != null && contextMenu.isVisible() && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            contextMenu.hide();
            return true;
        }
        if (presetDropdown != null && presetDropdown.isExpanded() && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            presetDropdown.close();
            return true;
        }
        if (nameField != null && nameField.isFocused()
                && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)) {
            commitName();
            nameField.setFocused(false);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (picker != null && picker.isVisible()) return picker.charTyped(c);
        return super.charTyped(c, modifiers);
    }

    @Override
    public void onClose() {
        commitName();
        flushPicked();
        StageGraphConfig.invalidateCache();
        this.minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    // --- data ---

    private record Member(String graphKey, String stageId, boolean individual, String name, boolean unlocked) {}

    /** One look at the groups and their members per frame. */
    private record Snapshot(Map<String, GraphStageData.Group> groups, Map<String, List<Member>> byGroup,
                            int ungrouped, boolean byHand) {
        static Snapshot now() {
            GraphStageData.Snapshot data = GraphStageData.get();
            Map<String, List<Member>> byGroup = new java.util.HashMap<>();
            int ungrouped = 0;
            for (boolean individual : new boolean[]{false, true}) {
                Map<String, StageEntry> stages = individual ? StageManager.getIndividualStages() : StageManager.getStages();
                for (Map.Entry<String, StageEntry> e : stages.entrySet()) {
                    String group = data.groupOf(e.getKey(), individual);
                    if (group == null) {
                        ungrouped++;
                        continue;
                    }
                    boolean unlocked = individual ? ClientIndividualStageCache.isStageUnlocked(e.getKey())
                            : ClientStageCache.isStageUnlocked(e.getKey());
                    byGroup.computeIfAbsent(group, k -> new ArrayList<>()).add(new Member(
                            StageManager.graphKey(e.getKey(), individual), e.getKey(), individual,
                            e.getValue().getDisplayName(), unlocked));
                }
            }
            for (List<Member> list : byGroup.values()) {
                list.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
            }
            return new Snapshot(data.groups(), byGroup, ungrouped, data.lanesOrderedByHand());
        }

        int memberCount(String id) {
            return byGroup.getOrDefault(id, List.of()).size();
        }

        int unlocked(String id) {
            int n = 0;
            for (Member m : byGroup.getOrDefault(id, List.of())) if (m.unlocked) n++;
            return n;
        }

        List<Member> members(String id) {
            return byGroup.getOrDefault(id, List.of());
        }
    }
}
