package com.ldgd2.masterbridge.client.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;

import java.util.UUID;

public record SkinUpdateS2CPacket(UUID targetPlayer, String texturePath) implements CustomPayload {
    public static final CustomPayload.Id<SkinUpdateS2CPacket> ID = new CustomPayload.Id<>(Identifier.of("masterbridge", "skin_update"));
    
    public static final PacketCodec<RegistryByteBuf, SkinUpdateS2CPacket> CODEC = PacketCodec.tuple(
        Uuids.PACKET_CODEC, SkinUpdateS2CPacket::targetPlayer,
        PacketCodecs.STRING, SkinUpdateS2CPacket::texturePath,
        SkinUpdateS2CPacket::new
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
