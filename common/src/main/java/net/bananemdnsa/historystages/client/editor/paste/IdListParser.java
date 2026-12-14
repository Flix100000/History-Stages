package net.bananemdnsa.historystages.client.editor.paste;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Picks the ids out of whatever a pack maker pastes: a plain list, a KubeJS script, a
 * CraftTweaker/GameStages script with {@code <item:...>} brackets. Everything that is not an id
 * is ignored, so the stage name in {@code addItemStage("iron", ...)} never turns into an entry.
 *
 * <p>Pure on purpose: no registry, no Minecraft. Whether an id actually exists is the
 * classifier's question.
 */
public final class IdListParser {

    public enum Kind { ID, TAG, MOD }

    public record Token(Kind kind, String value) {}

    // A namespace starts with a letter so that "12:30" in a comment is not taken for an id.
    private static final String NS = "[a-z_][a-z0-9_.-]*";
    private static final String PATH = "[a-z0-9_][a-z0-9_./-]*";
    private static final String RL = NS + ":" + PATH;

    // Order matters: the bracket forms have to win before the bare id sees "item:minecraft".
    private static final Pattern TOKEN = Pattern.compile(
            "<item:(" + RL + ")>"
                    + "|<tag:(?:items?|blocks?):(" + RL + ")>"
                    + "|(?<![\\w@#:/.-])#(" + RL + ")"
                    + "|(?<![\\w@#:/.-])@(" + NS + ")"
                    + "|(?<![\\w@#:/.-])(" + RL + ")");

    private IdListParser() {}

    /** Tokens in the order they first appear, each one once. */
    public static List<Token> parse(String text) {
        Set<Token> seen = new LinkedHashSet<>();
        if (text == null || text.isEmpty()) return List.of();
        Matcher m = TOKEN.matcher(text);
        while (m.find()) {
            if (m.group(1) != null) seen.add(new Token(Kind.ID, trim(m.group(1))));
            else if (m.group(2) != null) seen.add(new Token(Kind.TAG, trim(m.group(2))));
            else if (m.group(3) != null) seen.add(new Token(Kind.TAG, trim(m.group(3))));
            else if (m.group(4) != null) seen.add(new Token(Kind.MOD, trim(m.group(4))));
            else if (m.group(5) != null) seen.add(new Token(Kind.ID, trim(m.group(5))));
        }
        return new ArrayList<>(seen);
    }

    /** "minecraft:stone." at the end of a sentence means minecraft:stone. */
    private static String trim(String id) {
        int end = id.length();
        while (end > 0 && ".-/".indexOf(id.charAt(end - 1)) >= 0) end--;
        return id.substring(0, end);
    }
}
