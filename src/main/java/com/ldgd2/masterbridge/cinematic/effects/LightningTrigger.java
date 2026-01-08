package com.ldgd2.masterbridge.cinematic.effects;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

/**
 * Triggers a dramatic lightning strike effect
 * - Client mod: Sends shader + camera tilt packet
 * - Vanilla: Blindness flash + Nausea shake + Title
 */
public record LightningTrigger(
    Vec3d offset  // Offset from player where lightning spawns
) implements EffectTrigger {
    
    @Override
    public void execute(MinecraftServer server, ServerPlayerEntity player, boolean hasClientMod) {
        Vec3d playerPos = player.getPos();
        Vec3d strikePos = playerPos.add(offset);
        
        // Summon actual lightning (both modes)
        LightningEntity lightning = EntityType.LIGHTNING_BOLT.create(player.getWorld());
        if (lightning != null) {
            lightning.refreshPositionAfterTeleport(strikePos);
            player.getWorld().spawnEntity(lightning);
        }
        
        if (hasClientMod) {
            // Client mod will handle advanced rendering (shader, roll, etc.)
            // The CinematicController will send the appropriate packet
            // This is just for the physical lightning entity
        } else {
            // Vanilla fallback: Use status effects to simulate dramatic effect
            
            // 1. Blindness for flash effect (1 second)
            player.addStatusEffect(new StatusEffectInstance(
                StatusEffects.BLINDNESS,
                20,  // 1 second
                0,
                false,
                false,
                true  // Show particles
            ));
            
            // 2. Nausea for screen shake (5 seconds)
            player.addStatusEffect(new StatusEffectInstance(
                StatusEffects.NAUSEA,
                100,  // 5 seconds
                0,
                false,
                false,
                true
            ));
            
            // 3. Dramatic title
            player.sendMessage(
                Text.literal("⚡").formatted(Formatting.RED, Formatting.BOLD),
                true  // Overlay (actionbar)
            );
        }
        
        // Sound effect (both modes)
        player.playSound(
            SoundEvents.ENTITY_WARDEN_SONIC_BOOM,
            2.0f,
            0.5f  // Lower pitch for extra drama
        );
    }
    
    /**
     * Creates a lightning strike directly on the player
     */
    public static LightningTrigger onPlayer() {
        return new LightningTrigger(new Vec3d(0, 0, 0));
    }
    
    /**
     * Creates a lightning strike nearby (more cinematic)
     */
    public static LightningTrigger nearby() {
        return new LightningTrigger(new Vec3d(3, 0, 3));
    }
    
    /**
     * Creates a lightning strike in front of the player
     */
    public static LightningTrigger inFront(double distance) {
        return new LightningTrigger(new Vec3d(0, 0, distance));
    }
}
