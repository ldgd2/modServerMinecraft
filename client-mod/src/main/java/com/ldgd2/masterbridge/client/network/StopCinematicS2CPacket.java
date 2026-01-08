package com.ldgd2.masterbridge.client.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Server to client packet to stop active cinematic.
 * Simple signal packet with no data.
 */
public record StopCinematicS2CPacket() implements CustomPayload {
    
    public static final CustomPayload.Id<StopCinematicS2CPacket> ID = 
        new CustomPayload.Id<>(Identifier.of("masterbridge", "stop_cinematic"));
    
    public static final PacketCodec<PacketByteBuf, StopCinematicS2CPacket> CODEC = 
        PacketCodec.of(
            (packet, buf) -> {}, // No data to write
            (buf) -> new StopCinematicS2CPacket() // No data to read
        );
    
    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
