package net.bananemdnsa.historystages.data.graph;

/** A fully resolved node style — no nulls, ready to draw. */
public record ResolvedStyle(
        String shape, double size, int cornerRadius,
        int border, int borderWidth, int fill, double fillOpacity,
        String label, int labelColor, boolean checkmark, Extras extras) {

    /**
     * The 6.4.0 showcase values, kept in their own record so the ten classic fields keep a
     * readable constructor.
     *
     * @param aura          texture path, empty = no aura
     * @param tooltipBorder 0xRRGGBB, or -1 for the house-style frame
     */
    public record Extras(double iconSize, String aura, double auraSize, double auraOpacity,
                         boolean auraSpin, boolean auraPulse, int tooltipBorder,
                         double entityYaw, double entityPitch, double entityZoom, boolean entityAlive) {

        public static final Extras DEFAULT =
                new Extras(1.0, "", 2.0, 1.0, false, false, -1, 30.0, 0.0, 1.0, false);

        /**
         * Reads the eleven leaves by name — from graph.toml values or an editor's unsaved
         * buffer. A missing or unparseable value keeps the default.
         */
        public static Extras parse(java.util.function.Function<String, String> leaf) {
            StageStyle s = new StageStyle();
            for (String name : StageStyleFields.LEAVES.subList(
                    StageStyleFields.LEAVES.indexOf("iconSize"), StageStyleFields.LEAVES.size())) {
                StageStyleFields.set(s, name, leaf.apply(name));
            }
            return DEFAULT.merge(s);
        }

        Extras merge(StageStyle o) {
            return new Extras(
                    o.iconSize != null ? o.iconSize : iconSize,
                    o.aura != null ? o.aura.trim() : aura,
                    o.auraSize != null ? o.auraSize : auraSize,
                    o.auraOpacity != null ? o.auraOpacity : auraOpacity,
                    o.auraSpin != null ? o.auraSpin : auraSpin,
                    o.auraPulse != null ? o.auraPulse : auraPulse,
                    o.tooltipBorder == null ? tooltipBorder
                            : o.tooltipBorder.isBlank() ? -1 : parseColor(o.tooltipBorder, tooltipBorder),
                    o.entityYaw != null ? o.entityYaw : entityYaw,
                    o.entityPitch != null ? o.entityPitch : entityPitch,
                    o.entityZoom != null ? o.entityZoom : entityZoom,
                    o.entityAlive != null ? o.entityAlive : entityAlive);
        }
    }

    /**
     * Layers an override on top of a base. Any null field in {@code override} keeps the base
     * value, which is what lets a pack author change one colour without restating a block.
     */
    public static ResolvedStyle merge(ResolvedStyle base, StageStyle override) {
        if (override == null || override.isEmpty()) return base;
        return new ResolvedStyle(
                override.shape != null ? override.shape.toUpperCase(java.util.Locale.ROOT) : base.shape(),
                override.size != null ? override.size : base.size(),
                override.cornerRadius != null ? override.cornerRadius : base.cornerRadius(),
                override.border != null ? parseColor(override.border, base.border()) : base.border(),
                override.borderWidth != null ? override.borderWidth : base.borderWidth(),
                override.fill != null ? parseColor(override.fill, base.fill()) : base.fill(),
                override.fillOpacity != null ? override.fillOpacity : base.fillOpacity(),
                override.label != null ? override.label.toUpperCase(java.util.Locale.ROOT) : base.label(),
                override.labelColor != null ? parseColor(override.labelColor, base.labelColor()) : base.labelColor(),
                override.checkmark != null ? override.checkmark : base.checkmark(),
                base.extras().merge(override));
    }

    /**
     * The fill colour with this style's opacity baked into the alpha channel.
     *
     * <p>Deliberately not {@code Fade.rgba}: the node is drawn by blitting a tinted texture, and
     * that path treats a fully-zero alpha byte as "no alpha given" and renders opaque. A literal
     * {@code fillOpacity = 0} would therefore paint a solid node instead of an invisible one,
     * which is why the alpha floors at 1 rather than 0.
     */
    public int fillArgb() {
        double clamped = Math.max(0.0, Math.min(1.0, fillOpacity));
        int a = Math.max(1, Math.round(0xFF * (float) clamped));
        return (a << 24) | fill;
    }

    /** Parses {@code #RRGGBB} (with or without the hash) into 0xRRGGBB; falls back on garbage. */
    public static int parseColor(String text, int fallback) {
        if (text == null) return fallback;
        String s = text.trim();
        if (s.startsWith("#")) s = s.substring(1);
        try {
            return Integer.parseInt(s, 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
