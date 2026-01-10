package com.ldgd2.masterbridge.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/**
 * Registers network packets for the MasterBridge mod.
 * 
 * UPDATED: Now includes Event Instance System packets for multi-instance support
 */
public class NetworkRegistry {
    public static final Identifier CINEMATIC_DATA_PACKET_ID = Identifier.of("masterbridge", "start_cinematic");
    public static final Identifier CINEMATIC_STOP_PACKET_ID = Identifier.of("masterbridge", "stop_cinematic");

    public static void register() {
        // ==================== S2C PACKETS (Server to Client) ====================
        
        // Cinematic System
        PayloadTypeRegistry.playS2C().register(CinematicDataS2CPacket.ID, CinematicDataS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(CinematicStopS2CPacket.ID, CinematicStopS2CPacket.CODEC);
        
        // Legacy Skin System (may be deprecated in favor of Armor Stands)
        PayloadTypeRegistry.playS2C().register(SkinUpdateS2CPacket.ID, SkinUpdateS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(AdminSkinS2CPacket.ID, AdminSkinS2CPacket.CODEC);
        
        // Event Instance System (NEW - Multi-instance support)
        PayloadTypeRegistry.playS2C().register(EventInstanceJoinS2CPacket.ID, EventInstanceJoinS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(EventInstanceExitS2CPacket.ID, EventInstanceExitS2CPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(EventInstanceUpdateS2CPacket.ID, EventInstanceUpdateS2CPacket.CODEC);
        
        // Visual Effects
        PayloadTypeRegistry.playS2C().register(ParticleEffectS2CPacket.ID, ParticleEffectS2CPacket.CODEC);
        
        // Dialog System (replaces resource pack approach)
        PayloadTypeRegistry.playS2C().register(DialogS2CPacket.ID, DialogS2CPacket.CODEC);

        // ==================== C2S PACKETS (Client to Server) ====================
        
        // Handshake
        PayloadTypeRegistry.playC2S().register(HandshakeC2SPacket.ID, HandshakeC2SPacket.CODEC);
        
        // Handle Handshake
        ServerPlayNetworking.registerGlobalReceiver(HandshakeC2SPacket.ID, (payload, context) -> {
            context.server().execute(() -> {
                // Mark player as having the mod installed
                ClientTracker.onHandshakeReceived(context.player(), payload.modVersion());
                System.out.println("[MasterBridge-Network] Player " + context.player().getName().getString() + 
                                 " connected with MasterBridge Client v" + payload.modVersion());
            });
        });
        
        System.out.println("[MasterBridge-Network] Registered " + getTotalPacketCount() + " network packets");
    }

    /**
     * Sends a packet to a specific player
     */
    public static void sendToPlayer(ServerPlayerEntity player, CustomPayload payload) {
        ServerPlayNetworking.send(player, payload);
    }
    
    /**
     * Returns total number of registered packets (for debugging)
     */
    private static int getTotalPacketCount() {
        // 7 S2C + 1 C2S = 8 total
        return 8;
    }
}
