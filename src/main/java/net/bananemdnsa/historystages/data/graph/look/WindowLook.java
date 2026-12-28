package net.bananemdnsa.historystages.data.graph.look;

/**
 * How the stage window looks, with the base style already folded in.
 *
 * @param texture         resource path of the background texture, as stored
 * @param ownStateColors  UNLOCKED, REACHABLE, LOCKED, BLOCKED; used when {@code stateColors} is
 *                        {@link Look.StateColors#OWN}. The accessor hands out a copy.
 */
public record WindowLook(
        // frame
        Look.WindowBackground background, int boxColor, String texture, int textureDarken,
        Look.TileScale tileScale, int opacity, Look.BorderKind borderKind, int borderColor,
        int borderWidth, Look.Corners corners, Look.AccentEdge accentEdge, int accent,
        Look.ShadowKind shadow,
        // header
        Look.HeaderLayout headerLayout, Look.IconTile iconTile, Look.Align tilePosition,
        Look.CreatureSize creature, boolean showSubtitle,
        Look.HeaderBackground headerBackground, Look.StateStyle stateStyle, boolean showStageId,
        Look.TitleSize titleSize, int titleColor,
        // text
        int textColor, int headingColor, int dimColor, Look.HeadingKind headingKind,
        Look.Align headingAlign, boolean counters, Look.Description description,
        // entries
        Look.StageEntries stageEntries, Look.StateMarker stateMarker, Look.ItemEntries itemEntries,
        Look.SlotStyle slotStyle, Look.Spacing spacing, Look.StateColors stateColors,
        int[] ownStateColors,
        // button
        Look.ButtonKind buttonKind, Look.ButtonPosition buttonPosition, int buttonColor,
        int buttonAccent) {

    public WindowLook {
        ownStateColors = ownStateColors.clone();
    }

    /** One own state colour by {@code NodeState} ordinal; drawing code calls this per entry. */
    public int ownStateColor(int index) {
        return ownStateColors[index];
    }

    @Override
    public int[] ownStateColors() {
        return ownStateColors.clone();
    }
}
