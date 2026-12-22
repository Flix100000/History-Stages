package net.bananemdnsa.historystages.data.graph.decor;

/**
 * One picture, text box or icon on the stage map.
 *
 * <p>Positions and sizes are in grid cells, the unit the layout uses, so decoration keeps its
 * place against the stages at any zoom. A pinned object stores its position as an offset from
 * the stage it is pinned to. Fields a kind does not use stay at their defaults.
 *
 * @param rotation   degrees clockwise, 0 to below 360
 * @param opacity    0 to 1
 * @param pin        graph key of the stage it moves with, or null
 * @param iconId     item or entity id for the two icon kinds
 */
public record DecorObject(String id, Kind kind, double x, double y, double w, double h,
                          double rotation, double opacity, Layer layer, String pin,
                          DecorVisibility visibility, String texture, String text,
                          String textColor, String frameColor, String backColor, double backOpacity,
                          int padding, String iconId) {

    public enum Kind { IMAGE, TEXT, ITEM, ENTITY }

    /** Both layers sit under the stages; they differ only in whether the lines cross them. */
    public enum Layer { BELOW_LINES, ABOVE_LINES }

    public static final String DEFAULT_TEXT_COLOR = "#FFFFFF";
    public static final String DEFAULT_BACK_COLOR = "#000000";
    public static final double DEFAULT_BACK_OPACITY = 0.5;
    public static final int DEFAULT_PADDING = 4;

    private static DecorObject base(String id, Kind kind, double x, double y, double w, double h) {
        return new DecorObject(id, kind, x, y, w, h, 0.0, 1.0, Layer.BELOW_LINES, null, DecorVisibility.ALWAYS,
                "", "", DEFAULT_TEXT_COLOR, "", DEFAULT_BACK_COLOR, DEFAULT_BACK_OPACITY, DEFAULT_PADDING, "");
    }

    public static DecorObject image(String id, double x, double y, double w, double h, String texture) {
        return base(id, Kind.IMAGE, x, y, w, h).withTexture(texture);
    }

    public static DecorObject text(String id, double x, double y, double w, double h, String text) {
        return base(id, Kind.TEXT, x, y, w, h).withText(text);
    }

    /** An item or creature icon; both sides are {@code size}. */
    public static DecorObject icon(String id, Kind kind, double x, double y, double size, String iconId) {
        return base(id, kind, x, y, size, size).withIconId(iconId);
    }

    public DecorObject withId(String v) {
        return new DecorObject(v, kind, x, y, w, h, rotation, opacity, layer, pin, visibility, texture, text,
                textColor, frameColor, backColor, backOpacity, padding, iconId);
    }

    public DecorObject withPos(double nx, double ny) {
        return new DecorObject(id, kind, nx, ny, w, h, rotation, opacity, layer, pin, visibility, texture, text,
                textColor, frameColor, backColor, backOpacity, padding, iconId);
    }

    public DecorObject withSize(double nw, double nh) {
        return new DecorObject(id, kind, x, y, nw, nh, rotation, opacity, layer, pin, visibility, texture, text,
                textColor, frameColor, backColor, backOpacity, padding, iconId);
    }

    public DecorObject withRotation(double v) {
        return new DecorObject(id, kind, x, y, w, h, v, opacity, layer, pin, visibility, texture, text,
                textColor, frameColor, backColor, backOpacity, padding, iconId);
    }

    public DecorObject withOpacity(double v) {
        return new DecorObject(id, kind, x, y, w, h, rotation, v, layer, pin, visibility, texture, text,
                textColor, frameColor, backColor, backOpacity, padding, iconId);
    }

    public DecorObject withLayer(Layer v) {
        return new DecorObject(id, kind, x, y, w, h, rotation, opacity, v, pin, visibility, texture, text,
                textColor, frameColor, backColor, backOpacity, padding, iconId);
    }

    public DecorObject withPin(String v) {
        return new DecorObject(id, kind, x, y, w, h, rotation, opacity, layer, v, visibility, texture, text,
                textColor, frameColor, backColor, backOpacity, padding, iconId);
    }

    public DecorObject withVisibility(DecorVisibility v) {
        return new DecorObject(id, kind, x, y, w, h, rotation, opacity, layer, pin, v, texture, text,
                textColor, frameColor, backColor, backOpacity, padding, iconId);
    }

    public DecorObject withTexture(String v) {
        return new DecorObject(id, kind, x, y, w, h, rotation, opacity, layer, pin, visibility, v, text,
                textColor, frameColor, backColor, backOpacity, padding, iconId);
    }

    public DecorObject withText(String v) {
        return new DecorObject(id, kind, x, y, w, h, rotation, opacity, layer, pin, visibility, texture, v,
                textColor, frameColor, backColor, backOpacity, padding, iconId);
    }

    public DecorObject withColors(String text, String frame, String back, double backAlpha) {
        return new DecorObject(id, kind, x, y, w, h, rotation, opacity, layer, pin, visibility, texture, this.text,
                text, frame, back, backAlpha, padding, iconId);
    }

    public DecorObject withPadding(int v) {
        return new DecorObject(id, kind, x, y, w, h, rotation, opacity, layer, pin, visibility, texture, text,
                textColor, frameColor, backColor, backOpacity, v, iconId);
    }

    public DecorObject withIconId(String v) {
        return new DecorObject(id, kind, x, y, w, h, rotation, opacity, layer, pin, visibility, texture, text,
                textColor, frameColor, backColor, backOpacity, padding, v);
    }
}
