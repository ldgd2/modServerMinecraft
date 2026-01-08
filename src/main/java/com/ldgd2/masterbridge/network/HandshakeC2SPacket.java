package com.ldgd2.masterbridge.network;

import net.minecraft.network.RegistryByteBuf;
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
    
    public static final PacketCodec<RegistryByteBuf, HandshakeC2SPacket> CODEC = PacketCodec.of(
        (value, buf) -> {
            buf.writeString(value.modVersion);
            buf.writeInt(value.protocolVersion);
        },
        buf -> new HandshakeC2SPacket(buf.readString(), buf.readInt())
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
