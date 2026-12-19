package net.bananemdnsa.historystages.client.editor.paste;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PastedIdSorterTest {

    private static final PastedIdSorter.Lookup LOOKUP = new PastedIdSorter.Lookup(
            Set.of("minecraft:iron_axe", "minecraft:iron_sword", "create:brass_ingot")::contains,
            Set.of("c:ingots/iron")::contains,
            Set.of("create", "minecraft")::contains);

    private static final PastedIdSorter.Existing EMPTY =
            new PastedIdSorter.Existing(List.of(), List.of(), List.of());

    @Test
    void sortsEachIdIntoItsTab() {
        PastedIdSorter.Result r = PastedIdSorter.sort(
                IdListParser.parse("minecraft:iron_axe #c:ingots/iron @create create:brass_ingot"),
                LOOKUP, EMPTY);
        assertEquals(List.of("minecraft:iron_axe", "create:brass_ingot"), r.items());
        assertEquals(List.of("c:ingots/iron"), r.tags());
        assertEquals(List.of("create"), r.mods());
        assertEquals(4, r.addable());
    }

    @Test
    void unknownIdsAreKeptAsWrittenAndNotAdded() {
        PastedIdSorter.Result r = PastedIdSorter.sort(
                IdListParser.parse("foo:bar #foo:baz @nope"), LOOKUP, EMPTY);
        assertEquals(List.of("foo:bar", "#foo:baz", "@nope"), r.unknown());
        assertEquals(0, r.addable());
    }

    @Test
    void entriesTheStageHasAlreadyAreSkipped() {
        PastedIdSorter.Existing existing = new PastedIdSorter.Existing(
                List.of("minecraft:iron_sword"), List.of("c:ingots/iron"), List.of());
        PastedIdSorter.Result r = PastedIdSorter.sort(
                IdListParser.parse("minecraft:iron_sword minecraft:iron_axe #c:ingots/iron"),
                LOOKUP, existing);
        assertEquals(List.of("minecraft:iron_axe"), r.items());
        assertEquals(List.of(), r.tags());
        assertEquals(List.of("minecraft:iron_sword", "#c:ingots/iron"), r.alreadyPresent());
    }
}
