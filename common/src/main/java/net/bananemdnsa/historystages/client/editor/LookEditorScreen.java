package net.bananemdnsa.historystages.client.editor;

import net.bananemdnsa.historystages.GraphConfig;
import net.bananemdnsa.historystages.api.editor.widget.FormattedTextScreen;
import net.bananemdnsa.historystages.api.editor.widget.PickerOverlay;
import net.bananemdnsa.historystages.client.editor.anim.Anim;
import net.bananemdnsa.historystages.client.editor.anim.Ease;
import net.bananemdnsa.historystages.client.editor.anim.Fade;
import net.bananemdnsa.historystages.client.editor.anim.Timing;
import net.bananemdnsa.historystages.client.editor.dialog.ColorInputScreen;
import net.bananemdnsa.historystages.client.editor.graph.FlowLayout;
import net.bananemdnsa.historystages.client.editor.widget.EditorTooltip;
import net.bananemdnsa.historystages.client.editor.widget.StyledButton;
import net.bananemdnsa.historystages.client.editor.widget.dropdown.EnumDropdown;
import net.bananemdnsa.historystages.client.editor.widget.list.ConfigRowList;
import net.bananemdnsa.historystages.client.editor.widget.list.RowFlash;
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableTextureList;
import net.bananemdnsa.historystages.data.graph.look.LookEntryBinding;
import net.bananemdnsa.historystages.data.graph.look.LookKeys;
import net.bananemdnsa.historystages.data.graph.look.LookResolver;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * One of the three look editors: settings on the left, tab by tab, and a live preview on the
 * right, the same split the tooltip and scroll editors use.
 *
 * <p>Like {@link GraphStyleScreen} the screen owns no values. It edits the config editor's own
 * entries, so one Save covers everything and the unsaved marker stays truthful. What it adds is
 * the base style: an area key left empty follows the base, and its row shows the base's value
 * with a tag. The row is a display copy, because writing the base value into the area entry
 * would freeze it there and the next base change would no longer reach it.
 */
public abstract class LookEditorScreen extends Screen {

    private static final int TAB_H = 16;
    private static final int TAB_GAP = 2;
    private static final int TABS_Y = 26;
    private static final int BUTTON_BAND = 40;
    private static final int DIM_OVERLAY = 0xA0101012;

    /** One setting: the config editor's entry that is saved, and the copy the row draws. */
    private static final class Row {
        final ConfigEditorScreen.ConfigEntry owner;
        final ConfigEditorScreen.ConfigEntry shown;
        final String path;
        final String leaf;
        final String tab;
        final boolean inheritable;
        /** Left empty it follows something: the base style, or for the label colour each node style. */
        final boolean follows;
        final boolean isEnum;
        String lastShown;

        Row(ConfigEditorScreen.ConfigEntry owner, String prefix) {
            this.owner = owner;
            this.path = owner.path;
            this.leaf = path.startsWith(prefix) ? path.substring(prefix.length()) : path;
            this.tab = LookKeys.tab(path);
            this.inheritable = LookKeys.inheritable(path);
            this.follows = LookKeys.clearable(path);
            this.isEnum = owner.type == ConfigEditorScreen.ConfigType.ENUM;
            this.shown = ConfigEditorScreen.ConfigEntry.styleRow(owner.key, owner.type, owner.value,
                    owner.defaultValue, owner.labelKey, owner.min, owner.max,
                    owner.enumConstants, owner.enumType);
            this.shown.clearable = LookKeys.clearable(path);
        }
    }

    /** Owns the rows and saves them; not necessarily the screen this one goes back to. */
    protected final ConfigEditorScreen parent;
    private final Screen returnTo;
    private final LookKeys.Editor editor;
    private final List<String> tabs;
    private final List<Row> rows = new ArrayList<>();
    private final Map<String, ConfigEditorScreen.ConfigEntry> baseOwners = new HashMap<>();
    private final ConfigRowList rowList = new ConfigRowList();
    private String tab;

