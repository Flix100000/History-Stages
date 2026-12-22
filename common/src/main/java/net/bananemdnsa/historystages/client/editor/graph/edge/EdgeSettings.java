package net.bananemdnsa.historystages.client.editor.graph.edge;

import net.bananemdnsa.historystages.GraphConfig;
import net.bananemdnsa.historystages.data.graph.ResolvedStyle;

import java.util.function.Function;

/**
 * The {@code [edges]} settings the canvas draws with. Read from the config once per frame, or,
 * for the look editor's preview, from the values being edited, so a change shows before it is
 * saved.
 */
public record EdgeSettings(GraphConfig.EdgeRouting routing, int width, boolean arrowheads,
                           int colorMet, int colorNext, int colorOpen,
                           GraphConfig.EdgeStyle styleMet, GraphConfig.EdgeStyle styleOpen,
                           GraphConfig.EdgeStyle orGroupStyle) {

    public static EdgeSettings fromConfig() {
        GraphConfig.Graph c = GraphConfig.GRAPH;
        return new EdgeSettings(c.edgeRouting.get(), c.edgeWidth.get(), c.edgeArrowheads.get(),
                color(c.edgeColorMet.get(), 0x88BB88), color(c.edgeColorNext.get(), 0xECECEC),
                color(c.edgeColorOpen.get(), 0x666666),
                c.edgeStyleMet.get(), c.edgeStyleOpen.get(), c.orGroupStyle.get());
    }

    /**
     * From editor values keyed by their {@code edges.*} path; a missing or broken value falls
     * back to what the config holds.
     */
    public static EdgeSettings from(Function<String, String> value) {
        EdgeSettings c = fromConfig();
        return new EdgeSettings(
                enumOr(GraphConfig.EdgeRouting.class, value.apply("edges.routing"), c.routing()),
                intOr(value.apply("edges.width"), c.width()),
                boolOr(value.apply("edges.arrowheads"), c.arrowheads()),
                colorOr(value.apply("edges.colorMet"), c.colorMet()),
                colorOr(value.apply("edges.colorNext"), c.colorNext()),
                colorOr(value.apply("edges.colorOpen"), c.colorOpen()),
                enumOr(GraphConfig.EdgeStyle.class, value.apply("edges.styleMet"), c.styleMet()),
                enumOr(GraphConfig.EdgeStyle.class, value.apply("edges.styleOpen"), c.styleOpen()),
                enumOr(GraphConfig.EdgeStyle.class, value.apply("edges.orGroupStyle"), c.orGroupStyle()));
    }

    private static int color(String text, int fallback) {
        return 0xFF000000 | ResolvedStyle.parseColor(text, fallback);
    }

    private static int colorOr(String text, int fallback) {
        if (text == null || text.isEmpty()) return fallback;
        return 0xFF000000 | ResolvedStyle.parseColor(text, fallback & 0xFFFFFF);
    }

    public static int intOr(String text, int fallback) {
        try {
            return text == null ? fallback : Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static boolean boolOr(String text, boolean fallback) {
        if ("true".equalsIgnoreCase(text)) return true;
        if ("false".equalsIgnoreCase(text)) return false;
        return fallback;
    }

    public static <E extends Enum<E>> E enumOr(Class<E> type, String text, E fallback) {
        if (text == null) return fallback;
        try {
            return Enum.valueOf(type, text.trim());
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
