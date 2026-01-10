package com.ldgd2.masterbridge.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * S2C Packet: Triggers particle effects on client
 * Used for exit cubes, rewards, special effects, etc.
 */
public record ParticleEffectS2CPacket(
    String particleType, // "exit_cube", "reward_spawn", "teleport", "custom"
    double x,
    double y,
    double z,
    int count,
    double spreadX,
    double spreadY,
    double spreadZ
) implements CustomPayload {
    
    public static final CustomPayload.Id<ParticleEffectS2CPacket> ID = 
        new CustomPayload.Id<>(Identifier.of("masterbridge", "particle_effect"));
    
    public static final PacketCodec<RegistryByteBuf, ParticleEffectS2CPacket> CODEC = PacketCodec.of(
        (value, buf) -> {
            buf.writeString(value.particleType);
            buf.writeDouble(value.x);
            buf.writeDouble(value.y);
            buf.writeDouble(value.z);
            buf.writeInt(value.count);
            buf.writeDouble(value.spreadX);
            buf.writeDouble(value.spreadY);
            buf.writeDouble(value.spreadZ);
        },
        buf -> new ParticleEffectS2CPacket(
            buf.readString(),
            buf.readDouble(),
            buf.readDouble(),
            buf.readDouble(),
            buf.readInt(),
            buf.readDouble(),
            buf.readDouble(),
            buf.readDouble()
        )
    );
    
    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
