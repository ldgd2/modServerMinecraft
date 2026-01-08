package com.ldgd2.masterbridge.controllers;

import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.passive.PigEntity;
import net.minecraft.entity.projectile.thrown.SnowballEntity;
import net.minecraft.entity.projectile.thrown.PotionEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class ParanoiaSystem {

    private static final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);
    private static final Map<UUID, Long> activeSessions = new ConcurrentHashMap<>();

    public static void start(ServerPlayerEntity player, int durationSeconds) {
        long endTime = System.currentTimeMillis() + (durationSeconds * 1000L);
        activeSessions.put(player.getUuid(), endTime);
        
        // Schedule first scare immediately or after a short delay
        scheduleNextScare(player);
    }

    private static void scheduleNextScare(ServerPlayerEntity player) {
        UUID uuid = player.getUuid();
        if (!activeSessions.containsKey(uuid)) return;

        long endTime = activeSessions.get(uuid);
        if (System.currentTimeMillis() >= endTime || !player.isAlive()) {
            activeSessions.remove(uuid);
            return;
        }

        // Random delay between 5 and 15 seconds (optimized for gameplay pacing)
        long delay = 5000 + (long)(Math.random() * 10000);

        scheduler.schedule(() -> {
            if (!activeSessions.containsKey(uuid)) return; // Stopped in meantime
            
            // Execute scare on server thread
            player.getServer().execute(() -> {
                if (player.isAlive() && activeSessions.containsKey(uuid)) {
                    performRandomScare(player);
                    // Recursively schedule next
                    scheduleNextScare(player);
                }
            });
        }, delay, TimeUnit.MILLISECONDS);
    }

    private static void performRandomScare(ServerPlayerEntity player) {
        int roll = (int) (Math.random() * 100);

        // Nivel 1: Sutil
        if (roll < 20) scarePhantomArrow(player);
        else if (roll < 40) scareFakeDamage(player);
        
        // Nivel 2: Visual
        else if (roll < 60) scareFakeTNT(player);
        else if (roll < 75) scareFakeCreeper(player);
        
        // Nivel 3: Físico
        else if (roll < 85) scareKungFuAnimal(player); // Vaca pega y corre
        else if (roll < 95) scareSnowballSniper(player);
        
        // Nivel 4: Pesadilla (5%)
        else scareFakeWarden(player);
    }

    // --- SUSTOS ---

    private static void scareFakeTNT(ServerPlayerEntity p) {
        TntEntity tnt = new TntEntity(p.getWorld(), p.getX()+1, p.getY(), p.getZ()+1, null);
        tnt.setFuse(40);
        p.getWorld().spawnEntity(tnt);
        p.playSound(SoundEvents.ENTITY_TNT_PRIMED, 1, 1);
        
        scheduleOnServer(p, 35, () -> {
            if (tnt.isAlive()) {
                ((ServerWorld)p.getWorld()).spawnParticles(ParticleTypes.SMOKE, tnt.getX(), tnt.getY(), tnt.getZ(), 10, 0,0,0, 0.1);
                p.playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH, 1, 1);
                tnt.discard();
            }
        });
    }

    private static void scareFakeCreeper(ServerPlayerEntity p) {
        CreeperEntity c = EntityType.CREEPER.create(p.getWorld());
        Vec3d pos = p.getPos().subtract(p.getRotationVector().multiply(2));
        c.refreshPositionAndAngles(pos.x, p.getY(), pos.z, 0, 0);
        c.ignite();
        p.getWorld().spawnEntity(c);
        p.playSound(SoundEvents.ENTITY_CREEPER_PRIMED, 1, 1);
        
        scheduleOnServer(p, 20, () -> {
            if (c.isAlive()) {
                ((ServerWorld)p.getWorld()).spawnParticles(ParticleTypes.POOF, c.getX(), c.getY(), c.getZ(), 5, 0,0,0,0);
                c.discard();
            }
        });
    }

    private static void scarePhantomArrow(ServerPlayerEntity p) {
        p.sendMessage(Text.literal("¡Te disparan!").formatted(Formatting.RED), true);
        p.playSound(SoundEvents.ENTITY_ARROW_HIT, 1, 1);
    }

    private static void scareFakeDamage(ServerPlayerEntity p) {
        p.networkHandler.sendPacket(new PlaySoundS2CPacket(net.minecraft.registry.Registries.SOUND_EVENT.getEntry(SoundEvents.ENTITY_PLAYER_HURT), SoundCategory.PLAYERS, p.getX(), p.getY(), p.getZ(), 1f, 1f, 0));
        p.addVelocity((Math.random()-0.5)*0.5, 0.1, (Math.random()-0.5)*0.5);
        p.velocityModified = true;
    }

    private static void scareKungFuAnimal(ServerPlayerEntity p) {
        PigEntity pig = EntityType.PIG.create(p.getWorld());
        Vec3d pos = p.getPos().subtract(p.getRotationVector().multiply(1.5));
        pig.refreshPositionAndAngles(pos.x, p.getY(), pos.z, 0, 0);
        p.getWorld().spawnEntity(pig);
        p.damage(p.getWorld().getDamageSources().mobAttack(pig), 1.0f); // 0.5 corazon
        p.playSound(SoundEvents.ENTITY_PIG_HURT, 1, 1);
        
        scheduleOnServer(p, 40, pig::discard);
    }

    private static void scareSnowballSniper(ServerPlayerEntity p) {
        SnowballEntity s = new SnowballEntity(p.getWorld(), p.getX()+5, p.getY()+2, p.getZ());
        s.setVelocity(p.getX()-s.getX(), p.getEyeY()-s.getY(), p.getZ()-s.getZ(), 1.5f, 0);
        p.getWorld().spawnEntity(s);
    }

    private static void scareFakeWarden(ServerPlayerEntity p) {
        p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.DARKNESS, 100, 0));
        p.playSound(SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1, 1);
        
        scheduleOnServer(p, 40, () -> {
            WardenEntity w = EntityType.WARDEN.create(p.getWorld());
            Vec3d pos = p.getPos().add(p.getRotationVector().multiply(3));
            w.refreshPositionAndAngles(pos.x, p.getY(), pos.z, 0, 0);
            w.setAiDisabled(true); w.setSilent(true); w.setPose(EntityPose.EMERGING);
            p.getWorld().spawnEntity(w);
            p.playSound(SoundEvents.ENTITY_WARDEN_EMERGE, 1, 1);
            
            scheduleOnServer(p, 30, w::discard);
        });
    }

    /**
     * Schedules a task to run on the main server thread after X ticks.
     * Uses the central scheduler safely.
     */
    private static void scheduleOnServer(ServerPlayerEntity p, int ticks, Runnable r) {
        scheduler.schedule(() -> {
            try {
                p.getServer().execute(r); 
            } catch(Exception e) {
                e.printStackTrace();
            }
        }, ticks * 50L, TimeUnit.MILLISECONDS);
    }
}