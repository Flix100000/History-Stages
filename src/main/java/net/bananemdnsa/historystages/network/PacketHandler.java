package net.bananemdnsa.historystages.network;
import net.bananemdnsa.historystages.reload.BackgroundReload;
import net.bananemdnsa.historystages.reload.LightReload;
import net.bananemdnsa.historystages.reload.StageReloadMode;
import net.bananemdnsa.historystages.reload.ReloadStats;

import net.bananemdnsa.historystages.network.serverbound.RequestTradeGoodsPacket;
import net.bananemdnsa.historystages.network.clientbound.SyncTradeGoodsPacket;
import net.bananemdnsa.historystages.network.clientbound.SyncZoneSelectionPacket;
import net.bananemdnsa.historystages.network.clientbound.SyncZoneShapesPacket;
import net.bananemdnsa.historystages.network.serverbound.RequestZoneSelectionPacket;
import net.bananemdnsa.historystages.network.clientbound.TradeLockedPacket;
import net.bananemdnsa.historystages.network.clientbound.SyncVisualConfigPacket;
import net.bananemdnsa.historystages.network.serverbound.TakeLecternScrollPacket;
import net.bananemdnsa.historystages.network.serverbound.SaveStageGraphStylePacket;
import net.bananemdnsa.historystages.network.serverbound.SaveGraphHiddenEdgesPacket;
import net.bananemdnsa.historystages.network.serverbound.SaveDisguisePacket;
import net.bananemdnsa.historystages.network.serverbound.SaveStageGraphInfoPacket;
import net.bananemdnsa.historystages.network.serverbound.SaveGraphConfigPacket;
import net.bananemdnsa.historystages.network.serverbound.RearrangeGraphPacket;
import net.bananemdnsa.historystages.network.serverbound.PedestalControlPacket;
import net.bananemdnsa.historystages.network.clientbound.OpenLecternScrollPacket;
import net.bananemdnsa.historystages.network.serverbound.ToggleStructureVizPacket;
import net.bananemdnsa.historystages.network.serverbound.ToggleStageLockPacket;
import net.bananemdnsa.historystages.network.serverbound.ToggleIndividualStageLockPacket;
import net.bananemdnsa.historystages.network.clientbound.SyncTemporaryCountsPacket;
import net.bananemdnsa.historystages.network.clientbound.SyncIndividualStatesPacket;
import net.bananemdnsa.historystages.network.clientbound.SyncDependencyStatusPacket;
import net.bananemdnsa.historystages.network.serverbound.SaveStagePacket;
import net.bananemdnsa.historystages.network.serverbound.SaveGraphPositionsPacket;
import net.bananemdnsa.historystages.network.serverbound.SaveConfigPacket;
import net.bananemdnsa.historystages.network.serverbound.RequestTemporaryCountsPacket;
import net.bananemdnsa.historystages.network.serverbound.RequestStructureDebugPacket;
import net.bananemdnsa.historystages.network.serverbound.RequestStageDependencyPacket;
import net.bananemdnsa.historystages.network.serverbound.RequestIndividualStatesPacket;
import net.bananemdnsa.historystages.network.serverbound.RequestEditorDataPacket;
import net.bananemdnsa.historystages.network.serverbound.SaveStageShowcasePacket;
import net.bananemdnsa.historystages.network.serverbound.SaveGraphDecorPacket;
import net.bananemdnsa.historystages.network.serverbound.SaveDisguisePacket;
import net.bananemdnsa.historystages.network.serverbound.SaveStylePresetPacket;
import net.bananemdnsa.historystages.network.serverbound.DeleteStylePresetPacket;
import net.bananemdnsa.historystages.network.serverbound.AssignStylePresetPacket;
import net.bananemdnsa.historystages.network.clientbound.SyncLockBordersPacket;
import net.bananemdnsa.historystages.network.clientbound.EditorFeedbackPacket;
import net.bananemdnsa.historystages.network.clientbound.LockFeedbackPacket;
import net.bananemdnsa.historystages.network.serverbound.RequestClusterShapesPacket;
import net.bananemdnsa.historystages.network.serverbound.RenameFolderPacket;
import net.bananemdnsa.historystages.network.serverbound.MoveStagesPacket;
import net.bananemdnsa.historystages.network.serverbound.MoveFoldersPacket;
import net.bananemdnsa.historystages.network.clientbound.EditorSyncPacket;
import net.bananemdnsa.historystages.network.serverbound.DepositDependencyPacket;
import net.bananemdnsa.historystages.network.serverbound.DeleteStagePacket;
import net.bananemdnsa.historystages.network.serverbound.DeleteFolderPacket;
import net.bananemdnsa.historystages.network.serverbound.CreateFolderPacket;
import net.bananemdnsa.historystages.network.serverbound.CheckDependencyPacket;
import net.bananemdnsa.historystages.network.clientbound.SyncStructureRegistryPacket;
import net.bananemdnsa.historystages.network.clientbound.SyncStagesPacket;
import net.bananemdnsa.historystages.network.clientbound.SyncStageDefinitionsPacket;
import net.bananemdnsa.historystages.network.clientbound.SyncIndividualStagesPacket;
import net.bananemdnsa.historystages.network.clientbound.SyncLostStagesPacket;
import net.bananemdnsa.historystages.network.clientbound.SyncGraphConfigPacket;
import net.bananemdnsa.historystages.network.clientbound.SyncConfigPacket;
import net.bananemdnsa.historystages.network.clientbound.StageUnlockedToastPacket;
import net.bananemdnsa.historystages.HistoryStages;
import net.bananemdnsa.historystages.data.lock.UngatedRecipes;
import net.bananemdnsa.historystages.data.lock.recipe.VisibleRecipes;
import net.bananemdnsa.historystages.util.DebugLogger;
import net.minecraft.network.protocol.game.ClientboundUpdateRecipesPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class PacketHandler {
        /**
         * Bumped to "11" when the stage definitions sync went gzipped. A client on the old
         * protocol reading the new format gets a decoder exception and a dropped connection; a
         * version mismatch gets it the "incompatible mod" screen instead, which is the same
         * information a player can act on.
         * "13" for 6.2.0: new slot and prune messages, and the lock feedback carries its subject.
         * "14" for 6.3.0: new message for the graph lines a stage hides.
         * "15" for 6.4.0: showcase and decoration messages, and the definitions sync carries the decoration.
         */
        private static final String PROTOCOL_VERSION = "15";
        public static final SimpleChannel INSTANCE = NetworkRegistry.newSimpleChannel(
                        new ResourceLocation(HistoryStages.MOD_ID, "main"),
                        () -> PROTOCOL_VERSION,
                        PROTOCOL_VERSION::equals,
                        PROTOCOL_VERSION::equals);

        public static void register() {
                int id = 0;
                INSTANCE.registerMessage(id++, SyncStagesPacket.class, SyncStagesPacket::encode,
                                SyncStagesPacket::decode,
                                SyncStagesPacket::handle);
                INSTANCE.registerMessage(id++, StageUnlockedToastPacket.class, StageUnlockedToastPacket::encode,
                                StageUnlockedToastPacket::decode, StageUnlockedToastPacket::handle);
                INSTANCE.registerMessage(id++, RequestEditorDataPacket.class, RequestEditorDataPacket::encode,
                                RequestEditorDataPacket::decode, RequestEditorDataPacket::handle);
                INSTANCE.registerMessage(id++, EditorSyncPacket.class, EditorSyncPacket::encode,
                                EditorSyncPacket::decode,
                                EditorSyncPacket::handle);
                INSTANCE.registerMessage(id++, SaveStagePacket.class, SaveStagePacket::encode, SaveStagePacket::decode,
                                SaveStagePacket::handle);
                INSTANCE.registerMessage(id++, DeleteStagePacket.class, DeleteStagePacket::encode,
                                DeleteStagePacket::decode,
                                DeleteStagePacket::handle);
                INSTANCE.registerMessage(id++, ToggleStageLockPacket.class, ToggleStageLockPacket::encode,
                                ToggleStageLockPacket::decode, ToggleStageLockPacket::handle);
                INSTANCE.registerMessage(id++, SaveConfigPacket.class, SaveConfigPacket::encode,
                                SaveConfigPacket::decode,
                                SaveConfigPacket::handle);
                INSTANCE.registerMessage(id++, SyncStageDefinitionsPacket.class, SyncStageDefinitionsPacket::encode,
                                SyncStageDefinitionsPacket::decode, SyncStageDefinitionsPacket::handle);
                INSTANCE.registerMessage(id++, SyncConfigPacket.class, SyncConfigPacket::encode,
                                SyncConfigPacket::decode,
                                SyncConfigPacket::handle);
                INSTANCE.registerMessage(id++, SyncIndividualStagesPacket.class, SyncIndividualStagesPacket::encode,
                                SyncIndividualStagesPacket::decode, SyncIndividualStagesPacket::handle);
                INSTANCE.registerMessage(id++, CheckDependencyPacket.class, CheckDependencyPacket::encode,
                                CheckDependencyPacket::decode, CheckDependencyPacket::handle);
                INSTANCE.registerMessage(id++, SyncDependencyStatusPacket.class, SyncDependencyStatusPacket::encode,
                                SyncDependencyStatusPacket::decode, SyncDependencyStatusPacket::handle);
                INSTANCE.registerMessage(id++, DepositDependencyPacket.class, DepositDependencyPacket::toBytes,
                                DepositDependencyPacket::new, DepositDependencyPacket::handle);
                INSTANCE.registerMessage(id++, SyncStructureRegistryPacket.class, SyncStructureRegistryPacket::encode,
                                SyncStructureRegistryPacket::decode, SyncStructureRegistryPacket::handle);
                INSTANCE.registerMessage(id++, LockFeedbackPacket.class, LockFeedbackPacket::encode,
                                LockFeedbackPacket::decode, LockFeedbackPacket::handle);
                INSTANCE.registerMessage(id++, RequestStructureDebugPacket.class,
                                RequestStructureDebugPacket::encode,
                                RequestStructureDebugPacket::decode, RequestStructureDebugPacket::handle);
                INSTANCE.registerMessage(id++, EditorFeedbackPacket.class,
                                EditorFeedbackPacket::encode,
                                EditorFeedbackPacket::decode, EditorFeedbackPacket::handle);
                INSTANCE.registerMessage(id++, SyncLockBordersPacket.class,
                                SyncLockBordersPacket::encode,
                                SyncLockBordersPacket::decode, SyncLockBordersPacket::handle);
                INSTANCE.registerMessage(id++, RequestClusterShapesPacket.class,
                                RequestClusterShapesPacket::encode,
                                RequestClusterShapesPacket::decode, RequestClusterShapesPacket::handle);
                INSTANCE.registerMessage(id++, ToggleStructureVizPacket.class,
                                ToggleStructureVizPacket::encode,
                                ToggleStructureVizPacket::decode, ToggleStructureVizPacket::handle);
                INSTANCE.registerMessage(id++, RequestTemporaryCountsPacket.class,
                                RequestTemporaryCountsPacket::encode,
                                RequestTemporaryCountsPacket::decode, RequestTemporaryCountsPacket::handle);
                INSTANCE.registerMessage(id++, SyncTemporaryCountsPacket.class,
                                SyncTemporaryCountsPacket::encode,
                                SyncTemporaryCountsPacket::decode, SyncTemporaryCountsPacket::handle);
                INSTANCE.registerMessage(id++, RequestIndividualStatesPacket.class,
                                RequestIndividualStatesPacket::encode,
                                RequestIndividualStatesPacket::decode, RequestIndividualStatesPacket::handle);
                INSTANCE.registerMessage(id++, SyncIndividualStatesPacket.class,
                                SyncIndividualStatesPacket::encode,
                                SyncIndividualStatesPacket::decode, SyncIndividualStatesPacket::handle);
                INSTANCE.registerMessage(id++, ToggleIndividualStageLockPacket.class,
                                ToggleIndividualStageLockPacket::encode,
                                ToggleIndividualStageLockPacket::decode,
                                ToggleIndividualStageLockPacket::handle);
                INSTANCE.registerMessage(id++, CreateFolderPacket.class,
                                CreateFolderPacket::encode,
                                CreateFolderPacket::decode, CreateFolderPacket::handle);
                INSTANCE.registerMessage(id++, RenameFolderPacket.class,
                                RenameFolderPacket::encode,
                                RenameFolderPacket::decode, RenameFolderPacket::handle);
                INSTANCE.registerMessage(id++, DeleteFolderPacket.class,
                                DeleteFolderPacket::encode,
                                DeleteFolderPacket::decode, DeleteFolderPacket::handle);
                INSTANCE.registerMessage(id++, MoveStagesPacket.class,
                                MoveStagesPacket::encode,
                                MoveStagesPacket::decode, MoveStagesPacket::handle);
                INSTANCE.registerMessage(id++, MoveFoldersPacket.class,
                                MoveFoldersPacket::encode,
                                MoveFoldersPacket::decode, MoveFoldersPacket::handle);
                INSTANCE.registerMessage(id++, SyncGraphConfigPacket.class,
                                SyncGraphConfigPacket::encode,
                                SyncGraphConfigPacket::decode, SyncGraphConfigPacket::handle);
                INSTANCE.registerMessage(id++, SyncVisualConfigPacket.class, SyncVisualConfigPacket::encode,
                                SyncVisualConfigPacket::decode, SyncVisualConfigPacket::handle);
                INSTANCE.registerMessage(id++, RequestTradeGoodsPacket.class, RequestTradeGoodsPacket::encode,
                                RequestTradeGoodsPacket::decode, RequestTradeGoodsPacket::handle);
                INSTANCE.registerMessage(id++, TradeLockedPacket.class, TradeLockedPacket::encode,
                                TradeLockedPacket::decode, TradeLockedPacket::handle);
                INSTANCE.registerMessage(id++, SyncTradeGoodsPacket.class, SyncTradeGoodsPacket::encode,
                                SyncTradeGoodsPacket::decode, SyncTradeGoodsPacket::handle);
                INSTANCE.registerMessage(id++, SyncZoneSelectionPacket.class, SyncZoneSelectionPacket::encode,
                                SyncZoneSelectionPacket::decode, SyncZoneSelectionPacket::handle);
                INSTANCE.registerMessage(id++, SyncZoneShapesPacket.class, SyncZoneShapesPacket::encode,
                                SyncZoneShapesPacket::decode, SyncZoneShapesPacket::handle);
                INSTANCE.registerMessage(id++, RequestZoneSelectionPacket.class, RequestZoneSelectionPacket::encode,
                                RequestZoneSelectionPacket::decode, RequestZoneSelectionPacket::handle);
                INSTANCE.registerMessage(id++, RequestStageDependencyPacket.class,
                                RequestStageDependencyPacket::encode,
                                RequestStageDependencyPacket::decode, RequestStageDependencyPacket::handle);
                INSTANCE.registerMessage(id++, SaveGraphPositionsPacket.class,
                                SaveGraphPositionsPacket::encode,
                                SaveGraphPositionsPacket::decode, SaveGraphPositionsPacket::handle);
                INSTANCE.registerMessage(id++, RearrangeGraphPacket.class,
                                RearrangeGraphPacket::encode,
                                RearrangeGraphPacket::decode, RearrangeGraphPacket::handle);
                INSTANCE.registerMessage(id++, SaveStageGraphInfoPacket.class,
                                SaveStageGraphInfoPacket::encode,
                                SaveStageGraphInfoPacket::decode, SaveStageGraphInfoPacket::handle);
                INSTANCE.registerMessage(id++, SaveGraphConfigPacket.class,
                                SaveGraphConfigPacket::encode,
                                SaveGraphConfigPacket::decode, SaveGraphConfigPacket::handle);
                INSTANCE.registerMessage(id++, SaveStageShowcasePacket.class,
                                SaveStageShowcasePacket::encode,
                                SaveStageShowcasePacket::decode, SaveStageShowcasePacket::handle);
                INSTANCE.registerMessage(id++, SaveGraphDecorPacket.class,
                                SaveGraphDecorPacket::encode,
                                SaveGraphDecorPacket::decode, SaveGraphDecorPacket::handle);
                INSTANCE.registerMessage(id++, SaveStageGraphStylePacket.class,
                                SaveStageGraphStylePacket::encode,
                                SaveStageGraphStylePacket::decode, SaveStageGraphStylePacket::handle);
                INSTANCE.registerMessage(id++, SaveGraphHiddenEdgesPacket.class,
                                SaveGraphHiddenEdgesPacket::encode,
                                SaveGraphHiddenEdgesPacket::decode, SaveGraphHiddenEdgesPacket::handle);
                INSTANCE.registerMessage(id++, SaveDisguisePacket.class,
                                SaveDisguisePacket::encode,
                                SaveDisguisePacket::decode, SaveDisguisePacket::handle);
                INSTANCE.registerMessage(id++, SaveStylePresetPacket.class,
                                SaveStylePresetPacket::encode,
                                SaveStylePresetPacket::decode, SaveStylePresetPacket::handle);
                INSTANCE.registerMessage(id++, DeleteStylePresetPacket.class,
                                DeleteStylePresetPacket::encode,
                                DeleteStylePresetPacket::decode, DeleteStylePresetPacket::handle);
                INSTANCE.registerMessage(id++, AssignStylePresetPacket.class,
                                AssignStylePresetPacket::encode,
                                AssignStylePresetPacket::decode, AssignStylePresetPacket::handle);
                INSTANCE.registerMessage(id++, SyncLostStagesPacket.class,
                                SyncLostStagesPacket::encode,
                                SyncLostStagesPacket::decode, SyncLostStagesPacket::handle);
                INSTANCE.registerMessage(id++, PedestalControlPacket.class,
                                PedestalControlPacket::encode,
                                PedestalControlPacket::decode, PedestalControlPacket::handle);
                INSTANCE.registerMessage(id++, OpenLecternScrollPacket.class,
                                OpenLecternScrollPacket::encode,
                                OpenLecternScrollPacket::decode, OpenLecternScrollPacket::handle);
                INSTANCE.registerMessage(id++, TakeLecternScrollPacket.class,
                                TakeLecternScrollPacket::encode,
                                TakeLecternScrollPacket::decode, TakeLecternScrollPacket::handle);
                INSTANCE.registerMessage(id++, net.bananemdnsa.historystages.network.clientbound.PruneUnknownPreviewPacket.class,
                                net.bananemdnsa.historystages.network.clientbound.PruneUnknownPreviewPacket::encode,
                                net.bananemdnsa.historystages.network.clientbound.PruneUnknownPreviewPacket::decode,
                                net.bananemdnsa.historystages.network.clientbound.PruneUnknownPreviewPacket::handle);
                INSTANCE.registerMessage(id++, net.bananemdnsa.historystages.network.serverbound.PruneUnknownEntriesPacket.class,
                                net.bananemdnsa.historystages.network.serverbound.PruneUnknownEntriesPacket::encode,
                                net.bananemdnsa.historystages.network.serverbound.PruneUnknownEntriesPacket::decode,
                                net.bananemdnsa.historystages.network.serverbound.PruneUnknownEntriesPacket::handle);
                INSTANCE.registerMessage(id++, net.bananemdnsa.historystages.network.clientbound.SlotTargetPacket.class,
                                net.bananemdnsa.historystages.network.clientbound.SlotTargetPacket::encode,
                                net.bananemdnsa.historystages.network.clientbound.SlotTargetPacket::decode,
                                net.bananemdnsa.historystages.network.clientbound.SlotTargetPacket::handle);
                INSTANCE.registerMessage(id++, net.bananemdnsa.historystages.network.serverbound.SlotPickModePacket.class,
                                net.bananemdnsa.historystages.network.serverbound.SlotPickModePacket::encode,
                                net.bananemdnsa.historystages.network.serverbound.SlotPickModePacket::decode,
                                net.bananemdnsa.historystages.network.serverbound.SlotPickModePacket::handle);
        }

        // Send the locked-structure border BBs to a specific player.
        public static void sendLockBordersToPlayer(SyncLockBordersPacket packet, ServerPlayer player) {
                INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }

        // Send editor-styled toast feedback to a specific player
        public static void sendEditorFeedback(EditorFeedbackPacket packet, ServerPlayer player) {
                INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }

        // Send lock feedback (dimension or mob) to a specific player — client decides display
        public static void sendLockFeedbackToPlayer(LockFeedbackPacket packet, ServerPlayer player) {
                INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }

        // Send structure registry to a specific player (on login)
        public static void sendStructureRegistryToPlayer(SyncStructureRegistryPacket packet, ServerPlayer player) {
                INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }

        // Hilfsmethode, um das Paket an alle Spieler zu senden
        public static void sendToAll(SyncStagesPacket packet) {
                INSTANCE.send(PacketDistributor.ALL.noArg(), packet);
        }

        // Hilfsmethode, um das Paket an einen bestimmten Spieler zu senden (z.B. beim
        // Login)
        public static void sendToPlayer(SyncStagesPacket packet, ServerPlayer player) {
                INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }

        // Toast-Benachrichtigung an alle Spieler senden
        public static void sendToastToAll(StageUnlockedToastPacket packet) {
                INSTANCE.send(PacketDistributor.ALL.noArg(), packet);
        }

        // Send an unlock toast to a specific player (e.g. individual-stage unlock)
        public static void sendToastToPlayer(StageUnlockedToastPacket packet, ServerPlayer player) {
                INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }

        // Send stage definitions to a specific player (e.g. on login)
        public static void sendDefinitionsToPlayer(SyncStageDefinitionsPacket packet, ServerPlayer player) {
                INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }

        // Send stage definitions to all players (e.g. after editor save/delete)
        public static void sendDefinitionsToAll(SyncStageDefinitionsPacket packet) {
                INSTANCE.send(PacketDistributor.ALL.noArg(), packet);
        }

        // Send config to a specific player (e.g. on login)
        public static void sendConfigToPlayer(SyncConfigPacket packet, ServerPlayer player) {
                INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }

        // Send config to all players (e.g. after admin saves config)
        public static void sendConfigToAll(SyncConfigPacket packet) {
                INSTANCE.send(PacketDistributor.ALL.noArg(), packet);
        }

        // Send individual stages to a specific player
        public static void sendIndividualStagesToPlayer(SyncIndividualStagesPacket packet, ServerPlayer player) {
                INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }

        // Send graph.toml to a specific player (e.g. on login)
        public static void sendGraphConfigToPlayer(SyncGraphConfigPacket packet, ServerPlayer player) {
                INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }

        public static void sendLostStagesToPlayer(SyncLostStagesPacket packet, ServerPlayer player) {
                INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }

        // Send graph.toml to all players (e.g. after admin saves the graph config)
        public static void sendGraphConfigToAll(SyncGraphConfigPacket packet) {
                INSTANCE.send(PacketDistributor.ALL.noArg(), packet);
        }

        public static void sendVisualConfigToPlayer(SyncVisualConfigPacket packet, ServerPlayer player) {
                INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }

        public static void sendVisualConfigToAll(SyncVisualConfigPacket packet) {
                INSTANCE.send(PacketDistributor.ALL.noArg(), packet);
        }

        /** Never broadcast: a zone selection is the marking player's own business. */
        public static void sendZoneSelection(SyncZoneSelectionPacket packet, ServerPlayer player) {
                INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }

        /** Also per player: which zones are locked differs between them, and so does what they see. */
        public static void sendZoneShapes(SyncZoneShapesPacket packet, ServerPlayer player) {
                INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }

        /** The trade goods the editor picker offers. Answer to a request, so never broadcast. */
        public static void sendTradeGoodsToPlayer(SyncTradeGoodsPacket packet, ServerPlayer player) {
                INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }

        /** Why the trade window that just opened is empty. Sent right after the window itself. */
        public static void sendTradeLockedToPlayer(TradeLockedPacket packet, ServerPlayer player) {
                INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }

        // Send a packet from client to server
        public static void sendToServer(Object packet) {
                INSTANCE.sendToServer(packet);
        }

        /**
         * Asks for whatever a change to what is gated needs. Carried out by
         * {@link #runRequestedLockReload} at the end of the tick.
         *
         * <p>Only asks, so that unlocking three stages in the same tick — a quest handing out a
         * bundle, an auto-trigger catching up — ends in one piece of work rather than three.
         */
        public static void reloadForLockChange(MinecraftServer server) {
                reloadRequested = true;
        }

        /**
         * Carries out a requested reload, at most once per tick, and picks the cheapest one that
         * will do.
         *
         * <p><strong>Resending is the normal case.</strong> The gate itself needs nothing: it is
         * consulted when a recipe is asked for, so it flips the moment the stage does. What the
         * resend is for is the clients — it is what makes JEI notice, and without it items hidden
         * by a stage never come back after an unlock.
         *
         * <p><strong>A full datapack reload only when the set of hidden recipes actually
         * changed.</strong> A machine that takes the whole recipe list and searches it itself —
         * Create's basin, and most modded machines — keeps that list until a datapack reload tells
         * it to let go, so without one it would take a lock correctly and then stay stuck after
         * the unlock. But it only needs to be told when the list would come out different, and
         * {@code VisibleRecipes.gatedSetChanged} answers exactly that by working the set out and
         * comparing it. A stage gating blocks, biomes or mobs costs nothing; so does saving a
         * stage in the editor without changing what it gates.
         *
         * <p>The reason for being this careful: reloading every datapack on a large modpack
         * freezes the server for as long as it takes, and this can be reached from an
         * auto-trigger, which fires while people are playing.
         */
        public static void runRequestedLockReload(MinecraftServer server) {
                if (!reloadRequested) return;
                reloadRequested = false;

                var recipes = UngatedRecipes.of(server.getRecipeManager());
                int gatedBefore = VisibleRecipes.gatedCount();
                boolean changed = VisibleRecipes.gatedSetChanged(recipes);
                int gatedAfter = VisibleRecipes.gatedCount();
                StageReloadMode mode = LightReload.mode();
                ReloadStats.begin(changed ? mode.name().toLowerCase(java.util.Locale.ROOT) : "none",
                                gatedBefore, gatedAfter, recipes.size());

                // The resend only exists to restart JEI; /hsreloadlab jei picks.
                if (!changed) {
                        if (LightReload.resendRecipes()) resyncRecipes(server);
                        ReloadStats.end(null);
                        return;
                }

                // FULL is what 6.1 shipped; BACKGROUND the same reload without the freeze;
                // TARGETED only the mods' listeners, the default.
                if (mode != StageReloadMode.FULL) {
                        BackgroundReload.request(server);
                        // A full reload ends by sending the recipe list itself; the targeted one does not.
                        if (mode == StageReloadMode.TARGETED && LightReload.resendRecipes()) resyncRecipes(server);
                        return;
                }

                server.reloadResources(server.getPackRepository().getSelectedIds())
                                .whenComplete((ignored, e) -> ReloadStats.end(e))
                                .exceptionally(e -> {
                                        DebugLogger.warn("Recipe Locks",
                                                        "Reloading datapacks after a stage change failed: " + e.getMessage()
                                                                        + ". Machines that keep their own copy of the recipe list may "
                                                                        + "still be going by the old one until /reload.");
                                        return null;
                                });
        }

        /**
         * Pushes the recipes back to every client, and the recipe book along with them.
         *
         * <p>The book has to go with the packet. Replacing the client's recipe manager leaves the
         * book pointing at recipes that are no longer the same objects, and the crafting table
         * goes blank and stays blank, past an F3+T, until the player rejoins. Vanilla pairs the
         * two everywhere it sends them: on join and in {@code PlayerList.reloadResources}, which
         * is also what covers the reload branch above.
         *
         * <p>The ungated list, because {@code getRecipes} is gated on the server now and sending
         * it would take the locked recipes off every client and out of their recipe book.
         */
        public static void resyncRecipes(MinecraftServer server) {
                ClientboundUpdateRecipesPacket recipePacket = new ClientboundUpdateRecipesPacket(
                                UngatedRecipes.of(server.getRecipeManager()));
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                        p.connection.send(recipePacket);
                        p.getRecipeBook().sendInitialRecipeBook(p);
                }
        }

        private static volatile boolean reloadRequested;
}