    private final Map<String, int[]> tabRects = new HashMap<>();
    private final Map<String, Anim> tabHover = new HashMap<>();
    private final EditorTooltip tooltip = new EditorTooltip();
    private EnumDropdown openDropdown;
    private PickerOverlay picker;
    private StyledButton resetButton;

    private int rowsTop;
    private int rowsBottom;
    private int maxScroll;
    private double scrollOffset;
    private final Anim smoothScroll = new Anim();

    /** The row {@link #focus} asked for, until the first layout can scroll to it. */
    private String focusPath;
    private final RowFlash flash = new RowFlash();

    /** Bumped on every edit, so the preview resolves again only when something changed. */
    private long changes;
    private long resolvedAt = -1;
    private LookResolver.Resolved resolved;

    protected LookEditorScreen(ConfigEditorScreen parent, Screen returnTo, LookKeys.Editor editor) {
        super(Component.translatable("editor.historystages.look.title." + editor.name().toLowerCase(java.util.Locale.ROOT)));
        this.parent = parent;
        this.returnTo = returnTo;
        this.editor = editor;
        this.tabs = LookKeys.tabs(editor);
        this.tab = tabs.get(0);
        String prefix = LookKeys.prefix(editor);
        for (ConfigEditorScreen.ConfigEntry owner : parent.lookEntries(editor)) {
            if (owner.path != null && LookKeys.tab(owner.path) != null) rows.add(new Row(owner, prefix));
        }
        String basePrefix = LookKeys.prefix(LookKeys.Editor.BASE);
        for (ConfigEditorScreen.ConfigEntry e : parent.lookEntries(LookKeys.Editor.BASE)) {
            baseOwners.put(e.path.substring(basePrefix.length()), e);
        }
        sync();
    }

    /** Opens on the tab of this setting, scrolled to its row. A row hidden right now leaves just the tab. */
    void focus(String path) {
        for (Row r : rows) {
            if (!r.path.equals(path)) continue;
            tab = r.tab;
            focusPath = path;
        }
    }

    private void scrollToFocus() {
        if (focusPath == null) return;
        for (Item item : items()) {
            if (item.row() == null || !item.row().path.equals(focusPath)) continue;
            int middle = item.top() - (rowsBottom - rowsTop - item.height()) / 2;
            scrollOffset = Math.max(0, Math.min(maxScroll, middle));
            smoothScroll.set((float) scrollOffset);
            flash.start(focusPath);
        }
        focusPath = null;
    }

    // --- Values ------------------------------------------------------------------------------

    /**
     * Writes edits made through a row back to its entry, then refreshes every row from the
     * entries. Runs each frame: the colour and text dialogs edit the row copy while this screen
     * is not even open, and this is where their result arrives.
     */
    private void sync() {
        for (Row r : rows) {
            if (r.lastShown != null && !Objects.equals(r.shown.value, r.lastShown)) {
                r.owner.value = LookEntryBinding.store(r.shown.value, false, r.isEnum);
                changes++;
            }
        }
        for (Row r : rows) {
            LookEntryBinding.Row d = LookEntryBinding.display(r.owner.value,
                    r.inheritable ? baseValue(r.leaf) : "", r.follows);
            r.shown.value = d.shown();
            r.shown.inherited = d.inherited();
            r.shown.inheritTag = d.inherited() ? Component.translatable(tagKey(r)).getString() : null;
            r.lastShown = d.shown();
        }
    }

    /**
     * What an area key shows while it follows the base. Heading colour and button accent have no
     * base key of their own; they follow this window's accent, which may in turn follow the base.
     */
    private String baseValue(String leaf) {
        ConfigEditorScreen.ConfigEntry base = baseOwners.get(leaf);
        if (base != null) return base.value;
        Row accent = row("accentColor");
        if (accent == null) return "";
        return LookEntryBinding.display(accent.owner.value, baseValue("accentColor"), true).shown();
    }

    private static String tagKey(Row r) {
        return r.inheritable ? "editor.historystages.look.inherit_tag" : "editor.historystages.look.node_style_tag";
    }

    private Row row(String leaf) {
        for (Row r : rows) if (r.leaf.equals(leaf)) return r;
        return null;
    }

