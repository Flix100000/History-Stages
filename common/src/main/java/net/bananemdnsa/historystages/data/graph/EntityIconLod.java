package net.bananemdnsa.historystages.data.graph;

/**
 * How a creature icon is drawn at a given size. From about normal zoom up it is the live model;
 * further out a still picture of the same creature, which costs no more than an item icon; below
 * a few pixels nothing, like the item icons.
 */
public final class EntityIconLod {

    public static final float MODEL_MIN_SIDE = 18f;
    public static final float MIN_SIDE = 6f;

    private EntityIconLod() {}

    public static boolean useModel(float iconSidePx) {
        return iconSidePx >= MODEL_MIN_SIDE;
    }

    public static boolean useSnapshot(float iconSidePx) {
        return iconSidePx >= MIN_SIDE && iconSidePx < MODEL_MIN_SIDE;
    }

    /** What the icon slot shows: nothing, the item, the live model, the still picture, or a gap while it is taken. */
    public enum Choice { NONE, ITEM, MODEL, STILL, WAIT }

    public static Choice choose(float iconSidePx, boolean hasCreature, boolean creatureBroken, boolean stillReady) {
        if (iconSidePx < MIN_SIDE) return Choice.NONE;
        if (!hasCreature || creatureBroken) return Choice.ITEM;
        if (useModel(iconSidePx)) return Choice.MODEL;
        return stillReady ? Choice.STILL : Choice.WAIT;
    }

    /**
     * How many icon squares wide a still picture is, so a creature zoomed past the icon square is
     * not cut at the picture's edge: twice the square, or the zoom itself when that is larger.
     */
    public static float stillCover(double entityZoom) {
        return (float) Math.max(2.0, entityZoom);
    }
}
