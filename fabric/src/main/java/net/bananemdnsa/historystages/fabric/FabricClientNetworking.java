package net.bananemdnsa.historystages.fabric;

import net.bananemdnsa.historystages.network.PacketHandler;
import net.bananemdnsa.historystages.platform.IPayloadContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The client half of the packet registration: ClientPlayNetworking is not on a dedicated server,
 * so this class must never be loaded there. Walks {@link PacketHandler#CLIENTBOUND} so a new
 * clientbound packet cannot be left without a receiver.
 */
public final class FabricClientNetworking {

    private FabricClientNetworking() {}

    public static void register() {
        for (PacketHandler.Clientbound<?> packet : PacketHandler.CLIENTBOUND) {
            bind(packet);
        }
    }

    private static <T extends CustomPacketPayload> void bind(PacketHandler.Clientbound<T> packet) {
        ClientPlayNetworking.registerGlobalReceiver(packet.type(),
                (payload, context) -> packet.handler().accept(payload, IPayloadContext.of(context.player())));
    }
}
