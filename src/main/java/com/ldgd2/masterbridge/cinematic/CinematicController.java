package com.ldgd2.masterbridge.cinematic;

import com.ldgd2.masterbridge.cinematic.effects.EffectTrigger;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.GameMode;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Main controller for the cinematic camera system.
 * Manages active cinematics, client mod detection, and coordinating rendering.
 */
public class CinematicController {
    private static CinematicController INSTANCE;
    
    private final MinecraftServer server;
    private final Map<UUID, ActiveCinematic> activeCinematics;
    private final Set<UUID> clientModPlayers;  // Players who have the client companion mod
    
    private CinematicController(MinecraftServer server) {
        this.server = server;
        this.activeCinematics = new ConcurrentHashMap<>();
        this.clientModPlayers = ConcurrentHashMap.newKeySet();
    }
    
    /**
     * Initializes the cinematic controller
     */
    public static void init(MinecraftServer server) {
        INSTANCE = new CinematicController(server);
        System.out.println("[MasterBridge] Cinematic Controller initialized");
    }
    
    /**
     * Gets the singleton instance
     */
    public static CinematicController getInstance() {
        return INSTANCE;
    }
    
    /**
     * Registers a player as having the client mod installed
     * Called when client sends handshake packet
     */
    public void registerClientModPlayer(UUID playerId, String version) {
        clientModPlayers.add(playerId);
        System.out.println("[MasterBridge] Player " + playerId + " has CinematicClient v" + version);
    }
    
    /**
     * Unregisters a client mod player (when they disconnect)
     */
    public void unregisterClientModPlayer(UUID playerId) {
        clientModPlayers.remove(playerId);
    }
    
    /**
     * Checks if a player has the client mod installed
     */
    public boolean hasClientMod(UUID playerId) {
        return clientModPlayers.contains(playerId);
    }
    
    /**
     * Starts a cinematic for a player
     */
    public void startCinematic(ServerPlayerEntity player, CinematicPath path) {
        if (!path.isValid()) {
            System.out.println("[MasterBridge] Invalid cinematic path: " + path.name());
            return;
        }
        
        UUID playerId = player.getUuid();
        
        // Stop any existing cinematic for this player
        if (activeCinematics.containsKey(playerId)) {
            stopCinematic(player);
        }
        
        // Save original player state
        PlayerState originalState = PlayerState.from(player);
        
        // Check if player has client mod
        boolean hasClientMod = hasClientMod(playerId);
        
        // Create active cinematic
        ActiveCinematic cinematic = new ActiveCinematic(
            path,
            originalState,
            hasClientMod,
            server.getTicks()
        );
        
        activeCinematics.put(playerId, cinematic);
        
        if (hasClientMod) {
            // Send cinematic data packet to client
            com.ldgd2.masterbridge.network.NetworkRegistry.sendToPlayer(player, 
                new com.ldgd2.masterbridge.network.CinematicDataS2CPacket(path));
            
            System.out.println("[MasterBridge] Starting cinematic '" + path.name() + "' for " + 
                             player.getName().getString() + " (Client Mod)");
        } else {
            // Fallback: Use spectator mode
            player.changeGameMode(GameMode.SPECTATOR);
            System.out.println("[MasterBridge] Starting cinematic '" + path.name() + "' for " +
                             player.getName().getString() + " (Vanilla Mode)");
        }
    }
    
    /**
     * Stops a cinematic for a player
     */
    public void stopCinematic(ServerPlayerEntity player) {
        UUID playerId = player.getUuid();
        ActiveCinematic cinematic = activeCinematics.remove(playerId);
        
        if (cinematic != null) {
            // Restore original player state
            cinematic.getOriginalState().restoreTo(player);
            
            if (cinematic.hasClientMod()) {
                // Send stop packet to client
                com.ldgd2.masterbridge.network.NetworkRegistry.sendToPlayer(player, 
                    new com.ldgd2.masterbridge.network.CinematicStopS2CPacket());
            }
            
            System.out.println("[MasterBridge] Stopped cinematic for " + player.getName().getString());
        }
    }
    
    /**
     * Main tick method - called every server tick (20 times per second)
     * Updates all active cinematics
     */
    public void tick() {
        long currentTick = server.getTicks();
        
        for (var entry : activeCinematics.entrySet()) {
            UUID playerId = entry.getKey();
            ActiveCinematic cinematic = entry.getValue();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerId);
            
            if (player == null) {
                // Player disconnected
                activeCinematics.remove(playerId);
                continue;
            }
            
            // Calculate current camera state
            CameraState state = cinematic.interpolate(currentTick);
            
            if (cinematic.hasClientMod()) {
                // Send camera update packet to client
                // TODO: Implement packet sending
                // For now, still teleport for basic positioning
                player.setYaw(state.yaw());
                player.setPitch(state.pitch());
                player.requestTeleport(state.x(), state.y(), state.z());
            } else {
                // Vanilla mode: Teleport in spectator mode
                player.setYaw(state.yaw());
                player.setPitch(state.pitch());
                player.requestTeleport(state.x(), state.y(), state.z());
            }
            
            // Trigger effects
            for (EffectTrigger effect : cinematic.getEffectsToTrigger(currentTick)) {
                try {
                    effect.execute(server, player, cinematic.hasClientMod());
                } catch (Exception e) {
                    System.out.println("[MasterBridge] Error executing effect: " + e.getMessage());
                    e.printStackTrace();
                }
            }
            
            // Check if cinematic is complete
            if (cinematic.isComplete(currentTick)) {
                stopCinematic(player);
            }
        }
    }
    
    /**
     * Gets the number of active cinematics
     */
    public int getActiveCinematicCount() {
        return activeCinematics.size();
    }
    
    /**
     * Checks if a player is currently in a cinematic
     */
    public boolean isInCinematic(UUID playerId) {
        return activeCinematics.containsKey(playerId);
    }
    
    /**
     * Gets info about all active cinematics (for API)
     */
    public Map<UUID, ActiveCinematic> getActiveCinematics() {
        return Map.copyOf(activeCinematics);
    }
    
    /**
     * Shuts down the controller
     */
    public void shutdown() {
        // Stop all active cinematics
        for (UUID playerId : activeCinematics.keySet()) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(playerId);
            if (player != null) {
                stopCinematic(player);
            }
        }
        activeCinematics.clear();
        clientModPlayers.clear();
        System.out.println("[MasterBridge] Cinematic Controller shut down");
    }
}
