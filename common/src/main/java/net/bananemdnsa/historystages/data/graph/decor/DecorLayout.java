package net.bananemdnsa.historystages.data.graph.decor;

import java.util.function.Function;
import java.util.function.Predicate;

/** Where a decoration object sits and whether a player sees it. Positions are grid cells. */
public final class DecorLayout {

    private DecorLayout() {}

    /** A stage that does not exist (any more) counts as not unlocked. */
    public static boolean visible(DecorVisibility v, Predicate<String> unlocked) {
        if (v == null || v.type() == null) return true;
        return switch (v.type()) {
            case ALWAYS -> true;
            case FROM -> v.stage() != null && unlocked.test(v.stage());
            case UNTIL -> v.stage() == null || !unlocked.test(v.stage());
        };
    }

    /**
     * The object's centre in grid cells, or null when it is pinned to a stage that has no
     * position (removed, renamed or not placed): an orphan, drawn nowhere.
     */
    public static double[] position(DecorObject o, Function<String, double[]> stagePos) {
        if (o.pin() == null) return new double[]{o.x(), o.y()};
        double[] stage = stagePos.apply(o.pin());
        return stage == null ? null : new double[]{stage[0] + o.x(), stage[1] + o.y()};
    }

    public static DecorObject pinKeepingPlace(DecorObject o, String stageKey, double[] stagePos) {
        double[] abs = o.pin() == null ? new double[]{o.x(), o.y()} : null;
        if (abs == null) return o; // re-pinning goes through unpin first, so the offset is never mixed up
        return o.withPin(stageKey).withPos(abs[0] - stagePos[0], abs[1] - stagePos[1]);
    }

    public static DecorObject unpinKeepingPlace(DecorObject o, double[] stagePos) {
        if (o.pin() == null) return o;
        return o.withPin(null).withPos(stagePos[0] + o.x(), stagePos[1] + o.y());
    }

    /** {@code {minX, minY, maxX, maxY}} of a {@code w x h} box centred on (cx, cy), turned by {@code rotationDeg}. */
    public static double[] bounds(double cx, double cy, double w, double h, double rotationDeg) {
        double rad = Math.toRadians(rotationDeg);
        double c = Math.abs(Math.cos(rad)), s = Math.abs(Math.sin(rad));
        double hw = (w * c + h * s) / 2, hh = (w * s + h * c) / 2;
        return new double[]{cx - hw, cy - hh, cx + hw, cy + hh};
    }
}
