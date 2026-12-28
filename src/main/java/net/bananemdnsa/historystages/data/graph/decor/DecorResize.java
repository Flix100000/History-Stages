package net.bananemdnsa.historystages.data.graph.decor;

/** Resizing by one of the eight handles: the grabbed side follows the mouse, the opposite one stays put. */
public final class DecorResize {

    /** Icons are models, not pictures, and are of no use at the size of a background. */
    public static final double MAX_ICON = DecorValidator.MAX_SIZE / 5;

    private DecorResize() {}

    /**
     * @param hx    -1, 0 or 1: the grabbed handle's side in the object's own turned frame; same for {@code hy}
     * @param lx    the mouse in that frame, in cells from the object's centre; same for {@code ly}
     * @param shape keep width against height
     * @param step  round sizes to this, 0 for not at all
     */
    public static DecorObject apply(DecorObject o, int hx, int hy, double lx, double ly, boolean shape, double step) {
        boolean icon = o.kind() == DecorObject.Kind.ITEM || o.kind() == DecorObject.Kind.ENTITY;
        double max = icon ? MAX_ICON : DecorValidator.MAX_SIZE;
        double w = hx == 0 ? o.w() : clamp(round(hx * lx + o.w() / 2, step), max);
        double h = hy == 0 ? o.h() : clamp(round(hy * ly + o.h() / 2, step), max);
        if (shape) {
            double k = hx == 0 ? h / o.h() : hy == 0 ? w / o.w() : Math.max(w / o.w(), h / o.h());
            // Both sides have to stay in range, so the tighter one decides.
            k = Math.max(k, DecorValidator.MIN_SIZE / Math.min(o.w(), o.h()));
            k = Math.min(k, max / Math.max(o.w(), o.h()));
            w = o.w() * k;
            h = o.h() * k;
        }
        double cx = hx * (w - o.w()) / 2, cy = hy * (h - o.h()) / 2;
        double rad = Math.toRadians(o.rotation());
        return o.withSize(clamp(w, max), clamp(h, max)).withPos(
                o.x() + cx * Math.cos(rad) - cy * Math.sin(rad),
                o.y() + cx * Math.sin(rad) + cy * Math.cos(rad));
    }

    private static double round(double v, double step) {
        return step <= 0 ? v : Math.max(step, Math.round(v / step) * step);
    }

    private static double clamp(double v, double max) {
        return Math.max(DecorValidator.MIN_SIZE, Math.min(max, v));
    }
}
