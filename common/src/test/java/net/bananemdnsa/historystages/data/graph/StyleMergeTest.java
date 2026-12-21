package net.bananemdnsa.historystages.data.graph;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StyleMergeTest {

    private static ResolvedStyle base() {
        return new ResolvedStyle("ROUNDED", 1.0, 4, 0x44CC99, 2, 0x2E8B62, 0.35,
                "DISPLAY_NAME", 0xDDDDDD, true, ResolvedStyle.Extras.DEFAULT);
    }

    @Test
    void extrasDefaultsMatchTheSpec() {
        assertEquals(new ResolvedStyle.Extras(1.0, "", 2.0, 1.0, false, false, -1, 30.0, 0.0, 1.0, false),
                ResolvedStyle.Extras.DEFAULT);
    }

    @Test
    void showcaseFieldsAreLayeredLikeTheOthers() {
        StageStyle override = new StageStyle();
        override.iconSize = 2.5;
        override.auraSpin = true;
        override.tooltipBorder = "#C03030";

        ResolvedStyle.Extras e = ResolvedStyle.merge(base(), override).extras();

        assertEquals(new ResolvedStyle.Extras(2.5, "", 2.0, 1.0, true, false, 0xC03030, 30.0, 0.0, 1.0, false), e);
    }

    @Test
    void extrasParseReadsLeavesByNameAndKeepsDefaultsForGarbage() {
        java.util.Map<String, String> values = java.util.Map.of(
                "iconSize", "2", "aura", "historystages:textures/graph/aura/fire.png",
                "auraSpin", "true", "entityZoom", "not a number", "tooltipBorder", "");

        ResolvedStyle.Extras e = ResolvedStyle.Extras.parse(values::get);

        assertEquals(new ResolvedStyle.Extras(2.0, "historystages:textures/graph/aura/fire.png", 2.0, 1.0,
                true, false, -1, 30.0, 0.0, 1.0, false), e);
    }

    @Test
    void anUnparseableTooltipBorderKeepsTheHouseStyle() {
        StageStyle override = new StageStyle();
        override.tooltipBorder = "red";

        assertEquals(-1, ResolvedStyle.merge(base(), override).extras().tooltipBorder());
    }

    @Test
    void emptyOverrideChangesNothing() {
        assertEquals(base(), ResolvedStyle.merge(base(), new StageStyle()));
    }

    @Test
    void nullOverrideChangesNothing() {
        assertEquals(base(), ResolvedStyle.merge(base(), null));
    }

    @Test
    void onlySuppliedFieldsAreOverridden() {
        StageStyle override = new StageStyle();
        override.border = "#C04040";

        ResolvedStyle merged = ResolvedStyle.merge(base(), override);

        assertEquals(0xC04040, merged.border());
        assertEquals(base().fill(), merged.fill(), "an untouched field must survive");
        assertEquals(base().size(), merged.size());
    }

    @Test
    void shapeIsCaseInsensitive() {
        StageStyle override = new StageStyle();
        override.shape = "hexagon";

        assertEquals("HEXAGON", ResolvedStyle.merge(base(), override).shape());
    }

    @Test
    void colorParsesWithAndWithoutHash() {
        assertEquals(0xC04040, ResolvedStyle.parseColor("#c04040", 0));
        assertEquals(0xC04040, ResolvedStyle.parseColor("C04040", 0));
    }

    @Test
    void garbageColorFallsBackInsteadOfThrowing() {
        assertEquals(0x123456, ResolvedStyle.parseColor("not a colour", 0x123456));
        assertEquals(0x123456, ResolvedStyle.parseColor(null, 0x123456));
    }

    @Test
    void falseIsAnOverrideNotAnAbsence() {
        StageStyle override = new StageStyle();
        override.checkmark = false;

        assertFalse(ResolvedStyle.merge(base(), override).checkmark(),
                "Boolean.FALSE must override a true base — this is why the field is boxed");
    }

    private static ResolvedStyle withOpacity(double opacity) {
        return new ResolvedStyle("ROUNDED", 1.0, 4, 0x44CC99, 2, 0x2E8B62, opacity,
                "DISPLAY_NAME", 0xDDDDDD, true, ResolvedStyle.Extras.DEFAULT);
    }

    @Test
    void fillArgbAppliesOpacity() {
        assertEquals(0xFF2E8B62, withOpacity(1.0).fillArgb());
        assertEquals(0x802E8B62, withOpacity(0.5019608).fillArgb());
    }

    @Test
    void fillArgbNeverProducesZeroAlpha() {
        // The blit path reads a zero alpha byte as "no alpha given" and draws the node opaque,
        // so a fully transparent fill would come out solid — the exact opposite of the setting.
        assertEquals(0x012E8B62, withOpacity(0.0).fillArgb());
    }

    @Test
    void fillArgbClampsOutOfRangeOpacity() {
        assertEquals(0xFF2E8B62, withOpacity(4.0).fillArgb());
        assertEquals(0x012E8B62, withOpacity(-1.0).fillArgb());
    }
}
