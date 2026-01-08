package com.ldgd2.masterbridge.cinematic.effects;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/**
 * Spawns particles at a specific location relative to the player
 */
public record ParticleTrigger(
    String particleId,     // e.g., "minecraft:dust" or "minecraft:explosion"
    Vec3d offset,          // Offset from player position
    float spreadX,         // Horizontal spread
    float spreadY,         // Vertical spread
    float spreadZ,         // Depth spread
    float speed,           // Particle speed
    int count              // Number of particles
) implements EffectTrigger {
    
    @Override
    public void execute(MinecraftServer server, ServerPlayerEntity player, boolean hasClientMod) {
        Vec3d playerPos = player.getPos();
        Vec3d spawnPos = playerPos.add(offset);
        
        try {
            // Get particle type from registry
            Identifier particleIdentifier = Identifier.of(particleId);
            ParticleEffect particle = (ParticleEffect) Registries.PARTICLE_TYPE.get(particleIdentifier);
            
            if (particle != null) {
                player.getServerWorld().spawnParticles(
                    particle,
                    spawnPos.x, spawnPos.y, spawnPos.z,
                    count,
                    spreadX, spreadY, spreadZ,
                    speed
                );
            }
        } catch (Exception e) {
            System.out.println("[MasterBridge] Error spawning particles: " + particleId);
            e.printStackTrace();
        }
    }
    
    /**
     * Common particle effect presets
     */
    public static class Presets {
        /**
         * Explosion effect
         */
        public static final ParticleTrigger EXPLOSION = new ParticleTrigger(
            "minecraft:explosion",
            new Vec3d(0, 1, 0),
            0.5f, 0.5f, 0.5f,
            0.1f,
            10
        );
        
        /**
         * Red dust cloud (for Sin City effect simulation)
         */
        public static final ParticleTrigger RED_DUST = new ParticleTrigger(
            "minecraft:dust",  // Note: This needs additional RGB data in real implementation
            new Vec3d(0, 1, 0),
            1.0f, 1.0f, 1.0f,
            0.0f,
            50
        );
        
        /**
         * Smoke effect
         */
        public static final ParticleTrigger SMOKE = new ParticleTrigger(
            "minecraft:large_smoke",
            new Vec3d(0, 0.5, 0),
            0.3f, 0.3f, 0.3f,
            0.05f,
            20
        );
        
        /**
         * Portal particles (mysterious effect)
         */
        public static final ParticleTrigger PORTAL = new ParticleTrigger(
            "minecraft:portal",
            new Vec3d(0, 1, 0),
            0.5f, 1.0f, 0.5f,
            0.5f,
            30
        );
        
        /**
         * Soul particles (spooky effect)
         */
        public static final ParticleTrigger SOUL = new ParticleTrigger(
            "minecraft:soul",
            new Vec3d(0, 0.5, 0),
            0.5f, 0.2f, 0.5f,
            0.1f,
            15
        );
    }
}
