package net.bananemdnsa.historystages.client.editor.paste;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static net.bananemdnsa.historystages.client.editor.paste.IdListParser.Kind.ID;
import static net.bananemdnsa.historystages.client.editor.paste.IdListParser.Kind.MOD;
import static net.bananemdnsa.historystages.client.editor.paste.IdListParser.Kind.TAG;
import static org.junit.jupiter.api.Assertions.assertEquals;

class IdListParserTest {

    private static IdListParser.Token t(IdListParser.Kind kind, String value) {
        return new IdListParser.Token(kind, value);
    }

    @Test
    void readsAPlainListInOrder() {
        assertEquals(List.of(t(ID, "minecraft:iron_axe"), t(TAG, "c:ingots/iron"), t(MOD, "create")),
                IdListParser.parse("minecraft:iron_axe\n#c:ingots/iron\n@create"));
    }

    @Test
    void picksIdsOutOfACraftTweakerScriptAndIgnoresTheStageName() {
        String script = "ItemStages.addItemStage(\"iron_age\", <item:minecraft:iron_pickaxe>);\n"
                + "ItemStages.addItemStage(\"iron_age\", <tag:items:c:ingots/iron>);";
        assertEquals(List.of(t(ID, "minecraft:iron_pickaxe"), t(TAG, "c:ingots/iron")),
                IdListParser.parse(script));
    }

    @Test
    void picksIdsOutOfAKubeJsScript() {
        String script = "event.remove({ output: 'create:brass_ingot' }); Item.of('#minecraft:logs', 2)";
        assertEquals(List.of(t(ID, "create:brass_ingot"), t(TAG, "minecraft:logs")),
                IdListParser.parse(script));
    }

    @Test
    void listsARepeatOnce() {
        assertEquals(List.of(t(ID, "minecraft:stone")),
                IdListParser.parse("minecraft:stone, minecraft:stone minecraft:stone"));
    }

    @Test
    void dropsSentencePunctuationAtTheEnd() {
        assertEquals(List.of(t(ID, "minecraft:stone")), IdListParser.parse("Lock minecraft:stone."));
    }

    @Test
    void ignoresTimesUrlsAndEmails() {
        assertEquals(List.of(), IdListParser.parse("at 12:30, see https://example.com or a@b.de"));
    }

    @Test
    void doesNotSplitABracketIdIntoTwo() {
        assertEquals(Set.of(t(ID, "minecraft:stone")),
                Set.copyOf(IdListParser.parse("<item:minecraft:stone>")));
    }

    @Test
    void emptyTextGivesNothing() {
        assertEquals(List.of(), IdListParser.parse(""));
        assertEquals(List.of(), IdListParser.parse(null));
    }
}
