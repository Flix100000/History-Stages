package net.bananemdnsa.historystages.data.graph.decor;

/**
 * When a decoration object shows in the player view: always, once a stage is unlocked, or
 * until a stage is unlocked. {@code stage} is a graph key ({@code g:id} or {@code i:id}).
 */
public record DecorVisibility(Type type, String stage) {

    public enum Type { ALWAYS, FROM, UNTIL }

    public static final DecorVisibility ALWAYS = new DecorVisibility(Type.ALWAYS, null);
}