    /** The stored value of a row of this editor, by leaf (or full path for moved keys). */
    protected String value(String leaf) {
        Row r = row(leaf);
        return r == null ? "" : r.shown.value;
    }

    /** Everything this and the other look editors hold right now, saved or not, resolved. */
    protected LookResolver.Resolved look() {
        if (resolvedAt != changes || resolved == null) {
            Map<String, String> values = new HashMap<>();
            for (ConfigEditorScreen.ConfigEntry e : parent.allLookEntries()) {
                if (e.path != null) values.put(e.path, e.value);
            }
            resolved = LookResolver.resolve(values);
            resolvedAt = changes;
        }
        return resolved;
    }

    /** The graph title as the pack set it, unsaved edits included. */
    protected Component graphTitle() {
        String raw = value("general.title");
        if (raw.isEmpty()) raw = GraphConfig.GRAPH.title.get();
        return I18n.exists(raw) ? Component.translatable(raw) : Component.literal(raw.replace('&', '§'));
    }

    /** False dims the row and ignores clicks on it: the setting has no effect as things stand. */
    protected boolean applies(String leaf) {
        return true;
    }

    protected abstract void renderPreview(GuiGraphics g, int x, int y, int w, int h,
                                          int mouseX, int mouseY, float partialTick);

    /** The name the preview cut short under the cursor, or null. */
    protected String previewHoveredName() {
        return null;
    }

    /** Extra buttons a subclass puts in the title row, right-aligned to {@code right}. */
    protected void addExtraButtons(int right, int y) {
    }

    private List<Row> current() {
        List<Row> out = new ArrayList<>();
        for (Row r : rows) if (r.tab.equals(tab)) out.add(r);
        return out;
    }

    // --- Sections, segments and tiles ---------------------------------------------------------

    private static final int SECTION_H = 16;
    private static final int TILE_ROW_H = 52;
    private static final int TILE_H = 32;
    private static final int INDENT = 12;
    private static final int SEGMENT_H = 16;

    /**
     * Lays a tab out in sections: each list is a heading's lang key, then the leaves under it
     * in order. Null keeps the tab one plain list. Rows of the tab no section names go last.
     */
    protected List<List<String>> sections(String tab) {
        return null;
    }

    /**
     * A setting that only matters through the one above it: drawn indented under it, and left
     * out entirely while it does not apply.
     */
    protected boolean dependent(String leaf) {
        return false;
    }

    /** An enum drawn as a row of tiles, each with a picture of its choice. */
    protected boolean tiles(String leaf) {
        return false;
    }

    /** An enum drawn as a row of segments, where they fit beside the label. */
    protected boolean segmented(String leaf) {
        return false;
    }

    /** The picture on a tile of {@link #tiles} rows, inside {@code x, y, w, h}. */
    protected void drawTileIcon(GuiGraphics g, String leaf, String constant, int x, int y, int w, int h, int color) {
    }

    /** The tab on show. */
    protected String currentTab() {
        return tab;
    }

    /** One line of the list: a section heading (no row) or a setting. {@code top} counts from the list's top. */
    private record Item(String heading, Row row, int top, int height, int indent) {}

    private List<Item> items() {
        List<Item> out = new ArrayList<>();
        List<Row> here = current();
        List<List<String>> secs = sections(tab);
        int y = 0;
        if (secs == null) {
            for (Row r : here) {
                out.add(new Item(null, r, y, rowHeight(r), 0));
                y += rowHeight(r);
            }
            return out;
        }
        List<Row> placed = new ArrayList<>();
        for (List<String> sec : secs) {
            boolean headed = false;
            for (String leaf : sec.subList(1, sec.size())) {
                Row r = null;
                for (Row c : here) if (c.leaf.equals(leaf)) r = c;
                if (r == null) continue;
                placed.add(r);
                boolean dep = dependent(leaf);
                if (dep && !applies(leaf)) continue;
                if (!headed) {
                    if (!out.isEmpty()) y += 4;
                    out.add(new Item(sec.get(0), null, y, SECTION_H, 0));
                    y += SECTION_H;
                    headed = true;
                }
                out.add(new Item(null, r, y, rowHeight(r), dep ? INDENT : 0));
                y += rowHeight(r);
            }
        }
        for (Row r : here) {
            if (placed.contains(r)) continue;
            out.add(new Item(null, r, y, rowHeight(r), 0));
            y += rowHeight(r);
        }
        return out;
    }

