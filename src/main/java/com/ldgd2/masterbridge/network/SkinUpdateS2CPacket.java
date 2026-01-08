package com.ldgd2.masterbridge.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import java.util.UUID;
import java.util.Map;
import net.minecraft.util.Identifier;

public record SkinUpdateS2CPacket(UUID targetPlayer, String texturePath) implements CustomPayload {
    public static final Id<SkinUpdateS2CPacket> ID = new Id<>(Identifier.of("masterbridge", "skin_update"));
    public static final PacketCodec<RegistryByteBuf, SkinUpdateS2CPacket> CODEC = PacketCodec.tuple(
        net.minecraft.util.Uuids.PACKET_CODEC, SkinUpdateS2CPacket::targetPlayer,
        PacketCodecs.STRING, SkinUpdateS2CPacket::texturePath,
        SkinUpdateS2CPacket::new
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
