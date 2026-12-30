package net.bananemdnsa.historystages.client.editor.look;

import net.bananemdnsa.historystages.GraphConfig;
import net.bananemdnsa.historystages.api.editor.widget.FormattedTextScreen;
import net.bananemdnsa.historystages.api.editor.widget.PickerOverlay;
import net.bananemdnsa.historystages.client.editor.ConfigEditorScreen;
import net.bananemdnsa.historystages.client.editor.anim.Ease;
import net.bananemdnsa.historystages.client.editor.anim.Fade;
import net.bananemdnsa.historystages.client.editor.anim.Timing;
import net.bananemdnsa.historystages.client.editor.dialog.ColorInputScreen;
import net.bananemdnsa.historystages.client.editor.graph.GraphKeys;
import net.bananemdnsa.historystages.client.editor.graph.decor.TextureSizes;
import net.bananemdnsa.historystages.client.editor.graph.node.AuraTextures;
import net.bananemdnsa.historystages.client.editor.graph.node.EntityIcons;
import net.bananemdnsa.historystages.client.editor.graph.node.EntitySnapshots;
import net.bananemdnsa.historystages.client.editor.graph.preview.PreviewDemo;
import net.bananemdnsa.historystages.client.editor.graph.preview.PreviewPane;
import net.bananemdnsa.historystages.client.editor.toast.EditorToast;
import net.bananemdnsa.historystages.client.editor.toast.EditorToastHandler;
import net.bananemdnsa.historystages.client.editor.widget.ArrowIcons;
import net.bananemdnsa.historystages.client.editor.widget.ConfirmDialog;
import net.bananemdnsa.historystages.client.editor.widget.EditorTooltip;
import net.bananemdnsa.historystages.client.editor.widget.StyledButton;
import net.bananemdnsa.historystages.client.editor.widget.dropdown.EnumDropdown;
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableTextureList;
import net.bananemdnsa.historystages.data.graph.look.Look;
import net.bananemdnsa.historystages.data.graph.look.LookEntryBinding;
import net.bananemdnsa.historystages.data.graph.look.LookResolver;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Settings on the left, a live preview on the right, and what both need: undo, resetting, the
 * dialogs, the buttons below. A subclass says which settings there are and what the preview shows.
 *
 * <p>By default the screen owns no values. It edits the config editor's own entries, so one Save
 * covers everything and the unsaved marker stays truthful. A subclass that keeps its values
 * elsewhere overrides {@link #stored}, {@link #store} and the four methods next to them.
 */
abstract class SettingsPreviewScreen<R extends SettingsPreviewScreen.Row> extends Screen {

    private static final int BUTTON_BAND = 40;
    private static final int ICON_BUTTON_W = 20;
    /** The dot that marks unsaved changes, right of the Save button. */
    private static final int UNSAVED_X = 179;

    /** One setting: the config editor's entry that is saved, and the copy the row draws. */
    static class Row {
        final ConfigEditorScreen.ConfigEntry owner;
        final ConfigEditorScreen.ConfigEntry shown;
        final String path;
        final String leaf;
        /** Left empty it takes its value from somewhere else, and the row says where. */
        final boolean follows;
        final boolean isEnum;
        private String lastShown;

        Row(ConfigEditorScreen.ConfigEntry owner, String leaf, boolean follows) {
            this(owner, owner.path, leaf, follows);
        }

        /** @param path what the value is stored under */
        Row(ConfigEditorScreen.ConfigEntry owner, String path, String leaf, boolean follows) {
            this.owner = owner;
            this.path = path;
            this.leaf = leaf;
            this.follows = follows;
            this.isEnum = owner.type == ConfigEditorScreen.ConfigType.ENUM;
            this.shown = ConfigEditorScreen.ConfigEntry.styleRow(owner.key, owner.type, owner.value,
                    owner.defaultValue, owner.labelKey, owner.min, owner.max,
                    owner.enumConstants, owner.enumType);
        }
    }

    /**
     * Owns the rows and saves them; not necessarily the screen this one goes back to. Null for a
     * subclass that keeps its values itself.
     */
    protected final ConfigEditorScreen parent;
    protected final Screen returnTo;
    private final List<R> rows = new ArrayList<>();
    private final Map<ConfigEditorScreen.ConfigEntry, R> byShown = new IdentityHashMap<>();
    protected final SettingsPanel panel = new SettingsPanel(new PanelHost());
    private final EditHistory history = new EditHistory();

    private final EditorTooltip tooltip = new EditorTooltip();
    private PickerOverlay picker;
    private StyledButton resetButton;
    private StyledButton undoButton;
    private StyledButton redoButton;

    private int rowsTop;
    private int rowsBottom;

    private PreviewPane pane;
    private StyledButton savedButton;
    private StyledButton largeButton;
    /** The setting the preview acts out while no row is under the mouse: the last one worked on. */
    private String touchedPath;
    private String actedLeaf;

    /** Bumped on every edit, so the preview resolves again only when something changed. */
    private long changes;
    private long resolvedAt = -1;
    private PreviewValues edited;
    /** Only while the "before" button is held; a save in between would make it stale. */
    private PreviewValues saved;

    protected SettingsPreviewScreen(Component title, ConfigEditorScreen parent, Screen returnTo) {
        super(title);
        this.parent = parent;
        this.returnTo = returnTo;
    }

    /** To be followed by one {@link #sync()} after the last row. */
    protected final void addRow(R r) {
        rows.add(r);
        byShown.put(r.shown, r);
    }

    protected final List<R> rows() {
        return rows;
    }

    // --- What the subclass decides -------------------------------------------------------------

    /** The settings on show, hidden ones included. */
    protected abstract List<R> current();

    /** The list as drawn: {@link #current()} under headings. */
    protected abstract List<SettingsPanel.Item> items();

    /** Switches to where this setting is listed. */
    protected abstract void reveal(R r);

    /** What the preview shows; asked for once. */
    protected abstract PreviewPane.Scene previewScene();

    /** The preview part the settings on show belong to. */
    protected abstract String currentPart();

    /** The author clicked a part of the preview. */
    protected abstract void openPart(String part);

    /** What a row that {@link Row#follows} shows while it is left empty. */
    protected abstract String followedValue(R r);

    /** Lang key naming what such a row follows; the same key with {@code .tooltip} explains it. */
    protected abstract String tagKey(R r);

    /** The key {@link PreviewDemo} knows a setting by. */
    protected abstract String demoKey(R r);

    /** Places what goes above the list and returns where the list starts. */
    protected abstract int layoutHeader();

    protected abstract void renderHeader(GuiGraphics g, int mouseX, int mouseY);

    protected abstract boolean headerClicked(double mouseX, double mouseY, int button);

    /** Tooltip text for something in the header under the cursor, or null. */
    protected String headerTooltip(int mouseX, int mouseY) {
        return null;
    }

    /** Lang key for whom the values here count, shown beside the title if it exists. */
    protected abstract String scopeKey();

    /** What the reset button covers. */
    protected List<R> resetScope() {
        return rows;
    }

    protected Component resetTooltip() {
        return Component.translatable("editor.historystages.look.reset_all.tooltip");
    }

    protected Component resetQuestion() {
        return Component.translatable("editor.historystages.look.reset_all.confirm");
    }

    /** Top of the preview beside the list; the large one always starts where the list does. */
    protected int previewTop() {
        return rowsTop;
    }

    /** A dropdown in the header, drawn and clicked before everything below it; or null. */
    protected EnumDropdown headerDropdown() {
        return null;
    }

    // --- Where the values are kept -------------------------------------------------------------

    /** The value as saved, or null for one that is not set at all. */
    protected String stored(String path) {
        return rowAt(path).owner.value;
    }

    protected void store(String path, String value) {
        rowAt(path).owner.value = value;
    }

    protected boolean unsaved() {
        return parent.hasChanges();
    }

    protected void save() {
        parent.saveConfig();
    }

    /** Back to where this screen was opened from, asking first where edits would be lost. */
    protected void leave() {
        parent.leaveSubEditor(this, returnTo);
    }

    /** @param ofSaved the values as last saved instead of the edited ones */
    protected PreviewValues collect(boolean ofSaved) {
        return PreviewValues.collect(parent, ofSaved);
    }

    // --- Values ------------------------------------------------------------------------------

    /** Refreshes what every row shows from the entries. Runs each frame: a followed value can change under a row. */
    protected final void sync() {
        for (R r : rows) {
            display(r);
            // Another admin's save arrives in the entry, not through a row.
            Row row = r;
            if (!Objects.equals(row.lastShown, r.shown.value)) changes++;
            row.lastShown = r.shown.value;
        }
    }

    /** Fills in what a row shows: its value, and where that comes from if it is not its own. */
    protected void display(R r) {
        LookEntryBinding.Row d = LookEntryBinding.display(r.owner.value,
                r.follows ? followedValue(r) : "", r.follows);
        r.shown.value = d.shown();
        r.shown.inherited = d.inherited();
        r.shown.inheritTag = d.inherited() ? tagText(r) : null;
        // Leaves the tag out where it would cover the value; the dimmed label still tells.
        r.shown.inheritTagFull = r.shown.inheritTag;
    }

    protected String tagText(R r) {
        return Component.translatable(tagKey(r)).getString();
    }

    protected String tagTooltip(R r) {
        return Component.translatable(tagKey(r) + ".tooltip").getString();
    }

    /** Has the preview read the values again, after a change that did not come through a row. */
    protected final void valuesChanged() {
        changes++;
    }

    /** One edit by the author, as one step to undo. */
    protected final void change(R r, String value) {
        applyStep(List.of(new EditHistory.Change(r.path, null, value)));
        edited(r);
    }

    /** Writes the new values, as one step to undo. What was there before is looked up here. */
    protected final void applyStep(List<EditHistory.Change> changesToMake) {
        List<EditHistory.Change> step = new ArrayList<>();
        for (EditHistory.Change c : changesToMake) {
            String before = stored(c.key());
            store(c.key(), c.after());
            // Read back: a store may write a value differently, and undo compares.
            step.add(new EditHistory.Change(c.key(), before, stored(c.key())));
        }
        history.record(step, Util.getMillis());
        changes++;
        sync();
    }

    private void edited(R r) {
        touchedPath = r.path;
        changes++;
        sync();
    }

    /**
     * What the reset button of a row writes: the default, or for a row that holds its default as
     * a value of its own but could follow the base style, the way back to following. Null when
     * there is nothing to reset.
     */
    private String defaultFor(R r) {
        String def = r.owner.defaultValue;
        // Hex digits may be written either way; in the title the case is the author's.
        boolean same = r.owner.type == ConfigEditorScreen.ConfigType.COLOR
                ? def.equalsIgnoreCase(r.owner.value) : def.equals(r.owner.value);
        if (!same) return def;
        if (r.follows && !Look.isInherit(r.owner.value)) return LookEntryBinding.store("", true, r.isEnum);
        return null;
    }

    /** Whether the reset button of a row has anything to do. */
    protected boolean resettable(R r) {
        return defaultFor(r) != null;
    }

    /** What that button writes; null unsets the value, where that is possible. */
    protected String resetValue(R r) {
        return defaultFor(r);
    }

    protected String resetRowTooltip(R r) {
        return r.follows && Look.isInherit(resetValue(r))
                ? Component.translatable("editor.historystages.look.reset_row.inherit", tagText(r)).getString()
                : Component.translatable("editor.historystages.look.reset_row").getString();
    }

    /** What the button for resetting everything changes. */
    protected List<EditHistory.Change> resetStep() {
        List<EditHistory.Change> step = new ArrayList<>();
        for (R r : resetScope()) step.add(new EditHistory.Change(r.path, null, r.owner.defaultValue));
        return step;
    }

    private R rowAt(String path) {
        for (R r : rows) if (r.path.equals(path)) return r;
        return null;
    }

    /** Undo when {@code backwards}, redo otherwise. */
    private void travel(boolean backwards) {
        panel.commitEdit();
        panel.closePopup();
        if (headerDropdown() != null) headerDropdown().close();
        EditHistory.Travel t = backwards ? history.undo(this::stored) : history.redo(this::stored);
        if (t.result() == EditHistory.Result.DISCARDED) {
            EditorToastHandler.show(EditorToast.Level.INFO,
                    Component.translatable("editor.historystages.graph.history.discarded.title"),
                    Component.translatable("editor.historystages.look.history.discarded"));
        }
        if (t.result() != EditHistory.Result.DONE) return;
        t.values().forEach(this::store);
        changes++;
        sync();
        // Shown where it happened, or an undo somewhere else would look like nothing happened.
        R first = null;
        for (String path : t.values().keySet()) if (first == null) first = rowAt(path);
        if (first == null) return;
        if (current().stream().noneMatch(r -> t.values().containsKey(r.path))) reveal(first);
        if (t.values().size() == 1) {
            touchedPath = first.path;
            panel.scrollTo(first.shown.key);
        }
    }

    /** "Undo: Grid size", or "Nothing to undo", with the shortcut below. */
    private String describe(List<EditHistory.Change> step, String direction) {
        String prefix = "editor.historystages.graph.history." + direction;
        String text = step == null ? Component.translatable(prefix + ".none").getString()
                : Component.translatable(prefix, step.size() == 1
                        ? Component.translatable(labelKey(step.get(0).key()))
                        : Component.translatable("editor.historystages.look.history.values", step.size())).getString();
        return text + "\n§8" + Component.translatable("editor.historystages.graph.keys." + direction + ".key").getString();
    }

    /** Names a value in the undo tooltip. */
    protected String labelKey(String path) {
        return rowAt(path).shown.labelKey;
    }

    /** The list's questions about its rows, answered from the entries behind them. */
    private final class PanelHost implements SettingsPanel.Host {

        @Override
        public void set(ConfigEditorScreen.ConfigEntry entry, String value) {
            change(byShown.get(entry), value);
        }

        @Override
        public void reset(ConfigEditorScreen.ConfigEntry entry) {
            R r = byShown.get(entry);
            change(r, resetValue(r));
        }

        @Override
        public String resetTooltip(ConfigEditorScreen.ConfigEntry entry) {
            R r = byShown.get(entry);
            return resettable(r) ? resetRowTooltip(r) : null;
        }

        @Override
        public void openDialog(ConfigEditorScreen.ConfigEntry entry) {
            SettingsPreviewScreen.this.openDialog(byShown.get(entry));
        }

        @Override
        public boolean applies(ConfigEditorScreen.ConfigEntry entry) {
            return SettingsPreviewScreen.this.applies(byShown.get(entry).leaf);
        }

        @Override
        public String inheritTag(ConfigEditorScreen.ConfigEntry entry) {
            R r = byShown.get(entry);
            return r.follows ? tagText(r) : null;
        }

        @Override
        public String inheritTooltip(ConfigEditorScreen.ConfigEntry entry) {
            return tagTooltip(byShown.get(entry));
        }

        @Override
        public boolean tiles(ConfigEditorScreen.ConfigEntry entry) {
            return SettingsPreviewScreen.this.tiles(byShown.get(entry).leaf);
        }

        @Override
        public void drawTileIcon(GuiGraphics g, ConfigEditorScreen.ConfigEntry entry, String constant,
                                 int x, int y, int w, int h, int color) {
            SettingsPreviewScreen.this.drawTileIcon(g, byShown.get(entry).leaf, constant, x, y, w, h, color);
        }
    }

    /** The values being edited, or the ones last saved. */
    protected PreviewValues values(boolean ofSaved) {
        if (ofSaved) {
            if (saved == null) saved = collect(true);
            return saved;
        }
        if (resolvedAt != changes || edited == null) {
            edited = collect(false);
            resolvedAt = changes;
        }
        return edited;
    }

    /** The looks as edited in any of the look editors, saved or not. */
    protected LookResolver.Resolved look() {
        return values(false).look();
    }

    /** False dims the row and ignores clicks on it: the setting has no effect as things stand. */
    protected boolean applies(String leaf) {
        return true;
    }

    protected final PreviewPane pane() {
        if (pane == null) pane = new PreviewPane(previewScene(), this::openPart);
        return pane;
    }

    /** Brings a setting into view and lights it up. */
    protected final void show(R r) {
        reveal(r);
        panel.scrollTo(r.shown.key);
        pane().setLarge(false);
    }

    /** Nothing was worked on yet where the list now is. */
    protected final void forgetTouched() {
        touchedPath = null;
    }

    /** Only for what is on show: one long label elsewhere would push every control here to the right. */
    protected final void fitLabels() {
        List<ConfigEditorScreen.ConfigEntry> shown = new ArrayList<>();
        for (R r : current()) shown.add(r.shown);
        panel.fitLabels(shown);
    }

    /** The name the preview cut short under the cursor, or null. */
    protected String previewHoveredName() {
        return null;
    }

    /** Extra buttons a subclass puts in the title row, right-aligned to {@code right}. */
    protected void addExtraButtons(int right, int y) {
    }

    /** An enum drawn as a row of tiles, each with a picture of its choice. */
    protected boolean tiles(String leaf) {
        return "corners".equals(leaf);
    }

    /** The picture on a tile of {@link #tiles} rows, inside {@code x, y, w, h}. */
    protected void drawTileIcon(GuiGraphics g, String leaf, String constant, int x, int y, int w, int h, int color) {
        if (!"corners".equals(leaf)) return;
        // Cut deeper than the real two pixels, or the tile would not tell them apart.
        int cut = Look.Corners.BEVELED.name().equals(constant) ? 4 : 0;
        int bw = Math.min(30, w), x0 = x + (w - bw) / 2, x1 = x0 + bw, y0 = y + 1, y1 = y + h - 1;
        g.fill(x0 + cut, y0, x1 - cut, y0 + 1, color);
        g.fill(x0 + cut, y1 - 1, x1 - cut, y1, color);
        g.fill(x0, y0 + cut, x0 + 1, y1 - cut, color);
        g.fill(x1 - 1, y0 + cut, x1, y1 - cut, color);
        for (int i = 1; i < cut; i++) {
            g.fill(x0 + i, y0 + cut - i, x0 + i + 1, y0 + cut - i + 1, color);
            g.fill(x1 - i - 1, y0 + cut - i, x1 - i, y0 + cut - i + 1, color);
            g.fill(x0 + i, y1 - 1 - cut + i, x0 + i + 1, y1 - cut + i, color);
            g.fill(x1 - i - 1, y1 - 1 - cut + i, x1 - i, y1 - cut + i, color);
        }
    }

    /** The setting under the mouse, or else the last one touched; null for neither. */
    protected String actedLeaf() {
        return actedLeaf;
    }

    // --- Layout --------------------------------------------------------------------------------

    @Override
    protected void init() {
        rowsTop = layoutHeader();
        rowsBottom = this.height - BUTTON_BAND;
        fitLabels();

        int y = this.height - 30;
        this.addRenderableWidget(StyledButton.of(Component.translatable("editor.historystages.look.done"),
                btn -> onClose(), 10, y, 60, 20));
        // Next to Done rather than centred, so the band still fits a 320px wide window.
        this.addRenderableWidget(StyledButton.of(Component.translatable("editor.historystages.save"),
                btn -> save(), 74, y, 100, 20));
        int resetW = Math.max(70, this.font.width(Component.translatable("editor.historystages.look.reset_all")) + 12);
        // The sign alone where the full text would push undo and redo into the Save button.
        boolean roomForText = this.width - 10 - resetW - 4 - ICON_BUTTON_W * 2 - 2 >= UNSAVED_X + 10;
        if (!roomForText) resetW = ICON_BUTTON_W;
        resetButton = this.addRenderableWidget(StyledButton.of(roomForText
                        ? Component.translatable("editor.historystages.look.reset_all") : Component.literal(ArrowIcons.RESET),
                btn -> askResetAll(), this.width - 10 - resetW, y, resetW, 20));
        int iconX = this.width - 10 - resetW - 4 - ICON_BUTTON_W;
        redoButton = this.addRenderableWidget(StyledButton.of(
                Component.translatable("editor.historystages.graph.button.redo"),
                btn -> travel(false), iconX, y, ICON_BUTTON_W, 20));
        iconX -= ICON_BUTTON_W + 2;
        undoButton = this.addRenderableWidget(StyledButton.of(
                Component.translatable("editor.historystages.graph.button.undo"),
                btn -> travel(true), iconX, y, ICON_BUTTON_W, 20));
        addExtraButtons(this.width - 10, 4);
        // A resource pack may have changed the textures since the last visit.
        AuraTextures.clear();
        TextureSizes.clear();
        savedButton = this.addRenderableWidget(StyledButton.of(Component.translatable("editor.historystages.look.preview.before"),
                btn -> {
                    saved = null;
                    pane().setSaved(true);
                }, 0, 0, 40, PREVIEW_BUTTON_H));
        largeButton = this.addRenderableWidget(StyledButton.of(Component.empty(), btn -> {
            pane().setLarge(!pane().isLarge());
            panel.closePopup();
            placePreviewButtons();
        }, 0, 0, 40, PREVIEW_BUTTON_H));
        placePreviewButtons();
        // Back from a dialog: whatever it changed counts as an edit.
        changes++;
    }

    private static final int PREVIEW_BUTTON_H = 16;

    /** Where the preview goes ({x, y, w, h}), or null where the window has no room for it. */
    private int[] previewRect() {
        int x = pane().isLarge() ? contentLeft() : contentRight() + 20;
        int w = this.width - x - 12;
        int y = pane().isLarge() ? rowsTop : previewTop();
        int h = rowsBottom - y - PREVIEW_BUTTON_H - 4;
        return w >= 80 && h >= 60 ? new int[]{x, y, w, h} : null;
    }

    private void placePreviewButtons() {
        boolean tall = rowsBottom - rowsTop - PREVIEW_BUTTON_H - 4 >= 60;
        // Too low for a preview at all: the settings have to come back.
        if (!tall) pane().setLarge(false);
        boolean large = pane().isLarge();
        boolean room = previewRect() != null;
        largeButton.setMessage(Component.translatable("editor.historystages.look.preview." + (large ? "small" : "large")));
        savedButton.visible = room;
        // Where the window is too narrow for both, the large view is the only preview there is.
        largeButton.visible = tall;
        int y = rowsBottom - PREVIEW_BUTTON_H;
        int right = this.width - 12;
        for (StyledButton b : List.of(largeButton, savedButton)) {
            b.setWidth(this.font.width(b.getMessage()) + 14);
            b.setPosition(right - b.getWidth(), y);
            right -= b.getWidth() + 4;
        }
    }

    protected final int contentLeft() {
        return 12;
    }

    protected final int contentRight() {
        return Math.max(220, this.width / 2 + 10);
    }

    // --- Rendering -----------------------------------------------------------------------------

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Drawn in render(), like the config screen, to stay clear of 1.21's menu blur.
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Before anything is drawn: taking a still picture switches the framebuffer. Without it the
        // preview's creature stays blank until the real graph has been open once.
        EntitySnapshots.bakePending();
        sync();
        EnumDropdown header = headerDropdown();
        boolean headerOpen = header != null && header.isExpanded();
        boolean modal = picker != null || headerOpen;
        int mx = modal ? -1 : mouseX;
        int my = modal ? -1 : mouseY;

        g.fill(0, 0, this.width, this.height, 0xE0101010);
        g.drawCenteredString(this.font, StyleLevelBar.clip(this.font, this.title.getString(), this.width - 20),
                this.width / 2, 10, 0xFFFFFF);
        renderScope(g);
        renderHeader(g, mx, my);

        String tipKey = null;
        String tipText = null;
        R hoveredRow = null;
        if (!pane().isLarge()) {
            panel.setBounds(contentLeft(), contentRight(), rowsTop, rowsBottom);
            panel.setItems(items());
            panel.render(g, mx, my);
            hoveredRow = panel.hovered() == null ? null : byShown.get(panel.hovered());
            tipKey = panel.tipKey();
            tipText = panel.tipText();
        }

        actOut(hoveredRow);
        int[] pr = previewRect();
        if (pr != null) {
            if (!pane().isLarge()) {
                g.drawString(this.font, Component.translatable(pane().showsSaved()
                        ? "editor.historystages.look.preview.saved" : "editor.historystages.look.preview"),
                        pr[0], pr[1] - 11, 0xFF888888, false);
            }
            g.fill(pr[0] - 1, pr[1] - 1, pr[0] + pr[2] + 1, pr[1] + pr[3] + 1, 0xFF3D3D3D);
            pane().render(g, this.font, pr[0], pr[1], pr[2], pr[3], mx, my, partialTick);
            String name = previewHoveredName();
            if (name != null && tipKey == null) {
                tipKey = "preview:" + name;
                tipText = name;
            }
        } else {
            pane().hide();
        }
        undoButton.active = history.canUndo();
        redoButton.active = history.canRedo();
        savedButton.active = pane().showsSaved() || unsaved();

        if (unsaved()) {
            int dotX = UNSAVED_X;
            float phase = (System.currentTimeMillis() % (long) Timing.BREATHE_PERIOD_MS) / Timing.BREATHE_PERIOD_MS;
            g.fill(dotX, this.height - 25, dotX + 6, this.height - 19,
                    Fade.rgba(0xFFCC00, 0.4f + 0.6f * Ease.breathe(phase)));
            String unsaved = Component.translatable("editor.historystages.unsaved").getString();
            // In a narrow window the dot alone has to do.
            if (dotX + 9 + this.font.width(unsaved) < undoButton.getX()) {
                ConfigEditorScreen.drawSmallText(g, unsaved, dotX + 9, this.height - 24, 0xFFCC00);
            }
        }

        super.render(g, mx, my, partialTick);
        if (tipKey == null && over(resetButton, mx, my)) {
            tipKey = "reset_all";
            tipText = resetTooltip().getString();
        }
        if (tipKey == null && over(undoButton, mx, my)) {
            tipKey = "undo";
            tipText = describe(history.peekUndo(), "undo");
        }
        if (tipKey == null && over(redoButton, mx, my)) {
            tipKey = "redo";
            tipText = describe(history.peekRedo(), "redo");
        }
        if (tipKey == null && savedButton.visible && over(savedButton, mx, my)) {
            tipKey = "before";
            tipText = Component.translatable("editor.historystages.look.preview.before.tooltip").getString();
        }
        if (tipKey == null) {
            tipText = headerTooltip(mx, my);
            // Told apart by its text: the header has more than one thing to explain.
            if (tipText != null) tipKey = "header:" + tipText;
        }
        if (tipKey == null) {
            String extra = extraButtonTooltip(mx, my);
            if (extra != null) {
                tipKey = "extra";
                tipText = extra;
            }
        }

        if (!pane().isLarge()) panel.renderPopup(g, mx, my);
        if (header != null) header.renderPopup(g, this.font, picker != null ? -1 : mouseX, picker != null ? -1 : mouseY);
        if (panel.popupOpen() || headerOpen) tipKey = null;

        if (picker != null) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(0, 0, this.width, this.height, 0x80000000);
            picker.render(g, this.font, mouseX, mouseY);
            g.pose().popPose();
            tipKey = null;
        }
        tooltip.render(g, this.font, tipKey, tipText, mouseX, mouseY, this.width, this.height);
    }

    /** Who the values here count for, beside the title where there is room. */
    private void renderScope(GuiGraphics g) {
        String key = scopeKey();
        if (!I18n.exists(key)) return;
        String text = I18n.get(key);
        int x = this.width / 2 + this.font.width(this.title) / 2 + 10;
        if (x + this.font.width(text) <= this.width - 10) g.drawString(this.font, text, x, 10, 0xFF888888, false);
    }

    /** Has the preview show what the setting under the mouse, or else the last one touched, does. */
    private void actOut(R hovered) {
        if (hovered != null && !hovered.path.equals(touchedPath)) touchedPath = null;
        R shown = hovered;
        if (shown == null) {
            for (R r : rows) if (r.path.equals(touchedPath)) shown = r;
        }
        actedLeaf = shown == null ? null : shown.leaf;
        pane().setHighlight(hovered == null ? null : currentPart());
        // A window on top draws this screen as its backdrop; a tooltip acted out would poke through it.
        if (shown == null || !applies(shown.leaf) || this.minecraft.screen != this) {
            pane().setDemo(PreviewDemo.NONE, 0);
            return;
        }
        int limit = 0;
        try {
            limit = Integer.parseInt(shown.shown.value.trim());
        } catch (NumberFormatException e) {
            // Not a number: no zoom limit either.
        }
        pane().setDemo(PreviewDemo.of(demoKey(shown)), limit);
    }

    /** Tooltip text for a subclass's own button under the cursor, or null. */
    protected String extraButtonTooltip(int mouseX, int mouseY) {
        return null;
    }

    protected static boolean over(StyledButton b, int mx, int my) {
        return b != null && mx >= b.getX() && mx < b.getX() + b.getWidth()
                && my >= b.getY() && my < b.getY() + b.getHeight();
    }

    // --- Input ---------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (picker != null) {
            // The pick callback clears the field itself, hence the local.
            PickerOverlay open = picker;
            boolean consumed = open.mouseClicked(mouseX, mouseY);
            // A picker may have put another one in its place.
            if (picker == open && (!open.isVisible() || !consumed)) picker = null;
            return true;
        }
        if (panel.clickedFirst(mouseX, mouseY)) return true;
        EnumDropdown header = headerDropdown();
        if (header != null) {
            boolean wasOpen = header.isExpanded();
            if (header.mouseClicked(mouseX, mouseY) || wasOpen) return true;
        }

        if (headerClicked(mouseX, mouseY, button)) return true;
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (pane().mouseClicked(mouseX, mouseY)) return true;
        return !pane().isLarge() && panel.mouseClicked(mouseX, mouseY, button);
    }

    private void openDialog(R r) {
        ConfigEditorScreen.ConfigEntry entry = r.shown;
        touchedPath = r.path;
        switch (entry.type) {
            case COLOR -> openColor(r);
            case TEXTURE -> openTexture(r);
            case RICH_TEXT -> this.minecraft.setScreen(new FormattedTextScreen(this,
                    Component.translatable(entry.labelKey), entry.value, entry.defaultValue,
                    List.of(GraphConfig.GRAPH.title.getDefault()), text -> change(r, text)));
            default -> {
                // No other type with a dialog appears in a look editor.
            }
        }
    }

    protected void openTexture(R r) {
        SearchableTextureList list = new SearchableTextureList(texture -> {
            change(r, texture);
            showPicker(null);
        });
        showPicker(list);
        list.show(this.width / 2, this.height / 2, this.width);
    }

    /** Lays a picker over the screen; null takes it away. */
    protected final void showPicker(PickerOverlay next) {
        picker = next;
    }

    /** The preview follows the colour while it is picked; only the confirmed one is an edit. */
    private void openColor(R r) {
        String before = stored(r.path);
        String opened = r.shown.value;
        // Shows one of several values, so confirming that one is a choice after all.
        boolean varied = r.shown.varies;
        boolean[] moved = {false};
        this.minecraft.setScreen(ColorInputScreen.docked(this, Component.translatable(r.shown.labelKey),
                r.shown.value, r.owner.defaultValue,
                live -> {
                    moved[0] = true;
                    store(r.path, live);
                    edited(r);
                },
                picked -> {
                    // Confirming what was there already must not turn an inherited colour into an own one.
                    if (!moved[0] && !varied && picked.equalsIgnoreCase(opened)) return;
                    store(r.path, before);
                    change(r, picked);
                },
                () -> {
                    if (!moved[0]) return;
                    store(r.path, before);
                    edited(r);
                }));
    }

    private void askResetAll() {
        this.minecraft.setScreen(new ConfirmDialog(this,
                Component.translatable("editor.historystages.look.reset_all"),
                resetQuestion(), () -> {
            resetAll();
            this.minecraft.setScreen(this);
        }));
    }

    private void resetAll() {
        applyStep(resetStep());
    }

    protected static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (picker != null && picker.mouseDragged(mouseX, mouseY)) return true;
        if (panel.mouseDragged(mouseY)) return true;
        if (pane().mouseDragged(mouseX, mouseY, dragX, dragY)) return true;
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        pane().setSaved(false);
        if (picker != null && picker.mouseReleased()) return true;
        if (panel.mouseReleased()) return true;
        if (pane().mouseReleased(mouseX, mouseY, button)) return true;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (picker != null) return picker.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        panel.closePopup();
        if (headerDropdown() != null) headerDropdown().close();
        if (pane().mouseScrolled(mouseX, mouseY, scrollY)) return true;
        if (!pane().isLarge() && panel.mouseScrolled(mouseX, scrollY)) return true;
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (picker != null) {
            if (keyCode == 256) {
                picker = null;
                return true;
            }
            PickerOverlay open = picker;
            boolean consumed = open.keyPressed(keyCode);
            if (picker == open && !open.isVisible()) picker = null;
            return consumed;
        }
        if (keyCode == 256 && headerDropdown() != null && headerDropdown().isExpanded()) {
            headerDropdown().close();
            return true;
        }
        if (panel.keyPressed(keyCode)) return true;
        if (keyCode == 256 && pane().isLarge()) {
            pane().setLarge(false);
            placePreviewButtons();
            return true;
        }
        GraphKeys.Action action = GraphKeys.resolve(keyCode, GLFW.glfwGetKeyName(keyCode, scanCode),
                hasControlDown(), hasShiftDown());
        if (action == GraphKeys.Action.UNDO || action == GraphKeys.Action.REDO) {
            travel(action == GraphKeys.Action.UNDO);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        // The "before" button can be held with Enter or Space as well.
        pane().setSaved(false);
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    /** Lets the sample's creature move, as the real map does. */
    @Override
    public void tick() {
        super.tick();
        EntityIcons.tickVisible(values(false).animations());
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (picker != null) return picker.charTyped(c);
        if (panel.charTyped(c)) return true;
        return super.charTyped(c, modifiers);
    }

    @Override
    public void onClose() {
        panel.commitEdit();
        panel.closePopup();
        picker = null;
        leave();
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }
}
