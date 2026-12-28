package net.bananemdnsa.historystages.data.graph.look;

import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LookResolverTest {

    @Test
    void emptyConfigGivesTheDocumentedDefaults() {
        LookResolver.Resolved r = LookResolver.resolve(Map.of());
        assertEquals(BaseLook.DEFAULT, r.base());
        assertEquals(Look.HeaderLayout.LARGE, r.window().headerLayout());
        assertEquals(Look.HoverLines.HIGHLIGHT, r.view().hoverLines());
        assertEquals(Look.Progress.BAR, r.view().progress());
        assertEquals(Look.SidebarSort.NAME, r.view().sidebarSort());
        // Not there today, so off until a pack asks for it.
        assertEquals(Look.TooltipContent.OFF, r.view().tooltipContent());
        assertFalse(r.view().zoomButtons());
    }

    @Test
    void inheritedAreaValuesFollowTheBase() {
        LookResolver.Resolved r = LookResolver.resolve(Map.of(
                "look.base.accentColor", "#5FE0D0",
                "look.window.accentColor", "",
                "look.view.borderKind", "INHERIT",
                "look.base.borderKind", "VANILLA"));
        assertEquals(0x5FE0D0, r.window().accent());
        assertEquals(0x5FE0D0, r.window().headingColor());
        assertEquals(0x5FE0D0, r.window().buttonAccent());
        assertEquals(Look.BorderKind.VANILLA, r.view().borderKind());
    }

    @Test
    void anAreaOverrideSurvivesABaseChange() {
        LookResolver.Resolved r = LookResolver.resolve(Map.of(
                "look.base.accentColor", "#5FE0D0",
                "look.window.accentColor", "#FF0000"));
        assertEquals(0xFF0000, r.window().accent());
        assertEquals(0x5FE0D0, r.view().accent());
    }

    @Test
    void garbageFallsBackToDefaultsNotToInherit() {
        LookResolver.Resolved r = LookResolver.resolve(Map.of(
                "look.base.accentColor", "banana",
                "look.base.shadow", "INHERIT",
                "look.window.borderWidth", "-3",
                "look.view.vignette", "VERY"));
        assertEquals(0xFFCC00, r.base().accent());
        assertEquals(Look.ShadowKind.HARD, r.base().shadow());
        assertEquals(1, r.window().borderWidth());
        assertEquals(Look.Vignette.OFF, r.view().vignette());
    }

    @Test
    void anEmptyLabelColourMeansTheNodeStyleDecides() {
        assertEquals(-1, LookResolver.resolve(Map.of()).view().labelColor());
        assertEquals(0x123456,
                LookResolver.resolve(Map.of("look.view.labelColor", "#123456")).view().labelColor());
    }

    @Test
    void resolvedRecordsNeverCarryInherit() throws Exception {
        Map<String, String> all = new HashMap<>();
        for (String leaf : LookResolver.baseBackedLeaves()) {
            all.put(LookResolver.VIEW + leaf, "INHERIT");
            all.put(LookResolver.WINDOW + leaf, "");
        }
        LookResolver.Resolved r = LookResolver.resolve(all);
        for (Record rec : new Record[]{r.base(), r.view(), r.window()}) {
            for (RecordComponent c : rec.getClass().getRecordComponents()) {
                Object v = c.getAccessor().invoke(rec);
                if (v instanceof Enum<?> e) assertNotEquals("INHERIT", e.name(), c.getName());
            }
        }
    }

    @Test
    void inheritTextIsRecognised() {
        assertTrue(Look.isInherit(""));
        assertTrue(Look.isInherit(null));
        assertTrue(Look.isInherit("INHERIT"));
        assertFalse(Look.isInherit("#FFCC00"));
    }

    @Test
    void ownStateColoursAreACopy() {
        LookResolver.Resolved r = LookResolver.resolve(Map.of());
        int[] colors = r.window().ownStateColors();
        colors[0] = 0;
        assertEquals(0x44CC99, r.window().ownStateColors()[0]);
    }

    @Test
    void anUntouchedGraphViewKeepsTheOldChrome() {
        // Before the look editors labels had no shadow and the legend no drop shadow.
        LookResolver.Resolved r = LookResolver.resolve(new HashMap<>());
        assertFalse(r.view().labelShadow());
        assertEquals(Look.ShadowKind.NONE, r.view().shadow());
    }

    @Test
    void theLegendShadowCanStillFollowTheBase() {
        Map<String, String> values = new HashMap<>();
        values.put("look.view.shadow", "INHERIT");
        values.put("look.base.shadow", "SOFT");
        assertEquals(Look.ShadowKind.SOFT, LookResolver.resolve(values).view().shadow());
    }

    @Test
    void aSingleOwnStateColourIsReadWithoutCopyingTheArray() {
        WindowLook w = LookResolver.resolve(new HashMap<>()).window();
        assertEquals(0x44CC99, w.ownStateColor(0));
        assertEquals(0xFF5555, w.ownStateColor(3));
    }

    @Test
    void theStageWindowShowsSubtitleAndLargeCreatureUnlessToldOtherwise() {
        WindowLook def = LookResolver.resolve(Map.of()).window();
        assertTrue(def.showSubtitle());
        assertEquals(Look.CreatureSize.LARGE, def.creature());
        WindowLook own = LookResolver.resolve(Map.of(
                LookResolver.WINDOW + "showSubtitle", "false", LookResolver.WINDOW + "creature", "OFF")).window();
        assertFalse(own.showSubtitle());
        assertEquals(Look.CreatureSize.OFF, own.creature());
    }
}
