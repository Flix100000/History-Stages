package net.bananemdnsa.historystages.gametest;

import net.bananemdnsa.historystages.HistoryStages;
import net.bananemdnsa.historystages.api.stage.StageScope;
import net.bananemdnsa.historystages.compat.script.ScriptStageApi;
import net.bananemdnsa.historystages.data.DependencyGroup;
import net.bananemdnsa.historystages.data.dependency.IndividualStageDep;
import net.bananemdnsa.historystages.data.logic.Condition;
import net.bananemdnsa.historystages.data.logic.LogicBlock;
import net.bananemdnsa.historystages.data.logic.LogicBlockTypes;
import net.bananemdnsa.historystages.data.logic.LogicCodec;
import net.bananemdnsa.historystages.data.saveddata.IndividualStageData;
import net.bananemdnsa.historystages.data.saveddata.StageData;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code HistoryStages.canUnlock}, the question a script asks before it unlocks anything.
 *
 * <p>Stage ids are unique per test: the suite ticks its tests side by side.
 */
@GameTestHolder(HistoryStages.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ScriptCanUnlockTests {

    private ScriptCanUnlockTests() {}

    private static final String P = GameTestStages.PREFIX;

    @GameTest(template = HsGameTest.EMPTY)
    public static void canUnlockFollowsTheIndividualPrerequisite(GameTestHelper helper) {
        IndividualStageData data = IndividualStageData.get(helper.getLevel());
        ServerPlayer player = GameTestPlayers.create(helper);
        try {
            DependencyGroup group = new DependencyGroup();
            group.setIndividualStages(new ArrayList<>(List.of(
                    new IndividualStageDep(P + "can_first", IndividualStageDep.MODE_PLAYER))));
            GameTestStages.individual("can_first");
            GameTestStages.individual("can_second", group);

            if (ScriptStageApi.canUnlock(player, P + "can_second")) {
                helper.fail("the player lacks the prerequisite, but canUnlock said yes");
                return;
            }
            data.addStage(player.getUUID(), P + "can_first");
            if (!ScriptStageApi.canUnlock(player, P + "can_second")) {
                helper.fail("the player has the prerequisite, but canUnlock said no");
                return;
            }
            data.addStage(player.getUUID(), P + "can_second");
            if (ScriptStageApi.canUnlock(player, P + "can_second")) {
                helper.fail("the player already has the stage, but canUnlock said yes");
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
            data.removeStage(player.getUUID(), P + "can_first");
            data.removeStage(player.getUUID(), P + "can_second");
        }
    }

    @GameTest(template = HsGameTest.EMPTY)
    public static void canUnlockTakesGlobalStagesAndRespectsTheirLogic(GameTestHelper helper) {
        StageData data = StageData.get(helper.getLevel());
        ServerPlayer player = GameTestPlayers.create(helper);
        try {
            GameTestStages.global("can_rival");
            GameTestStages.global("can_blocked", stage -> stage.setLogic(LogicCodec.write(List.of(
                    LogicBlock.of(LogicBlockTypes.BLOCKED_WHILE,
                            new Condition.Unlocked(P + "can_rival", StageScope.GLOBAL))))));

            if (!ScriptStageApi.canUnlock(player, P + "can_blocked")) {
                helper.fail("nothing blocks the global stage yet, but canUnlock said no");
                return;
            }
            data.addStage(P + "can_rival");
            if (ScriptStageApi.canUnlock(player, P + "can_blocked")) {
                helper.fail("the stage is blocked by its logic, but canUnlock said yes");
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
            data.removeStage(P + "can_rival");
        }
    }

    @GameTest(template = HsGameTest.EMPTY)
    public static void canUnlockSaysNoToAnUnknownStageOrNoPlayer(GameTestHelper helper) {
        try {
            GameTestStages.individual("can_known");
            ServerPlayer player = GameTestPlayers.create(helper);
            if (ScriptStageApi.canUnlock(player, P + "can_typo")
                    || ScriptStageApi.canUnlock(null, P + "can_known")) {
                helper.fail("an unknown stage or a missing player must answer no");
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
        }
    }
}
