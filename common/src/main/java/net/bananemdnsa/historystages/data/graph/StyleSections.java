package net.bananemdnsa.historystages.data.graph;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Which heading a style row sits under in the stage style editor. Twenty-one rows in one run
 * are hard to scan; grouped, the aura's five rows read as one thing.
 */
public final class StyleSections {

    /** Section keys in display order; {@code other} catches a leaf nobody filed yet. */
    public static final List<String> ORDER = List.of("shape", "label", "icon", "aura", "tooltip", "creature", "other");

    private StyleSections() {}

    public static String of(String leaf) {
        return switch (leaf) {
            case "shape", "size", "cornerRadius", "border", "borderWidth", "fill", "fillOpacity", "checkmark" -> "shape";
            case "label", "labelColor" -> "label";
            case "iconSize" -> "icon";
            case "aura", "auraSize", "auraOpacity", "auraSpin", "auraPulse" -> "aura";
            case "tooltipBorder" -> "tooltip";
            case "entityYaw", "entityPitch", "entityZoom", "entityAlive" -> "creature";
            default -> "other";
        };
    }

    /** The leaves under their headings, both in display order; empty headings left out. */
    public static Map<String, List<String>> group(List<String> leaves) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (String section : ORDER) {
            List<String> members = new ArrayList<>();
            for (String leaf : leaves) {
                if (section.equals(of(leaf))) members.add(leaf);
            }
            if (!members.isEmpty()) out.put(section, members);
        }
        return out;
    }
}
