package net.bananemdnsa.historystages.data.graph.look;

/**
 * Between what an area key stores and what its editor row shows. Stored, an inherited value is
 * {@code ""} (colour) or {@code INHERIT} (enum); shown, it is the base style's value with a
 * "Base style" tag. Writing the base value itself into the area key would freeze it there, and the
 * next change to the base would no longer reach it.
 */
public final class LookEntryBinding {

    public record Row(String shown, boolean inherited) {}

    private LookEntryBinding() {}

    /** @param inheritable false for base keys and anything else that has no base to follow */
    public static Row display(String stored, String baseValue, boolean inheritable) {
        if (inheritable && Look.isInherit(stored)) return new Row(baseValue, true);
        return new Row(stored, false);
    }

    public static String store(String shown, boolean inherited, boolean isEnum) {
        if (!inherited) return shown;
        return isEnum ? Look.INHERIT : "";
    }
}
