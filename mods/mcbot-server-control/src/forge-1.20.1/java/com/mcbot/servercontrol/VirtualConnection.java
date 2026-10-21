package com.mcbot.servercontrol;

import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;

/**
 * In-process sink; no network listener or second Minecraft client. Version shim for MC 1.20.1: Connection's methods
 * differ between game versions, every version folder has this class with the same package-visible methods.
 */
public final class VirtualConnection extends Connection {
    private final EmbeddedChannel localChannel;
    private PacketListener listener;
    VirtualConnection() { super(PacketFlow.SERVERBOUND); localChannel=new EmbeddedChannel(this); }
    @Override public void setListener(PacketListener listener) { this.listener=listener; }
    @Override public PacketListener getPacketListener() { return listener; }
    void setVirtualListener(PacketListener listener) { this.listener=listener; }
    @Override public boolean isMemoryConnection() { return true; }
    @Override public void send(Packet<?> packet,PacketSendListener callback) { if(callback!=null) callback.onSuccess(); }
    /** The 1.21 send's shape, which the shared code and the game listener call. */
    void send(Packet<?> packet,PacketSendListener callback,boolean flush) { send(packet,callback); }
    @Override public void tick() { }
    @Override public void disconnect(Component reason) { if(localChannel.isOpen()) localChannel.close(); }
    void closeSink() { localChannel.finishAndReleaseAll(); }
}
