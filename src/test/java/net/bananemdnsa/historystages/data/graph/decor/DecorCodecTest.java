package net.bananemdnsa.historystages.data.graph.decor;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DecorCodecTest {

    private static DecorObject full() {
        return new DecorObject("d1", DecorObject.Kind.TEXT, 3.5, -2.25, 4.0, 1.5, 30.0, 0.75,
                DecorObject.Layer.ABOVE_LINES, "g:iron_age",
                new DecorVisibility(DecorVisibility.Type.FROM, "i:boss"),
                "", "&6Welcome", "#FFCC00", "#202020", "#000000", 0.4, 6, "");
    }

    @Test
    void everyFieldRoundTrips() {
        GraphDecorData.Snapshot snap = new GraphDecorData.Snapshot(List.of(full(),
                DecorObject.image("d2", 1, 2, 3, 4, "historystages:textures/graph/aura/fire.png"),
                DecorObject.icon("d3", DecorObject.Kind.ENTITY, 0, 0, 2, "minecraft:ender_dragon")));
        GraphDecorData.Snapshot back = GraphDecorData.fromJson(GraphDecorData.toJson(snap));
        assertEquals(snap, back);
    }

    @Test
    void anEmptyOrBrokenFileIsNoDecoration() {
        assertTrue(GraphDecorData.fromJson("").objects().isEmpty());
        assertTrue(GraphDecorData.fromJson("{not json").objects().isEmpty());
        assertTrue(GraphDecorData.fromJson("{}").objects().isEmpty());
    }

    @Test
    void anUnknownKindIsDroppedAndTheRestLoads() {
        String json = "{\"objects\":[{\"id\":\"a\",\"kind\":\"hologram\",\"x\":0,\"y\":0},"
                + "{\"id\":\"b\",\"kind\":\"image\",\"x\":1,\"y\":1,\"w\":2,\"h\":2,"
                + "\"texture\":\"minecraft:textures/block/stone.png\"}]}";
        List<DecorObject> objects = GraphDecorData.fromJson(json).objects();
        assertEquals(1, objects.size());
        assertEquals("b", objects.get(0).id());
    }

    @Test
    void missingOptionalFieldsTakeTheDefaults() {
        String json = "{\"objects\":[{\"id\":\"b\",\"kind\":\"image\",\"x\":1,\"y\":1,\"w\":2,\"h\":2,"
                + "\"texture\":\"minecraft:textures/block/stone.png\"}]}";
        DecorObject o = GraphDecorData.fromJson(json).objects().get(0);
        assertEquals(0.0, o.rotation());
        assertEquals(1.0, o.opacity());
        assertEquals(DecorObject.Layer.BELOW_LINES, o.layer());
        assertNull(o.pin());
        assertEquals(DecorVisibility.ALWAYS, o.visibility());
    }

    @Test
    void theLargestLegalFileFitsThePacketLimit() {
        String longText = "x".repeat(DecorValidator.MAX_TEXT);
        String path = "somepack:textures/" + "p".repeat(200) + ".png";
        java.util.ArrayList<DecorObject> objects = new java.util.ArrayList<>();
        for (int i = 0; i < DecorValidator.MAX_OBJECTS; i++) {
            objects.add(new DecorObject("object-" + i, DecorObject.Kind.TEXT, -99999.5, -99999.5, 99, 99,
                    359.5, 0.5, DecorObject.Layer.ABOVE_LINES, "g:" + "s".repeat(60),
                    new DecorVisibility(DecorVisibility.Type.UNTIL, "i:" + "t".repeat(60)),
                    path, longText, "#FFFFFF", "#FFFFFF", "#FFFFFF", 0.5, 32, "minecraft:" + "e".repeat(40),
                    new DecorObject.Extra(true, true, 375, DecorObject.Align.CENTER, -175, 375)));
        }
        String json = GraphDecorData.toCompactJson(new GraphDecorData.Snapshot(objects));
        assertTrue(json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= GraphDecorData.MAX_JSON_BYTES,
                "size " + json.length());
    }

    @Test
    void aFullMapOfApostrophesStillFitsThePacket() {
        java.util.List<DecorObject> all = new java.util.ArrayList<>();
        for (int i = 0; i < DecorValidator.MAX_OBJECTS; i++) {
            all.add(DecorObject.text("d" + i, 0, 0, 4, 2, "'".repeat(DecorValidator.MAX_TEXT)));
        }
        String json = GraphDecorData.toCompactJson(new GraphDecorData.Snapshot(all));
        assertTrue(json.length() <= GraphDecorData.MAX_JSON_BYTES, "was " + json.length());
    }
}
