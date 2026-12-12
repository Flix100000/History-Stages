package net.bananemdnsa.historystages.client.editor.check;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The editor's soft warnings about how stages relate, kept free of Minecraft so they can be
 * tested on their own. Nothing here blocks a save: a pack author may mean every one of these.
 */
public final class StageConflicts {

    private StageConflicts() {}

    /**
     * Every stage that needs {@code self} first, directly or through other stages. A lock held by
     * one of these is still in place when {@code self} is being worked on.
     *
     * @param requires for each stage, the stages its dependencies name
     */
    public static Set<String> stagesAfter(String self, Map<String, ? extends Collection<String>> requires) {
        Set<String> after = new LinkedHashSet<>();
        Deque<String> todo = new ArrayDeque<>();
        todo.add(self);
        while (!todo.isEmpty()) {
            String current = todo.poll();
            for (Map.Entry<String, ? extends Collection<String>> e : requires.entrySet()) {
                if (e.getKey().equals(self) || after.contains(e.getKey())) continue;
                if (e.getValue().contains(current)) {
                    after.add(e.getKey());
                    todo.add(e.getKey());
                }
            }
        }
        return after;
    }

    /**
     * Of the stages that lock a required item, the ones that make it unobtainable while
     * {@code self} is still locked: {@code self} itself and anything that comes after it.
     */
    public static List<String> deadEndBlockers(String self, Collection<String> gating, Set<String> after) {
        List<String> out = new ArrayList<>();
        for (String stage : gating) {
            if ((stage.equals(self) || after.contains(stage)) && !out.contains(stage)) out.add(stage);
        }
        return out;
    }

    /**
     * For a tag requirement: dead only if every member is blocked, since any one of them counts.
     * An empty tag is left alone; that is a different problem and not this warning's to report.
     *
     * @return the blockers across all members, or an empty list when some member is obtainable
     */
    public static List<String> tagDeadEndBlockers(List<List<String>> blockersPerMember) {
        if (blockersPerMember.isEmpty()) return List.of();
        List<String> all = new ArrayList<>();
        for (List<String> member : blockersPerMember) {
            if (member.isEmpty()) return List.of();
            for (String s : member) if (!all.contains(s)) all.add(s);
        }
        return all;
    }

    /**
     * Other stages that list the same id in the same category. Two interchangeable stages
     * sharing an id are an OR group on purpose, so that pair is not reported.
     */
    public static List<String> alsoLockedIn(String self, boolean selfInterchangeable, String id,
                                            Map<String, ? extends Collection<String>> idsByStage,
                                            Predicate<String> interchangeable) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, ? extends Collection<String>> e : idsByStage.entrySet()) {
            String other = e.getKey();
            if (other.equals(self) || !e.getValue().contains(id)) continue;
            if (selfInterchangeable && interchangeable.test(other)) continue;
            out.add(other);
        }
        return out;
    }
}
