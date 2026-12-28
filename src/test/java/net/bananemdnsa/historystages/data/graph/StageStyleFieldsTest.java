package net.bananemdnsa.historystages.data.graph;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StageStyleFieldsTest {

    @Test
    void everyLeafRoundTrips() {
        StageStyle style = new StageStyle();
        for (String leaf : StageStyleFields.LEAVES) {
            String written = switch (leaf) {
                case "shape" -> "HEXAGON";
                case "label" -> "ID";
                case "border", "fill", "labelColor" -> "#C04040";
                case "size", "fillOpacity" -> "1.5";
                case "checkmark", "auraSpin", "auraPulse", "entityAlive" -> "true";
                case "iconSize", "auraSize", "auraOpacity", "entityYaw", "entityPitch", "entityZoom" -> "2.5";
                case "aura" -> "historystages:textures/graph/aura/fire.png";
                case "tooltipBorder" -> "#C03030";
                default -> "3";
            };
            StageStyleFields.set(style, leaf, written);
            assertEquals(written, StageStyleFields.get(style, leaf), "leaf " + leaf);
        }
    }

    @Test
    void showcaseLeavesFollowCheckmarkInOrder() {
        java.util.List<String> leaves = StageStyleFields.LEAVES;
        int at = leaves.indexOf("checkmark");
        assertEquals(java.util.List.of("iconSize", "aura", "auraSize", "auraOpacity", "auraSpin",
                        "auraPulse", "tooltipBorder", "entityYaw", "entityPitch", "entityZoom", "entityAlive"),
                leaves.subList(at + 1, leaves.size()));
    }

    @Test
    void clearingALeafPutsItBackToInherit() {
        StageStyle style = new StageStyle();
        StageStyleFields.set(style, "size", "1.5");
        StageStyleFields.set(style, "size", null);

        assertNull(style.size);
        assertNull(StageStyleFields.get(style, "size"));
        assertTrue(style.isEmpty());
    }

    @Test
    void unparseableNumbersClearTheFieldInsteadOfThrowing() {
        StageStyle style = new StageStyle();
        StageStyleFields.set(style, "size", "not a number");

        assertNull(style.size, "a half-typed value must not become a crash");
    }

    @Test
    void unknownLeafIsIgnored() {
        StageStyle style = new StageStyle();
        StageStyleFields.set(style, "nonsense", "1");
        assertTrue(style.isEmpty());
        assertNull(StageStyleFields.get(style, "nonsense"));
    }

    @Test
    void leavesCoverEveryFieldOfStageStyle() {
        // Guards against a field added to StageStyle that nothing here knows about: such a field
        // would be silently uneditable and silently unvalidated.
        java.util.Set<String> fields = new java.util.HashSet<>();
        for (java.lang.reflect.Field f : StageStyle.class.getFields()) {
            if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) fields.add(f.getName());
        }
        assertEquals(fields, new java.util.HashSet<>(StageStyleFields.LEAVES));
    }
}
