package com.ldgd2.masterbridge.cinematic.effects;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.Random;

/**
 * Simulates bodycam/handheld camera shake
 * - Client mod: Sends shake parameters for smooth Perlin noise
 * - Vanilla: Small random teleports + yaw/pitch variance
 */
public record BodycamShakeTrigger(
    float intensity,    // Shake intensity (0.5 = subtle, 2.0 = extreme)
    int durationTicks   // How long to shake (20 ticks = 1 second)
) implements EffectTrigger {
    
    private static final Random RANDOM = new Random();
    
    @Override
    public void execute(MinecraftServer server, ServerPlayerEntity player, boolean hasClientMod) {
        if (hasClientMod) {
            // Client mod will handle smooth Perlin noise shake
            // The CinematicController will send shake parameters via packet
        } else {
            // Vanilla fallback: Apply small random position/rotation offsets
            // This creates a subtle shake effect
            
            double offsetX = (RANDOM.nextDouble() - 0.5) * 0.05 * intensity;  // ±2.5cm per intensity
            double offsetY = (RANDOM.nextDouble() - 0.5) * 0.05 * intensity;
            double offsetZ = (RANDOM.nextDouble() - 0.5) * 0.05 * intensity;
            
            Vec3d currentPos = player.getPos();
            player.getServerWorld().getChunkManager().updatePosition(player);
            player.requestTeleport(
                currentPos.x + offsetX,
                currentPos.y + offsetY,
                currentPos.z + offsetZ
            );
            
            // Add subtle rotation variance
            float yawOffset = (RANDOM.nextFloat() - 0.5f) * 2.0f * intensity;
            float pitchOffset = (RANDOM.nextFloat() - 0.5f) * 1.0f * intensity;
            
            player.setYaw(player.getYaw() + yawOffset);
            player.setPitch(player.getPitch() + pitchOffset);
        }
    }
    
    /**
     * Creates a subtle bodycam shake
     */
    public static BodycamShakeTrigger subtle() {
        return new BodycamShakeTrigger(0.5f, 60);  // 3 seconds
    }
    
    /**
     * Creates a moderate shake (normal bodycam)
     */
    public static BodycamShakeTrigger normal() {
        return new BodycamShakeTrigger(1.0f, 60);
    }
    
    /**
     * Creates an intense shake (earthquake/explosion)
     */
    public static BodycamShakeTrigger intense() {
        return new BodycamShakeTrigger(2.0f, 40);  // 2 seconds
    }
}
