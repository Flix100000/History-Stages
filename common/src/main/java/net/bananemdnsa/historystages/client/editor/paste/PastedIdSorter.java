package net.bananemdnsa.historystages.client.editor.paste;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;

/**
 * Decides which tab each pasted id belongs to. Only items, item tags and mods for now: a name
 * like {@code minecraft:water} is a fluid and a block at once, and guessing the tab there would
 * lock something the author did not mean.
 *
 * <p>The registry questions come in as predicates, so this stays testable without a game.
 */
public final class PastedIdSorter {

    /** What the stage already holds, per tab, so repeats are skipped rather than added twice. */
    public record Existing(Collection<String> items, Collection<String> tags, Collection<String> mods) {}

    public record Lookup(Predicate<String> isItem, Predicate<String> isItemTag, Predicate<String> isMod) {}

    /**
     * @param unknown tokens as the author wrote them ({@code #ns:path}, {@code @mod}, {@code ns:path})
     * @param alreadyPresent the same, for entries the stage holds already
     */
    public record Result(List<String> items, List<String> tags, List<String> mods,
                         List<String> unknown, List<String> alreadyPresent) {
        public int addable() {
            return items.size() + tags.size() + mods.size();
        }
    }

    private PastedIdSorter() {}

    public static Result sort(List<IdListParser.Token> tokens, Lookup lookup, Existing existing) {
        List<String> items = new ArrayList<>();
        List<String> tags = new ArrayList<>();
        List<String> mods = new ArrayList<>();
        List<String> unknown = new ArrayList<>();
        List<String> present = new ArrayList<>();

        for (IdListParser.Token token : tokens) {
            String v = token.value();
            switch (token.kind()) {
                case ID -> place(v, v, lookup.isItem(), existing.items(), items, unknown, present);
                case TAG -> place(v, "#" + v, lookup.isItemTag(), existing.tags(), tags, unknown, present);
                case MOD -> place(v, "@" + v, lookup.isMod(), existing.mods(), mods, unknown, present);
            }
        }
        return new Result(items, tags, mods, unknown, present);
    }

    private static void place(String value, String shown, Predicate<String> exists,
                              Collection<String> already, List<String> target,
                              List<String> unknown, List<String> present) {
        if (!exists.test(value)) unknown.add(shown);
        else if (already.contains(value)) present.add(shown);
        else target.add(value);
    }
}
