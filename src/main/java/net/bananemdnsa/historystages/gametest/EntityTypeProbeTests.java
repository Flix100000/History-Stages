package net.bananemdnsa.historystages.gametest;

import java.util.ArrayList;
import java.util.List;

import net.bananemdnsa.historystages.HistoryStages;
import net.bananemdnsa.historystages.util.EntityTypeProbe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The entity picker's living check, which no longer builds an entity to answer (#149).
 *
 * <p>Run against the server level because the answer cannot differ by side: attributes are
 * registered once, for both. What the old check did on the client, building each type and asking
 * {@code instanceof}, is done here for comparison, so a type the new rule judges differently
 * shows up by name instead of as a missing row in the editor.
 */
@GameTestHolder(HistoryStages.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EntityTypeProbeTests {

    private EntityTypeProbeTests() {}

    /** Every registered type gets the same answer it got when the editor built one to ask. */
    @GameTest(template = "empty")
    public static void theLivingCheckAgreesWithBuildingTheEntity(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> disagreements = new ArrayList<>();

        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            Entity built;
            try {
                built = type.create(level);
            } catch (RuntimeException e) {
                continue; // a type that cannot be built here could not be compared before either
            }
            boolean wasLiving = built instanceof LivingEntity;
            if (built != null) built.discard();

            if (wasLiving != EntityTypeProbe.isLiving(type, level.enabledFeatures())) {
                disagreements.add(BuiltInRegistries.ENTITY_TYPE.getKey(type)
                        + " (built: " + (wasLiving ? "living" : "not living") + ")");
            }
        }

        if (!disagreements.isEmpty()) {
            helper.fail("the living check without an instance disagrees with building one for "
                    + disagreements);
            return;
        }
        helper.succeed();
    }

    /**
     * A type whose construction throws an error is skipped instead of taking the game with it.
     *
     * <p>An error rather than an exception, because that is what a mixin failing to apply
     * looks like by the time it reaches the editor.
     */
    @GameTest(template = "empty")
    public static void aConstructorThatThrowsAnErrorYieldsNothing(GameTestHelper helper) {
        List<Throwable> reported = new ArrayList<>();
        Object result;
        try {
            result = EntityTypeProbe.attempt(() -> {
                throw new NoClassDefFoundError("simulated broken mixin target");
            }, reported::add);
        } catch (Throwable t) {
            helper.fail("an error while building escaped the guard: " + t);
            return;
        }
        if (result != null) {
            helper.fail("a failed build still produced something");
            return;
        }
        if (reported.size() != 1) {
            helper.fail("the failure should be reported once, it was reported " + reported.size()
                    + " times");
            return;
        }
        helper.succeed();
    }
}
