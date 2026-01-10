package com.ldgd2.masterbridge.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * S2C Packet: Notifies client when player exits an event instance
 * Used to cleanup client-side state, hide UI, stop music, etc.
 */
public record EventInstanceExitS2CPacket(
    String instanceId,
    String eventType,
    String reason // "manual_exit", "event_ended", "kicked", "error"
) implements CustomPayload {
    
    public static final CustomPayload.Id<EventInstanceExitS2CPacket> ID = 
        new CustomPayload.Id<>(Identifier.of("masterbridge", "event_instance_exit"));
    
    public static final PacketCodec<RegistryByteBuf, EventInstanceExitS2CPacket> CODEC = PacketCodec.of(
        (value, buf) -> {
            buf.writeString(value.instanceId);
            buf.writeString(value.eventType);
            buf.writeString(value.reason);
        },
        buf -> new EventInstanceExitS2CPacket(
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
