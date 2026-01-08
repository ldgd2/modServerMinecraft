package com.ldgd2.masterbridge.cinematic;

/**
 * Represents a saved player state before entering cinematic mode.
 * Used to restore player after cinematic ends.
 */
public record PlayerState(
    double x,
    double y,
    double z,
    float yaw,
    float pitch,
    String gameMode,  // SURVIVAL, CREATIVE, ADVENTURE, SPECTATOR
    String dimensionId  // minecraft:overworld, minecraft:the_nether, etc.
) {
    /**
     * Creates a PlayerState from a ServerPlayerEntity
     */
    public static PlayerState from(net.minecraft.server.network.ServerPlayerEntity player) {
        return new PlayerState(
            player.getX(),
            player.getY(),
            player.getZ(),
            player.getYaw(),
            player.getPitch(),
            player.interactionManager.getGameMode().getName(),
            player.getWorld().getRegistryKey().getValue().toString()
        );
    }
    
    /**
     * Restores this state to the player
     */
    public void restoreTo(net.minecraft.server.network.ServerPlayerEntity player) {
        // Restore gamemode
        net.minecraft.world.GameMode gameMode = net.minecraft.world.GameMode.byName(this.gameMode);
        if (gameMode != null) {
            player.changeGameMode(gameMode);
        }
        
        // Restore position and rotation
        player.teleport(x, y, z, true);
        player.setYaw(yaw);
        player.setPitch(pitch);
        
        // TODO: Handle dimension changes if needed
        // For now, we assume cinematics don't change dimensions
    }
}
