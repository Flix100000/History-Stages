package net.bananemdnsa.historystages.data.graph.decor;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DecorExtraTest {

    private static DecorObject roundTrip(DecorObject o) {
        return GraphDecorData.fromJson(GraphDecorData.toJson(new GraphDecorData.Snapshot(List.of(o)))).objects().get(0);
    }

    @Test
    void theNewSettingsRoundTrip() {
        DecorObject text = DecorObject.text("a", 0, 0, 4, 2, "Hi").withLocked(true).withTextSize(150)
                .withAlign(DecorObject.Align.RIGHT);
        DecorObject cow = DecorObject.icon("b", DecorObject.Kind.ENTITY, 0, 0, 2, "minecraft:cow").withYaw(-90).withZoom(250);
        DecorObject image = DecorObject.image("c", 0, 0, 4, 2, "a:textures/b.png").withFreeSize(true);
        assertEquals(text, roundTrip(text));
        assertEquals(cow, roundTrip(cow));
        assertEquals(image, roundTrip(image));
    }

    @Test
    void defaultsStayOutOfTheFile() {
        String json = GraphDecorData.toJson(new GraphDecorData.Snapshot(List.of(
                DecorObject.text("a", 0, 0, 4, 2, "Hi"),
                DecorObject.image("c", 0, 0, 4, 2, "a:textures/b.png"),
                DecorObject.icon("b", DecorObject.Kind.ENTITY, 0, 0, 2, "minecraft:cow"))));
        for (String key : List.of("locked", "freeSize", "textSize", "align", "yaw", "zoom")) {
            assertFalse(json.contains('"' + key + '"'), key);
        }
    }

    @Test
    void valuesOutOfRangeAreDropped() {
        DecorObject text = DecorObject.text("a", 0, 0, 4, 2, "Hi");
        DecorObject cow = DecorObject.icon("b", DecorObject.Kind.ENTITY, 0, 0, 2, "minecraft:cow");
        assertEquals(0, DecorValidator.sanitize(List.of(text.withTextSize(20))).size());
        assertEquals(0, DecorValidator.sanitize(List.of(text.withTextSize(900))).size());
        assertEquals(0, DecorValidator.sanitize(List.of(cow.withZoom(0))).size());
        assertEquals(0, DecorValidator.sanitize(List.of(cow.withYaw(400))).size());
        assertEquals(2, DecorValidator.sanitize(List.of(text.withTextSize(400), cow.withYaw(-180).withZoom(25))).size());
    }

    @Test
    void anUnknownAlignmentIsReadAsLeft() {
        String json = "{\"objects\":[{\"id\":\"a\",\"kind\":\"text\",\"x\":1,\"y\":1,\"text\":\"x\",\"align\":\"diagonal\"}]}";
        assertEquals(DecorObject.Align.LEFT, GraphDecorData.fromJson(json).objects().get(0).extra().align());
    }

    @Test
    void otherChangesKeepTheNewSettings() {
        DecorObject o = DecorObject.text("a", 0, 0, 4, 2, "Hi").withLocked(true).withTextSize(150);
        DecorObject changed = o.withPos(1, 1).withSize(2, 2).withRotation(5).withOpacity(0.5).withPin("g:x")
                .withText("y").withPadding(2).withColors("#111111", "", "#222222", 0.1).withId("z")
                .withLayer(DecorObject.Layer.ABOVE_LINES).withVisibility(DecorVisibility.ALWAYS).withTexture("").withIconId("");
        assertEquals(o.extra(), changed.extra());
    }

    @Test
    void theNeededHeightShowsEveryLine() {
        for (int lines = 1; lines < 12; lines++) {
            for (float lineH : new float[]{4.5f, 9f, 11.25f, 36f}) {
                for (int pad : new int[]{0, 4, 32}) {
                    int needed = DecorText.neededPx(lines, pad, lineH);
                    assertTrue(DecorText.rows(needed, pad, lineH) >= lines, lines + " " + lineH + " " + pad);
                }
            }
        }
        assertEquals(0, DecorText.rows(5, 4, 9f));
    }
}
