package net.bananemdnsa.historystages.events.lock;

import net.bananemdnsa.historystages.data.lock.entity.EntityNbt;

import net.bananemdnsa.historystages.HistoryStages;
import net.bananemdnsa.historystages.data.StageEntry;
import net.bananemdnsa.historystages.data.StageManager;
import net.bananemdnsa.historystages.data.lock.engine.LockResolution;
import net.bananemdnsa.historystages.data.lock.engine.StageLocks;
import net.bananemdnsa.historystages.api.stage.StageScope;
import net.bananemdnsa.historystages.network.clientbound.LockFeedbackPacket;
import net.bananemdnsa.historystages.network.PacketHandler;
import net.bananemdnsa.historystages.util.DebugLogger;
import net.bananemdnsa.historystages.util.HsRuntimeCategories;
import net.minecraft.core.registries.BuiltInRegistries;
import net.bananemdnsa.historystages.data.saveddata.IndividualStageData;
import net.bananemdnsa.historystages.data.saveddata.StageData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = HistoryStages.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class MobLockHandler {

    private static final Map<UUID, Long> MESSAGE_COOLDOWNS = new HashMap<>();
    private static final long COOLDOWN_MS = 2000;

    @SubscribeEvent
    public static void onMobAttacked(LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide()) return;

        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;

        ResourceLocation entityType = ForgeRegistries.ENTITY_TYPES.getKey(event.getEntity().getType());
        if (entityType == null) return;

        String entityId = entityType.toString();

        var targetMatches = EntityNbt.matcherFor(event.getEntity());
        List<String> requiredStageIds =
                StageLocks.engine().gatingStagesForEntityAttack(entityId, targetMatches, StageScope.GLOBAL);
        List<String> individualStageIds =
                StageLocks.engine().gatingStagesForEntityAttack(entityId, targetMatches, StageScope.INDIVIDUAL);

        List<String> lockedStages =
                new ArrayList<>(LockResolution.missingStages(StageScope.GLOBAL, requiredStageIds, StageLocks.serverGlobal()));
        lockedStages.addAll(LockResolution.missingStages(StageScope.INDIVIDUAL,
                individualStageIds, StageLocks.serverIndividual(player.getUUID())));

        if (lockedStages.isEmpty() && requiredStageIds.isEmpty() && individualStageIds.isEmpty()) return;

        if (!lockedStages.isEmpty()) {
            event.setCanceled(true);
            DebugLogger.runtimeThrottled(HsRuntimeCategories.MOB_ATTACK_LOCK, "mob_attack_" + player.getUUID() + "_" + entityId,
                    "<" + player.getName().getString() + "> Attack on '" + entityId + "' blocked — missing stages: " + lockedStages);

            long now = System.currentTimeMillis();
            Long lastMessage = MESSAGE_COOLDOWNS.get(player.getUUID());
            if (lastMessage != null && (now - lastMessage) < COOLDOWN_MS) return;
            MESSAGE_COOLDOWNS.put(player.getUUID(), now);

            List<String> displayNames = new ArrayList<>(lockedStages.size());
            for (String stageId : lockedStages) {
                StageEntry stageEntry = StageManager.getStages().get(stageId);
                displayNames.add(net.bananemdnsa.historystages.data.logic.StageLogicGate.nameForAnyScope(stageId, player.getUUID()));
            }

            PacketHandler.sendLockFeedbackToPlayer(
                    new LockFeedbackPacket(LockFeedbackPacket.KIND_MOB, entityId, displayNames),
                    player
            );
        }
    }
}
