package net.bananemdnsa.historystages.neoforge.gametest;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

import java.util.List;

/**
 * Registers the GameTests shared with Fabric. They live in common, which cannot carry
 * {@code @GameTestHolder}, so NeoForge's scan does not find them; the NeoForge-only tests in this
 * module carry the annotation and are found on their own.
 */
public final class NeoForgeGameTests {

    private NeoForgeGameTests() {}

    private static final List<Class<?>> SHARED = List.of(
            net.bananemdnsa.historystages.gametest.AddonApiTests.class,
            net.bananemdnsa.historystages.gametest.AddonHookTests.class,
            net.bananemdnsa.historystages.gametest.AutoTriggerTests.class,
            net.bananemdnsa.historystages.gametest.BackgroundReloadTests.class,
            net.bananemdnsa.historystages.gametest.ConfigCodecTests.class,
            net.bananemdnsa.historystages.gametest.ContainerLockTests.class,
            net.bananemdnsa.historystages.gametest.CropLockTests.class,
            net.bananemdnsa.historystages.gametest.DependencyCheckerTests.class,
            net.bananemdnsa.historystages.gametest.DisguiseGameTests.class,
            net.bananemdnsa.historystages.gametest.EnchantmentEffectLockTests.class,
            net.bananemdnsa.historystages.gametest.EntityTypeProbeTests.class,
            net.bananemdnsa.historystages.gametest.FluidLockTests.class,
            net.bananemdnsa.historystages.gametest.GraphReachabilityTests.class,
            net.bananemdnsa.historystages.gametest.HarnessTests.class,
            net.bananemdnsa.historystages.gametest.InterchangeableStageTests.class,
            net.bananemdnsa.historystages.gametest.ItemTagDepositTests.class,
            net.bananemdnsa.historystages.gametest.JeiRefresherTests.class,
            net.bananemdnsa.historystages.gametest.LockTests.class,
            net.bananemdnsa.historystages.gametest.LootrLootFilterTests.class,
            net.bananemdnsa.historystages.gametest.PacketTests.class,
            net.bananemdnsa.historystages.gametest.PersistenceTests.class,
            net.bananemdnsa.historystages.gametest.ReachTests.class,
            net.bananemdnsa.historystages.gametest.RecipeLockTests.class,
            net.bananemdnsa.historystages.gametest.RelockTests.class,
            net.bananemdnsa.historystages.gametest.ScrollShelfTests.class,
            net.bananemdnsa.historystages.gametest.SpawnControlTests.class,
            net.bananemdnsa.historystages.gametest.StageLogicRevokeTests.class,
            net.bananemdnsa.historystages.gametest.StageLogicRound2Tests.class,
            net.bananemdnsa.historystages.gametest.StageLogicTests.class,
            net.bananemdnsa.historystages.gametest.StageQueryTests.class,
            net.bananemdnsa.historystages.gametest.TeamShareTests.class,
            net.bananemdnsa.historystages.gametest.TradeLockTests.class,
            net.bananemdnsa.historystages.gametest.ZoneLockTests.class,
            net.bananemdnsa.historystages.gametest.ZoneMarkingTests.class    );

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterGameTestsEvent.class, event -> SHARED.forEach(event::register));
    }
}
