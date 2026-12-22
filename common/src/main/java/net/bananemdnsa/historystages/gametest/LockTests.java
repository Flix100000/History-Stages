package net.bananemdnsa.historystages.gametest;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonObject;
import net.bananemdnsa.historystages.data.ItemEntry;
import net.bananemdnsa.historystages.data.NbtFilter;
import net.bananemdnsa.historystages.data.lock.NamedLockEntry;
import net.bananemdnsa.historystages.data.lock.engine.StageLocks;
import net.bananemdnsa.historystages.api.stage.StageScope;
import net.bananemdnsa.historystages.data.saveddata.IndividualStageData;
import net.bananemdnsa.historystages.data.saveddata.StageData;
import net.bananemdnsa.historystages.util.lock.StageLockHelper;
import net.bananemdnsa.historystages.platform.bus.EventBus;
import net.bananemdnsa.historystages.platform.event.entity.player.PlayerInteractEvent;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.Items;

/**
 * The lock engine answering about a real item, for a real player.
 *
 * <p>One step out from {@code DependencyCheckerTests}: that asks whether a stage <em>may</em> be
 * unlocked, this asks what a locked stage actually does to an item. Both halves matter and a
 * mistake in either looks the same from a player's chair.
 *
 * <p>Asked through {@code StageLockHelper}, which is the path the mod's own handlers use. Until
 * Phase 8 that choice mattered a great deal: {@code CategoryLocks.isLockedForPlayer} resolved
 * through {@code LockCategory.matches}, which the built-in categories left at its default of
 * false, so it answered "not locked" for every one of them — silently, and the first version of
 * this test believed it. The built-ins now answer for themselves and both routes agree;
 * {@code CategoryLocksBuiltInTest} holds that.
 */
public class LockTests {

    private static final String LOCKED_ITEM = "minecraft:diamond_sword";

    public LockTests() {}

