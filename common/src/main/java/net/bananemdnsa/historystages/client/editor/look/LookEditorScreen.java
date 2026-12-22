package net.bananemdnsa.historystages.client.editor.look;

import net.bananemdnsa.historystages.GraphConfig;
import net.bananemdnsa.historystages.client.editor.ConfigEditorScreen;
import net.bananemdnsa.historystages.client.editor.TabBar;
import net.bananemdnsa.historystages.data.graph.look.LookEntryBinding;
import net.bananemdnsa.historystages.data.graph.look.LookKeys;
import net.bananemdnsa.historystages.data.graph.look.LookSections;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * One of the three look editors, with its settings tab by tab.
 *
 * <p>What it adds is the base style: an area key left empty follows the base, and its row shows
 * the base's value with a tag. The row is a display copy, because writing the base value into the
 * area entry would freeze it there and the next base change would no longer reach it.
 */
public abstract class LookEditorScreen extends SettingsPreviewScreen<LookEditorScreen.LookRow> {

    private static final int TABS_Y = 26;

    static final class LookRow extends SettingsPreviewScreen.Row {
        final String tab;
        /** Follows the base style; the label colour follows each stage's node style instead. */
        final boolean inheritable;

        LookRow(ConfigEditorScreen.ConfigEntry owner, String prefix) {
            super(owner, owner.path.startsWith(prefix) ? owner.path.substring(prefix.length()) : owner.path,
                    LookKeys.clearable(owner.path));
            this.tab = LookKeys.tab(owner.path);
            this.inheritable = LookKeys.inheritable(owner.path);
        }
    }

    private final LookKeys.Editor editor;
    private final List<String> tabs;
    private final TabBar tabBar;
    private final Map<String, ConfigEditorScreen.ConfigEntry> baseOwners = new HashMap<>();
    private String tab;

    protected LookEditorScreen(ConfigEditorScreen parent, Screen returnTo, LookKeys.Editor editor) {
        super(Component.translatable("editor.historystages.look.title." + editor.name().toLowerCase(Locale.ROOT)),
                parent, returnTo);
        this.editor = editor;
        this.tabs = LookKeys.tabs(editor);
        this.tabBar = new TabBar(tabs, t -> Component.translatable("editor.historystages.look.tab." + t));
        this.tab = tabs.get(0);
        String prefix = LookKeys.prefix(editor);
        for (ConfigEditorScreen.ConfigEntry owner : parent.lookEntries(editor)) {
            if (owner.path == null || LookKeys.tab(owner.path) == null) continue;
            addRow(new LookRow(owner, prefix));
        }
        String basePrefix = LookKeys.prefix(LookKeys.Editor.BASE);
        for (ConfigEditorScreen.ConfigEntry e : parent.lookEntries(LookKeys.Editor.BASE)) {
            baseOwners.put(e.path.substring(basePrefix.length()), e);
        }
        sync();
    }

    /** Opens on the tab of this setting, scrolled to its row. A row hidden right now leaves just the tab. */
    public void focus(String path) {
        for (LookRow r : rows()) if (r.path.equals(path)) show(r);
    }

    // --- Values ------------------------------------------------------------------------------

    @Override
    protected String followedValue(LookRow r) {
        return r.inheritable ? baseValue(r.leaf) : "";
    }

    /**
     * What an area key shows while it follows the base. Heading colour and button accent have no
     * base key of their own; they follow this window's accent, which may in turn follow the base.
     */
    private String baseValue(String leaf) {
        ConfigEditorScreen.ConfigEntry base = baseOwners.get(leaf);
        if (base != null) return base.value;
        LookRow accent = row("accentColor");
        if (accent == null) return "";
        return LookEntryBinding.display(accent.owner.value, baseValue("accentColor"), true).shown();
    }

    @Override
    protected String tagKey(LookRow r) {
        return r.inheritable ? "editor.historystages.look.inherit_tag" : "editor.historystages.look.node_style_tag";
    }

    @Override
    protected String demoKey(LookRow r) {
        return r.path;
    }

    private LookRow row(String leaf) {
        for (LookRow r : rows()) if (r.leaf.equals(leaf)) return r;
        return null;
    }

    /** The stored value of a row of this editor, by leaf (or full path for moved keys). */
    protected String value(String leaf) {
        LookRow r = row(leaf);
        return r == null ? "" : r.shown.value;
    }

    /** The graph title as the pack set it. */
    protected static Component graphTitle(PreviewValues values) {
        String raw = values.value("general.title");
        if (raw == null || raw.isEmpty()) raw = GraphConfig.GRAPH.title.get();
        return I18n.exists(raw) ? Component.translatable(raw) : Component.literal(raw.replace('&', '§'));
    }

    // --- Tabs ----------------------------------------------------------------------------------

    /** The tab on show. */
    protected String currentTab() {
        return tab;
    }

    @Override
    protected String currentPart() {
        return tab;
    }

    /** A click on a part of the preview leads to its settings. */
    @Override
    protected void openPart(String part) {
        if (tabs.contains(part) && !part.equals(tab)) openTab(part);
    }

    private void openTab(String next) {
        showTab(next);
        click();
    }

    private void showTab(String next) {
        tab = next;
        forgetTouched();
        panel.closePopup();
        panel.scrollToTop();
        fitLabels();
    }

    @Override
    protected void reveal(LookRow r) {
        if (!r.tab.equals(tab)) showTab(r.tab);
    }

    @Override
    protected String scopeKey() {
        return "editor.historystages.look.scope." + editor.name().toLowerCase(Locale.ROOT);
    }

    @Override
    protected int layoutHeader() {
        return tabBar.layout(this.font, contentLeft(), contentRight() - contentLeft(), TABS_Y) + 6;
    }

    @Override
    protected void renderHeader(GuiGraphics g, int mouseX, int mouseY) {
        tabBar.render(g, this.font, tab, mouseX, mouseY);
    }

    @Override
    protected boolean headerClicked(double mouseX, double mouseY, int button) {
        String t = tabBar.at(mouseX, mouseY);
        if (t == null) return false;
        if (!t.equals(tab)) openTab(t);
        else click();
        return true;
    }

    // --- The list ------------------------------------------------------------------------------

    @Override
    protected List<LookRow> current() {
        List<LookRow> out = new ArrayList<>();
        for (LookRow r : rows()) if (r.tab.equals(tab)) out.add(r);
        return out;
    }

    /**
     * A setting that only matters through the one above it: drawn indented under it, and left
     * out entirely while it does not apply.
     */
    protected boolean dependent(String leaf) {
        return false;
    }

    @Override
    protected List<SettingsPanel.Item> items() {
        List<SettingsPanel.Item> out = new ArrayList<>();
        List<LookRow> here = current();
        for (LookSections.Section sec : LookSections.of(editor, tab)) {
            boolean headed = false;
            for (String leaf : sec.leaves()) {
                LookRow r = null;
                for (LookRow c : here) if (c.leaf.equals(leaf)) r = c;
                if (r == null) continue;
                here.remove(r);
                boolean dep = dependent(leaf);
                if (dep && !applies(leaf)) continue;
                if (!headed) out.add(new SettingsPanel.Item(sec.titleKey(), null, false));
                headed = true;
                out.add(new SettingsPanel.Item(null, r.shown, dep));
            }
        }
        for (LookRow r : here) out.add(new SettingsPanel.Item(null, r.shown, false));
        return out;
    }
}
