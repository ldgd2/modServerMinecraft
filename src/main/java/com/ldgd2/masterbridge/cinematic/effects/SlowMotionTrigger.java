package com.ldgd2.masterbridge.cinematic.effects;

import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Simulates slow motion effect
 * - Client mod: Real time dilation
 * - Vanilla: Slowness + Mining Fatigue + Jump Boost (negative)
 */
public record SlowMotionTrigger(
    float intensity,    // 0.5 = half speed, 0.25 = quarter speed
    int durationTicks   // How long slow motion lasts (20 ticks = 1 second)
) implements EffectTrigger {
    
    @Override
    public void execute(MinecraftServer server, ServerPlayerEntity player, boolean hasClientMod) {
        if (hasClientMod) {
            // Client mod will handle real time dilation via tick manipulation
            // The CinematicController will send slow-motion parameters
        } else {
            // Vanilla fallback: Use status effects to simulate slow motion
            
            // Calculate amplifier based on intensity (lower intensity = higher amplifier)
            int amplifier = (int) ((1.0f / intensity) - 1.0f);
            amplifier = Math.min(amplifier, 4);  // Cap at 4 (very slow)
            
            // 1. Slowness (reduces movement speed)
            player.addStatusEffect(new StatusEffectInstance(
                StatusEffects.SLOWNESS,
                durationTicks,
                amplifier,
                false,
                false,
                false  // Hide particles for cleaner effect
            ));
            
            // 2. Mining Fatigue (reduces interaction speed)
            player.addStatusEffect(new StatusEffectInstance(
                StatusEffects.MINING_FATIGUE,
                durationTicks,
                amplifier,
                false,
                false,
                false
            ));
            
            // 3. Jump Boost with high amplifier (prevents jumping - simulates "heavy" feeling)
            player.addStatusEffect(new StatusEffectInstance(
                StatusEffects.JUMP_BOOST,
                durationTicks,
                128,  // Negative effect (disables jumping)
                false,
                false,
                false
            ));
            
            // Note: We can't slow down sounds in vanilla mode
            // Client mod will handle pitch-shifted audio
        }
    }
    
    /**
     * Creates a half-speed slow motion
     */
    public static SlowMotionTrigger halfSpeed(int durationSeconds) {
        return new SlowMotionTrigger(0.5f, durationSeconds * 20);
    }
    
    /**
     * Creates a dramatic quarter-speed slow motion
     */
    public static SlowMotionTrigger quarterSpeed(int durationSeconds) {
        return new SlowMotionTrigger(0.25f, durationSeconds * 20);
    }
    
    /**
     * Creates a bullet-time effect (1/10 speed)
     */
    public static SlowMotionTrigger bulletTime(int durationSeconds) {
        return new SlowMotionTrigger(0.1f, durationSeconds * 20);
    }
}
