package net.bananemdnsa.historystages.platform;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Sending a payload, on whichever loader. The payloads themselves and their handlers are declared
 * once in {@code PacketHandler}; each loader registers them its own way.
 */
public final class Network {

    private Network() {}

    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        Services.PLATFORM.sendToPlayer(player, payload);
    }

    public static void sendToAllPlayers(MinecraftServer server, CustomPacketPayload payload) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Services.PLATFORM.sendToPlayer(player, payload);
        }
    }

    /** Client only. */
    public static void sendToServer(CustomPacketPayload payload) {
        Services.PLATFORM.sendToServer(payload);
    }
}
