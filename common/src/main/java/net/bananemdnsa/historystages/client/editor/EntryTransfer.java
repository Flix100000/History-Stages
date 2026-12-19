package net.bananemdnsa.historystages.client.editor;

import net.bananemdnsa.historystages.api.editor.CategoryTab;
import net.bananemdnsa.historystages.data.lock.category.LockCategories;
import net.bananemdnsa.historystages.api.lock.LockCategory;
import net.bananemdnsa.historystages.data.StageEntry;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;

/**
 * Copies selected rows of one tab into another stage, settings and all.
 *
 * <p>Goes through the tab itself instead of reading the rows' extras by hand. Every tab knows how
 * to store its rows with their lock actions, NBT and disguises, and how to drop a row so that
 * those extras stay attached to the right neighbours. So: store the tab, drop every row that was
 * not picked, store again, and the second snapshot holds exactly the picked entries in the
 * category's own format. That works the same for every list tab, an addon's included, without
 * this class knowing what any of them keep.
 *
 * <p>The tab is put back exactly as it was before this returns, whatever happens.
 */
final class EntryTransfer {

    record Outcome(StageEntry target, int added, int skipped) {}

    private EntryTransfer() {}

    /** Whether rows of this tab can be moved at all: its category has to be known by id. */
    static boolean supports(@Nullable CategoryTab tab) {
        return tab != null && LockCategories.byId(tab.categoryId()) != null;
    }

    /**
     * @param selected row indices of {@code tab} to copy
     * @return the target with the rows appended; rows the target already lists are skipped
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static Outcome copyInto(CategoryTab tab, SortedSet<Integer> selected, StageEntry target) {
        LockCategory category = LockCategories.byId(tab.categoryId());
        StageEntry snapshot = new StageEntry();
        tab.store(snapshot);
        try {
            tab.load(target);
            Set<String> alreadyThere = new HashSet<>(tab.entries());

            tab.load(snapshot);
            int skipped = 0;
            for (int i = tab.entries().size() - 1; i >= 0; i--) {
                boolean picked = selected.contains(i);
                if (picked && alreadyThere.contains(tab.entries().get(i))) skipped++;
                if (!picked || alreadyThere.contains(tab.entries().get(i))) tab.removeAt(i);
            }
            int added = tab.entries().size();
            StageEntry picked = new StageEntry();
            tab.store(picked);

            StageEntry merged = target.copy();
            List combined = new ArrayList(category.read(merged));
            combined.addAll(category.read(picked));
            category.write(merged, combined);
            return new Outcome(merged, added, skipped);
        } finally {
            tab.load(snapshot);
        }
    }
}
