package net.bananemdnsa.historystages.client.editor;

import java.util.List;

/** Which entry of a list is selected after entries were added or removed around it. */
final class GroupSelection {

    private GroupSelection() {}

    /**
     * The index {@code selected} has now. If it is gone, the entry that took its place, or the
     * last one. Compared by identity: a fresh copy equals its original but is not the one open.
     */
    static int after(List<?> items, Object selected, int previousIndex) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i) == selected) return i;
        }
        return Math.max(0, Math.min(previousIndex, items.size() - 1));
    }
}
