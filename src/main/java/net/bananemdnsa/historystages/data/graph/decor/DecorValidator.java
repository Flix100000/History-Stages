package net.bananemdnsa.historystages.data.graph.decor;

import net.bananemdnsa.historystages.data.StagePaths;
import net.bananemdnsa.historystages.data.graph.GraphColors;
import net.bananemdnsa.historystages.data.graph.StageStyleValidator;
import net.bananemdnsa.historystages.util.DebugLogger;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Keeps what may be stored and drawn. Used on load (hand-edited files) and on the server for
 * every save, so a bad entry is dropped with one log line instead of breaking the map.
 */
public final class DecorValidator {

    public static final int MAX_OBJECTS = 512;
    public static final int MAX_TEXT = 256;
    public static final double MAX_COORD = 100000;
    public static final double MIN_SIZE = 0.1;
    public static final double MAX_SIZE = 100;
    public static final int MAX_PADDING = 32;
    public static final int MIN_TEXT_SIZE = 50;
    public static final int MAX_TEXT_SIZE = 400;
    public static final int MIN_ZOOM = 25;
    public static final int MAX_ZOOM = 400;

    private static final Pattern OBJECT_ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final Pattern RESOURCE_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    private DecorValidator() {}

    public static List<DecorObject> sanitize(List<DecorObject> objects) {
        List<DecorObject> out = new ArrayList<>();
        if (objects == null) return out;
        Set<String> ids = new HashSet<>();
        for (DecorObject o : objects) {
            if (out.size() >= MAX_OBJECTS) {
                DebugLogger.error("Stage Graph", "More than " + MAX_OBJECTS + " decoration objects; the rest were dropped");
                break;
            }
            String why = problem(o);
            if (why == null && !ids.add(o.id())) why = "duplicate id";
            if (why != null) {
                DebugLogger.error("Stage Graph", "Dropped decoration " + (o == null ? "?" : o.id()) + ": " + why);
                continue;
            }
            out.add(o.withRotation(wrap(o.rotation())).withColors(
                    colour(o.textColor()), colour(o.frameColor()), colour(o.backColor()), o.backOpacity()));
        }
        return out;
    }

    /** True for {@code g:id} or {@code i:id} with a valid stage id. */
    public static boolean isStageKey(String key) {
        return key != null && key.length() > 2 && (key.startsWith("g:") || key.startsWith("i:"))
                && StagePaths.isValidSegment(key.substring(2));
    }

    private static String problem(DecorObject o) {
        if (o == null || o.kind() == null || o.layer() == null || o.visibility() == null) return "incomplete";
        if (o.id() == null || !OBJECT_ID.matcher(o.id()).matches()) return "bad id";
        if (!finite(o.x(), o.y(), o.w(), o.h(), o.rotation(), o.opacity(), o.backOpacity())) return "not a number";
        if (Math.abs(o.x()) > MAX_COORD || Math.abs(o.y()) > MAX_COORD) return "too far out";
        if (o.w() < MIN_SIZE || o.w() > MAX_SIZE || o.h() < MIN_SIZE || o.h() > MAX_SIZE) return "size out of range";
        if (o.opacity() < 0 || o.opacity() > 1 || o.backOpacity() < 0 || o.backOpacity() > 1) return "opacity out of range";
        if (o.padding() < 0 || o.padding() > MAX_PADDING) return "padding out of range";
        DecorObject.Extra extra = o.extra();
        if (extra == null || extra.align() == null) return "incomplete";
        if (extra.textSize() < MIN_TEXT_SIZE || extra.textSize() > MAX_TEXT_SIZE) return "text size out of range";
        if (Math.abs(extra.yaw()) > 180 || extra.zoom() < MIN_ZOOM || extra.zoom() > MAX_ZOOM) return "creature view out of range";
        if (o.pin() != null && !isStageKey(o.pin())) return "bad pin";
        DecorVisibility v = o.visibility();
        if (v.type() == null || (v.type() != DecorVisibility.Type.ALWAYS && !isStageKey(v.stage()))) return "bad condition";
        return switch (o.kind()) {
            case IMAGE -> StageStyleValidator.isTexturePath(o.texture()) ? null : "bad texture";
            case TEXT -> textProblem(o);
            case ITEM, ENTITY -> o.iconId() != null && o.iconId().length() <= 128
                    && RESOURCE_ID.matcher(o.iconId()).matches() && !o.iconId().contains("..") ? null : "bad icon id";
        };
    }

    private static String textProblem(DecorObject o) {
        if (o.text() == null || o.text().length() > MAX_TEXT) return "text too long";
        if (!GraphColors.isValid(o.textColor()) || !GraphColors.isValid(o.backColor())) return "bad colour";
        if (o.frameColor() == null || (!o.frameColor().isEmpty() && !GraphColors.isValid(o.frameColor()))) return "bad colour";
        return null;
    }

    /** Hand-written files may leave out the # or carry blanks; everything after this sees #RRGGBB. */
    private static String colour(String hex) {
        return GraphColors.isValid(hex) ? GraphColors.format(GraphColors.parse(hex, 0)) : hex;
    }

    private static boolean finite(double... values) {
        for (double v : values) if (!Double.isFinite(v)) return false;
        return true;
    }

    private static double wrap(double deg) {
        double r = deg % 360.0;
        return r < 0 ? r + 360.0 : r;
    }
}
