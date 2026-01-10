package com.ldgd2.masterbridge.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * S2C Packet: Updates client about event instance status
 * Used for HUD updates, countdown timers, score displays, etc.
 */
public record EventInstanceUpdateS2CPacket(
    String instanceId,
    String updateType, // "player_joined", "player_left", "countdown", "score_update", "phase_change"
    String data // JSON string with update-specific data
) implements CustomPayload {
    
    public static final CustomPayload.Id<EventInstanceUpdateS2CPacket> ID = 
        new CustomPayload.Id<>(Identifier.of("masterbridge", "event_instance_update"));
    
    public static final PacketCodec<RegistryByteBuf, EventInstanceUpdateS2CPacket> CODEC = PacketCodec.of(
        (value, buf) -> {
            buf.writeString(value.instanceId);
            buf.writeString(value.updateType);
            buf.writeString(value.data);
        },
        buf -> new EventInstanceUpdateS2CPacket(
            buf.readString(),
            buf.readString(),
            buf.readString()
        )
    );
    
    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
