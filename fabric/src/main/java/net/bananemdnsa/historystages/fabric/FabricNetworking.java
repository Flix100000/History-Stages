package net.bananemdnsa.historystages.fabric;

import net.bananemdnsa.historystages.network.PacketHandler;
import net.bananemdnsa.historystages.platform.IPayloadContext;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Binds {@link PacketHandler}'s packet lists to Fabric's networking API.
 *
 * <p>NeoForge gates a channel on a version string; Fabric has no such gate, so a client of an
 * incompatible version fails while decoding and is disconnected. Same outcome, worse message.
 */
public final class FabricNetworking {

    private FabricNetworking() {}

    /** Every codec, and the receivers for packets arriving at the server. Both sides. */
    public static void register() {
        for (PacketHandler.Clientbound<?> packet : PacketHandler.CLIENTBOUND) {
            registerClientboundCodec(packet);
        }
        for (PacketHandler.Serverbound<?> packet : PacketHandler.SERVERBOUND) {
            registerServerbound(packet);
        }
    }

    private static <T extends CustomPacketPayload> void registerClientboundCodec(PacketHandler.Clientbound<T> packet) {
        PayloadTypeRegistry.playS2C().register(packet.type(), packet.codec());
    }

    private static <T extends CustomPacketPayload> void registerServerbound(PacketHandler.Serverbound<T> packet) {
        PayloadTypeRegistry.playC2S().register(packet.type(), packet.codec());
        ServerPlayNetworking.registerGlobalReceiver(packet.type(),
                (payload, context) -> packet.handler().accept(payload, IPayloadContext.of(context.player())));
    }
}
