package net.bananemdnsa.historystages.client.editor.look;

import net.bananemdnsa.historystages.client.editor.ConfigEditorScreen;
import net.bananemdnsa.historystages.client.editor.graph.preview.SampleGraph;
import net.bananemdnsa.historystages.client.editor.graph.style.GraphStyleSource;
import net.bananemdnsa.historystages.data.graph.NodeState;
import net.bananemdnsa.historystages.data.graph.ResolvedStyle;
import net.minecraft.client.Minecraft;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/** The style of every node state as the config editor holds it, for drawing the sample graph. */
final class EditedStyles implements GraphStyleSource {

    private final Map<String, ResolvedStyle> styles = new HashMap<>();

    /** @param saved take the values as last saved instead of the edited ones */
    EditedStyles(ConfigEditorScreen editor, boolean saved) {
        for (Map.Entry<String, List<ConfigEditorScreen.ConfigEntry>> block : editor.styleEntries().entrySet()) {
            Map<String, String> values = new HashMap<>();
            for (ConfigEditorScreen.ConfigEntry e : block.getValue()) {
                values.put(e.path.substring(e.path.lastIndexOf('.') + 1), saved ? e.initialValue : e.value);
            }
            styles.put(block.getKey(), resolve(values::get));
        }
    }

    /** A style from its leaves' raw values; a missing one falls back to the stock value. */
    static ResolvedStyle resolve(Function<String, String> leaf) {
        return new ResolvedStyle(
                text(leaf.apply("shape"), "ROUNDED"),
                number(leaf.apply("size"), 1.0),
                (int) number(leaf.apply("cornerRadius"), 4),
                ResolvedStyle.parseColor(leaf.apply("border"), 0xFFFFFF),
                (int) number(leaf.apply("borderWidth"), 2),
                ResolvedStyle.parseColor(leaf.apply("fill"), 0),
                number(leaf.apply("fillOpacity"), 0.35),
                text(leaf.apply("label"), "DISPLAY_NAME"),
                ResolvedStyle.parseColor(leaf.apply("labelColor"), 0xDDDDDD),
                Boolean.parseBoolean(leaf.apply("checkmark")),
                ResolvedStyle.Extras.parse(leaf));
    }

    private static String text(String value, String fallback) {
        return value == null || value.isEmpty() ? fallback : value;
    }

    private static double number(String value, double fallback) {
        try {
            return value == null ? fallback : Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    @Override
    public ResolvedStyle style(String stageId, boolean individual, NodeState state) {
        ResolvedStyle style = styles.get((individual ? "individual." : "global.") + state.name().toLowerCase(Locale.ROOT));
        return style != null ? style : GraphStyleSource.SAVED.style(stageId, individual, state);
    }

    @Override
    public String creature(String stageId, boolean individual) {
        // Without a world there is nothing to create the creature in.
        return Minecraft.getInstance().level == null ? null : SampleGraph.creature(stageId);
    }
}
