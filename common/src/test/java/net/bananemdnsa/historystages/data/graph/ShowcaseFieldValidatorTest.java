package net.bananemdnsa.historystages.data.graph;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShowcaseFieldValidatorTest {

    @Test
    void aSubtitleUpToTheLimitPasses() {
        assertEquals("&oInterlude Boss!", ShowcaseFieldValidator.subtitle("&oInterlude Boss!"));
        assertEquals("x".repeat(256), ShowcaseFieldValidator.subtitle("x".repeat(256)));
    }

    @Test
    void aSubtitleOverTheLimitIsRefused() {
        assertNull(ShowcaseFieldValidator.subtitle("x".repeat(257)));
    }

    @Test
    void blankMeansClearNotRefuse() {
        assertEquals("", ShowcaseFieldValidator.subtitle("   "));
        assertEquals("", ShowcaseFieldValidator.subtitle(null));
        assertEquals("", ShowcaseFieldValidator.entityIcon(""));
    }

    @Test
    void entityIdsMustBeResourceLocations() {
        assertEquals("minecraft:wither", ShowcaseFieldValidator.entityIcon(" minecraft:wither "));
        assertEquals("cataclysm:ender_guardian", ShowcaseFieldValidator.entityIcon("cataclysm:ender_guardian"));
        assertNull(ShowcaseFieldValidator.entityIcon("Bad Id"));
        assertNull(ShowcaseFieldValidator.entityIcon("../../x"));
        assertNull(ShowcaseFieldValidator.entityIcon("a:b:c"));
    }
}
