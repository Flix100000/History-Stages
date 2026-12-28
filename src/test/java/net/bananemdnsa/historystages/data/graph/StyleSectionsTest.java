package net.bananemdnsa.historystages.data.graph;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class StyleSectionsTest {

    @Test
    void groupsEveryLeafInTheMockupsOrder() {
        Map<String, List<String>> sections = StyleSections.group(StageStyleFields.LEAVES);

        assertEquals(List.of("shape", "label", "icon", "aura", "tooltip", "creature"), List.copyOf(sections.keySet()));
        assertEquals(List.of("shape", "size", "cornerRadius", "border", "borderWidth", "fill", "fillOpacity", "checkmark"),
                sections.get("shape"), "the badge belongs to the node's look, even though graph.toml lists it last");
        assertEquals(List.of("label", "labelColor"), sections.get("label"));
        assertEquals(List.of("iconSize"), sections.get("icon"));
        assertEquals(List.of("aura", "auraSize", "auraOpacity", "auraSpin", "auraPulse"), sections.get("aura"));
        assertEquals(List.of("tooltipBorder"), sections.get("tooltip"));
        assertEquals(List.of("entityYaw", "entityPitch", "entityZoom", "entityAlive"), sections.get("creature"));
    }

    @Test
    void emptySectionsAreLeftOut() {
        Map<String, List<String>> sections = StyleSections.group(List.of("fill", "aura"));
        assertEquals(List.of("shape", "aura"), List.copyOf(sections.keySet()));
    }

    @Test
    void anUnknownLeafStillShowsUpRatherThanVanishing() {
        Map<String, List<String>> sections = StyleSections.group(List.of("fill", "somethingNew"));
        assertEquals(List.of("somethingNew"), sections.get("other"));
    }
}
