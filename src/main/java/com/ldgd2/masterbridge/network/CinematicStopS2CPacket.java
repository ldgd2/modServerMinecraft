package com.ldgd2.masterbridge.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record CinematicStopS2CPacket() implements CustomPayload {
    public static final CustomPayload.Id<CinematicStopS2CPacket> ID = new CustomPayload.Id<>(NetworkRegistry.CINEMATIC_STOP_PACKET_ID);
    
    // Codec for empty packet
    public static final PacketCodec<RegistryByteBuf, CinematicStopS2CPacket> CODEC = PacketCodec.unit(new CinematicStopS2CPacket());

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
