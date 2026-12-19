package net.bananemdnsa.historystages.gametest;

/** What the GameTests share on both loaders. */
public final class HsGameTest {

    /**
     * A 1x1x1 air structure the mod ships at {@code data/historystages/structure/empty.nbt}. Every
     * test builds what it needs itself. Fabric takes a namespaced template as it is; the NeoForge
     * module builds the test functions itself so that it does too.
     */
    public static final String EMPTY = "historystages:empty";

    private HsGameTest() {}
}
