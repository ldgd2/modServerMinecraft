package com.ldgd2.masterbridge.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * S2C Packet: Notifies client when player joins an event instance
 * Used to show UI, update HUD, play sounds, etc.
 */
public record EventInstanceJoinS2CPacket(
    String instanceId,
    String eventType,
    String ownerName,
    int participantCount,
    boolean isSpectator
) implements CustomPayload {
    
    public static final CustomPayload.Id<EventInstanceJoinS2CPacket> ID = 
        new CustomPayload.Id<>(Identifier.of("masterbridge", "event_instance_join"));
    
    public static final PacketCodec<RegistryByteBuf, EventInstanceJoinS2CPacket> CODEC = PacketCodec.of(
        (value, buf) -> {
            buf.writeString(value.instanceId);
            buf.writeString(value.eventType);
            buf.writeString(value.ownerName);
            buf.writeInt(value.participantCount);
            buf.writeBoolean(value.isSpectator);
        },
        buf -> new EventInstanceJoinS2CPacket(
            buf.readString(),
            buf.readString(),
            buf.readString(),
            buf.readInt(),
            buf.readBoolean()
        )
    );
    
    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
