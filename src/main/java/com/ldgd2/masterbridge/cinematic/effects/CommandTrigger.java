package com.ldgd2.masterbridge.cinematic.effects;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Executes an arbitrary server command
 * Useful for custom effects that aren't predefined
 */
public record CommandTrigger(
    String command  // Command without leading slash, e.g., "particle minecraft:explosion ~ ~ ~ 0 0 0 0 10"
) implements EffectTrigger {
    
    @Override
    public void execute(MinecraftServer server, ServerPlayerEntity player, boolean hasClientMod) {
        try {
            // Replace placeholders
            String processedCommand = command
                .replace("{player}", player.getName().getString())
                .replace("{x}", String.valueOf((int)player.getX()))
                .replace("{y}", String.valueOf((int)player.getY()))
                .replace("{z}", String.valueOf((int)player.getZ()));
            
            // Execute command as server
            server.getCommandManager().executeWithPrefix(
                server.getCommandSource(),
                processedCommand
            );
        } catch (Exception e) {
            System.out.println("[MasterBridge] Error executing command: " + command);
            e.printStackTrace();
        }
    }
    
    /**
     * Creates a command to give an effect to the player
     */
    public static CommandTrigger giveEffect(String effect, int duration, int amplifier) {
        return new CommandTrigger(
            String.format("effect give {player} %s %d %d", effect, duration, amplifier)
        );
    }
    
    /**
     * Creates a command to summon an entity
     */
    public static CommandTrigger summon(String entityType, double offsetX, double offsetY, double offsetZ) {
        return new CommandTrigger(
            String.format("execute at {player} run summon %s ~%.1f ~%.1f ~%.1f", 
                entityType, offsetX, offsetY, offsetZ)
        );
    }
}
