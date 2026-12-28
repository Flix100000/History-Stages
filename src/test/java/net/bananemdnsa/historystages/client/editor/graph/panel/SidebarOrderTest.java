package net.bananemdnsa.historystages.client.editor.graph.panel;

import net.bananemdnsa.historystages.data.graph.look.Look;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.bananemdnsa.historystages.data.graph.NodeState.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SidebarOrderTest {

    private static SidebarOrder.Entry e(String label, net.bananemdnsa.historystages.data.graph.NodeState s,
                                        Integer col, Integer row) {
        return new SidebarOrder.Entry("g:" + label, label, s, col, row);
    }

    private static List<String> labels(List<SidebarOrder.Entry> list) {
        return list.stream().map(SidebarOrder.Entry::label).toList();
    }

    @Test
    void nameOrderIgnoresCase() {
        var out = SidebarOrder.sort(List.of(e("beta", LOCKED, 0, 0), e("Alpha", LOCKED, 1, 0)),
                Look.SidebarSort.NAME);
        assertEquals(List.of("Alpha", "beta"), labels(out));
    }

    @Test
    void graphOrderReadsLeftToRightThenTopToBottom() {
        var out = SidebarOrder.sort(List.of(e("c", LOCKED, 2, 0), e("b", LOCKED, 0, 1),
                e("a", LOCKED, 0, 0), e("unplaced", LOCKED, null, null)), Look.SidebarSort.GRAPH);
        assertEquals(List.of("a", "b", "c", "unplaced"), labels(out));
    }

    @Test
    void stateOrderPutsUnlockedFirstAndNamesBreakTies() {
        var out = SidebarOrder.sort(List.of(e("z", BLOCKED, 0, 0), e("y", LOCKED, 0, 0),
                e("b", UNLOCKED, 0, 0), e("x", REACHABLE, 0, 0), e("a", UNLOCKED, 0, 0)),
                Look.SidebarSort.STATE);
        assertEquals(List.of("a", "b", "x", "y", "z"), labels(out));
    }

    @Test
    void groupingAlwaysOrdersByStateFirst() {
        var out = SidebarOrder.order(List.of(e("a", LOCKED, 0, 0), e("b", UNLOCKED, 1, 0)),
                Look.SidebarSort.NAME, true);
        assertEquals(List.of("b", "a"), labels(out));
    }

    @Test
    void groupHeadersMarkEachStateChange() {
        var sorted = List.of(e("a", UNLOCKED, 0, 0), e("b", UNLOCKED, 0, 0),
                e("c", LOCKED, 0, 0), e("d", BLOCKED, 0, 0));
        assertEquals(List.of(0, 2, 3), SidebarOrder.groupHeaders(sorted));
        assertEquals(List.of(), SidebarOrder.groupHeaders(List.of()));
    }
}
