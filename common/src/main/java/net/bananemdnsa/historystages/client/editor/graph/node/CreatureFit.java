package net.bananemdnsa.historystages.client.editor.graph.node;

/**
 * How to draw a creature so that all of it lands inside a box. A creature's hitbox says little
 * about its model (an allay's wings and a dragon's tail reach far past theirs), so this works
 * from the corners the model really draws.
 *
 * @param scale pixels per model unit
 * @param dx    pixels to move the drawing so the model sits in the middle of the box
 * @param dy    as {@code dx}, downwards
 * @param lift  how far to raise the drawing so its back does not sink into what is behind it
 */
record CreatureFit(float scale, float dx, float dy, float lift) {

    /** Extent of a model drawn at one pixel per unit around the origin, y pointing down. */
    record Bounds(float minX, float minY, float maxX, float maxY, float minZ) {}

    /** The wanted scale, or the largest one below it at which the model still fits. */
    static CreatureFit of(Bounds b, float wantedScale, float box) {
        float widest = Math.max(b.maxX() - b.minX(), b.maxY() - b.minY());
        float scale = Math.min(wantedScale, box / widest);
        return new CreatureFit(scale, -(b.minX() + b.maxX()) / 2f * scale, -(b.minY() + b.maxY()) / 2f * scale,
                Math.max(0f, -b.minZ() * scale));
    }

    /** Takes the drawn corners one by one. */
    static final class Collector {
        private float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
        private float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
        private boolean broken;

        void add(float x, float y, float z) {
            broken |= !Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z);
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
            minZ = Math.min(minZ, z);
        }

        /** Null when there is nothing to measure. */
        Bounds bounds() {
            if (broken || !(Math.max(maxX - minX, maxY - minY) > 0.01f)) return null;
            return new Bounds(minX, minY, maxX, maxY, minZ);
        }
    }
}
