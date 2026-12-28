package net.bananemdnsa.historystages.data.graph.look;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LookSectionsTest {

    /** A leaf left out would still show, but below everything and under the wrong heading. */
    @ParameterizedTest
    @EnumSource(LookKeys.Editor.class)
    void everySettingHasItsPlace(LookKeys.Editor editor) {
        String prefix = LookKeys.prefix(editor);
        for (String tab : LookKeys.tabs(editor)) {
            List<String> expected = new ArrayList<>();
            for (String path : LookKeys.paths(editor)) {
                if (tab.equals(LookKeys.tab(path))) {
                    expected.add(path.startsWith(prefix) ? path.substring(prefix.length()) : path);
                }
            }
            List<String> placed = new ArrayList<>();
            for (LookSections.Section s : LookSections.of(editor, tab)) {
                assertTrue(s.titleKey().startsWith("editor.historystages.look.section."));
                placed.addAll(s.leaves());
            }
            assertEquals(expected.stream().sorted().toList(), placed.stream().sorted().toList(), tab);
        }
    }
}
