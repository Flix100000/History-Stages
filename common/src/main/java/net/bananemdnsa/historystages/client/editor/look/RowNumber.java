package net.bananemdnsa.historystages.client.editor.look;

/**
 * How a number setting is shown on its stepper: whole steps with a unit, where the file may hold
 * a factor such as {@code 0.35} for 35 %.
 *
 * @param scale   shown value per stored 1
 * @param decimal the file stores a decimal number
 */
record RowNumber(int min, int max, int step, int scale, boolean decimal, String unit) {

    /** @param leaf the setting's name; of a dotted path only the last part counts */
    static RowNumber of(String leaf, double min, double max, boolean decimal) {
        String name = leaf.substring(leaf.lastIndexOf('.') + 1);
        String unit = unit(name, decimal);
        int scale = decimal && "%".equals(unit) ? 100 : 1;
        int lo = (int) Math.round(min * scale), hi = (int) Math.round(max * scale);
        return new RowNumber(lo, hi, step(name, hi - lo), scale, decimal, unit);
    }

    private static String unit(String name, boolean decimal) {
        return switch (name) {
            case "entityYaw", "entityPitch" -> "°";
            case "canvasDarken", "lodCaptions", "lodIcons", "sidebarOpacity", "textureDarken", "opacity" -> "%";
            // Counted in grid cells, which the tooltip says.
            case "stubLength" -> "";
            default -> decimal ? "%" : "px";
        };
    }

    private static int step(String name, int range) {
        return switch (name) {
            case "entityYaw", "entityPitch" -> 15;
            case "gridSize", "backgroundTileSize" -> 8;
            case "stubLength" -> 1;
            default -> range <= 20 ? 1 : range <= 160 ? 5 : 10;
        };
    }

    /** The stored text as the stepper shows it, inside the range; the minimum for a broken one. */
    int shown(String stored) {
        try {
            double v = Double.parseDouble(stored.trim());
            if (Double.isNaN(v)) return min;
            return (int) Math.max(min, Math.min(max, Math.round(v * scale)));
        } catch (NumberFormatException | NullPointerException e) {
            return min;
        }
    }

    /** What to store for a shown value, written the way the config itself writes it. */
    String stored(int shown) {
        return decimal ? Double.toString(shown / (double) scale) : String.valueOf(shown);
    }
}
