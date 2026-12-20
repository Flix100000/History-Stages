package net.bananemdnsa.historystages.network.serverbound;

import net.bananemdnsa.historystages.HistoryStages;
import net.bananemdnsa.historystages.data.StageManager;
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

/**
 * Creates, replaces or deletes one stage group in {@code graph_stages.json}.
 *
 * <p>As with presets, an {@code id} the file does not know yet creates a new group and the server
 * picks the id from the name. Deleting a group takes every stage out of it; the stages keep all
 * else, including a preset they got from the group.
 *
 * @param color   band colour {@code #RRGGBB}, or empty for no band
 * @param preset  preset id new members get, or empty for none
 */
public record SaveStageGroupPacket(String id, String name, String color, String preset, boolean collapsed,
                                   boolean delete) implements CustomPacketPayload {

    public static final int MAX_NAME_LENGTH = 32;

    public static final CustomPacketPayload.Type<SaveStageGroupPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HistoryStages.MOD_ID, "save_stage_group"));

    public static final StreamCodec<FriendlyByteBuf, SaveStageGroupPacket> STREAM_CODEC =
            StreamCodec.of(SaveStageGroupPacket::encode, SaveStageGroupPacket::decode);

    public static SaveStageGroupPacket save(String id, GraphStageData.Group group) {
        return new SaveStageGroupPacket(id, group.name, group.color == null ? "" : group.color,
                group.preset == null ? "" : group.preset, group.startsCollapsed(), false);
    }

    public static SaveStageGroupPacket delete(String id) {
        return new SaveStageGroupPacket(id, "", "", "", false, true);
    }

    private static void encode(FriendlyByteBuf buffer, SaveStageGroupPacket msg) {
        buffer.writeUtf(msg.id == null ? "" : msg.id, 256);
        buffer.writeUtf(msg.name == null ? "" : msg.name, 256);
        buffer.writeUtf(msg.color == null ? "" : msg.color, 16);
        buffer.writeUtf(msg.preset == null ? "" : msg.preset, 256);
        buffer.writeBoolean(msg.collapsed);
        buffer.writeBoolean(msg.delete);
    }

    private static SaveStageGroupPacket decode(FriendlyByteBuf buffer) {
        return new SaveStageGroupPacket(buffer.readUtf(256), buffer.readUtf(256), buffer.readUtf(16),
                buffer.readUtf(256), buffer.readBoolean(), buffer.readBoolean());
    }

    /** {@code #RRGGBB}, or null for anything else. */
    public static String cleanColor(String color) {
        if (color == null) return null;
        String c = color.trim();
        return c.matches("#[0-9A-Fa-f]{6}") ? c.toUpperCase(java.util.Locale.ROOT) : null;
    }

    public static void handle(SaveStageGroupPacket msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (!player.hasPermissions(2)) return;

            GraphStageData.Snapshot data = GraphStageData.get();
            if (msg.delete) {
                GraphStageData.Group old = data.groups().get(msg.id);
                if (old == null) return;
                GraphStageData.set(data.withoutGroup(msg.id));
                finish(player, "editor.historystages.graph.group.toast.deleted.message", old.name);
                return;
            }

            String name = msg.name == null ? "" : msg.name.trim();
            if (name.isEmpty() || name.length() > MAX_NAME_LENGTH) return;
            boolean exists = msg.id != null && data.groups().containsKey(msg.id);
            String id = exists ? msg.id : GraphStageData.newGroupId(name, data.groups().keySet());
            if (data.groupNameTaken(name, id)) return;

            GraphStageData.Group group = new GraphStageData.Group();
            group.name = name;
            group.color = cleanColor(msg.color);
            group.preset = msg.preset != null && data.presets().containsKey(msg.preset) ? msg.preset : null;
            group.collapsed = msg.collapsed ? Boolean.TRUE : null;
            // The lane place is the reorder packet's business: keep it, and put a new group last
            // when the lanes are ordered by hand.
            if (exists) {
                group.order = data.groups().get(id).order;
            } else if (data.lanesOrderedByHand()) {
                int last = -1;
                for (GraphStageData.Group other : data.groups().values()) {
                    if (other.order != null) last = Math.max(last, other.order);
                }
                group.order = last + 1;
            }
            GraphStageData.set(data.withGroup(id, group));
            finish(player, "editor.historystages.graph.group.toast.saved.message", name);
        });
    }

    /** Saves, lays the unfrozen trees out again (lanes follow membership) and tells everyone. */
    static void finish(ServerPlayer player, String messageKey, String name) {
        GraphStageData.save();
        StageManager.recomputeGraphLayout();
        PacketHandler.sendDefinitionsToAll(new SyncStageDefinitionsPacket(StageManager.getStages()));
        PacketHandler.sendEditorFeedback(
                EditorFeedbackPacket.success("editor.historystages.graph.group.toast.title", messageKey, name),
                player);
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