    private int rowHeight(Row r) {
        return tiles(r.leaf) ? TILE_ROW_H : ConfigRowList.ENTRY_HEIGHT;
    }

    /** The segments' boxes ({x, y, w, h} each), or null where they do not fit beside the label. */
    private int[][] segmentRects(Row r, int left, int y) {
        if (!segmented(r.leaf) || r.shown.enumConstants == null) return null;
        String[] constants = r.shown.enumConstants.toArray(new String[0]);
        int[] widths = new int[constants.length];
        int total = -2;
        for (int i = 0; i < constants.length; i++) {
            widths[i] = this.font.width(ConfigRowList.enumLabel(r.shown, constants[i])) + 10;
            total += widths[i] + 2;
        }
        // Right-aligned, so they may reach back as far as the label: the value column alone is
        // too narrow for most of them.
        int labelEnd = left + 8 + this.font.width(Component.translatable(r.shown.labelKey)) + 10;
        int x = Math.min(rowList.controlX(r.shown, left), contentRight() - 5 - total);
        if (x < labelEnd) return null;
        int[][] out = new int[constants.length][];
        for (int i = 0; i < constants.length; i++) {
            out[i] = new int[]{x, y + (ConfigRowList.ENTRY_HEIGHT - SEGMENT_H) / 2, widths[i], SEGMENT_H};
            x += widths[i] + 2;
        }
        return out;
    }

    /** The tiles' boxes ({x, y, w, h} each) under the label, sharing the row's width. */
    private int[][] tileRects(Row r, int left, int y) {
        String[] constants = r.shown.enumConstants.toArray(new String[0]);
        int x0 = left + 6, x1 = contentRight() - 4, gap = 3;
        int w = (x1 - x0 - gap * (constants.length - 1)) / constants.length;
        int[][] out = new int[constants.length][];
        for (int i = 0; i < constants.length; i++) {
            out[i] = new int[]{x0 + i * (w + gap), y + 16, w, TILE_H};
        }
        return out;
    }

