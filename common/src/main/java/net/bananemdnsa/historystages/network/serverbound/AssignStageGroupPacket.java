package net.bananemdnsa.historystages.network.serverbound;

import net.bananemdnsa.historystages.HistoryStages;
import net.bananemdnsa.historystages.data.StageManager;
import net.bananemdnsa.historystages.data.StagePaths;
import net.bananemdnsa.historystages.data.graph.GraphStageData;
import net.bananemdnsa.historystages.network.PacketHandler;
import net.bananemdnsa.historystages.network.clientbound.EditorFeedbackPacket;
import net.bananemdnsa.historystages.network.clientbound.SyncStageDefinitionsPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.bananemdnsa.historystages.platform.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Puts many stages into one group — or into none, with an empty {@code groupId} — in one go, so
 * grouping a selection is one save, one layout and one broadcast rather than one per stage.
 */
public record AssignStageGroupPacket(List<Target> targets, String groupId) implements CustomPacketPayload {

    /** One stage, by id and tree. */
    public record Target(String stageId, boolean individual) {}

    private static final int MAX_TARGETS = 4096;

    public static final CustomPacketPayload.Type<AssignStageGroupPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HistoryStages.MOD_ID, "assign_stage_group"));

    public static final StreamCodec<FriendlyByteBuf, AssignStageGroupPacket> STREAM_CODEC =
            StreamCodec.of(AssignStageGroupPacket::encode, AssignStageGroupPacket::decode);

    private static void encode(FriendlyByteBuf buffer, AssignStageGroupPacket msg) {
        buffer.writeUtf(msg.groupId == null ? "" : msg.groupId);
        buffer.writeVarInt(msg.targets.size());
        for (Target target : msg.targets) {
            buffer.writeUtf(target.stageId());
            buffer.writeBoolean(target.individual());
        }
    }

    private static AssignStageGroupPacket decode(FriendlyByteBuf buffer) {
        String groupId = buffer.readUtf();
        int count = Math.min(buffer.readVarInt(), MAX_TARGETS);
        List<Target> targets = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            targets.add(new Target(buffer.readUtf(), buffer.readBoolean()));
        }
        return new AssignStageGroupPacket(targets, groupId);
    }

    public static void handle(AssignStageGroupPacket msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (!player.hasPermissions(2)) return;

            GraphStageData.Snapshot data = GraphStageData.get();
            String groupId = msg.groupId == null || msg.groupId.isEmpty() ? null : msg.groupId;
            if (groupId != null && !data.groups().containsKey(groupId)) return;

            int changed = 0;
            for (Target target : msg.targets) {
                // Stage ids are file names; a value that fails this check must never reach
                // graph_stages.json.
                if (!StagePaths.isValidSegment(target.stageId())) continue;
                data = data.withAssignedGroup(target.stageId(), target.individual(), groupId);
                changed++;
            }
            if (changed == 0) return;

            GraphStageData.set(data);
            GraphStageData.save();
            StageManager.recomputeGraphLayout();
            PacketHandler.sendDefinitionsToAll(new SyncStageDefinitionsPacket(StageManager.getStages()));
            PacketHandler.sendEditorFeedback(
                    EditorFeedbackPacket.success(
                            "editor.historystages.graph.group.toast.title",
                            groupId == null
                                    ? "editor.historystages.graph.group.toast.cleared.message"
                                    : "editor.historystages.graph.group.toast.assigned.message",
                            String.valueOf(changed),
                            groupId == null ? "" : data.groups().get(groupId).name),
                    player);
        });
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
