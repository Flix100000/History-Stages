package net.bananemdnsa.historystages.network.serverbound;

import net.bananemdnsa.historystages.data.StageManager;
import net.bananemdnsa.historystages.data.StagePaths;
import net.bananemdnsa.historystages.data.graph.GraphStageData;
import net.bananemdnsa.historystages.network.PacketHandler;
import net.bananemdnsa.historystages.network.clientbound.SyncStageDefinitionsPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Sets which incoming lines the graph does not draw, for every stage the lines popup touched.
 * Only the drawing changes; each stage still needs every prerequisite.
 *
 * <p>One packet for the whole popup, so "Leads to → all" on a hub stage costs one save and one
 * definitions sync instead of one per successor. No toast, for the same reason.
 */
public record SaveGraphHiddenEdgesPacket(List<GraphStageData.HiddenEdges> changes) {

    /** More stages than any single stage has lines to; keeps a forged packet small. */
    public static final int MAX_CHANGES = 512;

    public static void encode(SaveGraphHiddenEdgesPacket msg, FriendlyByteBuf buffer) {
        int changes = Math.min(msg.changes.size(), MAX_CHANGES);
        buffer.writeVarInt(changes);
        for (int c = 0; c < changes; c++) {
            GraphStageData.HiddenEdges change = msg.changes.get(c);
            buffer.writeUtf(change.stageId());
            buffer.writeBoolean(change.individual());
            List<String> keys = change.keys() == null ? List.of() : change.keys();
            int count = Math.min(keys.size(), GraphStageData.MAX_HIDDEN_FROM);
            buffer.writeVarInt(count);
            for (int i = 0; i < count; i++) buffer.writeUtf(keys.get(i), 256);
        }
    }

    public static SaveGraphHiddenEdgesPacket decode(FriendlyByteBuf buffer) {
        int changes = buffer.readVarInt();
        if (changes < 0 || changes > MAX_CHANGES) throw new IllegalArgumentException("Too many stages: " + changes);
        List<GraphStageData.HiddenEdges> out = new ArrayList<>(changes);
        for (int c = 0; c < changes; c++) {
            String stageId = buffer.readUtf();
            boolean individual = buffer.readBoolean();
            int count = buffer.readVarInt();
            if (count < 0 || count > GraphStageData.MAX_HIDDEN_FROM) {
                throw new IllegalArgumentException("Too many hidden lines: " + count);
            }
            List<String> keys = new ArrayList<>(count);
            for (int i = 0; i < count; i++) keys.add(buffer.readUtf(256));
            out.add(new GraphStageData.HiddenEdges(stageId, individual, keys));
        }
        return new SaveGraphHiddenEdgesPacket(out);
    }

    public static void handle(SaveGraphHiddenEdgesPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || !player.hasPermissions(2)) return;
            // Stage ids are file names; one that fails this check must never reach the file.
            List<GraphStageData.HiddenEdges> valid = msg.changes.stream()
                    .filter(change -> StagePaths.isValidSegment(change.stageId()))
                    .toList();
            if (valid.isEmpty()) return;

            GraphStageData.set(GraphStageData.get().withHiddenFrom(valid));
            GraphStageData.save();
            PacketHandler.sendDefinitionsToAll(new SyncStageDefinitionsPacket(StageManager.getStages()));
        });
        ctx.get().setPacketHandled(true);
    }
}
