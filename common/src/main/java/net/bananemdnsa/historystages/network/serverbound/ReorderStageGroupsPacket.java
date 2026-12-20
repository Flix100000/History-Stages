package net.bananemdnsa.historystages.network.serverbound;

import net.bananemdnsa.historystages.HistoryStages;
import net.bananemdnsa.historystages.data.graph.GraphStageData;
import net.bananemdnsa.historystages.platform.IPayloadContext;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * Orders the groups' lanes by hand, top first, or hands the order back to the auto layout with
 * an empty list. One packet for the whole order, so moving a lane is one save and one layout.
 */
public record ReorderStageGroupsPacket(List<String> groupIds) implements CustomPacketPayload {

    private static final int MAX_GROUPS = 1024;

    public static final CustomPacketPayload.Type<ReorderStageGroupsPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HistoryStages.MOD_ID, "reorder_stage_groups"));

    public static final StreamCodec<FriendlyByteBuf, ReorderStageGroupsPacket> STREAM_CODEC =
            StreamCodec.of(ReorderStageGroupsPacket::encode, ReorderStageGroupsPacket::decode);

    private static void encode(FriendlyByteBuf buffer, ReorderStageGroupsPacket msg) {
        buffer.writeVarInt(msg.groupIds.size());
        for (String id : msg.groupIds) buffer.writeUtf(id, 256);
    }

    private static ReorderStageGroupsPacket decode(FriendlyByteBuf buffer) {
        int count = Math.min(buffer.readVarInt(), MAX_GROUPS);
        List<String> ids = new ArrayList<>(count);
        for (int i = 0; i < count; i++) ids.add(buffer.readUtf(256));
        return new ReorderStageGroupsPacket(ids);
    }

    public static void handle(ReorderStageGroupsPacket msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (!player.hasPermissions(2)) return;
            GraphStageData.set(GraphStageData.get().withLaneOrder(msg.groupIds));
            SaveStageGroupPacket.finish(player, msg.groupIds.isEmpty()
                    ? "editor.historystages.graph.group.toast.order_auto.message"
                    : "editor.historystages.graph.group.toast.order.message", "");
        });
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
