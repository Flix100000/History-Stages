package net.bananemdnsa.historystages.neoforge;

import net.bananemdnsa.historystages.network.PacketHandler;
import net.bananemdnsa.historystages.platform.IPayloadContext;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Binds {@link PacketHandler}'s packet lists to NeoForge's payload registrar. */
final class NeoForgeNetworking {

    /**
     * Bumped whenever a packet's layout changes, so a mismatched client meets NeoForge's
     * "incompatible mod" screen instead of a decoder exception.
     */
    private static final String PROTOCOL = "3";

    private NeoForgeNetworking() {}

    static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL);
        for (PacketHandler.Clientbound<?> packet : PacketHandler.CLIENTBOUND) {
            clientbound(registrar, packet);
        }
        for (PacketHandler.Serverbound<?> packet : PacketHandler.SERVERBOUND) {
            serverbound(registrar, packet);
        }
    }

    private static <T extends CustomPacketPayload> void clientbound(PayloadRegistrar registrar,
                                                                    PacketHandler.Clientbound<T> packet) {
        registrar.playToClient(packet.type(), packet.codec(),
                (payload, context) -> packet.handler().accept(payload, IPayloadContext.of(context.player())));
    }

    private static <T extends CustomPacketPayload> void serverbound(PayloadRegistrar registrar,
                                                                    PacketHandler.Serverbound<T> packet) {
        registrar.playToServer(packet.type(), packet.codec(),
                (payload, context) -> packet.handler().accept(payload, IPayloadContext.of(context.player())));
    }
}
