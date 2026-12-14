package net.bananemdnsa.historystages.client.editor;

import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.input.MouseButtonEvent;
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
import net.bananemdnsa.historystages.client.editor.widget.list.SearchableTextureList;
import net.bananemdnsa.historystages.data.graph.look.LookEntryBinding;
import net.bananemdnsa.historystages.data.graph.look.LookKeys;
import net.bananemdnsa.historystages.data.graph.look.LookResolver;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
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

    protected final ConfigEditorScreen parent;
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

    /** Bumped on every edit, so the preview resolves again only when something changed. */
    private long changes;
    private long resolvedAt = -1;
    private LookResolver.Resolved resolved;

    protected LookEditorScreen(ConfigEditorScreen parent, LookKeys.Editor editor) {
        super(Component.translatable("editor.historystages.look.title." + editor.name().toLowerCase(java.util.Locale.ROOT)));
        this.parent = parent;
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
        return net.bananemdnsa.historystages.client.LegacyGui.i18nExists(raw) ? Component.translatable(raw) : Component.literal(raw.replace('&', '§'));
    }

    /** False dims the row and ignores clicks on it: the setting has no effect as things stand. */
    protected boolean applies(String leaf) {
        return true;
    }

    protected abstract void renderPreview(GuiGraphicsExtractor g, int x, int y, int w, int h,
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

    // --- Layout --------------------------------------------------------------------------------

    @Override
    protected void init() {
        layoutTabs();
        rowsBottom = this.height - BUTTON_BAND;
        List<ConfigEditorScreen.ConfigEntry> shown = new ArrayList<>();
        for (Row r : rows) shown.add(r.shown);
        rowList.fitLabelColumn(shown);
        updateMaxScroll();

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
        int contentHeight = current().size() * ConfigRowList.ENTRY_HEIGHT;
        maxScroll = Math.max(0, contentHeight - (rowsBottom - rowsTop));
        scrollOffset = Math.min(scrollOffset, maxScroll);
    }

    private int contentLeft() {
        return 12;
    }

    private int contentRight() {
        return Math.max(220, this.width / 2 + 10);
    }

    private int rowTop(int index) {
        return rowsTop - Math.round(smoothScroll.value()) + index * ConfigRowList.ENTRY_HEIGHT;
    }

    private static Component tabLabel(String tab) {
        return Component.translatable("editor.historystages.look.tab." + tab);
    }

    // --- Rendering -----------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
    }

    public void renderBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        // Drawn in render(), like the config screen, to stay clear of 1.21's menu blur.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        render(graphics, mouseX, mouseY, partialTick);
    }

    public void render(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        sync();
        smoothScroll.approach((float) scrollOffset, Timing.SCROLL_HALF_LIFE_MS);
        smoothScroll.settle((float) scrollOffset, 0.5f);
        boolean modal = picker != null;
        int mx = modal ? -1 : mouseX;
        int my = modal ? -1 : mouseY;

        g.fill(0, 0, this.width, this.height, 0xE0101010);
        g.centeredText(this.font, this.title, this.width / 2, 10, 0xFFFFFFFF);
        renderTabs(g, mx, my);

        String tipKey = null;
        String tipText = null;
        g.enableScissor(contentLeft() - 6, rowsTop, contentRight() + 6, rowsBottom);
        int y = rowTop(0);
        for (Row r : current()) {
            rowList.renderRow(g, r.shown, contentLeft(), y, contentRight(), mx, my);
            boolean live = applies(r.leaf);
            if (!live) g.fill(contentLeft() - 4, y, contentRight() + 4, y + ConfigRowList.ENTRY_HEIGHT, DIM_OVERLAY);
            boolean hovered = mx >= contentLeft() && mx <= contentRight()
                    && my >= Math.max(y, rowsTop) && my < Math.min(y + ConfigRowList.ENTRY_HEIGHT, rowsBottom);
            if (hovered) {
                if (!live) {
                    tipKey = "na:" + r.path;
                    tipText = Component.translatable("editor.historystages.look.not_applicable").getString();
                } else if (ConfigRowList.overInheritTag(r.shown, contentRight(), y, mx, my)) {
                    tipKey = "inherit:" + r.path;
                    tipText = Component.translatable(tagKey(r) + ".tooltip").getString();
                } else if (net.bananemdnsa.historystages.client.LegacyGui.i18nExists(r.shown.descKey)) {
                    tipKey = r.shown.descKey;
                    tipText = Component.translatable(r.shown.descKey).getString();
                }
            }
            y += ConfigRowList.ENTRY_HEIGHT;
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
            g.text(this.font, Component.translatable("editor.historystages.look.preview"),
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
                    dotX + 9, this.height - 24, 0xFFFFCC00);
        }

        super.extractRenderState(g, mouseX, mouseY, partialTick);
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
            g.pose().pushMatrix();
            g.pose().translate(0, 0);
            g.fill(0, 0, this.width, this.height, 0x80000000);
            picker.render(g, this.font, mouseX, mouseY);
            g.pose().popMatrix();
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

    private void renderTabs(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        for (String t : tabs) {
            int[] r = tabRects.get(t);
            if (r == null) continue;
            boolean active = t.equals(tab);
            boolean hovered = mouseX >= r[0] && mouseX < r[0] + r[2] && mouseY >= r[1] && mouseY < r[1] + TAB_H;
            float hp = Ease.outCubic(tabHover.computeIfAbsent(t, k -> new Anim())
                    .ramp(hovered && !active, Timing.HOVER_IN_MS, Timing.HOVER_OUT_MS));
            g.fill(r[0], r[1], r[0] + r[2], r[1] + TAB_H, active ? 0x40FFCC00 : Fade.mix(0x15FFFFFF, 0x25FFFFFF, hp));
            if (active) g.fill(r[0], r[1] + TAB_H - 2, r[0] + r[2], r[1] + TAB_H, 0xFFFFCC00);
            g.centeredText(this.font, tabLabel(t), r[0] + r[2] / 2, r[1] + 4,
                    active ? 0xFFFFFFFF : Fade.mix(0xFF999999, 0xFFDDDDDD, hp));
        }
    }

    // --- Input ---------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return mouseClicked(event.x(), event.y(), event.button());
    }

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

        if (super.mouseClicked(new MouseButtonEvent(mouseX, mouseY, new MouseButtonInfo(button, 0)), false)) return true;
        if (mouseY < rowsTop || mouseY >= rowsBottom) return false;

        int y = rowTop(0);
        for (Row r : current()) {
            if (mouseY >= y && mouseY < y + ConfigRowList.ENTRY_HEIGHT && !applies(r.leaf)) return true;
            if (r.follows && rowList.hitTestClear(r.shown, contentLeft(), y, mouseX, mouseY)) {
                r.owner.value = LookEntryBinding.store(r.shown.value, true, r.isEnum);
                changes++;
                sync();
                click();
                return true;
            }
            if (rowList.hitTest(r.shown, contentLeft(), contentRight(), y, mouseX, mouseY)) {
                click();
                clickRow(r, y, rowList.toggleValueAt(r.shown, contentLeft(), mouseX));
                return true;
            }
            y += ConfigRowList.ENTRY_HEIGHT;
        }
        return false;
    }

    /** Each dialog returns here and edits the row copy; {@link #sync} carries the result over. */
    private void clickRow(Row r, int rowY, Boolean pickedHalf) {
        ConfigEditorScreen.ConfigEntry entry = r.shown;
        switch (entry.type) {
            case BOOLEAN -> {
                if (pickedHalf != null) entry.value = String.valueOf(pickedHalf.booleanValue());
            }
            case COLOR -> this.minecraft.gui.setScreen(new ColorInputScreen(this, entry));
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
                dropdown.setPosition(rowList.controlX(entry, contentLeft()), rowY + ConfigRowList.DROPDOWN_INSET_Y);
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
            case RICH_TEXT -> this.minecraft.gui.setScreen(new FormattedTextScreen(this,
                    Component.translatable(entry.labelKey), entry.value, entry.defaultValue,
                    List.of(GraphConfig.GRAPH.title.getDefault()), text -> entry.value = text));
            case INTEGER, DOUBLE, STRING -> this.minecraft.gui.setScreen(new ConfigEditorScreen.ValueInputScreen(this, entry));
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
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return mouseDragged(event.x(), event.y(), event.button(), dragX, dragY);
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (picker != null && picker.mouseDragged(mouseX, mouseY)) return true;
        return super.mouseDragged(new MouseButtonEvent(mouseX, mouseY, new MouseButtonInfo(button, 0)), dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return mouseReleased(event.x(), event.y(), event.button());
    }

    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (picker != null && picker.mouseReleased()) return true;
        return super.mouseReleased(new MouseButtonEvent(mouseX, mouseY, new MouseButtonInfo(button, 0)));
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
    public boolean keyPressed(KeyEvent event) {
        return keyPressed(event.key(), event.scancode(), event.modifiers());
    }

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
        return super.keyPressed(new KeyEvent(keyCode, scanCode, modifiers));
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return charTyped((char) event.codepoint(), 0);
    }

    public boolean charTyped(char c, int modifiers) {
        if (picker != null) return picker.charTyped(c);
        return super.charTyped(new CharacterEvent(c));
    }

    @Override
    public void onClose() {
        openDropdown = null;
        picker = null;
        this.minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }
}
