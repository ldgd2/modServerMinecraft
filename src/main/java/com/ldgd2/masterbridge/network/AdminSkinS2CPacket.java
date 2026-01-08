package com.ldgd2.masterbridge.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;

import java.util.UUID;

public record AdminSkinS2CPacket(UUID entityId, String skinPath) implements CustomPayload {
    public static final CustomPayload.Id<AdminSkinS2CPacket> ID = new CustomPayload.Id<>(Identifier.of("masterbridge", "admin_skin"));
    public static final PacketCodec<RegistryByteBuf, AdminSkinS2CPacket> CODEC = PacketCodec.tuple(
        Uuids.PACKET_CODEC, AdminSkinS2CPacket::entityId,
        PacketCodecs.STRING, AdminSkinS2CPacket::skinPath,
        AdminSkinS2CPacket::new
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
