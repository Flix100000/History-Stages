package net.bananemdnsa.historystages.data.graph.look;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LookEntryBindingTest {

    @Test
    void anEmptyAreaColourShowsTheBaseValueAsInherited() {
        LookEntryBinding.Row row = LookEntryBinding.display("", "#5FE0D0", true);
        assertEquals("#5FE0D0", row.shown());
        assertTrue(row.inherited());
    }

    @Test
    void anInheritEnumShowsTheBaseValue() {
        LookEntryBinding.Row row = LookEntryBinding.display("INHERIT", "VANILLA", true);
        assertEquals("VANILLA", row.shown());
        assertTrue(row.inherited());
    }

    @Test
    void anOverrideShowsItselfAndIsNotInherited() {
        LookEntryBinding.Row row = LookEntryBinding.display("#FF0000", "#5FE0D0", true);
        assertEquals("#FF0000", row.shown());
        assertFalse(row.inherited());
    }

    @Test
    void aBaseKeyIsNeverInherited() {
        assertFalse(LookEntryBinding.display("#FFCC00", "#FFCC00", false).inherited());
        assertFalse(LookEntryBinding.display("", "#FFCC00", false).inherited());
    }

    @Test
    void storingAnInheritedEnumWritesInherit() {
        assertEquals("INHERIT", LookEntryBinding.store("LINE", true, true));
    }

    @Test
    void storingAnInheritedColourWritesEmpty() {
        assertEquals("", LookEntryBinding.store("#5FE0D0", true, false));
    }

    @Test
    void storingAnOverrideWritesTheValue() {
        assertEquals("#FF0000", LookEntryBinding.store("#FF0000", false, false));
        assertEquals("NONE", LookEntryBinding.store("NONE", false, true));
    }
}
