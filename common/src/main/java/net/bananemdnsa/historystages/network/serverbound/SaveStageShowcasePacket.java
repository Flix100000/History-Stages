package net.bananemdnsa.historystages.network.serverbound;

import net.bananemdnsa.historystages.HistoryStages;
import net.bananemdnsa.historystages.data.StageManager;
import net.bananemdnsa.historystages.data.StagePaths;
import net.bananemdnsa.historystages.data.graph.GraphStageData;
import net.bananemdnsa.historystages.data.graph.ShowcaseFieldValidator;
import net.bananemdnsa.historystages.network.PacketHandler;
import net.bananemdnsa.historystages.network.clientbound.EditorFeedbackPacket;
import net.bananemdnsa.historystages.network.clientbound.SyncStageDefinitionsPacket;
import net.bananemdnsa.historystages.platform.IPayloadContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * Sets the graph subtitle or the creature icon of one or more stages in
 * {@code graph_stages.json}. An empty value clears the field. One packet for a whole selection,
 * so it costs one save and one sync.
 */
public record SaveStageShowcasePacket(Field field, String value, List<AssignStylePresetPacket.Target> targets)
        implements CustomPacketPayload {

    public enum Field { SUBTITLE, ENTITY_ICON }

    private static final int MAX_TARGETS = 4096;

    public static final CustomPacketPayload.Type<SaveStageShowcasePacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HistoryStages.MOD_ID, "save_stage_showcase"));

    public static final StreamCodec<FriendlyByteBuf, SaveStageShowcasePacket> STREAM_CODEC =
            StreamCodec.of(SaveStageShowcasePacket::encode, SaveStageShowcasePacket::decode);

    private static void encode(FriendlyByteBuf buffer, SaveStageShowcasePacket msg) {
        buffer.writeEnum(msg.field);
        buffer.writeUtf(msg.value == null ? "" : msg.value, 1024);
        buffer.writeVarInt(msg.targets.size());
        for (AssignStylePresetPacket.Target target : msg.targets) {
            buffer.writeUtf(target.stageId());
            buffer.writeBoolean(target.individual());
        }
    }

    private static SaveStageShowcasePacket decode(FriendlyByteBuf buffer) {
        Field field = buffer.readEnum(Field.class);
        String value = buffer.readUtf(1024);
        int count = Math.min(buffer.readVarInt(), MAX_TARGETS);
        List<AssignStylePresetPacket.Target> targets = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            targets.add(new AssignStylePresetPacket.Target(buffer.readUtf(), buffer.readBoolean()));
        }
        return new SaveStageShowcasePacket(field, value, targets);
    }

    public static void handle(SaveStageShowcasePacket msg, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (!player.hasPermissions(2)) return;

            String clean = msg.field == Field.SUBTITLE
                    ? ShowcaseFieldValidator.subtitle(msg.value)
                    : ShowcaseFieldValidator.entityIcon(msg.value);
            if (clean == null) {
                PacketHandler.sendEditorFeedback(EditorFeedbackPacket.error(
                        "editor.historystages.graph.toast.showcase_refused.title",
                        "editor.historystages.graph.toast.showcase_refused.message",
                        String.valueOf(ShowcaseFieldValidator.MAX_SUBTITLE)), player);
                return;
            }
            if (msg.field == Field.ENTITY_ICON && !clean.isEmpty()
                    && !BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.parse(clean))) return;

            GraphStageData.Snapshot data = GraphStageData.get();
            int changed = 0;
            for (AssignStylePresetPacket.Target target : msg.targets) {
                // Stage ids are file names; a value that fails this check must never reach
                // graph_stages.json.
                if (!StagePaths.isValidSegment(target.stageId())) continue;
                data = msg.field == Field.SUBTITLE
                        ? data.withSubtitle(target.stageId(), target.individual(), clean)
                        : data.withEntityIcon(target.stageId(), target.individual(), clean);
                changed++;
            }
            if (changed == 0) return;

            GraphStageData.set(data);
            GraphStageData.save();
            PacketHandler.sendDefinitionsToAll(new SyncStageDefinitionsPacket(StageManager.getStages()));
            PacketHandler.sendEditorFeedback(
                    EditorFeedbackPacket.success(
                            "editor.historystages.graph.toast.showcase_saved.title",
                            msg.field == Field.SUBTITLE
                                    ? "editor.historystages.graph.toast.subtitle_saved.message"
                                    : "editor.historystages.graph.toast.creature_saved.message",
                            String.valueOf(changed)),
                    player);
        });
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
