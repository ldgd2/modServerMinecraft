package com.ldgd2.masterbridge.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * S2C Packet: Shows custom dialog on client (Admin NPC dialog, event announcements)
 * Replaces resource pack approach with in-game title/subtitle system
 */
public record DialogS2CPacket(
    String speaker, // "Administrator", "System", etc.
    String message,
    int displayTicks, // How long to show (20 = 1 second)
    String style // "title_subtitle", "actionbar", "chat", "overlay"
) implements CustomPayload {
    
    public static final CustomPayload.Id<DialogS2CPacket> ID = 
        new CustomPayload.Id<>(Identifier.of("masterbridge", "dialog"));
    
    public static final PacketCodec<RegistryByteBuf, DialogS2CPacket> CODEC = PacketCodec.of(
        (value, buf) -> {
            buf.writeString(value.speaker);
            buf.writeString(value.message);
            buf.writeInt(value.displayTicks);
            buf.writeString(value.style);
        },
        buf -> new DialogS2CPacket(
            buf.readString(),
            buf.readString(),
            buf.readInt(),
            buf.readString()
        )
    );
    
    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