    @GameTest(template = HsGameTest.EMPTY)
    public static void anItemInALockedStageIsLocked(GameTestHelper helper) {
        try {
            lockingStage("locked_item");
            ServerPlayer player = GameTestPlayers.create(helper);

            if (!StageLockHelper.isItemLockedForPlayer(new ItemStack(Items.DIAMOND_SWORD),
                    player.getUUID())) {
                helper.fail(LOCKED_ITEM + " sits in a stage that is not unlocked, "
                        + "but the lock engine reports it as available");
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
        }
    }

    @GameTest(template = HsGameTest.EMPTY)
    public static void theSameItemIsFreeOnceTheStageIsUnlocked(GameTestHelper helper) {
        StageData data = StageData.get(helper.getLevel());
        String stageId = GameTestStages.PREFIX + "locked_item";
        try {
            lockingStage("locked_item");
            data.addStage(stageId);

            ServerPlayer player = GameTestPlayers.create(helper);

            if (StageLockHelper.isItemLockedForPlayer(new ItemStack(Items.DIAMOND_SWORD),
                    player.getUUID())) {
                helper.fail("the stage holding " + LOCKED_ITEM + " is unlocked, "
                        + "but the lock engine still reports the item as locked");
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
            // Unlocked state lives in SavedData and outlives both the test and the stage entry.
            data.removeStage(stageId);
        }
    }

    @GameTest(template = HsGameTest.EMPTY)
    public static void anItemNobodyLockedIsFree(GameTestHelper helper) {
        try {
            lockingStage("locked_item");
            ServerPlayer player = GameTestPlayers.create(helper);

            // The control. Without it an engine that answers "locked" to everything passes the
            // first test, and every item in the game would be unusable.
            if (StageLockHelper.isItemLockedForPlayer(new ItemStack(Items.DIRT),
                    player.getUUID())) {
                helper.fail("minecraft:dirt is in no stage at all, "
                        + "but the lock engine reports it as locked");
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
        }
    }

    @GameTest(template = HsGameTest.EMPTY)
    public static void anItemIsLockedByItsModAndFreedByAnException(GameTestHelper helper) {
        try {
            GameTestStages.global("mod_lock", stage -> {
                stage.setMods(new ArrayList<>(List.of("minecraft")));
                stage.setModExceptions(new ArrayList<>(List.of("minecraft:stone")));
            });

            ServerPlayer player = GameTestPlayers.create(helper);

            if (!StageLockHelper.isItemLockedForPlayer(new ItemStack(Items.DIAMOND), player.getUUID())) {
                helper.fail("minecraft:diamond belongs to a locked mod, "
                        + "but the lock engine reports it as available");
                return;
            }
            if (StageLockHelper.isItemLockedForPlayer(new ItemStack(Items.STONE), player.getUUID())) {
                helper.fail("minecraft:stone is a mod exception on the locking stage, "
                        + "but the lock engine still reports it as locked");
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
        }
    }

    @GameTest(template = HsGameTest.EMPTY)
    public static void aStageGatingAnItemByBothIdAndModIsReportedOnce(GameTestHelper helper) {
        // Items, mods and tags are three categories but one question. Asking them separately
        // would name this stage twice and in a different order, and that order is what the
        // "you still need" tooltip prints.
        try {
            GameTestStages.global("id_and_mod", stage -> {
                stage.setItemEntries(new ArrayList<>(List.of(new ItemEntry("minecraft:diamond"))));
                stage.setMods(new ArrayList<>(List.of("minecraft")));
            });

            List<String> gating = StageLocks.engine().gatingStagesForItem(
                    "minecraft:diamond", "minecraft", new ItemStack(Items.DIAMOND), StageScope.GLOBAL);

            if (!gating.equals(List.of(GameTestStages.PREFIX + "id_and_mod"))) {
                helper.fail("expected the gating stage exactly once, got " + gating);
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
        }
    }

    @GameTest(template = HsGameTest.EMPTY)
    public static void everyGatingStageIsNamedInCandidateOrder(GameTestHelper helper) {
        try {
            GameTestStages.global("by_id", stage ->
                    stage.setItemEntries(new ArrayList<>(List.of(new ItemEntry("minecraft:diamond")))));
            GameTestStages.global("by_mod", stage ->
                    stage.setMods(new ArrayList<>(List.of("minecraft"))));

            List<String> gating = StageLocks.engine().gatingStagesForItem(
                    "minecraft:diamond", "minecraft", new ItemStack(Items.DIAMOND), StageScope.GLOBAL);

            // The relevance index lists id hits before mod hits, and that is the order the
            // caller gets — not the stage map's.
            if (!gating.equals(List.of(GameTestStages.PREFIX + "by_id", GameTestStages.PREFIX + "by_mod"))) {
                helper.fail("expected [by_id, by_mod] in candidate order, got " + gating);
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
        }
    }

    @GameTest(template = HsGameTest.EMPTY)
    public static void anIndividualStageLocksTheItemForThatPlayerOnly(GameTestHelper helper) {
        // Individual stages are the half that features keep forgetting; the item path has its
        // own copy of every rule, so it gets its own test.
        try {
            GameTestStages.individual("individual_item", stage ->
                    stage.setItemEntries(new ArrayList<>(List.of(new ItemEntry(LOCKED_ITEM)))));

            ServerPlayer player = GameTestPlayers.create(helper);

            if (!StageLockHelper.isItemLockedForPlayer(new ItemStack(Items.DIAMOND_SWORD),
                    player.getUUID())) {
                helper.fail(LOCKED_ITEM + " sits in an individual stage this player has not "
                        + "unlocked, but the lock engine reports it as available");
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
        }
    }

    @GameTest(template = HsGameTest.EMPTY)
    public static void anNbtCriterionIsNotAnsweredFromAnotherStack(GameTestHelper helper) {
        // The memo behind the item check remembers what gates an item, keyed by its id. That is
        // only legal while the answer cannot differ between two stacks of the same item — and an
        // NBT criterion is exactly what makes it differ. Get this wrong and one tagged sword's
        // verdict is served for every plain one, which reads as a config mistake, not a cache.
        try {
            JsonObject criterion = new JsonObject();
            criterion.addProperty("questItem", true);

            GameTestStages.global("nbt_lock", stage -> stage.setItemEntries(
                    new ArrayList<>(List.of(new ItemEntry(LOCKED_ITEM, criterion)))));

            ServerPlayer player = GameTestPlayers.create(helper);

            ItemStack tagged = new ItemStack(Items.DIAMOND_SWORD);
            CompoundTag tag = new CompoundTag();
            tag.putBoolean("questItem", true);
            tagged.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

            ItemStack plain = new ItemStack(Items.DIAMOND_SWORD);

            // Ask about the plain one first, so a memo would be filled with "not locked" before
            // the tagged one is ever seen. Asking the other way round would hide the fault.
            if (StageLockHelper.isItemLockedForPlayer(plain, player.getUUID())) {
                helper.fail("the plain sword matches no NBT criterion and must stay free");
                return;
            }
            if (!StageLockHelper.isItemLockedForPlayer(tagged, player.getUUID())) {
                helper.fail("the tagged sword matches the stage's NBT criterion and must be "
                        + "locked — it was answered from the plain sword's result");
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
        }
    }

    /** Two NBT variants on one entry, the Tinkers' "parts of cobalt or manyullyn" case. */
    private static NbtFilter materialVariants() {
        return NbtFilter.fromJson(com.google.gson.JsonParser.parseString(
                "[{\"Material\":\"cobalt\"},{\"Material\":\"manyullyn\"}]"));
    }

    private static ItemStack withMaterial(net.minecraft.world.item.Item item, String material) {
        ItemStack stack = new ItemStack(item);
        if (material != null) {
            CompoundTag tag = new CompoundTag();
            tag.putString("Material", material);
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
        return stack;
    }

    /** Both variants locked, a third material and the bare item free. Null when it holds. */
    private static String checkVariants(net.minecraft.world.item.Item item, ServerPlayer player) {
        for (String material : new String[]{"cobalt", "manyullyn"}) {
            if (!StageLockHelper.isItemLockedForPlayer(withMaterial(item, material), player.getUUID())) {
                return material + " matches one of the two variants and must be locked";
            }
        }
        if (StageLockHelper.isItemLockedForPlayer(withMaterial(item, "iron"), player.getUUID())) {
            return "iron matches neither variant and must stay free";
        }
        if (StageLockHelper.isItemLockedForPlayer(withMaterial(item, null), player.getUUID())) {
            return "an item without data matches neither variant and must stay free";
        }
        return null;
    }

    @GameTest(template = HsGameTest.EMPTY)
    public static void anItemEntryWithTwoNbtVariantsLocksBothAndNotAThird(GameTestHelper helper) {
        try {
            GameTestStages.global("nbt_variants_item", stage -> stage.setItemEntries(new ArrayList<>(List.of(
                    ItemEntry.withFilter("minecraft:paper", materialVariants(), null, null, null)))));
            String problem = checkVariants(Items.PAPER, GameTestPlayers.create(helper));
            if (problem != null) {
                helper.fail(problem);
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
        }
    }

    @GameTest(template = HsGameTest.EMPTY)
    public static void aTagEntryWithTwoNbtVariantsLocksBothAndNotAThird(GameTestHelper helper) {
        try {
            GameTestStages.global("nbt_variants_tag", stage -> stage.setTagEntries(new ArrayList<>(List.of(
                    NamedLockEntry.withFilter("minecraft:bookshelf_books", null, null, null, materialVariants())))));
            String problem = checkVariants(Items.BOOK, GameTestPlayers.create(helper));
            if (problem != null) {
                helper.fail(problem);
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
        }
    }

    @GameTest(template = HsGameTest.EMPTY)
    public static void unlockingAStageIsSeenImmediatelyByTheMaskPath(GameTestHelper helper) {
        // The item answer is remembered; the player's unlocked set is a mask rebuilt from a
        // version counter. This is the pair working together: what gates the item does not
        // change, what the player holds does, and the check has to notice within the same tick.
        StageData data = StageData.get(helper.getLevel());
        String stageId = GameTestStages.PREFIX + "mask_unlock";
        try {
            lockingStage("mask_unlock");
            ServerPlayer player = GameTestPlayers.create(helper);
            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);

            if (!StageLockHelper.isItemLockedForPlayer(sword, player.getUUID())) {
                helper.fail(LOCKED_ITEM + " should start out locked");
                return;
            }

            data.addStage(stageId);

            if (StageLockHelper.isItemLockedForPlayer(sword, player.getUUID())) {
                helper.fail("the stage was just unlocked, but the check still reports the item "
                        + "as locked — a cached player mask outlived its version counter");
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
            data.removeStage(stageId);
        }
    }

    @GameTest(template = HsGameTest.EMPTY)
    public static void unlockingAnIndividualStageIsSeenImmediately(GameTestHelper helper) {
        // The individual counterpart, and it needed writing: breaking the global mask's version
        // check failed two tests, breaking the individual one failed none. The per-player mask
        // is the half that goes stale per player, which is also the half nobody would notice.
        IndividualStageData data = IndividualStageData.get(helper.getLevel());
        String stageId = GameTestStages.PREFIX + "individual_mask";
        ServerPlayer player = GameTestPlayers.create(helper);
        try {
            GameTestStages.individual("individual_mask", stage ->
                    stage.setItemEntries(new ArrayList<>(List.of(new ItemEntry(LOCKED_ITEM)))));

            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);

            if (!StageLockHelper.isItemLockedForPlayer(sword, player.getUUID())) {
                helper.fail(LOCKED_ITEM + " sits in an individual stage this player has not "
                        + "unlocked and should start out locked");
                return;
            }

            data.addStage(player.getUUID(), stageId);

            if (StageLockHelper.isItemLockedForPlayer(sword, player.getUUID())) {
                helper.fail("the individual stage was just unlocked for this player, but the "
                        + "check still reports the item as locked — a cached player mask "
                        + "outlived its version counter");
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
            data.removeStage(player.getUUID(), stageId);
        }
    }

    // --- Action locks ---
    //
    // isItemActionLocked is a different question from isItemLocked, and until now nothing
    // watched it: it decides whether a recipe may be crafted, whether loot may drop and whether
    // an icon is drawn, and it runs on the furnace path once per tick. Both directions appear,
    // because an implementation that always says "blocked" passes the first case alone and one
    // that always says "free" passes the second.

    @GameTest(template = HsGameTest.EMPTY)
    public static void anActionListedOnTheEntryIsBlocked(GameTestHelper helper) {
        try {
            stageLockingActions("action_blocked", List.of("recipe"));

            if (!StageLockHelper.isActionLockedForServer(new ItemStack(Items.DIAMOND_SWORD), "recipe")) {
                helper.fail(LOCKED_ITEM + " lists \"recipe\" among its locked actions in a stage "
                        + "that is not unlocked, but the engine reports the action as allowed");
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
        }
    }

    @GameTest(template = HsGameTest.EMPTY)
    public static void anActionTheEntryDoesNotListIsFree(GameTestHelper helper) {
        try {
            stageLockingActions("action_allowed", List.of("recipe"));

            if (StageLockHelper.isActionLockedForServer(new ItemStack(Items.DIAMOND_SWORD), "loot")) {
                helper.fail(LOCKED_ITEM + " locks only \"recipe\", but \"loot\" was reported as "
                        + "blocked - the entry's action list is being ignored");
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
        }
    }

    @GameTest(template = HsGameTest.EMPTY)
    public static void anItemNoStageMentionsHasNoBlockedAction(GameTestHelper helper) {
        try {
            stageLockingActions("action_other_item", List.of("recipe"));

            // The path that made this worth guarding: an item no stage has ever heard of. The
            // candidate list is empty, so the answer is settled before anything is built to ask
            // the question with - and it must still be "free", not "free by accident".
            if (StageLockHelper.isActionLockedForServer(new ItemStack(Items.STONE), "recipe")) {
                helper.fail("minecraft:stone appears in no stage, but an action on it was "
                        + "reported as blocked");
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
        }
    }

    // --- Mod entries, narrowed (Issue #117) ---
    //
    // The item tests above cover the item tab. A mod entry is the one a pack reaches for to gate
    // a whole namespace at once, and it is where the narrowing was reported broken: an
    // individual stage locking "create" for nothing but recipes froze everything else the mod
    // owned. Both the narrowed list and the empty one are asked about, because they used to be
    // written to disk as the same file.

    @GameTest(template = HsGameTest.EMPTY)
    public static void aModEntryNarrowedToOneActionLeavesTheRestFree(GameTestHelper helper) {
        try {
            individualStageLockingMod("mod_narrowed", List.of("recipe"));
            ServerPlayer player = GameTestPlayers.create(helper);
            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);

            if (!StageLockHelper.isActionLockedByIndividualStage(sword, player.getUUID(), "recipe")) {
                helper.fail("the mod entry lists \"recipe\", but the engine reports it as allowed");
                return;
            }
            for (String free : List.of("pickup", "use", "equip", "break")) {
                if (StageLockHelper.isActionLockedByIndividualStage(sword, player.getUUID(), free)) {
                    helper.fail("the mod entry locks only \"recipe\", but \"" + free + "\" was "
                            + "reported as blocked - the entry's action list is being ignored");
                    return;
                }
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
        }
    }

    @GameTest(template = HsGameTest.EMPTY)
    public static void aModEntryWithEveryActionClearedBlocksNothing(GameTestHelper helper) {
        try {
            individualStageLockingMod("mod_cleared", List.of());
            ServerPlayer player = GameTestPlayers.create(helper);
            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);

            for (String action : net.bananemdnsa.historystages.api.lock.LockActions.ITEM) {
                if (StageLockHelper.isActionLockedByIndividualStage(sword, player.getUUID(), action)) {
                    helper.fail("every action was cleared on the mod entry, but \"" + action
                            + "\" was reported as blocked");
                    return;
                }
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
        }
    }

    // --- Fixed lock actions ---
    //
    // A fixed action takes the stage's value on every entry; the rest stays the entry's own. Each
    // test fixes one action each way, so both directions are seen through the real lock path.

    @GameTest(template = HsGameTest.EMPTY)
    public static void fixedActionsWinOverANarrowedItemEntry(GameTestHelper helper) {
        try {
            GameTestStages.global("fixed_actions_item", stage -> {
                stage.setItemEntries(new ArrayList<>(List.of(
                        new ItemEntry(LOCKED_ITEM, null, new ArrayList<>(List.of("pickup", "loot"))))));
                stage.setFixedItemLockActions(new java.util.LinkedHashMap<>(
                        java.util.Map.of("use", true, "loot", false)));
            });
            ItemStack stack = new ItemStack(Items.DIAMOND_SWORD);

            if (!StageLockHelper.isActionLockedForServer(stack, "use")) {
                helper.fail("\"use\" is fixed as locked, but it was reported as allowed - "
                        + "the fixed actions are being ignored");
                return;
            }
            if (StageLockHelper.isActionLockedForServer(stack, "loot")) {
                helper.fail("\"loot\" is fixed as allowed, but the entry's own lock still blocked it");
                return;
            }
            if (!StageLockHelper.isActionLockedForServer(stack, "pickup")) {
                helper.fail("\"pickup\" is not fixed and the entry locks it, but it was reported as allowed");
                return;
            }
            if (StageLockHelper.isActionLockedForServer(stack, "equip")) {
                helper.fail("\"equip\" is neither fixed nor in the entry, but it was reported as blocked");
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
        }
    }

    @GameTest(template = HsGameTest.EMPTY)
    public static void fixedActionsReachAModEntryOnAnIndividualStage(GameTestHelper helper) {
        try {
            GameTestStages.individual("fixed_actions_mod", stage -> {
                // No list of its own: the mod entry locks every action until one is fixed as allowed.
                stage.setModEntries(new ArrayList<>(List.of(new NamedLockEntry("minecraft"))));
                stage.setFixedItemLockActions(new java.util.LinkedHashMap<>(java.util.Map.of("pickup", false)));
            });
            ServerPlayer player = GameTestPlayers.create(helper);
            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);

            if (StageLockHelper.isActionLockedByIndividualStage(sword, player.getUUID(), "pickup")) {
                helper.fail("\"pickup\" is fixed as allowed, but the individual check still blocked it");
                return;
            }
            if (!StageLockHelper.isActionLockedByIndividualStage(sword, player.getUUID(), "use")) {
                helper.fail("the mod entry locks everything that is not fixed, but \"use\" was allowed");
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
        }
    }

    // A cow locked for every interaction, with "milk" fixed as allowed and "breed" left alone.
    // Asked through the engine for both scopes, since interaction locks exist on both.

    @GameTest(template = HsGameTest.EMPTY)
    public static void aFixedInteractionActionReachesAGlobalStage(GameTestHelper helper) {
        try {
            GameTestStages.global("fixed_interaction", LockTests::cowWithMilkFixedAsAllowed);
            checkFixedInteraction(helper, StageScope.GLOBAL);
        } finally {
            GameTestStages.removeAll();
        }
    }

    @GameTest(template = HsGameTest.EMPTY)
    public static void aFixedInteractionActionReachesAnIndividualStage(GameTestHelper helper) {
        try {
            GameTestStages.individual("fixed_interaction_ind", LockTests::cowWithMilkFixedAsAllowed);
            checkFixedInteraction(helper, StageScope.INDIVIDUAL);
        } finally {
            GameTestStages.removeAll();
        }
    }

    private static void cowWithMilkFixedAsAllowed(net.bananemdnsa.historystages.data.StageEntry stage) {
        stage.getEntities().setInteractionlock(new ArrayList<>(List.of(
                new net.bananemdnsa.historystages.data.lock.entity.EntityInteractionLockEntry("minecraft:cow"))));
        stage.setFixedInteractionLockActions(new java.util.LinkedHashMap<>(java.util.Map.of("milk", false)));
    }

    private static void checkFixedInteraction(GameTestHelper helper, StageScope scope) {
        var engine = StageLocks.engine();
        if (!engine.gatingStagesForEntityInteraction("minecraft:cow", "milk", ItemStack.EMPTY, scope).isEmpty()) {
            helper.fail("\"milk\" is fixed as allowed, but the " + scope + " lock engine still blocks it");
            return;
        }
        if (engine.gatingStagesForEntityInteraction("minecraft:cow", "breed", ItemStack.EMPTY, scope).isEmpty()) {
            helper.fail("\"breed\" is not fixed and the cow locks everything, but the " + scope
                    + " lock engine let it through");
            return;
        }
        helper.succeed();
    }

    // An NBT filter on entity locks is checked against the entity's real saved data, which a unit
    // test cannot produce. A stage locks oak boats only; a birch boat must stay free.

    @GameTest(template = HsGameTest.EMPTY)
    public static void anEntityNbtFilterLocksOnlyMatchingBoats(GameTestHelper helper) {
        try {
            com.google.gson.JsonObject oak = new com.google.gson.JsonObject();
            oak.addProperty("Type", "oak");
            var filter = net.bananemdnsa.historystages.data.NbtFilter.of(List.of(oak));
            GameTestStages.global("oak_boats", stage -> {
                stage.getEntities().setInteractionlock(new ArrayList<>(List.of(
                        new net.bananemdnsa.historystages.data.lock.entity.EntityInteractionLockEntry(
                                "minecraft:boat", null, null, filter))));
                stage.getEntities().setAttacklockEntries(List.of(
                        new net.bananemdnsa.historystages.data.lock.entity.EntityAttackLockEntry("minecraft:boat", filter)));
            });

            var oakBoat = helper.spawn(net.minecraft.world.entity.EntityType.BOAT, 1, 2, 1);
            oakBoat.setVariant(net.minecraft.world.entity.vehicle.Boat.Type.OAK);
            var birchBoat = helper.spawn(net.minecraft.world.entity.EntityType.BOAT, 3, 2, 1);
            birchBoat.setVariant(net.minecraft.world.entity.vehicle.Boat.Type.BIRCH);

            var engine = StageLocks.engine();
            var oakMatches = net.bananemdnsa.historystages.data.lock.entity.EntityNbt.matcherFor(oakBoat);
            var birchMatches = net.bananemdnsa.historystages.data.lock.entity.EntityNbt.matcherFor(birchBoat);

            if (engine.gatingStagesForEntityInteraction("minecraft:boat", "mount", ItemStack.EMPTY,
                    oakMatches, StageScope.GLOBAL).isEmpty()) {
                helper.fail("the oak boat matches the filter, but mounting it was not locked");
                return;
            }
            if (!engine.gatingStagesForEntityInteraction("minecraft:boat", "mount", ItemStack.EMPTY,
                    birchMatches, StageScope.GLOBAL).isEmpty()) {
                helper.fail("the birch boat does not match the filter, but mounting it was locked");
                return;
            }
            if (engine.gatingStagesForEntityAttack("minecraft:boat", oakMatches, StageScope.GLOBAL).isEmpty()
                    || !engine.gatingStagesForEntityAttack("minecraft:boat", birchMatches, StageScope.GLOBAL).isEmpty()) {
                helper.fail("the attack lock did not follow the NBT filter");
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
        }
    }

    // Big mod vehicles (Small Ships) are clicked through helper entities with a type of their own
    // that pass the click on to the vehicle. The lock on the vehicle has to hold there too.

    @GameTest(template = HsGameTest.EMPTY)
    public static void aLockedVehicleIsLockedThroughItsHitboxParts(GameTestHelper helper) {
        try {
            GameTestStages.global("locked_boat", stage -> stage.getEntities().setInteractionlock(
                    new ArrayList<>(List.of(
                            new net.bananemdnsa.historystages.data.lock.entity.EntityInteractionLockEntry("minecraft:boat")))));
            ServerPlayer player = GameTestPlayers.create(helper);
            var boat = helper.spawn(net.minecraft.world.entity.EntityType.BOAT, 1, 2, 1);
            var cart = helper.spawn(net.minecraft.world.entity.EntityType.MINECART, 3, 2, 1);

            if (!clickIsBlocked(player, boat)) {
                helper.fail("the boat is locked, but clicking it directly went through");
                return;
            }
            if (!clickIsBlocked(player, new HitboxPart(boat))) {
                helper.fail("the boat is locked, but clicking one of its hitbox parts went through");
                return;
            }
            if (clickIsBlocked(player, new HitboxPart(cart))) {
                helper.fail("the minecart is not locked, but clicking its hitbox part was blocked");
                return;
            }
            helper.succeed();
        } finally {
            GameTestStages.removeAll();
        }
    }

    /** Whether both forms of the right-click are cancelled; either one alone can seat the player. */
    private static boolean clickIsBlocked(ServerPlayer player, net.minecraft.world.entity.Entity target) {
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        boolean plain = EventBus.post(new PlayerInteractEvent.EntityInteract(player, hand, target)).isCanceled();
        boolean specific = EventBus.post(new PlayerInteractEvent.EntityInteractSpecific(player, hand, target,
                net.minecraft.world.phys.Vec3.ZERO)).isCanceled();
        return plain && specific;
    }

    /** Stands in for a mod's hitbox entity: its own type, and a parent it belongs to. */
    public static final class HitboxPart extends net.minecraft.world.entity.Marker {
        private final net.minecraft.world.entity.Entity parent;

        HitboxPart(net.minecraft.world.entity.Entity parent) {
            super(net.minecraft.world.entity.EntityType.MARKER, parent.level());
            this.parent = parent;
            setPos(parent.position());
        }

        public net.minecraft.world.entity.Entity getParent() {
            return parent;
        }
    }

    /** An individual stage locking the whole {@code minecraft} namespace, for the named actions. */
    private static void individualStageLockingMod(String name, List<String> actions) {
        GameTestStages.individual(name, stage -> stage.setModEntries(new ArrayList<>(
                List.of(new NamedLockEntry("minecraft", new ArrayList<>(actions))))));
    }

    /** A stage locking {@link #LOCKED_ITEM} for only the named actions. */
    private static void stageLockingActions(String name, List<String> actions) {
        GameTestStages.global(name, stage -> stage.setItemEntries(new ArrayList<>(
                List.of(new ItemEntry(LOCKED_ITEM, null, new ArrayList<>(actions))))));
    }

    /** A stage that locks {@link #LOCKED_ITEM}, written the way the editor tab writes it. */
    private static void lockingStage(String name) {
        GameTestStages.global(name, stage ->
                stage.setItemEntries(new ArrayList<>(List.of(new ItemEntry(LOCKED_ITEM)))));
    }
}
