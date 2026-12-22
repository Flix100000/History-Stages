package net.bananemdnsa.historystages.client.editor.look;

import net.bananemdnsa.historystages.Config;
import net.bananemdnsa.historystages.client.ClientPacketHandler;
import net.bananemdnsa.historystages.client.editor.ConfigEditorScreen;
import net.bananemdnsa.historystages.client.editor.TabBar;
import net.bananemdnsa.historystages.client.editor.dialog.StylePresetNameScreen;
import net.bananemdnsa.historystages.client.editor.graph.preview.PreviewPane;
import net.bananemdnsa.historystages.client.editor.graph.preview.SampleGraph;
import net.bananemdnsa.historystages.client.editor.graph.preview.StatesScene;
import net.bananemdnsa.historystages.client.editor.graph.preview.ViewScene;
import net.bananemdnsa.historystages.client.editor.graph.style.GraphStyleSource;
import net.bananemdnsa.historystages.client.editor.graph.style.LookConfig;
import net.bananemdnsa.historystages.client.editor.graph.style.StageGraphConfig;
import net.bananemdnsa.historystages.client.editor.graph.style.StyleLevels;
import net.bananemdnsa.historystages.client.editor.widget.ConfirmDialog;
import net.bananemdnsa.historystages.client.editor.widget.StyledButton;
import net.bananemdnsa.historystages.client.editor.widget.dropdown.EnumDropdown;
import net.bananemdnsa.historystages.data.StageEntry;
import net.bananemdnsa.historystages.data.StageManager;
import net.bananemdnsa.historystages.data.graph.GraphConfigCodec;
import net.bananemdnsa.historystages.data.graph.GraphConfigEntries;
import net.bananemdnsa.historystages.data.graph.GraphKey;
import net.bananemdnsa.historystages.data.graph.GraphStageData;
import net.bananemdnsa.historystages.data.graph.NodeState;
import net.bananemdnsa.historystages.data.graph.ResolvedCanvasBackground;
import net.bananemdnsa.historystages.data.graph.ResolvedStyle;
import net.bananemdnsa.historystages.data.graph.look.LookResolver;
import net.bananemdnsa.historystages.network.serverbound.SaveStageGraphStylePacket;
import net.bananemdnsa.historystages.network.serverbound.SaveStylePresetPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * One stage's own node style, the {@code style}, {@code styles} and {@code background} blocks of
 * {@code graph_stages.json}, or a style preset ({@link #forPreset}).
 *
 * <p>Unlike the other editors it keeps its values itself, in a {@link StyleBuffer}, and every one
 * of them can be unset. Such a row shows what the levels below give it, dimmed, with a tag naming
 * the level; the {@link StyleLevelBar} leads to the editors of those levels. A preset has no
 * background, since that is something a single stage brings along when it is unlocked.
 */
public class StageStyleScreen extends NodeStyleScreen<StageStyleScreen.StageRow> {

    private static final String TAB_ALL = StyleBuffer.ALL;
    private static final String TAB_BACKGROUND = StyleBuffer.BACKGROUND;
    private static final int PRESET_ROW_H = 22;
    /** In a window lower than this the header takes the full width, so the list keeps some height. */
    private static final int LOW_WINDOW = 300;

    static final class StageRow extends SettingsPreviewScreen.Row {
        final String tab;

        StageRow(ConfigEditorScreen.ConfigEntry owner, String tab, String leaf) {
            super(owner, tab + "." + leaf, leaf, true);
            this.tab = tab;
        }
    }

    /** Null in preset mode. */
    private final String stageId;
    private final boolean individual;
    /** The preset being edited, or null when this screen edits a stage. */
    private final String presetId;
    /** What the level bar was opened for; in stage mode {@link #trail()} is the live one. */
    private final StyleLevels.Trail openedFor;
    private final StyleLevelBar levelBar = new StyleLevelBar();
    private final List<String> tabs;
    private final TabBar tabBar;
    private String tab = TAB_ALL;

    /** Stage mode only: picks the stage's preset. Rebuilt in {@link #layoutHeader()}. */
    private EnumDropdown presetDropdown;
    private int presetLabelX, presetLabelY;
    /** The presets the dropdown was built for, by id and name. */
    private List<String> listedPresets = List.of();

    private final StyleBuffer buffer;
    /** The values as last saved. */
    private StyleBuffer savedBuffer;

    /** graph.toml's values by path. */
    private Map<String, String> graphValues = Map.of();
    /** The synced data the levels below were last read from; other instances mean a sync came in. */
    private Object seenLook;
    private Object seenStages;

    public StageStyleScreen(Screen parent, String stageId, boolean individual) {
        this(parent, Component.translatable("editor.historystages.graph.style.title_named",
                        StyleLevelBar.stageName(stageId, individual)),
                new StyleLevels.Trail(stageId, individual, null), false,
                GraphStageData.get().tree(individual).get(stageId), TAB_ALL);
    }

    /** The stage level of {@code trail}, reached through the level bar. */
    static StageStyleScreen forStage(Screen parent, StyleLevels.Trail trail, String tab) {
        return new StageStyleScreen(parent, Component.translatable("editor.historystages.graph.style.title_named",
                        StyleLevelBar.stageName(trail.stageId(), trail.individual())), trail, false,
                GraphStageData.get().tree(trail.individual()).get(trail.stageId()), tab);
    }

    /** Edits a style preset instead of a stage. */
    public static StageStyleScreen forPreset(Screen parent, String presetId) {
        return forPreset(parent, new StyleLevels.Trail(null, false, presetId), TAB_ALL);
    }

    /** The preset level of {@code trail}. */
    static StageStyleScreen forPreset(Screen parent, StyleLevels.Trail trail, String tab) {
        String presetId = trail.presetId();
        GraphStageData.Preset preset = GraphStageData.get().presets().get(presetId);
        GraphStageData.Entry loaded = new GraphStageData.Entry();
        if (preset != null) {
            loaded.style = preset.style;
            loaded.styles = preset.styles;
        }
        return new StageStyleScreen(parent, Component.translatable("editor.historystages.graph.preset.edit_title",
                preset == null ? presetId : preset.name), trail, true, loaded, tab);
    }

    private StageStyleScreen(Screen parent, Component title, StyleLevels.Trail openedFor, boolean preset,
                             GraphStageData.Entry loaded, String tab) {
        super(title, null, parent);
        this.openedFor = openedFor;
        this.stageId = preset ? null : openedFor.stageId();
        // A preset serves both trees; the global blocks are what it is shown against.
        this.individual = !preset && openedFor.individual();
        this.presetId = preset ? openedFor.presetId() : null;
        this.buffer = new StyleBuffer(loaded, individual, preset);
        this.savedBuffer = new StyleBuffer(loaded, individual, preset);

        List<String> all = new ArrayList<>(List.of(TAB_ALL));
        all.addAll(STATES);
        if (!preset) all.add(TAB_BACKGROUND);
        this.tabs = List.copyOf(all);
        this.tabBar = new TabBar(tabs, StageStyleScreen::tabLabel);
        // The background tab, coming from a stage to its preset, which has none.
        if (tabs.contains(tab)) this.tab = tab;

        followSync();
        buildRows();
        sync();
    }

    private static Component tabLabel(String tab) {
        return Component.translatable(STATES.contains(tab) ? STYLE_KEY + "state." + tab
                : "editor.historystages.graph.style.tab." + tab);
    }

    private boolean presetMode() {
        return presetId != null;
    }

    private boolean onBackgroundTab() {
        return TAB_BACKGROUND.equals(tab);
    }

    // --- Rows ----------------------------------------------------------------------------------

    private void buildRows() {
        String collection = individual ? "individual" : "global";
        for (String t : tabs) {
            if (TAB_BACKGROUND.equals(t)) {
                List<GraphKey> canvas = GraphConfigEntries.sections().getOrDefault("canvas", List.of());
                for (String leaf : StyleBuffer.BACKGROUND_LEAVES) {
                    for (GraphKey key : canvas) {
                        if (key.leaf().equals(leaf)) addRow(row(key, t, "editor.historystages.config.graph.canvas."));
                    }
                }
                continue;
            }
            // The all-states tab has no block of its own in graph.toml; the keys are the same in each.
            for (GraphKey key : GraphConfigEntries.styleKeys(collection, TAB_ALL.equals(t) ? "unlocked" : t)) {
                addRow(row(key, t, STYLE_KEY));
            }
        }
    }

    private static StageRow row(GraphKey key, String tab, String labelPrefix) {
        String leaf = key.leaf();
        return new StageRow(ConfigEditorScreen.ConfigEntry.styleRow("stagestyle." + tab + "." + leaf,
                ConfigEditorScreen.typeOf(key), key.defaultValue(), key.defaultValue(), labelPrefix + leaf,
                key.min() == null ? Double.NEGATIVE_INFINITY : key.min(),
                key.max() == null ? Double.POSITIVE_INFINITY : key.max(),
                key.enumConstants(), key.enumType()), tab, leaf);
    }

    @Override
    protected List<StageRow> current() {
        List<StageRow> out = new ArrayList<>();
        for (StageRow r : rows()) if (r.tab.equals(tab)) out.add(r);
        return out;
    }

    @Override
    protected List<SettingsPanel.Item> items() {
        if (!onBackgroundTab()) return super.items();
        List<SettingsPanel.Item> out = new ArrayList<>();
        for (StageRow r : current()) out.add(new SettingsPanel.Item(null, r.shown, false));
        return out;
    }

    /** Only the open tab: the other rows are filled in once theirs is. */
    @Override
    protected void display(StageRow r) {
        if (!r.tab.equals(tab)) return;
        ConfigEditorScreen.ConfigEntry e = r.shown;
        String own = buffer.get(r.path);
        String inherited = own != null ? null : buffer.inherited(r.tab, r.leaf);
        e.inherited = own == null;
        e.varies = own == null && inherited == null;
        String value = own != null ? own : buffer.seed(r.tab, r.leaf, r.owner.defaultValue);
        if (r.leaf.equals("tooltipBorder") && value.isBlank()) value = tooltipFrame();
        // Written by hand, the file takes either case.
        e.value = r.isEnum ? value.toUpperCase(Locale.ROOT) : value;
        e.inheritTag = null;
        e.inheritTagFull = null;
        if (!e.inherited) return;
        // Everything but a row of choices says so in place of its value.
        if (e.varies && !r.isEnum) return;
        // The states agree, but not all of them have it from the same place.
        if (!e.varies && buffer.origin(r.tab, r.leaf) == null) return;
        e.inheritTag = tagText(r);
        e.inheritTagFull = e.varies ? e.inheritTag : fullTag(r);
    }

    @Override
    protected String value(String leaf) {
        for (StageRow r : current()) if (r.leaf.equals(leaf)) return r.shown.varies ? null : r.shown.value;
        return "";
    }

    /** With one state's aura the settings for all states already matter. */
    @Override
    protected boolean hasAura() {
        if (!TAB_ALL.equals(tab)) return super.hasAura();
        for (NodeState state : NodeState.values()) {
            String aura = buffer.effective(state, "aura");
            if (aura != null && !aura.isBlank()) return true;
        }
        return false;
    }

    @Override
    protected boolean applies(String leaf) {
        return switch (leaf) {
            case "background" -> true;
            case "backgroundTexture" -> "TEXTURE".equals(value("background")) || "IMAGE".equals(value("background"));
            case "backgroundColor" -> ResolvedCanvasBackground.resolve(value("background"),
                    value("backgroundTexture"), null, null).colorShows();
            default -> super.applies(leaf);
        };
    }

    @Override
    protected String demoKey(StageRow r) {
        return TAB_BACKGROUND.equals(r.tab) ? "canvas." + r.leaf : r.leaf;
    }

    // --- Where unset values come from ----------------------------------------------------------

    @Override
    protected String followedValue(StageRow r) {
        return buffer.seed(r.tab, r.leaf, r.owner.defaultValue);
    }

    @Override
    protected String tagKey(StageRow r) {
        StyleLevels.Origin origin = buffer.origin(r.tab, r.leaf);
        if (origin == null || buffer.inherited(r.tab, r.leaf) == null) return "editor.historystages.graph.style.varies_tag";
        return switch (origin) {
            case PRESET -> "editor.historystages.graph.preset.tag";
            case ALL_STAGES -> "editor.historystages.config.graph.style";
            case OWN_ALL_STATES -> "editor.historystages.graph.style.tab.all";
            case GRAPH_VIEW -> "editor.historystages.config.graph.look.view";
        };
    }

    /** The tag in full, for a row with room to spare. */
    private String fullTag(StageRow r) {
        StyleLevels.Origin origin = buffer.origin(r.tab, r.leaf);
        if (origin == null) return tagText(r);
        return switch (origin) {
            case PRESET -> Component.translatable("editor.historystages.graph.origin.preset", presetName()).getString();
            case ALL_STAGES -> Component.translatable("editor.historystages.graph.origin.all_stages").getString();
            case OWN_ALL_STATES -> Component.translatable("editor.historystages.graph.origin.all_states").getString();
            case GRAPH_VIEW -> tagText(r);
        };
    }

    @Override
    protected String tagTooltip(StageRow r) {
        StyleLevels.Origin origin = buffer.origin(r.tab, r.leaf);
        if (origin == null || r.shown.varies) return super.tagTooltip(r);
        return switch (origin) {
            case PRESET -> Component.translatable("editor.historystages.graph.preset.tag.tooltip", presetName()).getString();
            case ALL_STAGES -> Component.translatable("editor.historystages.graph.origin.all_stages.tooltip").getString();
            case OWN_ALL_STATES -> Component.translatable("editor.historystages.graph.origin.all_states.tooltip").getString();
            case GRAPH_VIEW -> Component.translatable("editor.historystages.graph.origin.graph_view.tooltip").getString();
        };
    }

    private String presetName() {
        GraphStageData.Preset preset = buffer.preset() == null ? null : GraphStageData.get().presets().get(buffer.preset());
        return preset == null ? "" : preset.name;
    }

    // --- Values --------------------------------------------------------------------------------

    @Override
    protected String stored(String path) {
        return buffer.get(path);
    }

    @Override
    protected void store(String path, String value) {
        // Undo may lead back to a preset that was deleted since.
        boolean gone = StyleBuffer.PRESET.equals(path) && !GraphStageData.get().presets().containsKey(value == null ? "" : value);
        buffer.set(path, gone ? null : value);
    }

    @Override
    protected String labelKey(String path) {
        return StyleBuffer.PRESET.equals(path) ? "editor.historystages.graph.preset.label" : super.labelKey(path);
    }

    @Override
    protected boolean resettable(StageRow r) {
        return buffer.get(r.path) != null;
    }

    @Override
    protected String resetValue(StageRow r) {
        return null;
    }

    @Override
    protected String resetRowTooltip(StageRow r) {
        return buffer.inherited(r.tab, r.leaf) == null || buffer.origin(r.tab, r.leaf) == null
                ? Component.translatable("editor.historystages.graph.style.reset_row.varies").getString()
                : Component.translatable("editor.historystages.look.reset_row.inherit", tagText(r)).getString();
    }

    /** Every own value; the preset stays, being a choice of its own. */
    @Override
    protected List<EditHistory.Change> resetStep() {
        List<EditHistory.Change> step = new ArrayList<>();
        for (String key : buffer.values().keySet()) step.add(new EditHistory.Change(key, null, null));
        return step;
    }

    @Override
    protected Component resetTooltip() {
        return resetText("tooltip");
    }

    @Override
    protected Component resetQuestion() {
        return resetText("confirm");
    }

    private Component resetText(String which) {
        return Component.translatable("editor.historystages.graph.style.reset_"
                + (presetMode() ? "preset." : "all.") + which);
    }

    /** Follows a sync that arrives while this screen is open, such as a preset saved by someone else. */
    private void followSync() {
        Object look = LookConfig.get();
        GraphStageData.Snapshot stages = GraphStageData.get();
        if (look == seenLook && stages == seenStages) return;
        seenLook = look;
        seenStages = stages;
        graphValues = GraphConfigCodec.collect();
        for (StyleBuffer b : List.of(buffer, savedBuffer)) {
            // Deleting a preset takes it off its stages on the server as well.
            if (b.preset() != null && !stages.presets().containsKey(b.preset())) b.set(StyleBuffer.PRESET, null);
            b.follow(graphValues::get, stages::presetStyle);
        }
        valuesChanged();
    }

    // --- Saving and leaving --------------------------------------------------------------------

    @Override
    protected boolean unsaved() {
        return !savedBuffer.json().equals(buffer.json());
    }

    /** Stays on the screen: the point of saving here is to look at the preview and go on. */
    @Override
    protected void save() {
        String json = buffer.json();
        // Applied locally from the very text that is sent. On a dedicated server the change would
        // stay invisible until the answer is back.
        GraphStageData.Entry sent = GraphStageData.entryFromJson(json);
        if (presetMode()) {
            GraphStageData.Preset known = GraphStageData.get().presets().get(presetId);
            GraphStageData.Preset preset = new GraphStageData.Preset();
            preset.name = known == null ? presetId : known.name;
            preset.style = sent.style;
            preset.styles = sent.styles;
            ClientPacketHandler.sendToServer(new SaveStylePresetPacket(presetId, preset.name, json));
            GraphStageData.set(GraphStageData.get().withPreset(presetId, preset));
        } else {
            ClientPacketHandler.sendToServer(new SaveStageGraphStylePacket(stageId, individual, json));
            GraphStageData.set(GraphStageData.get().withStyle(stageId, individual, sent));
        }
        // Only the sync path does this by itself.
        StageGraphConfig.invalidateCache();
        savedBuffer = new StyleBuffer(sent, individual, presetMode());
        savedBuffer.follow(graphValues::get, GraphStageData.get()::presetStyle);
    }

    /**
     * Turns what the node looks like right now, preset and own values together but without the
     * background, into a new preset, and points this stage at it. The own values live in the
     * preset from then on. Saved straight away, preset and stage alike.
     */
    private void saveAsPreset(String name) {
        GraphStageData.Snapshot data = GraphStageData.get();
        GraphStageData.Preset flat = buffer.flatten(name,
                buffer.preset() == null ? null : data.presets().get(buffer.preset()));
        // The server picks the id the same way from the same list, so this guess is what it stores.
        String id = GraphStageData.newPresetId(name, data.presets().keySet());
        GraphStageData.Entry blocks = new GraphStageData.Entry();
        blocks.style = flat.style;
        blocks.styles = flat.styles;
        ClientPacketHandler.sendToServer(new SaveStylePresetPacket(id, name, GraphStageData.entryToJson(blocks)));
        GraphStageData.set(data.withPreset(id, flat));
        followSync();

        List<EditHistory.Change> step = new ArrayList<>();
        step.add(new EditHistory.Change(StyleBuffer.PRESET, null, id));
        for (String key : buffer.values().keySet()) {
            if (!key.startsWith(TAB_BACKGROUND + ".")) step.add(new EditHistory.Change(key, null, null));
        }
        applyStep(step);
        save();
    }

    @Override
    protected void leave() {
        askThen(() -> this.minecraft.setScreen(returnTo));
    }

    /** Runs {@code go}, after a question where edits would be lost. */
    private void askThen(Runnable go) {
        if (!unsaved()) {
            go.run();
            return;
        }
        this.minecraft.setScreen(new ConfirmDialog(this,
                Component.translatable("editor.historystages.unsaved_warning_title"),
                Component.translatable("editor.historystages.unsaved_warning"), go));
    }

    // --- Header --------------------------------------------------------------------------------

    private static int headerY() {
        return StyleLevelBar.Y + StyleLevelBar.HEIGHT + 4;
    }

    @Override
    protected String scopeKey() {
        return presetMode() ? "" : "editor.historystages.look.scope.stage";
    }

    @Override
    protected int layoutHeader() {
        int y = headerY();
        if (!presetMode()) y = layoutPresetRow(y);
        return tabBar.layout(this.font, contentLeft(), headerRight() - contentLeft(), y) + 6;
    }

    private boolean wideHeader() {
        return !presetMode() && this.height < LOW_WINDOW;
    }

    private int headerRight() {
        return wideHeader() ? this.width - 12 : contentRight();
    }

    /** "Preset [dropdown] [Save as preset]", the button below where the list is too narrow for it. */
    private int layoutPresetRow(int y) {
        presetLabelX = contentLeft();
        presetLabelY = y + 5;
        buildPresetDropdown();
        Component text = Component.translatable("editor.historystages.graph.preset.save_as");
        int w = this.font.width(text) + 14;
        int x = presetDropdownX() + presetDropdown.getWidth() + 4;
        int buttonY = y;
        if (x + w > headerRight()) {
            x = contentLeft();
            buttonY += EnumDropdown.BUTTON_HEIGHT + 2;
        }
        this.addRenderableWidget(StyledButton.of(text,
                btn -> this.minecraft.setScreen(new StylePresetNameScreen(this,
                        Component.translatable("editor.historystages.graph.preset.save_as.title"),
                        null, null, this::saveAsPreset)),
                x, buttonY, w, EnumDropdown.BUTTON_HEIGHT));
        return buttonY + PRESET_ROW_H;
    }

    private int presetDropdownX() {
        return presetLabelX + this.font.width(Component.translatable("editor.historystages.graph.preset.label")) + 6;
    }

    private static List<String> presetNames() {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, GraphStageData.Preset> e : GraphStageData.get().presetsByName()) {
            out.add(e.getKey() + '|' + e.getValue().name);
        }
        return out;
    }

    private void buildPresetDropdown() {
        listedPresets = presetNames();
        List<String> options = new ArrayList<>();
        options.add("");
        for (Map.Entry<String, GraphStageData.Preset> e : GraphStageData.get().presetsByName()) options.add(e.getKey());
        int room = headerRight() - presetDropdownX() - 16;
        presetDropdown = new EnumDropdown(options, buffer.preset() == null ? "" : buffer.preset(), 100,
                id -> Component.literal(StyleLevelBar.clip(this.font, presetLabel(id), room)),
                picked -> applyStep(List.of(new EditHistory.Change(StyleBuffer.PRESET, null, picked))));
        presetDropdown.setPosition(presetDropdownX(), presetLabelY - 5);
    }

    private static String presetLabel(String id) {
        if (id.isEmpty()) return Component.translatable("editor.historystages.graph.preset.none").getString();
        GraphStageData.Preset preset = GraphStageData.get().presets().get(id);
        return preset == null || preset.name == null ? id : preset.name;
    }

    @Override
    protected EnumDropdown headerDropdown() {
        return presetDropdown;
    }

    /** Beside the switches, which only the list needs above it. */
    @Override
    protected int previewTop() {
        return wideHeader() ? super.previewTop() + 8 : headerY() + 11;
    }

    /** Follows the preset row at once, saved or not. */
    private StyleLevels.Trail trail() {
        return presetMode() ? openedFor : new StyleLevels.Trail(stageId, individual, buffer.preset());
    }

    private StyleLevels.Level level() {
        return presetMode() ? StyleLevels.Level.PRESET : StyleLevels.Level.STAGE;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        followSync();
        // Laid out anew, as a longer name moves the button beside the list. Not while it is open.
        if (presetDropdown != null && !presetDropdown.isExpanded() && this.minecraft.screen == this
                && !listedPresets.equals(presetNames())) rebuildWidgets();
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    protected void renderHeader(GuiGraphics g, int mouseX, int mouseY) {
        levelBar.render(g, this.font, trail(), level(), buffer.count(), this.width, mouseX, mouseY);
        if (presetDropdown != null) {
            // Undo changes the preset without going through the dropdown.
            presetDropdown.setValue(buffer.preset() == null ? "" : buffer.preset());
            g.drawString(this.font, Component.translatable("editor.historystages.graph.preset.label"),
                    presetLabelX, presetLabelY, 0xFFCCCCCC, false);
            presetDropdown.renderButton(g, this.font, mouseX, mouseY);
        }
        tabBar.render(g, this.font, tab, mouseX, mouseY);
    }

    @Override
    protected String headerTooltip(int mouseX, int mouseY) {
        StyleLevels.Level level = levelBar.at(mouseX, mouseY);
        return level == null ? null : StyleLevelBar.tooltip(level, trail());
    }

    @Override
    protected boolean headerClicked(double mouseX, double mouseY, int button) {
        StyleLevels.Level target = button == 0 ? levelBar.at(mouseX, mouseY) : null;
        if (target != null) {
            if (target != level() && StyleLevelBar.clickable(target, trail())) {
                click();
                switchLevel(target);
            }
            return true;
        }
        String t = tabBar.at(mouseX, mouseY);
        if (t == null) return false;
        click();
        switchTab(t);
        return true;
    }

    private void switchLevel(StyleLevels.Level target) {
        StyleLevels.Trail next = trail();
        if (!presetMode() && target == StyleLevels.Level.ALL) {
            // An unsaved preset choice is discarded on the way, so it must not travel along.
            next = new StyleLevels.Trail(stageId, individual, savedBuffer.preset());
        }
        StyleLevels.Trail trail = next;
        askThen(() -> this.minecraft.setScreen(StyleLevelBar.open(target, trail, tab, returnTo)));
    }

    /** Between the states the list stays where it is scrolled to, to compare the same setting. */
    private void switchTab(String next) {
        if (next.equals(tab)) return;
        if (TAB_BACKGROUND.equals(next) || onBackgroundTab()) panel.scrollToTop();
        tab = next;
        panel.closePopup();
        sync();
        fitLabels();
    }

    @Override
    protected String currentPart() {
        return tab;
    }

    /** A click on a stage of the preview leads to the settings of its state. */
    @Override
    protected void openPart(String part) {
        if (tabs.contains(part) && !part.equals(tab)) {
            click();
            switchTab(part);
        }
    }

    @Override
    protected void reveal(StageRow r) {
        switchTab(r.tab);
    }

    // --- Preview -------------------------------------------------------------------------------

    /** The style of this stage or preset, whatever stage it is asked for. */
    @Override
    protected PreviewValues collect(boolean ofSaved) {
        StyleBuffer from = ofSaved ? savedBuffer : buffer;
        return new PreviewValues(LookResolver.resolve(graphValues), graphValues, new GraphStyleSource() {
            @Override
            public ResolvedStyle style(String id, boolean ignored, NodeState state) {
                return ResolvedStyle.merge(baseStyle(state), from.override(state));
            }

            @Override
            public String creature(String id, boolean ignored) {
                return null;
            }
        });
    }

    private ResolvedStyle baseStyle(NodeState state) {
        String block = GraphConfigEntries.STYLE + (individual ? ".individual." : ".global.") + StyleBuffer.tab(state) + ".";
        return EditedStyles.resolve(leaf -> graphValues.get(block + leaf));
    }

    /** The stages around the edited one, as graph.toml styles them. */
    private final GraphStyleSource others = new GraphStyleSource() {
        @Override
        public ResolvedStyle style(String id, boolean ignored, NodeState state) {
            return baseStyle(state);
        }

        @Override
        public String creature(String id, boolean ignored) {
            return Minecraft.getInstance().level == null ? null : SampleGraph.creature(id);
        }
    };

    @Override
    protected PreviewPane.Scene previewScene() {
        return new StatesScene(ofSaved -> {
            PreviewValues v = values(ofSaved);
            StyleBuffer from = ofSaved ? savedBuffer : buffer;
            boolean background = onBackgroundTab();
            String acted = actedLeaf();
            // The background comes with the unlock, so that is the stage to see it with.
            NodeState selected = background ? NodeState.UNLOCKED : TAB_ALL.equals(tab) ? null : StyleBuffer.state(tab);
            return new StatesScene.Input(
                    new ViewScene.Input(v.look().view(), v.look().base(), Component.empty(),
                            path -> background ? withBackground(from, path) : v.value(path), v.styles(), true, false),
                    selected, acted != null && acted.startsWith("entity"), v.animations(), subject(),
                    background ? Component.translatable("editor.historystages.graph.style.background.hint").getString() : null);
        });
    }

    private String withBackground(StyleBuffer from, String path) {
        String leaf = path.startsWith("canvas.") ? path.substring("canvas.".length()) : "";
        String own = StyleBuffer.BACKGROUND_LEAVES.contains(leaf) ? from.get(TAB_BACKGROUND + "." + leaf) : null;
        return own != null ? own : graphValues.get(path);
    }

    private StatesScene.Subject subject() {
        if (presetMode()) return new StatesScene.Subject(null, null, null, null, others);
        StageEntry entry = (individual ? StageManager.getIndividualStages() : StageManager.getStages()).get(stageId);
        String icon = entry == null || entry.getIcon().isEmpty() ? Config.VISUAL.defaultStageIcon.get() : entry.getIcon();
        return new StatesScene.Subject(stageId, StyleLevelBar.stageName(stageId, individual), icon,
                GraphStageData.get().entityIcon(stageId, individual), others);
    }
}
