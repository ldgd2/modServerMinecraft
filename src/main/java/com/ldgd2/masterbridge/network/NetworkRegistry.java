package com.ldgd2.masterbridge.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/**
 * Registers network packets for the MasterBridge mod.
 */
public class NetworkRegistry {
    public static final Identifier CINEMATIC_DATA_PACKET_ID = Identifier.of("masterbridge", "start_cinematic");
    public static final Identifier CINEMATIC_STOP_PACKET_ID = Identifier.of("masterbridge", "stop_cinematic");

    public static void register() {
        // Register S2C packets (Server to Client)
        PayloadTypeRegistry.playS2C().register(CinematicDataS2CPacket.ID, CinematicDataS2CPacket.CODEC);
        // Duplicate removed: PayloadTypeRegistry.playS2C().register(CinematicDataS2CPacket.ID, CinematicDataS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(CinematicStopS2CPacket.ID, CinematicStopS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(SkinUpdateS2CPacket.ID, SkinUpdateS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(AdminSkinS2CPacket.ID, AdminSkinS2CPacket.CODEC);

        // Register C2S packets (Client to Server)
        PayloadTypeRegistry.playC2S().register(HandshakeC2SPacket.ID, HandshakeC2SPacket.CODEC);
        
        // Handle Handshake
        ServerPlayNetworking.registerGlobalReceiver(HandshakeC2SPacket.ID, (payload, context) -> {
            context.server().execute(() -> {
                // Mark player as having the mod installed
                ClientTracker.onHandshakeReceived(context.player(), payload.modVersion());
                System.out.println("Player " + context.player().getName().getString() + " connected with MasterBridge Client v" + payload.modVersion());
            });
        });
    }

    public static void sendToPlayer(ServerPlayerEntity player, CustomPayload payload) {
        ServerPlayNetworking.send(player, payload);
    }
}
