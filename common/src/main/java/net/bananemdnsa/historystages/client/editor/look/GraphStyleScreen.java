package net.bananemdnsa.historystages.client.editor.look;

import net.bananemdnsa.historystages.client.editor.ConfigEditorScreen;
import net.bananemdnsa.historystages.client.editor.TabBar;
import net.bananemdnsa.historystages.client.editor.graph.preview.PreviewPane;
import net.bananemdnsa.historystages.client.editor.graph.preview.StatesScene;
import net.bananemdnsa.historystages.client.editor.graph.preview.ViewScene;
import net.bananemdnsa.historystages.client.editor.graph.style.GraphStyleSource;
import net.bananemdnsa.historystages.client.editor.graph.style.StyleLevels;
import net.bananemdnsa.historystages.data.graph.NodeState;
import net.bananemdnsa.historystages.data.graph.ResolvedStyle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The node-style blocks of {@code graph.toml}, one at a time: the stage collection and the lock
 * state are a pair of switches above the list, which shows only the keys the two select.
 */
public class GraphStyleScreen extends NodeStyleScreen<GraphStyleScreen.StyleRow> {

    private static final List<String> COLLECTIONS = List.of("global", "individual");
    private static final int HEADER_Y = 26;

    static final class StyleRow extends SettingsPreviewScreen.Row {
        final String collection;
        final String state;

        StyleRow(ConfigEditorScreen.ConfigEntry owner, String collection, String state) {
            super(owner, owner.path.substring(owner.path.lastIndexOf('.') + 1), owner.path.endsWith(".tooltipBorder"));
            this.collection = collection;
            this.state = state;
        }
    }

    /** The stage or preset this was reached from through the level bar, or null for no bar. */
    private final StyleLevels.Trail trail;
    private final StyleLevelBar levelBar = new StyleLevelBar();
    private final TabBar collectionBar = new TabBar(COLLECTIONS, c -> Component.translatable(STYLE_KEY + "collection." + c));
    private final TabBar stateBar = new TabBar(STATES, s -> Component.translatable(STYLE_KEY + "state." + s));

    private String collection = COLLECTIONS.get(0);
    private String state;

    public GraphStyleScreen(ConfigEditorScreen parent) {
        this(parent, parent);
    }

    public GraphStyleScreen(ConfigEditorScreen parent, Screen returnTo) {
        this(parent, returnTo, null, STATES.get(0));
    }

    GraphStyleScreen(ConfigEditorScreen parent, Screen returnTo, StyleLevels.Trail trail, String state) {
        super(Component.translatable("editor.historystages.graph.style.title_all"), parent, returnTo);
        this.trail = trail;
        this.state = state;
        if (trail != null && trail.individual()) this.collection = "individual";
        for (String c : COLLECTIONS) {
            for (String s : STATES) {
                for (ConfigEditorScreen.ConfigEntry e : parent.styleEntries().getOrDefault(c + "." + s, List.of())) {
                    addRow(new StyleRow(e, c, s));
                }
            }
        }
        sync();
    }

    /** Opens scrolled to this setting, lit up for a moment. One that is hidden right now is not looked for. */
    public void focus(String leaf) {
        for (StyleRow r : current()) if (r.leaf.equals(leaf)) show(r);
    }

    // --- Values ------------------------------------------------------------------------------

    @Override
    protected String value(String leaf) {
        for (StyleRow r : current()) if (r.leaf.equals(leaf)) return r.owner.value;
        return "";
    }

    @Override
    protected String followedValue(StyleRow r) {
        return tooltipFrame();
    }

    @Override
    protected String tagKey(StyleRow r) {
        return "editor.historystages.graph.style.tooltip_tag";
    }

    // --- The list ------------------------------------------------------------------------------

    @Override
    protected List<StyleRow> current() {
        List<StyleRow> out = new ArrayList<>();
        for (StyleRow r : rows()) if (r.collection.equals(collection) && r.state.equals(state)) out.add(r);
        return out;
    }

    // --- Collection and state ------------------------------------------------------------------

