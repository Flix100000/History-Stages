package net.bananemdnsa.historystages.data.graph.look;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LookKeysTest {

    @Test
    void movedKeysBelongToTheViewEditor() {
        assertEquals(Optional.of(LookKeys.Editor.VIEW), LookKeys.ownedByEditor("edges.colorMet"));
        assertEquals(Optional.of(LookKeys.Editor.VIEW), LookKeys.ownedByEditor("general.title"));
        assertEquals(Optional.of(LookKeys.Editor.VIEW), LookKeys.ownedByEditor("canvas.gridSize"));
        assertEquals(Optional.of(LookKeys.Editor.BASE), LookKeys.ownedByEditor("look.base.accentColor"));
        assertEquals(Optional.of(LookKeys.Editor.WINDOW), LookKeys.ownedByEditor("look.window.spacing"));
    }

    @Test
    void behaviourKeysStayInTheGraphTab() {
        assertEquals(Optional.empty(), LookKeys.ownedByEditor("visibility.mode"));
        assertEquals(Optional.empty(), LookKeys.ownedByEditor("panel.showItems"));
        assertEquals(Optional.empty(), LookKeys.ownedByEditor("general.enabled"));
        assertEquals(Optional.empty(), LookKeys.ownedByEditor("canvas.startZoom"));
        assertEquals(Optional.empty(), LookKeys.ownedByEditor("canvas.fitOnOpen"));
    }

    @Test
    void onlyAreaBaseBackedKeysMayInherit() {
        assertTrue(LookKeys.inheritable("look.window.accentColor"));
        assertTrue(LookKeys.inheritable("look.view.borderKind"));
        assertFalse(LookKeys.inheritable("look.base.accentColor"));
        assertFalse(LookKeys.inheritable("look.window.titleColor"));
        assertFalse(LookKeys.inheritable("style.global.unlocked.border"));
    }

    @Test
    void emptyColourIsLegalOnlyWhereTheSchemaSaysSo() {
        assertTrue(LookKeys.emptyColorAllowed("look.view.labelColor"));
        assertTrue(LookKeys.emptyColorAllowed("look.window.headingColor"));
        assertFalse(LookKeys.emptyColorAllowed("look.base.boxColor"));
        assertFalse(LookKeys.emptyColorAllowed("edges.colorMet"));
    }

    /** Empty is what the node style ships with: the tooltip keeps the frame of its own look. */
    @Test
    void theTooltipFrameOfANodeStyleMayBeEmpty() {
        assertTrue(LookKeys.emptyColorAllowed("style.global.unlocked.tooltipBorder"));
        assertTrue(LookKeys.emptyColorAllowed("style.individual.blocked.tooltipBorder"));
        assertFalse(LookKeys.emptyColorAllowed("style.global.unlocked.border"));
    }

    @Test
    void everyKeyHasATabListedForItsEditor() {
        for (LookKeys.Editor editor : LookKeys.Editor.values()) {
            List<String> tabs = LookKeys.tabs(editor);
            for (String path : LookKeys.paths(editor)) {
                String tab = LookKeys.tab(path);
                assertNotNull(tab, path);
                assertTrue(tabs.contains(tab), path + " -> " + tab);
            }
        }
    }

    @Test
    void movedKeysSitOnTheTabTheMockupShows() {
        assertEquals("canvas", LookKeys.tab("canvas.background"));
        assertEquals("lines", LookKeys.tab("edges.routing"));
        assertEquals("titlebar", LookKeys.tab("general.title"));
        assertEquals("sidebar", LookKeys.tab("general.sidebarOpen"));
        assertEquals("legend", LookKeys.tab("general.showLegend"));
    }

    @Test
    void anOptionalColourCanBeClearedLikeAnInheritedOne() {
        assertTrue(LookKeys.clearable("look.view.labelColor"));
        assertTrue(LookKeys.clearable("look.window.accentColor"));
        assertFalse(LookKeys.clearable("look.base.accentColor"));
        assertFalse(LookKeys.clearable("look.view.gridColor"));
    }
}
