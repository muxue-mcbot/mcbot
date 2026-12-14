package com.mcbot.servercontrol;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/**
 * Version shim for MC 1.20.1: joining the body to the server and the game listener under {@link VirtualGameListener}.
 * Before 1.20.2 a player joins straight from login, with no configuration phase.
 */
abstract class GameListenerBase extends ServerGamePacketListenerImpl {
    GameListenerBase(MinecraftServer server, VirtualConnection sink, ServerPlayer player) {
        super(server, sink, player);
    }

    /** Joins the body as vanilla joins a player that finished logging in (loads its save, sends the world, fires events). */
    static void placeNewPlayer(MinecraftServer server, VirtualConnection sink, ServerPlayer player) {
        server.getPlayerList().placeNewPlayer(sink, player);
    }

    /** Takes the body out as a disconnecting player (saves it, removes it from the list and the level). */
    static void disconnect(ServerGamePacketListenerImpl listener, Component reason) {
        listener.onDisconnect(reason);
    }
}
