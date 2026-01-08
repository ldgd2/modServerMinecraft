package com.ldgd2.masterbridge.client.network;

import com.ldgd2.masterbridge.client.cinematic.ClientCinematicController;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

/**
 * Handles registration of all custom packets for the client mod.
 */
public class NetworkRegistry {
    
    /**
     * Registers all packet types and receivers.
     * Called during client mod initialization.
     */
    public static void registerPackets() {
        System.out.println("[MasterBridge Client] Registering network packets");
        
        // Register C2S packet types
        PayloadTypeRegistry.playC2S().register(
            HandshakeC2SPacket.ID, 
            HandshakeC2SPacket.CODEC
        );
        
        // Register S2C packet types
        PayloadTypeRegistry.playS2C().register(
            StartCinematicS2CPacket.ID,
            StartCinematicS2CPacket.CODEC
        );
        PayloadTypeRegistry.playS2C().register(
            StopCinematicS2CPacket.ID,
            StopCinematicS2CPacket.CODEC
        );
        PayloadTypeRegistry.playS2C().register(
            com.ldgd2.masterbridge.network.AdminSkinS2CPacket.ID,
            com.ldgd2.masterbridge.network.AdminSkinS2CPacket.CODEC
        );
        PayloadTypeRegistry.playS2C().register(
            SkinUpdateS2CPacket.ID,
            SkinUpdateS2CPacket.CODEC
        );

        // Register S2C packet receivers
        registerS2CReceivers();
        
        // Send handshake when joining server
        registerHandshake();
        
        System.out.println("[MasterBridge Client] Network packets registered");
    }
    
    /**
     * Registers all server-to-client packet receivers
     */
    private static void registerS2CReceivers() {
        // Start Cinematic packet
        ClientPlayNetworking.registerGlobalReceiver(
            StartCinematicS2CPacket.ID,
            (payload, context) -> {
                context.client().execute(() -> {
                    System.out.println("[MasterBridge Client] Received Start Cinematic: " + 
                                     payload.path().name());
                    ClientCinematicController.getInstance()
                        .startCinematic(payload.path());
                });
            }
        );
        
        // Stop Cinematic packet
        ClientPlayNetworking.registerGlobalReceiver(
            StopCinematicS2CPacket.ID,
            (payload, context) -> {
                context.client().execute(() -> {
                    System.out.println("[MasterBridge Client] Received Stop Cinematic");
                    ClientCinematicController.getInstance()
                        .stopCinematic();
                });
            }
        );

        // Admin Skin packet
        ClientPlayNetworking.registerGlobalReceiver(
            com.ldgd2.masterbridge.network.AdminSkinS2CPacket.ID,
            (payload, context) -> {
                context.client().execute(() -> {
                     com.ldgd2.masterbridge.client.skins.ClientSkinManager.getInstance()
                        .setSkin(payload.entityId(), payload.skinPath());
                });
            }
        );

        // Skin Update packet
        ClientPlayNetworking.registerGlobalReceiver(
            SkinUpdateS2CPacket.ID,
            (payload, context) -> {
                context.client().execute(() -> {
                     com.ldgd2.masterbridge.client.skins.ClientSkinManager.getInstance()
                        .setSkin(payload.targetPlayer(), payload.texturePath());
                });
            }
        );
    }
    
    /**
     * Registers handshake to be sent when joining server
     */
    private static void registerHandshake() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            // Send handshake packet to server
            HandshakeC2SPacket handshake = HandshakeC2SPacket.create();
            ClientPlayNetworking.send(handshake);
            
            System.out.println("[MasterBridge Client] Sent handshake to server");
        });
    }
}
