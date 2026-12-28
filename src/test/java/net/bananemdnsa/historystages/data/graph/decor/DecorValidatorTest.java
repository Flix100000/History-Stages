package net.bananemdnsa.historystages.data.graph.decor;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DecorValidatorTest {

    private static DecorObject image(String id) {
        return DecorObject.image(id, 0, 0, 2, 2, "minecraft:textures/block/stone.png");
    }

    @Test
    void aValidObjectPassesUnchanged() {
        DecorObject o = image("a");
        assertEquals(List.of(o), DecorValidator.sanitize(List.of(o)));
    }

    @Test
    void nonFiniteOrHugeNumbersAreDropped() {
        assertTrue(DecorValidator.sanitize(List.of(image("a").withPos(Double.NaN, 0))).isEmpty());
        assertTrue(DecorValidator.sanitize(List.of(image("a").withPos(0, 1e9))).isEmpty());
        assertTrue(DecorValidator.sanitize(List.of(image("a").withSize(0, 2))).isEmpty());
        assertTrue(DecorValidator.sanitize(List.of(image("a").withSize(2, 101))).isEmpty());
    }

    @Test
    void aTexturePathOutOfThePackIsDropped() {
        assertTrue(DecorValidator.sanitize(List.of(
                DecorObject.image("a", 0, 0, 2, 2, "minecraft:textures/../../secret.png"))).isEmpty());
    }

    @Test
    void anIconNeedsANamespacedId() {
        assertTrue(DecorValidator.sanitize(List.of(
                DecorObject.icon("a", DecorObject.Kind.ITEM, 0, 0, 1, "not an id"))).isEmpty());
        assertEquals(1, DecorValidator.sanitize(List.of(
                DecorObject.icon("a", DecorObject.Kind.ITEM, 0, 0, 1, "minecraft:diamond"))).size());
    }

    @Test
    void tooLongTextAndBadColoursAreDropped() {
        DecorObject text = DecorObject.text("a", 0, 0, 4, 2, "hi");
        assertEquals(1, DecorValidator.sanitize(List.of(text)).size());
        assertTrue(DecorValidator.sanitize(List.of(DecorObject.text("a", 0, 0, 4, 2,
                "x".repeat(DecorValidator.MAX_TEXT + 1)))).isEmpty());
        assertTrue(DecorValidator.sanitize(List.of(text.withColors("red", "", "#000000", 0.5))).isEmpty());
    }

    @Test
    void badStageKeysInPinOrConditionAreDropped() {
        assertTrue(DecorValidator.sanitize(List.of(image("a").withPin("stone_age"))).isEmpty());
        assertTrue(DecorValidator.sanitize(List.of(image("a").withVisibility(
                new DecorVisibility(DecorVisibility.Type.FROM, "g:../x")))).isEmpty());
        assertEquals(1, DecorValidator.sanitize(List.of(image("a").withPin("g:stone_age")
                .withVisibility(new DecorVisibility(DecorVisibility.Type.UNTIL, "i:boss")))).size());
    }

    @Test
    void aDuplicateIdKeepsTheFirst() {
        DecorObject first = image("a");
        DecorObject second = image("a").withPos(5, 5);
        assertEquals(List.of(first), DecorValidator.sanitize(List.of(first, second)));
    }

    @Test
    void moreThanTheLimitIsCutToTheLimit() {
        List<DecorObject> many = new ArrayList<>();
        for (int i = 0; i <= DecorValidator.MAX_OBJECTS; i++) many.add(image("o" + i));
        assertEquals(DecorValidator.MAX_OBJECTS, DecorValidator.sanitize(many).size());
    }

    @Test
    void rotationIsWrappedAndOpacityKeptInRange() {
        DecorObject o = DecorValidator.sanitize(List.of(image("a").withRotation(370))).get(0);
        assertEquals(10.0, o.rotation(), 1e-9);
        assertEquals(350.0, DecorValidator.sanitize(List.of(image("a").withRotation(-10))).get(0).rotation(), 1e-9);
        assertTrue(DecorValidator.sanitize(List.of(image("a").withOpacity(1.5))).isEmpty());
    }

    @Test
    void sloppyHandWrittenColoursAreStoredInTheOneFormTheRestReads() {
        DecorObject text = DecorObject.text("a", 0, 0, 4, 2, "hi").withColors(" #ff0000 ", "00FF00", "0000ff", 0.5);
        DecorObject out = DecorValidator.sanitize(List.of(text)).get(0);
        assertEquals("#FF0000", out.textColor());
        assertEquals("#00FF00", out.frameColor());
        assertEquals("#0000FF", out.backColor());
    }

    @Test
    void noFrameColourStaysNone() {
        DecorObject text = DecorObject.text("a", 0, 0, 4, 2, "hi");
        assertEquals("", DecorValidator.sanitize(List.of(text)).get(0).frameColor());
    }
}
