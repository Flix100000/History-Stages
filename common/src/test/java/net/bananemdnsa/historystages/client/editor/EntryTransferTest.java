package net.bananemdnsa.historystages.client.editor;

import net.bananemdnsa.historystages.api.lock.LockCategory;
import net.bananemdnsa.historystages.client.editor.tab.RichEntryCategoryTab;
import net.bananemdnsa.historystages.data.NbtFilter;
import net.bananemdnsa.historystages.data.StageEntry;
import net.bananemdnsa.historystages.data.lock.NamedLockEntry;
import net.bananemdnsa.historystages.data.lock.category.LockCategories;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Moving rows to another stage has to take their settings along, and must leave the tab it
 * borrowed exactly as it found it — the editor is still showing that tab, unsaved edits and all.
 */
class EntryTransferTest {

    private static final RichEntryCategoryTab.EntryAdapter<NamedLockEntry> ADAPTER = new RichEntryCategoryTab.EntryAdapter<>() {
        @Override public String id(NamedLockEntry e) { return e.getId(); }
        @Override public NbtFilter nbt(NamedLockEntry e) { return e.getNbtFilter(); }
        @Override public List<String> lockActions(NamedLockEntry e) { return e.getLockActions(); }
        @Override public String nameText(NamedLockEntry e) { return e.getNameTextOverride(); }
        @Override public String tooltipText(NamedLockEntry e) { return e.getTooltipTextOverride(); }
        @Override public NamedLockEntry build(String id, NbtFilter nbt, List<String> actions, String name, String tip) {
            return NamedLockEntry.withFilter(id, actions, name, tip, nbt);
        }
    };

    @SuppressWarnings("unchecked")
    private static final LockCategory<NamedLockEntry> TAGS =
            (LockCategory<NamedLockEntry>) LockCategories.byId("historystages:tags");

    private static RichEntryCategoryTab<NamedLockEntry> tabOver(StageEntry stage) {
        RichEntryCategoryTab<NamedLockEntry> tab =
                new RichEntryCategoryTab<>(TAGS, (onSelect, added) -> null, () -> { }, ADAPTER);
        tab.load(stage);
        return tab;
    }

    private static StageEntry stageWith(NamedLockEntry... tags) {
        StageEntry stage = new StageEntry();
        TAGS.write(stage, new ArrayList<>(List.of(tags)));
        return stage;
    }

    @Test
    void picksOnlyTheSelectedRowsAndKeepsTheirSettings() {
        StageEntry source = stageWith(
                new NamedLockEntry("c:ingots/iron"),
                new NamedLockEntry("minecraft:logs", List.of("pickup"), "Logs", null),
                new NamedLockEntry("c:gems"));
        RichEntryCategoryTab<NamedLockEntry> tab = tabOver(source);

        EntryTransfer.Outcome out = EntryTransfer.copyInto(tab, new TreeSet<>(List.of(1)), stageWith());

        List<NamedLockEntry> moved = TAGS.read(out.target());
        assertEquals(1, moved.size());
        assertEquals("minecraft:logs", moved.get(0).getId());
        assertEquals(List.of("pickup"), moved.get(0).getLockActions());
        assertEquals("Logs", moved.get(0).getNameTextOverride());
        assertEquals(1, out.added());
    }

    @Test
    void skipsWhatTheTargetHasAndAppendsAfterItsOwnRows() {
        RichEntryCategoryTab<NamedLockEntry> tab = tabOver(stageWith(
                new NamedLockEntry("c:ingots/iron"), new NamedLockEntry("c:gems")));
        StageEntry target = stageWith(new NamedLockEntry("c:gems"), new NamedLockEntry("c:dusts"));

        EntryTransfer.Outcome out = EntryTransfer.copyInto(tab, new TreeSet<>(List.of(0, 1)), target);

        assertEquals(List.of("c:gems", "c:dusts", "c:ingots/iron"),
                TAGS.read(out.target()).stream().map(NamedLockEntry::getId).toList());
        assertEquals(1, out.added());
        assertEquals(1, out.skipped());
        assertEquals(2, TAGS.read(target).size(), "the stage passed in is not changed itself");
    }

    @Test
    void leavesTheBorrowedTabAsItWas() {
        RichEntryCategoryTab<NamedLockEntry> tab = tabOver(stageWith(
                new NamedLockEntry("c:ingots/iron"),
                new NamedLockEntry("minecraft:logs", List.of("pickup"), null, null)));

        EntryTransfer.copyInto(tab, new TreeSet<>(List.of(0)), stageWith(new NamedLockEntry("c:dusts")));

        assertEquals(List.of("c:ingots/iron", "minecraft:logs"), tab.entries());
        assertEquals(List.of("pickup"), tab.lockActionsByIndex().get(1));
        assertNull(tab.lockActionsByIndex().get(0));
    }
}
