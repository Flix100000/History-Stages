package net.bananemdnsa.historystages.client.editor.look;

import net.bananemdnsa.historystages.client.editor.graph.style.StyleLevels;
import net.bananemdnsa.historystages.data.graph.GraphStageData;
import net.bananemdnsa.historystages.data.graph.NodeState;
import net.bananemdnsa.historystages.data.graph.StageStyle;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class StyleBufferTest {

    private final Map<String, String> graph = new HashMap<>();
    private final StageStyle bossAll = new StageStyle();
    private final StageStyle bossLocked = new StageStyle();

    private StyleBuffer buffer(boolean preset) {
        for (NodeState state : NodeState.values()) {
            String block = "style.global." + state.name().toLowerCase() + ".";
            graph.put(block + "shape", "ROUNDED");
            graph.put(block + "fill", "#00000" + state.ordinal());
        }
        graph.put("canvas.background", "GRID");
        StyleBuffer b = new StyleBuffer(null, false, preset);
        b.follow(graph::get, (id, state) -> !"boss".equals(id) ? new StageStyle()
                : state == NodeState.LOCKED ? StageStyle.overlay(bossAll, bossLocked) : bossAll);
        return b;
    }

    @Test
    void anUntouchedBufferSetsNothingAndLookingChangesNothing() {
        StyleBuffer b = buffer(false);
        String before = b.json();
        assertNull(b.get("locked.shape"));
        b.inherited("locked", "shape");
        assertEquals(before, b.json());
        assertTrue(b.values().isEmpty());
    }

    @Test
    void valuesComeBackAsTheyAreStored() {
        StyleBuffer b = buffer(false);
        b.set("all.size", "2");
        assertEquals("2.0", b.get("all.size"));
        b.set("locked.fill", " #AABBCC ");
        assertEquals("#AABBCC", b.get("locked.fill"));
        b.set("background.background", "SOLID");
        b.set("background.backgroundColor", "#112233");
        assertEquals("SOLID", b.get("background.background"));
        assertEquals(Set.of("all.size", "locked.fill", "background.background", "background.backgroundColor"),
                b.values().keySet());
    }

    @Test
    void takingAValueBackLeavesTheBufferAsItWas() {
        StyleBuffer b = buffer(false);
        String before = b.json();
        for (String key : new String[]{"all.shape", "blocked.fill", "background.backgroundTexture", "preset"}) {
            b.set(key, "boss");
            assertNotEquals(before, b.json(), key);
            b.set(key, null);
            assertEquals(before, b.json(), key);
        }
    }

    @Test
    void aStateFollowsAllStatesThenThePresetThenTheGraph() {
        StyleBuffer b = buffer(false);
        assertEquals("ROUNDED", b.inherited("locked", "shape"));
        assertEquals(StyleLevels.Origin.ALL_STAGES, b.origin("locked", "shape"));

        bossAll.shape = "HEXAGON";
        b.set("preset", "boss");
        assertEquals("HEXAGON", b.inherited("locked", "shape"));
        assertEquals(StyleLevels.Origin.PRESET, b.origin("locked", "shape"));

        b.set("all.shape", "STAR");
        assertEquals("STAR", b.inherited("locked", "shape"));
        assertEquals(StyleLevels.Origin.OWN_ALL_STATES, b.origin("locked", "shape"));
        // Below its own value the tab still has the preset's.
        assertEquals("HEXAGON", b.inherited("all", "shape"));
    }

    @Test
    void allStatesHasNoInheritedValueWhereTheStatesDiffer() {
        StyleBuffer b = buffer(false);
        assertEquals("ROUNDED", b.inherited("all", "shape"));
        assertNull(b.inherited("all", "fill"));
        assertEquals("#000000", b.seed("all", "fill", "#FFFFFF"));

        bossLocked.shape = "SHIELD";
        b.set("preset", "boss");
        assertNull(b.inherited("all", "shape"));
        assertNull(b.origin("all", "shape"));
    }

    @Test
    void theBackgroundFollowsTheGraphView() {
        StyleBuffer b = buffer(false);
        assertEquals("GRID", b.inherited("background", "background"));
        assertEquals(StyleLevels.Origin.GRAPH_VIEW, b.origin("background", "background"));
    }

    @Test
    void theEffectiveValueIsTheOneOnTheMap() {
        StyleBuffer b = buffer(false);
        b.set("all.shape", "STAR");
        b.set("locked.shape", "CIRCLE");
        assertEquals("STAR", b.effective(NodeState.UNLOCKED, "shape"));
        assertEquals("CIRCLE", b.effective(NodeState.LOCKED, "shape"));
        assertEquals("#000000", b.effective(NodeState.UNLOCKED, "fill"));
        assertEquals("CIRCLE", b.override(NodeState.LOCKED).shape);
    }

    @Test
    void aPresetFollowsOnlyTheGraph() {
        bossAll.shape = "HEXAGON";
        GraphStageData.Entry loaded = new GraphStageData.Entry();
        loaded.preset = "boss";
        StyleBuffer b = new StyleBuffer(loaded, false, true);
        graph.put("style.global.locked.shape", "ROUNDED");
        b.follow(graph::get, (id, state) -> bossAll);
        assertEquals("ROUNDED", b.inherited("locked", "shape"));
    }

    @Test
    void theLoadedEntryIsNotWrittenInto() {
        GraphStageData.Entry loaded = new GraphStageData.Entry();
        loaded.style = new StageStyle();
        loaded.style.shape = "CIRCLE";
        StyleBuffer b = new StyleBuffer(loaded, false, false);
        b.set("all.shape", "STAR");
        assertEquals("CIRCLE", loaded.style.shape);
    }

    @Test
    void aChangedPresetIsPickedUp() {
        StyleBuffer b = buffer(false);
        b.set("preset", "boss");
        assertEquals("ROUNDED", b.inherited("locked", "shape"));
        StageStyle changed = new StageStyle();
        changed.shape = "DIAMOND";
        b.follow(graph::get, (id, state) -> changed);
        assertEquals("DIAMOND", b.inherited("locked", "shape"));
    }
}
