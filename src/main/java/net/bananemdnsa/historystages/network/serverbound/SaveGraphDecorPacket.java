package net.bananemdnsa.historystages.network.serverbound;

import net.bananemdnsa.historystages.data.StageManager;
import net.bananemdnsa.historystages.data.graph.decor.DecorValidator;
import net.bananemdnsa.historystages.data.graph.decor.GraphDecorData;
import net.bananemdnsa.historystages.network.PacketHandler;
import net.bananemdnsa.historystages.network.PacketJson;
import net.bananemdnsa.historystages.network.clientbound.EditorFeedbackPacket;
import net.bananemdnsa.historystages.network.clientbound.SyncStageDefinitionsPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Replaces the whole decoration list. The editor sends one after each finished gesture (a drag
 * released, a dialog closed), so the server never merges and the file always equals what the
 * author saw. No success toast: a toast per drag would bury the map.
 */
public record SaveGraphDecorPacket(String json) {

    public static SaveGraphDecorPacket of(GraphDecorData.Snapshot snapshot) {
        return new SaveGraphDecorPacket(GraphDecorData.toCompactJson(snapshot));
    }

    public static void encode(SaveGraphDecorPacket msg, FriendlyByteBuf buffer) {
        PacketJson.write(buffer, msg.json, GraphDecorData.MAX_JSON_BYTES, "graph decoration");
    }

    public static SaveGraphDecorPacket decode(FriendlyByteBuf buffer) {
        return new SaveGraphDecorPacket(PacketJson.read(buffer, GraphDecorData.MAX_JSON_BYTES, "graph decoration"));
    }

    public static void handle(SaveGraphDecorPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            if (!player.hasPermissions(2)) return;

            int sent = countObjects(msg.json);
            if (sent > DecorValidator.MAX_OBJECTS) {
                PacketHandler.sendEditorFeedback(EditorFeedbackPacket.error(
                        "editor.historystages.graph.toast.decor_too_many.title",
                        "editor.historystages.graph.toast.decor_too_many.message"), player);
                PacketHandler.sendDefinitionsToAll(new SyncStageDefinitionsPacket(StageManager.getStages()));
                return;
            }
            // fromJson runs the validator, so whatever survives is safe to write and to draw.
            GraphDecorData.set(GraphDecorData.fromJson(msg.json));
            GraphDecorData.save();
            PacketHandler.sendDefinitionsToAll(new SyncStageDefinitionsPacket(StageManager.getStages()));
        });
        ctx.get().setPacketHandled(true);
    }

    private static int countObjects(String json) {
        try {
            var root = com.google.gson.JsonParser.parseString(json);
            var list = root.isJsonObject() ? root.getAsJsonObject().get("objects") : null;
            return list != null && list.isJsonArray() ? list.getAsJsonArray().size() : 0;
        } catch (Exception e) {
            return 0;
        }
    }
}
