package com.ldgd2.masterbridge.cinematic.effects;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/**
 * Plays a sound effect at the player's location
 */
public record SoundTrigger(
    String soundId,    // e.g., "entity.warden.sonic_boom" or "masterbridge:cinematic.dramatic_hit"
    float volume,      // 0.0 to 2.0+
    float pitch        // 0.5 to 2.0 (lower = slower/deeper, higher = faster/higher)
) implements EffectTrigger {
    
    @Override
    public void execute(MinecraftServer server, ServerPlayerEntity player, boolean hasClientMod) {
        try {
            Identifier soundIdentifier = Identifier.of(soundId);
            SoundEvent sound = Registries.SOUND_EVENT.get(soundIdentifier);
            
            if (sound != null) {
                player.playSound(
                    sound,
                    volume,
                    pitch
                );
            } else {
                System.out.println("[MasterBridge] Unknown sound: " + soundId);
            }
        } catch (Exception e) {
            System.out.println("[MasterBridge] Error playing sound: " + soundId);
            e.printStackTrace();
        }
    }
    
    /**
     * Common sound effect presets
     */
    public static class Presets {
        public static final SoundTrigger THUNDER = new SoundTrigger(
            "entity.lightning_bolt.thunder",
            2.0f,
            0.5f  // Deeper/slower for drama
        );
        
        public static final SoundTrigger WARDEN_BOOM = new SoundTrigger(
            "entity.warden.sonic_boom",
            2.0f,
            0.6f
        );
        
        public static final SoundTrigger ENDER_DRAGON_GROWL = new SoundTrigger(
            "entity.ender_dragon.growl",
            1.5f,
            0.7f
        );
        
        public static final SoundTrigger CAVE_AMBIENCE = new SoundTrigger(
            "ambient.cave",
            1.0f,
            0.8f
        );
        
        public static final SoundTrigger ENDERMAN_SCREAM = new SoundTrigger(
            "entity.enderman.scream",
            1.5f,
            0.5f
        );
    }
}
