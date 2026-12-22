package net.bananemdnsa.historystages.client.editor.look;

import net.bananemdnsa.historystages.client.editor.ConfigEditorScreen;
import net.bananemdnsa.historystages.client.editor.graph.style.GraphStyleSource;
import net.bananemdnsa.historystages.data.graph.look.LookResolver;

import java.util.HashMap;
import java.util.Map;

/**
 * What a preview is drawn from: every value of the three look editors by toml path, the looks
 * resolved from them, and the node styles.
 */
record PreviewValues(LookResolver.Resolved look, Map<String, String> raw, GraphStyleSource styles) {

    /** @param saved the values as last saved instead of the edited ones */
    static PreviewValues collect(ConfigEditorScreen parent, boolean saved) {
        Map<String, String> values = new HashMap<>();
        for (ConfigEditorScreen.ConfigEntry e : parent.allLookEntries()) {
            if (e.path != null) values.put(e.path, saved ? e.initialValue : e.value);
        }
        return new PreviewValues(LookResolver.resolve(values), values, new EditedStyles(parent, saved));
    }

    String value(String path) {
        return raw.get(path);
    }

    boolean animations() {
        return !"false".equals(value("canvas.animations"));
    }
}
