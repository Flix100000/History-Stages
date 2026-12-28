package net.bananemdnsa.historystages.client.editor.graph.style;

import net.bananemdnsa.historystages.client.editor.graph.style.StyleLevels.Level;
import net.bananemdnsa.historystages.client.editor.graph.style.StyleLevels.Origin;
import net.bananemdnsa.historystages.client.editor.graph.style.StyleLevels.Trail;
import net.bananemdnsa.historystages.data.graph.CanvasBackgroundStyle;
import net.bananemdnsa.historystages.data.graph.NodeState;
import net.bananemdnsa.historystages.data.graph.StageStyle;
import net.bananemdnsa.historystages.data.graph.StateStyles;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StyleLevelsTest {

    private static final Set<String> KNOWN = Set.of("boss");

    @Test
    void stageHasThreeLevels() {
        Trail trail = new Trail("wither", false, "boss");
        assertEquals(List.of(Level.ALL, Level.PRESET, Level.STAGE), StyleLevels.levels(trail));
        for (Level level : Level.values()) assertTrue(StyleLevels.clickable(level, trail, KNOWN));
    }

    @Test
    void presetHasTwoLevels() {
        assertEquals(List.of(Level.ALL, Level.PRESET), StyleLevels.levels(new Trail(null, false, "boss")));
    }

    @Test
    void stageWithoutPresetHasGreyMiddle() {
        Trail trail = new Trail("wither", false, null);
        assertEquals(3, StyleLevels.levels(trail).size());
        assertFalse(StyleLevels.clickable(Level.PRESET, trail, KNOWN));
        assertTrue(StyleLevels.clickable(Level.ALL, trail, KNOWN));
        assertTrue(StyleLevels.clickable(Level.STAGE, trail, KNOWN));
    }

    @Test
    void unknownPresetIsNoPreset() {
        assertFalse(StyleLevels.clickable(Level.PRESET, new Trail("wither", false, "deleted"), KNOWN));
    }

    @Test
    void backgroundTabOpensUnlocked() {
        assertEquals("unlocked", StyleLevels.stateFor("background"));
        assertEquals("unlocked", StyleLevels.stateFor("all"));
    }

    @Test
    void stateTabIsKept() {
        for (String state : List.of("unlocked", "reachable", "locked", "blocked")) {
            assertEquals(state, StyleLevels.stateFor(state));
        }
    }

    @Test
    void aStateTabNamesTheNearestSource() {
        assertEquals(Origin.OWN_ALL_STATES, StyleLevels.originOnState(true, true));
        assertEquals(Origin.PRESET, StyleLevels.originOnState(false, true));
        assertEquals(Origin.ALL_STAGES, StyleLevels.originOnState(false, false));
    }

    @Test
    void allStatesTabNamesNoSourceWhenStatesDiffer() {
        assertEquals(Origin.PRESET, StyleLevels.originOnAllStates(4, 4));
        assertEquals(Origin.ALL_STAGES, StyleLevels.originOnAllStates(0, 4));
        assertNull(StyleLevels.originOnAllStates(1, 4));
    }

    @Test
    void ownValuesCountsEveryBlock() {
        StageStyle all = new StageStyle();
        all.fill = "#112233";
        all.aura = "";
        StateStyles states = new StateStyles();
        states.set(NodeState.LOCKED, new StageStyle());
        states.get(NodeState.LOCKED).size = 1.5;
        CanvasBackgroundStyle background = new CanvasBackgroundStyle();
        background.mode = "SOLID";
        assertEquals(4, StyleLevels.ownValues(all, states, background));
        assertEquals(0, StyleLevels.ownValues(null, null, null));
        assertEquals(0, StyleLevels.ownValues(new StageStyle(), new StateStyles(), new CanvasBackgroundStyle()));
    }
}
