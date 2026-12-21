package net.bananemdnsa.historystages.data.graph;

import java.util.regex.Pattern;

/**
 * Server-side checks for the per-stage {@code subtitle} and {@code entityIcon}. Both return
 * {@code ""} for "clear the field" and null for "refuse the value"; whether the entity type is
 * actually registered is the packet handler's job, as that needs the registry.
 */
public final class ShowcaseFieldValidator {

    public static final int MAX_SUBTITLE = 256;

    private static final Pattern RESOURCE_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    private ShowcaseFieldValidator() {}

    public static String subtitle(String text) {
        if (text == null || text.isBlank()) return "";
        return text.length() <= MAX_SUBTITLE ? text : null;
    }

    public static String entityIcon(String id) {
        if (id == null || id.isBlank()) return "";
        String t = id.trim();
        return t.length() <= 256 && !t.contains("..") && RESOURCE_ID.matcher(t).matches() ? t : null;
    }
}
