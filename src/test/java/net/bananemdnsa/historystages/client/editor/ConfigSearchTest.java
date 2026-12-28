package net.bananemdnsa.historystages.client.editor;

import net.bananemdnsa.historystages.client.editor.ConfigSearch.Row;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigSearchTest {

    private static final Row TOOLTIPS = new Row(0, "Tooltips & Icons", "Tooltips anzeigen", "visuals.showTooltips", null);
    private static final Row WIDTH = new Row(2, "Aussehen Graph-Ansicht Linien", "Breite", "edges.width", null);
    private static final Row COLOR = new Row(2, "Aussehen Grundstil Farben", "Rahmenfarbe", "look.base.borderColor", null);
    private static final Row FILL_A = new Row(2, "Alle Stages", "Füllung", "style.global.unlocked.fill", "fill");
    private static final Row FILL_B = new Row(2, "Alle Stages", "Füllung", "style.individual.locked.fill", "fill");
    private static final List<Row> ROWS = List.of(TOOLTIPS, WIDTH, COLOR, FILL_A, FILL_B);

    @Test
    void matchesIgnoringCase() {
        assertEquals(List.of(COLOR), ConfigSearch.find("RAHMEN", ROWS));
        assertEquals(List.of(FILL_A), ConfigSearch.find("füll", ROWS));
    }

    @Test
    void everyWordMustMatch() {
        assertEquals(List.of(WIDTH), ConfigSearch.find("  breite   linien ", ROWS));
        assertEquals(List.of(), ConfigSearch.find("breite grundstil", ROWS));
    }

    @Test
    void matchesSectionAndKey() {
        assertEquals(List.of(COLOR), ConfigSearch.find("grundstil", ROWS));
        assertEquals(List.of(TOOLTIPS), ConfigSearch.find("showtooltips", ROWS));
    }

    @Test
    void groupedRowsAppearOnce() {
        assertEquals(List.of(FILL_A), ConfigSearch.find("alle stages", ROWS));
    }

    @Test
    void aGroupIsShownByTheRowThatMatched() {
        assertEquals(List.of(FILL_B), ConfigSearch.find("individual.locked", ROWS));
    }

    @Test
    void countsPerTab() {
        assertArrayEquals(new int[]{1, 0, 3}, ConfigSearch.countPerTab(List.of(TOOLTIPS, WIDTH, COLOR, FILL_A), 3));
    }

    @Test
    void blankQueryIsNoSearch() {
        assertFalse(ConfigSearch.isSearch(null));
        assertFalse(ConfigSearch.isSearch("   "));
        assertTrue(ConfigSearch.isSearch(" a"));
        assertEquals(List.of(), ConfigSearch.find("   ", ROWS));
    }

    @Test
    void marksEveryWordInTheLabelAndMergesOverlaps() {
        assertMarks(List.of(new int[]{0, 6}), ConfigSearch.marks("Rahmenfarbe", "rahmen"), 1);
        assertMarks(List.of(new int[]{0, 11}), ConfigSearch.marks("Rahmenfarbe", "farbe rahmenf"), 1);
        assertMarks(List.of(new int[]{0, 1}, new int[]{2, 3}), ConfigSearch.marks("a a", "a"), 2);
        assertEquals(0, ConfigSearch.marks("Breite", "linien").size());
        assertEquals(0, ConfigSearch.marks("Breite", " ").size());
    }

    private static void assertMarks(List<int[]> expected, List<int[]> actual, int count) {
        assertEquals(count, actual.size());
        for (int i = 0; i < count; i++) assertArrayEquals(expected.get(i), actual.get(i));
    }
}