    @Override
    protected String currentPart() {
        return state;
    }

    /** A click on a stage of the preview leads to the settings of its state. */
    @Override
    protected void openPart(String part) {
        if (STATES.contains(part) && !part.equals(state)) {
            click();
            switchTo(collection, part);
        }
    }

    /** Stays where the list is scrolled to: the same setting in another state is what one compares. */
    private void switchTo(String nextCollection, String nextState) {
        collection = nextCollection;
        state = nextState;
        panel.closePopup();
        fitLabels();
    }

    @Override
    protected void reveal(StyleRow r) {
        switchTo(r.collection, r.state);
    }

    @Override
    protected List<StyleRow> resetScope() {
        return rows().stream().filter(r -> r.collection.equals(collection)).toList();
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
        return Component.translatable("editor.historystages.graph.style.reset_collection." + which,
                Component.translatable(STYLE_KEY + "collection." + collection));
    }

    // --- Header --------------------------------------------------------------------------------

    private int headerY() {
        return trail == null ? HEADER_Y : StyleLevelBar.Y + StyleLevelBar.HEIGHT + 4;
    }

    @Override
    protected String scopeKey() {
        return "editor.historystages.look.scope.all";
    }

    @Override
    protected int layoutHeader() {
        int w = contentRight() - contentLeft();
        int y = collectionBar.layout(this.font, contentLeft(), w, headerY());
        return stateBar.layout(this.font, contentLeft(), w, y + 1) + 6;
    }

    /** Beside the switches, which only the list needs above it. */
    @Override
    protected int previewTop() {
        return headerY() + 11;
    }

    @Override
    protected void renderHeader(GuiGraphics g, int mouseX, int mouseY) {
        if (trail != null) levelBar.render(g, this.font, trail, StyleLevels.Level.ALL, 0, this.width, mouseX, mouseY);
        collectionBar.render(g, this.font, collection, mouseX, mouseY);
        stateBar.render(g, this.font, state, mouseX, mouseY);
    }

    @Override
    protected String headerTooltip(int mouseX, int mouseY) {
        StyleLevels.Level level = trail == null ? null : levelBar.at(mouseX, mouseY);
        return level == null ? null : StyleLevelBar.tooltip(level, trail);
    }

    @Override
    protected boolean headerClicked(double mouseX, double mouseY, int button) {
        StyleLevels.Level level = trail == null || button != 0 ? null : levelBar.at(mouseX, mouseY);
        if (level != null) {
            if (level != StyleLevels.Level.ALL && StyleLevelBar.clickable(level, trail)) {
                click();
                parent.leaveSubEditor(this, () -> StyleLevelBar.open(level, trail, state, returnTo));
            }
            return true;
        }
        String c = collectionBar.at(mouseX, mouseY), s = stateBar.at(mouseX, mouseY);
        if (c == null && s == null) return false;
        click();
        switchTo(c == null ? collection : c, s == null ? state : s);
        return true;
    }

    // --- Preview -------------------------------------------------------------------------------

    @Override
    protected PreviewPane.Scene previewScene() {
        return new StatesScene(saved -> {
            PreviewValues v = values(saved);
            String acted = actedLeaf();
            return new StatesScene.Input(
                    new ViewScene.Input(v.look().view(), v.look().base(), Component.empty(), v::value, shownStyles(v), true, false),
                    NodeState.valueOf(state.toUpperCase(Locale.ROOT)),
                    acted != null && acted.startsWith("entity"), v.animations(), null, null);
        });
    }

    /** The sample's stages are all global; here they wear the collection being edited. */
    private GraphStyleSource shownStyles(PreviewValues v) {
        boolean individual = "individual".equals(collection);
        return new GraphStyleSource() {
            @Override
            public ResolvedStyle style(String stageId, boolean ignored, NodeState nodeState) {
                return v.styles().style(stageId, individual, nodeState);
            }

            @Override
            public String creature(String stageId, boolean ignored) {
                return v.styles().creature(stageId, individual);
            }
        };
    }
}
