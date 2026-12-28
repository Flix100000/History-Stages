package net.bananemdnsa.historystages.data.graph.decor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Lining up several objects by the boxes they cover on the map. */
public enum DecorAlign {
    LEFT, CENTER, RIGHT, TOP, MIDDLE, BOTTOM, SPREAD;

    /**
     * How far each box has to move, as {@code {dx, dy}}, in the order given.
     *
     * @param boxes {@code {minX, minY, maxX, maxY}} each, at least one
     */
    public double[][] moves(List<double[]> boxes) {
        double x0 = Double.MAX_VALUE, y0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, y1 = -Double.MAX_VALUE;
        for (double[] b : boxes) {
            x0 = Math.min(x0, b[0]);
            y0 = Math.min(y0, b[1]);
            x1 = Math.max(x1, b[2]);
            y1 = Math.max(y1, b[3]);
        }
        double[][] out = new double[boxes.size()][];
        if (this == SPREAD) return spread(boxes, out, x1 - x0 >= y1 - y0 ? 0 : 1);
        for (int i = 0; i < out.length; i++) {
            double[] b = boxes.get(i);
            out[i] = switch (this) {
                case LEFT -> new double[]{x0 - b[0], 0};
                case CENTER -> new double[]{(x0 + x1 - b[0] - b[2]) / 2, 0};
                case RIGHT -> new double[]{x1 - b[2], 0};
                case TOP -> new double[]{0, y0 - b[1]};
                case MIDDLE -> new double[]{0, (y0 + y1 - b[1] - b[3]) / 2};
                default -> new double[]{0, y1 - b[3]};
            };
        }
        return out;
    }

    /** Same distance from centre to centre along one axis; the first and last stay where they are. */
    private static double[][] spread(List<double[]> boxes, double[][] out, int axis) {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < boxes.size(); i++) order.add(i);
        order.sort(Comparator.comparingDouble(i -> centre(boxes.get(i), axis)));
        double from = centre(boxes.get(order.get(0)), axis);
        double to = centre(boxes.get(order.get(order.size() - 1)), axis);
        double gap = order.size() < 2 ? 0 : (to - from) / (order.size() - 1);
        for (int n = 0; n < order.size(); n++) {
            int i = order.get(n);
            double d = from + n * gap - centre(boxes.get(i), axis);
            out[i] = axis == 0 ? new double[]{d, 0} : new double[]{0, d};
        }
        return out;
    }

    private static double centre(double[] box, int axis) {
        return (box[axis] + box[axis + 2]) / 2;
    }
}
