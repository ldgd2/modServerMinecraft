package com.ldgd2.masterbridge.client.network;

import com.ldgd2.masterbridge.client.MasterBridgeClient;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Handshake packet sent from client to server on join.
 * Tells server that this client has the MasterBridge companion mod installed.
 */
public record HandshakeC2SPacket(String modVersion, int protocolVersion) implements CustomPayload {
    
    public static final CustomPayload.Id<HandshakeC2SPacket> ID = 
        new CustomPayload.Id<>(Identifier.of("masterbridge", "cinematic_handshake"));
    
    public static final PacketCodec<PacketByteBuf, HandshakeC2SPacket> CODEC = 
        PacketCodec.of(HandshakeC2SPacket::write, HandshakeC2SPacket::read);
    
    /**
     * Read packet from buffer
     */
    public static HandshakeC2SPacket read(PacketByteBuf buf) {
        String version = buf.readString();
        int protocol = buf.readInt();
        return new HandshakeC2SPacket(version, protocol);
    }
    
    /**
     * Write packet to buffer
     */
    public void write(PacketByteBuf buf) {
        buf.writeString(modVersion);
        buf.writeInt(protocolVersion);
    }
    
    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
    
    /**
     * Creates a handshake packet with current mod version
     */
    public static HandshakeC2SPacket create() {
        return new HandshakeC2SPacket(
            MasterBridgeClient.MOD_VERSION,
            MasterBridgeClient.PROTOCOL_VERSION
        );
    }
}
