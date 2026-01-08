package com.ldgd2.masterbridge.troll;

import com.ldgd2.masterbridge.network.ClientTracker;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.SpiderEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class TrollManager {

    private static final TrollManager INSTANCE = new TrollManager();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "MasterBridge-Troll-Worker");
        t.setDaemon(true);
        return t;
    });

    // Schizophrenia Tracking: MobUUID -> TargetUUID
    private final Map<UUID, UUID> schizoMobs = new ConcurrentHashMap<>();
    
    public static TrollManager getInstance() { return INSTANCE; }

    // --- TROLL API ---

    public void triggerRandomTroll(ServerPlayerEntity target) {
        int pick = (int) (Math.random() * 8);
        switch (pick) {
            case 0 -> fakeOp(target);
            case 1 -> fakeLag(target);
            case 2 -> jumpscare(target);
            case 3 -> fakeExplosion(target);
            case 4 -> shuffleInventory(target);
            case 5 -> spin(target);
            case 6 -> nausea(target);
            case 7 -> spawnSchizoMob(target); // Sometimes a random schizo mob appears as a troll
        }
    }

    public void fakeOp(ServerPlayerEntity target) {
        target.sendMessage(Text.literal("You are now op!").formatted(Formatting.GRAY, Formatting.ITALIC), false);
        // Note: We don't actually give OP, just the message.
    }

    public void fakeLag(ServerPlayerEntity target) {
        // Record current pos
        double x = target.getX();
        double y = target.getY();
        double z = target.getZ();
        float yaw = target.getYaw();
        float pitch = target.getPitch();
        ServerWorld world = (ServerWorld) target.getWorld();

        // Schedule rubberbanding
        scheduler.schedule(() -> {
            target.getServer().execute(() -> {
                target.teleport(world, x, y, z, yaw, pitch);
                target.sendMessage(Text.literal("Lag detected! rollback...").formatted(Formatting.RED), true);
            });
        }, 1500, TimeUnit.MILLISECONDS);
    }

    public void jumpscare(ServerPlayerEntity target) {
        target.networkHandler.sendPacket(new GameStateChangeS2CPacket(GameStateChangeS2CPacket.ELDER_GUARDIAN_EFFECT, 0));
    }

    public void fakeExplosion(ServerPlayerEntity target) {
        // Fuse sound
        target.playSound(SoundEvents.ENTITY_TNT_PRIMED, 1.0f, 1.0f);
        
        scheduler.schedule(() -> {
            target.getServer().execute(() -> {
                // Explosion packet for visual/sound only
                target.networkHandler.sendPacket(new ExplosionS2CPacket(
                    target.getX(), target.getY(), target.getZ(), 
                    4.0f, 
                    Collections.emptyList(), 
                    new net.minecraft.util.math.Vec3d(0, 0, 0), 
                    net.minecraft.world.explosion.Explosion.DestructionType.KEEP,
                    net.minecraft.particle.ParticleTypes.EXPLOSION,
                    net.minecraft.particle.ParticleTypes.EXPLOSION_EMITTER,
                    SoundEvents.ENTITY_GENERIC_EXPLODE
                ));
            });
        }, 3, TimeUnit.SECONDS);
    }

    public void shuffleInventory(ServerPlayerEntity target) {
        List<ItemStack> items = new ArrayList<>();
        // Gather hotbar items (0-8)
        for (int i = 0; i < 9; i++) {
            items.add(target.getInventory().getStack(i));
        }
        Collections.shuffle(items);
        for (int i = 0; i < 9; i++) {
            target.getInventory().setStack(i, items.get(i));
        }
        target.currentScreenHandler.sendContentUpdates();
        target.sendMessage(Text.literal("¿Dónde dejé mi espada?").formatted(Formatting.GOLD), true);
    }

    public void spin(ServerPlayerEntity target) {
        // Force rotation packets
        float finalYaw = target.getYaw() + 360f * 3;
        target.teleport((ServerWorld)target.getWorld(), target.getX(), target.getY(), target.getZ(), finalYaw, target.getPitch());
    }

    public void nausea(ServerPlayerEntity target) {
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 100, 4, false, false, false));
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 60, 0, false, false, false));
    }

    // --- SCHIZOPHRENIA MODE ---

    public void spawnSchizoMob(ServerPlayerEntity target) {
        ServerWorld world = (ServerWorld) target.getWorld();
        
        // Decide Mob Logic
        MobEntity mob;
        if (Math.random() < 0.5) {
            mob = EntityType.ZOMBIE.create(world);
            if (mob != null) {
                ((ZombieEntity)mob).setCanBreakDoors(false);
                mob.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET)); // Sun protection
            }
        } else {
            mob = EntityType.SPIDER.create(world);
        }

        if (mob == null) return;

        BlockPos spawnPos = findNearbyPosition(target);
        mob.refreshPositionAndAngles(spawnPos, 0, 0);

        // Core Schizo Properties
        mob.setSilent(true); // Silent to everyone globaly
        mob.setInvisible(true); // Invisible to everyone globally
        mob.setInvulnerable(true); // Can't be hurt by others (handled in Damage Logic)
        mob.setAiDisabled(false);
        
        world.spawnEntity(mob);
        
        // Track BEFORE sending packets
        schizoMobs.put(mob.getUuid(), target.getUuid());
        
        // PACKET HACK: Force visibility for Target
        // We need to send EntityTrackerUpdate removing the Invisible Flag (0x20 usually at index 0 or similar in DataTracker)
        // Since Fabric DataTracker mapping is complex, a simpler way is:
        // The client renders invisible mobs as translucent if they are on same team or admin.
        // BUT we want full visibility.
        // Actually, simplest hack: Don't set invisible server side? 
        // NO, then everyone sees it.
        // SOLUTION: Set Invisible True Server Side. Send Metadata Packet to Target saying Invisible False.
        
        overrideVisibilityForTarget(mob, target);
        
        // AI Targeting
        mob.setTarget(target);
        
        // Cleanup watcher
        scheduler.schedule(() -> {
            if (mob.isAlive()) {
                mob.discard(); // Maximum lifetime 30s
                schizoMobs.remove(mob.getUuid());
            }
        }, 30, TimeUnit.SECONDS);
    }

    private BlockPos findNearbyPosition(ServerPlayerEntity player) {
        double angle = Math.random() * 2 * Math.PI;
        double r = 5 + Math.random() * 5;
        return player.getBlockPos().add((int)(Math.cos(angle)*r), 0, (int)(Math.sin(angle)*r));
    }

    private void overrideVisibilityForTarget(Entity entity, ServerPlayerEntity target) {
        // Schedule slightly after spawn to ensure client has entity
        scheduler.schedule(() -> {
            try {
                // Construct metadata packet that lies about invisibility
                // This is NMS heavy. Alternative:
                // Just let the client think it's visible?
                // Protocol: EntityTrackerUpdateS2CPacket
                
                // If we can't easily forge the DataTracker packet without access to internal maps,
                // We rely on 'Glowing' maybe? No.
                
                // Let's try to remove the Invisible Flag explicitly for this player.
                // In 1.21, DataTracker entries are generic. 
                // We might rely on the fact that we can just tell the client "Hey, here is the metadata"
                // but passing a modified tracker is hard without Accessors.
                
                // ALTERNATIVE STRATEGY (Low Tech):
                // Don't set invisible server side.
                // Send 'Destroy Entities' packet to EVERYONE ELSE.
                // This is cleaner for the target, but desync prone for others (ghost collisions).
                
                hideEntityFromOthers(entity, target);
                
            } catch (Exception e) {
                e.printStackTrace();
            }
        }, 200, TimeUnit.MILLISECONDS);
    }

    private void hideEntityFromOthers(Entity entity, ServerPlayerEntity exception) {
        // Strategy: Entity IS Visible on Server.
        // We intercept the spawn packet? No, easier to just send DestroyPacket to everyone else nearby.
        
        entity.setInvisible(false);
        entity.setSilent(false); // We want target to hear it
        
        MinecraftServer server = exception.getServer();
        if (server == null) return;
        
        server.execute(() -> {
             ServerWorld world = (ServerWorld) entity.getWorld();
             world.getPlayers().forEach(p -> {
                 if (!p.getUuid().equals(exception.getUuid())) {
                     // Destroy packet
                     p.networkHandler.sendPacket(new EntitiesDestroyS2CPacket(entity.getId()));
                 }
             });
        });
        
        // Periodic check to ensure new players don't see it?
        // Yes, we will need a ticker to keep hiding it if new players enter range.
        // For this prototype, 'spawn time' hiding is mostly sufficient for small groups.
    }
    
    // --- DAMAGE LOGIC (Called from Mixin) ---
    
    public boolean shouldCancelDamage(LivingEntity entity, DamageSource source) {
        if (entity == null) return false;
        
        // Case 1: Schizo Mob taking damage
        if (schizoMobs.containsKey(entity.getUuid())) {
            // Only allow damage from the assigned Target
            UUID targetId = schizoMobs.get(entity.getUuid());
            Entity attacker = source.getAttacker();
            
            if (attacker != null && attacker.getUuid().equals(targetId)) {
                return false; // Allow damage (Target fighting back)
            }
            return true; // Cancel damage from anyone else (including environment? maybe allow env)
        }
        
        // Case 2: Schizo Mob dealing damage
        Entity attacker = source.getAttacker();
        if (attacker != null && schizoMobs.containsKey(attacker.getUuid())) {
            // Schizo Mob attacking someone
            UUID targetId = schizoMobs.get(attacker.getUuid());
            
            if (entity.getUuid().equals(targetId)) {
                // Attacking the target.
                // We want: Knockback YES, Damage NO.
                // If we cancel the event, no knockback usually.
                // We can set damage to 0.0f?
                // Returning FALSE here means "Don't Cancel completely", but we might modify amount elsewhere.
                // Actually, if we return True (Cancel), nothing happens.
                // We want the player to feel the hit.
                
                // Better approach: Let damage happen but set modifier to 0? 
                // Or heal immediately?
                // Let's Handle in Mixin: if returns true, we cancel.
                // We want to return FALSE (Allow) but modify val? 
                // The method name is `shouldCancelDamage`.
                
                return false; // Let it proceed, we will catch it in mixin to zero out damage?
            }
            
            return true; // Cancel attack on others
        }
        
        return false;
    }
    
    public boolean isSchizoMob(Entity e) {
        return e != null && schizoMobs.containsKey(e.getUuid());
    }

    public UUID getSchizoTarget(Entity mob) {
        return schizoMobs.get(mob.getUuid());
    }
    
    // --- Lifecycle ---
    public void tick() {
        // Maintenance if needed
        // Re-hide from others?
        if (!schizoMobs.isEmpty()) {
             // For every schizo mob, ensure others can't see it (Destroy Packet Spam is bad but effective)
             schizoMobs.forEach((mobId, targetId) -> {
                 // Logic to keep it hidden could go here if players drift in and out
             });
        }
    }
}