    private static boolean inside(int[] b, int mx, int my) {
        return mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3];
    }

    /** Hover wash and label of a row whose control this screen draws itself. */
    private void renderOwnRow(GuiGraphics g, Row r, int left, int y, int h, int mx, int my) {
        boolean hovered = mx >= left && mx <= contentRight() && my >= y && my < y + h;
        if (hovered) {
            g.fill(left, y, contentRight(), y + h, 0x15FFFFFF);
            g.fill(left, y, left + 1, y + h, 0xCCFFCC00);
        }
        g.drawString(this.font, Component.translatable(r.shown.labelKey), left + 8, h > ConfigRowList.ENTRY_HEIGHT ? y + 5 : y + 8,
                hovered ? 0xFFFFFFFF : 0xFFCCCCCC, false);
    }

    private void renderSegments(GuiGraphics g, Row r, int[][] rects, int mx, int my) {
        String[] constants = r.shown.enumConstants.toArray(new String[0]);
        for (int i = 0; i < constants.length; i++) {
            int[] b = rects[i];
            boolean active = constants[i].equals(r.shown.value);
            boolean over = inside(b, mx, my);
            g.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], active ? 0x40FFCC00 : over ? 0x30FFFFFF : 0x18FFFFFF);
            if (active) g.fill(b[0], b[1] + b[3] - 2, b[0] + b[2], b[1] + b[3], 0xFFFFCC00);
            g.drawCenteredString(this.font, ConfigRowList.enumLabel(r.shown, constants[i]), b[0] + b[2] / 2, b[1] + 4,
                    active ? 0xFFFFFFFF : over ? 0xFFDDDDDD : 0xFF999999);
        }
    }

    private void renderTiles(GuiGraphics g, Row r, int[][] rects, int mx, int my) {
        String[] constants = r.shown.enumConstants.toArray(new String[0]);
        for (int i = 0; i < constants.length; i++) {
            int[] b = rects[i];
            boolean active = constants[i].equals(r.shown.value);
            boolean over = inside(b, mx, my);
            int frame = active ? 0xFFFFCC00 : over ? 0xFF6A6A6A : 0xFF3A3A3A;
            g.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], frame);
            g.fill(b[0] + 1, b[1] + 1, b[0] + b[2] - 1, b[1] + b[3] - 1, active ? 0xFF2E2A1A : 0xFF1C1C1C);
            int ink = active ? 0xFFFFFFFF : over ? 0xFFDDDDDD : 0xFFAAAAAA;
            drawTileIcon(g, r.leaf, constants[i], b[0] + 4, b[1] + 3, b[2] - 8, 16, ink);
            String label = ConfigRowList.enumLabel(r.shown, constants[i]).getString();
            float scale = Math.min(1f, (b[2] - 4) / (float) Math.max(1, this.font.width(label)));
            scale = Math.min(scale, 0.75f);
            g.pose().pushPose();
            g.pose().translate(b[0] + b[2] / 2f, b[1] + b[3] - 9, 0);
            g.pose().scale(scale, scale, 1f);
            g.drawString(this.font, label, -this.font.width(label) / 2, 0, ink, false);
            g.pose().popPose();
        }
    }

    // --- Layout --------------------------------------------------------------------------------

    @Override
    protected void init() {
        layoutTabs();
        rowsBottom = this.height - BUTTON_BAND;
        List<ConfigEditorScreen.ConfigEntry> shown = new ArrayList<>();
        for (Row r : rows) shown.add(r.shown);
        rowList.fitLabelColumn(shown);
        updateMaxScroll();
        scrollToFocus();

        int y = this.height - 30;
        this.addRenderableWidget(StyledButton.of(Component.translatable("editor.historystages.look.done"),
                btn -> onClose(), 10, y, 60, 20));
        // Next to Done rather than centred, so the band still fits a 320px wide window.
        this.addRenderableWidget(StyledButton.of(Component.translatable("editor.historystages.save"),
                btn -> parent.saveConfig(), 74, y, 100, 20));
        int resetW = Math.max(70, this.font.width(Component.translatable("editor.historystages.look.reset_all")) + 12);
        resetButton = this.addRenderableWidget(StyledButton.of(
                Component.translatable("editor.historystages.look.reset_all"),
                btn -> resetAll(), this.width - 10 - resetW, y, resetW, 20));
        addExtraButtons(this.width - 10, 4);
        // Back from a dialog: whatever it changed counts as an edit.
        changes++;
    }

    private void layoutTabs() {
        tabRects.clear();
        int left = contentLeft();
        int maxW = contentRight() - left;
        int[] widths = new int[tabs.size()];
        for (int i = 0; i < tabs.size(); i++) widths[i] = this.font.width(tabLabel(tabs.get(i))) + 12;
        List<int[]> placed = FlowLayout.place(widths, maxW, TAB_GAP);
        int lines = 1;
        for (int i = 0; i < tabs.size(); i++) {
            int[] p = placed.get(i);
            tabRects.put(tabs.get(i), new int[]{left + p[0], TABS_Y + p[1] * (TAB_H + TAB_GAP), widths[i]});
            lines = Math.max(lines, p[1] + 1);
        }
        rowsTop = TABS_Y + lines * (TAB_H + TAB_GAP) + 6;
    }

    private void updateMaxScroll() {
        List<Item> all = items();
        int contentHeight = all.isEmpty() ? 0 : all.get(all.size() - 1).top() + all.get(all.size() - 1).height();
        maxScroll = Math.max(0, contentHeight - (rowsBottom - rowsTop));
        scrollOffset = Math.min(scrollOffset, maxScroll);
    }

    private int contentLeft() {
        return 12;
    }

    private int contentRight() {
        return Math.max(220, this.width / 2 + 10);
    }

    private int itemTop(Item item) {
        return rowsTop - Math.round(smoothScroll.value()) + item.top();
    }

    private static Component tabLabel(String tab) {
        return Component.translatable("editor.historystages.look.tab." + tab);
    }

    // --- Rendering -----------------------------------------------------------------------------

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Drawn in render(), like the config screen, to stay clear of 1.21's menu blur.
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        sync();
        smoothScroll.approach((float) scrollOffset, Timing.SCROLL_HALF_LIFE_MS);
        smoothScroll.settle((float) scrollOffset, 0.5f);
        boolean modal = picker != null;
        int mx = modal ? -1 : mouseX;
        int my = modal ? -1 : mouseY;

        g.fill(0, 0, this.width, this.height, 0xE0101010);
        g.drawCenteredString(this.font, this.title, this.width / 2, 10, 0xFFFFFF);
        renderTabs(g, mx, my);

        String tipKey = null;
        String tipText = null;
        updateMaxScroll();
        g.enableScissor(contentLeft() - 6, rowsTop, contentRight() + 6, rowsBottom);
        for (Item item : items()) {
            int y = itemTop(item);
            if (item.heading() != null) {
                String text = Component.translatable(item.heading()).getString().toUpperCase(java.util.Locale.ROOT);
                g.drawString(this.font, text, contentLeft() + 2, y + 6, 0xFFE0B040, false);
                int tx = contentLeft() + 2 + this.font.width(text) + 6;
                if (tx < contentRight()) g.fill(tx, y + 10, contentRight(), y + 11, 0x30FFFFFF);
                continue;
            }
            Row r = item.row();
            int left = contentLeft() + item.indent();
            int h = item.height();
            if (item.indent() > 0) g.fill(contentLeft() + 4, y, contentLeft() + 5, y + h, 0x30FFFFFF);
            flash.render(g, r.path, contentLeft(), y, contentRight(), y + h);
            int[][] segs = segmentRects(r, left, y);
            if (tiles(r.leaf) && r.shown.enumConstants != null) {
                renderOwnRow(g, r, left, y, h, mx, my);
                renderTiles(g, r, tileRects(r, left, y), mx, my);
            } else if (segs != null) {
                renderOwnRow(g, r, left, y, h, mx, my);
                renderSegments(g, r, segs, mx, my);
            } else {
                rowList.renderRow(g, r.shown, left, y, contentRight(), mx, my);
            }
            boolean live = applies(r.leaf);
            if (!live) g.fill(contentLeft() - 4, y, contentRight() + 4, y + h, DIM_OVERLAY);
            boolean hovered = mx >= contentLeft() && mx <= contentRight()
                    && my >= Math.max(y, rowsTop) && my < Math.min(y + h, rowsBottom);
            if (hovered) {
                if (!live) {
                    tipKey = "na:" + r.path;
                    tipText = Component.translatable("editor.historystages.look.not_applicable").getString();
                } else if (rowList.overInheritTag(r.shown, left, contentRight(), y, mx, my)) {
                    tipKey = "inherit:" + r.path;
                    tipText = Component.translatable(tagKey(r) + ".tooltip").getString();
                } else if (I18n.exists(r.shown.descKey)) {
                    tipKey = r.shown.descKey;
                    tipText = Component.translatable(r.shown.descKey).getString();
                }
            }
        }
        g.disableScissor();

        if (maxScroll > 0) {
            int track = rowsBottom - rowsTop;
            int barH = Math.max(20, track * track / (maxScroll + track));
            int barY = rowsTop + Math.round(smoothScroll.value() / maxScroll * (track - barH));
            int sx = contentRight() + 8;
            g.fill(sx, rowsTop, sx + 3, rowsBottom, 0x20FFFFFF);
            g.fill(sx, barY, sx + 3, barY + barH, 0x80FFFFFF);
        }

        int px = contentRight() + 20;
        int pw = this.width - px - 12;
        int ph = rowsBottom - rowsTop;
        if (pw >= 80 && ph >= 60) {
            g.drawString(this.font, Component.translatable("editor.historystages.look.preview"),
                    px, rowsTop - 11, 0xFF888888, false);
            g.fill(px - 1, rowsTop - 1, px + pw + 1, rowsTop + ph + 1, 0xFF3D3D3D);
            renderPreview(g, px, rowsTop, pw, ph, mx, my, partialTick);
            String name = previewHoveredName();
            if (name != null && tipKey == null) {
                tipKey = "preview:" + name;
                tipText = name;
            }
        }

        if (parent.hasChanges()) {
            int dotX = 179;
            float phase = (System.currentTimeMillis() % (long) Timing.BREATHE_PERIOD_MS) / Timing.BREATHE_PERIOD_MS;
            g.fill(dotX, this.height - 25, dotX + 6, this.height - 19,
                    Fade.rgba(0xFFCC00, 0.4f + 0.6f * Ease.breathe(phase)));
            ConfigEditorScreen.drawSmallText(g, Component.translatable("editor.historystages.unsaved").getString(),
                    dotX + 9, this.height - 24, 0xFFCC00);
        }

        super.render(g, mx, my, partialTick);
        if (tipKey == null && over(resetButton, mx, my)) {
            tipKey = "reset_all";
            tipText = Component.translatable("editor.historystages.look.reset_all.tooltip").getString();
        }
        if (tipKey == null) {
            String extra = extraButtonTooltip(mx, my);
            if (extra != null) {
                tipKey = "extra";
                tipText = extra;
            }
        }

        if (openDropdown != null) {
            openDropdown.renderButton(g, this.font, mx, my);
            openDropdown.renderPopup(g, this.font, mx, my);
            if (openDropdown.isExpanded()) tipKey = null;
        }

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

    /** Tooltip text for a subclass's own button under the cursor, or null. */
    protected String extraButtonTooltip(int mouseX, int mouseY) {
        return null;
    }

    protected static boolean over(StyledButton b, int mx, int my) {
        return b != null && mx >= b.getX() && mx < b.getX() + b.getWidth()
                && my >= b.getY() && my < b.getY() + b.getHeight();
    }

    private void renderTabs(GuiGraphics g, int mouseX, int mouseY) {
        for (String t : tabs) {
            int[] r = tabRects.get(t);
            if (r == null) continue;
            boolean active = t.equals(tab);
            boolean hovered = mouseX >= r[0] && mouseX < r[0] + r[2] && mouseY >= r[1] && mouseY < r[1] + TAB_H;
            float hp = Ease.outCubic(tabHover.computeIfAbsent(t, k -> new Anim())
                    .ramp(hovered && !active, Timing.HOVER_IN_MS, Timing.HOVER_OUT_MS));
            g.fill(r[0], r[1], r[0] + r[2], r[1] + TAB_H, active ? 0x40FFCC00 : Fade.mix(0x15FFFFFF, 0x25FFFFFF, hp));
            if (active) g.fill(r[0], r[1] + TAB_H - 2, r[0] + r[2], r[1] + TAB_H, 0xFFFFCC00);
            g.drawCenteredString(this.font, tabLabel(t), r[0] + r[2] / 2, r[1] + 4,
                    active ? 0xFFFFFF : Fade.mix(0xFF999999, 0xFFDDDDDD, hp));
        }
    }

    // --- Input ---------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (picker != null) {
            // The pick callback clears the field itself, hence the local.
            PickerOverlay open = picker;
            boolean consumed = open.mouseClicked(mouseX, mouseY);
            if (!open.isVisible() || !consumed) picker = null;
            return true;
        }
        if (openDropdown != null) {
            boolean wasExpanded = openDropdown.isExpanded();
            if (openDropdown.mouseClicked(mouseX, mouseY)) return true;
            openDropdown = null;
            if (wasExpanded) return true;
        }

        for (String t : tabs) {
            int[] r = tabRects.get(t);
            if (r == null || mouseX < r[0] || mouseX >= r[0] + r[2] || mouseY < r[1] || mouseY >= r[1] + TAB_H) continue;
            if (!t.equals(tab)) {
                tab = t;
                scrollOffset = 0;
                smoothScroll.set(0);
                updateMaxScroll();
            }
            click();
            return true;
        }

        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (mouseY < rowsTop || mouseY >= rowsBottom) return false;

        for (Item item : items()) {
            if (item.row() == null) continue;
            Row r = item.row();
            int y = itemTop(item);
            int left = contentLeft() + item.indent();
            if (mouseY >= y && mouseY < y + item.height() && !applies(r.leaf)) return true;
            int[][] own = tiles(r.leaf) && r.shown.enumConstants != null ? tileRects(r, left, y) : segmentRects(r, left, y);
            if (own != null) {
                for (int i = 0; i < own.length; i++) {
                    if (!inside(own[i], (int) mouseX, (int) mouseY)) continue;
                    r.owner.value = r.shown.enumConstants.get(i);
                    changes++;
                    sync();
                    updateMaxScroll();
                    click();
                    return true;
                }
                continue;
            }
            if (r.follows && rowList.hitTestClear(r.shown, left, y, mouseX, mouseY)) {
                r.owner.value = LookEntryBinding.store(r.shown.value, true, r.isEnum);
                changes++;
                sync();
                click();
                return true;
            }
            if (rowList.hitTest(r.shown, left, contentRight(), y, mouseX, mouseY)) {
                click();
                clickRow(r, y, left, rowList.toggleValueAt(r.shown, left, mouseX));
                return true;
            }
        }
        return false;
    }

    /** Each dialog returns here and edits the row copy; {@link #sync} carries the result over. */
    private void clickRow(Row r, int rowY, int left, Boolean pickedHalf) {
        ConfigEditorScreen.ConfigEntry entry = r.shown;
        switch (entry.type) {
            case BOOLEAN -> {
                if (pickedHalf != null) entry.value = String.valueOf(pickedHalf.booleanValue());
            }
            case COLOR -> this.minecraft.setScreen(new ColorInputScreen(this, entry));
            case ENUM -> {
                // Written to the entry directly: picking the inherited value is still a choice.
                EnumDropdown dropdown = new EnumDropdown(entry.enumConstants, entry.value,
                        ConfigRowList.DROPDOWN_MIN_WIDTH,
                        constant -> ConfigRowList.enumLabel(entry.enumType, constant),
                        picked -> {
                            r.owner.value = picked;
                            changes++;
                            sync();
                        });
                dropdown.setPosition(rowList.controlX(entry, left), rowY + ConfigRowList.DROPDOWN_INSET_Y);
                dropdown.expand();
                openDropdown = dropdown;
            }
            case TEXTURE -> {
                picker = new SearchableTextureList(texture -> {
                    entry.value = texture;
                    picker = null;
                });
                picker.show(this.width / 2, this.height / 2, this.width);
            }
            case RICH_TEXT -> this.minecraft.setScreen(new FormattedTextScreen(this,
                    Component.translatable(entry.labelKey), entry.value, entry.defaultValue,
                    List.of(GraphConfig.GRAPH.title.getDefault()), text -> entry.value = text));
            case INTEGER, DOUBLE, STRING -> this.minecraft.setScreen(new ConfigEditorScreen.ValueInputScreen(this, entry));
            default -> {
                // No other row type appears in a look editor.
            }
        }
    }

    private void resetAll() {
        for (Row r : rows) r.owner.value = r.owner.defaultValue;
        changes++;
        sync();
    }

    private static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (picker != null && picker.mouseDragged(mouseX, mouseY)) return true;
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (picker != null && picker.mouseReleased()) return true;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (picker != null) return picker.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        openDropdown = null;
        if (maxScroll <= 0 || mouseX > contentRight() + 12) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - scrollY * 16));
        return true;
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
            if (!open.isVisible()) picker = null;
            return consumed;
        }
        if (keyCode == 256 && openDropdown != null) {
            openDropdown = null;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (picker != null) return picker.charTyped(c);
        return super.charTyped(c, modifiers);
    }

    @Override
    public void onClose() {
        openDropdown = null;
        picker = null;
        // A dialog's result may not have reached the entries yet, and only those count as unsaved.
        sync();
        parent.leaveSubEditor(this, returnTo);
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }
}
