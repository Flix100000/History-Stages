package net.bananemdnsa.historystages.data;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class StageEntryScrollColorTest {

    @Test
    void anUnsetColourStaysOutOfTheJson() {
        assertFalse(new StageEntry().toJson().contains("scroll_color"));
    }

    @Test
    void aSetColourIsWrittenAndCopied() {
        StageEntry entry = new StageEntry();
        entry.setScrollColor("#C04040");
        JsonObject json = JsonParser.parseString(entry.toJson()).getAsJsonObject();
        assertEquals("#C04040", json.get("scroll_color").getAsString());
        assertEquals("#C04040", entry.copy().getScrollColor());
    }

    @Test
    void clearingTheColourRemovesItAgain() {
        StageEntry entry = new StageEntry();
        entry.setScrollColor("#C04040");
        entry.setScrollColor("");
        assertEquals("", entry.getScrollColor());
        assertFalse(entry.toJson().contains("scroll_color"));
    }
}
