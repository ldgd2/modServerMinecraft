package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.utils.Spawner;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class WaveManager {

    private static final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "MasterBridge-Wave-Worker");
        t.setDaemon(true);
        return t;
    });

    // Track active entities for the current wave
    private static final List<UUID> activeWaveEntities = Collections.synchronizedList(new ArrayList<>());
    private static volatile boolean isEventActive = false;
    private static volatile String currentEventType = "";
    
    // Multiplayer Support
    private static final List<ServerPlayerEntity> currentParticipants = Collections.synchronizedList(new ArrayList<>());
    private static final List<UUID> eliminatedPlayers = Collections.synchronizedList(new ArrayList<>());

    // TROLL CONFIG
    private static boolean isTrollMode = false;
    private static final List<String> schizoTargets = Collections.synchronizedList(new ArrayList<>());

    public static String getCurrentEventType() {
        return currentEventType;
    }

    public static java.util.Map<String, java.util.Map<String, Object>> getActiveEvents() {
        java.util.Map<String, java.util.Map<String, Object>> events = new java.util.HashMap<>();
        if (isEventActive) {
            for (ServerPlayerEntity player : currentParticipants) {
                java.util.Map<String, Object> data = new java.util.HashMap<>();
                data.put("type", currentEventType);
                data.put("is_eliminated", eliminatedPlayers.contains(player.getUuid()));
                data.put("remaining_mobs", activeWaveEntities.size());
                events.put(player.getUuidAsString(), data);
            }
        }
        return events;
    }

    public static void startEvent(List<ServerPlayerEntity> participants, String evenType, int startWave, int totalWaves, int difficulty) {
        startEvent(participants, evenType, startWave, totalWaves, difficulty, false, Collections.emptyList());
    }

    public static void startEvent(List<ServerPlayerEntity> participants, String evenType, int startWave, int totalWaves, int difficulty, boolean trollMode, List<String> schizoList) {
        if (isEventActive) {
            participants.get(0).sendMessage(Text.literal("Ya hay un evento en curso. Cancélalo o espera a que termine.").formatted(Formatting.RED), false);
            return;
        }

        if (participants.isEmpty()) return;

        isEventActive = true;
        currentEventType = evenType;
        activeWaveEntities.clear();
        currentParticipants.clear();
        currentParticipants.addAll(participants);
        eliminatedPlayers.clear();
        
        // Music: Intro (Specific to wave type)
        // Folder: waves/<type>/intro
        com.ldgd2.masterbridge.music.MidiMusicSystem.getInstance(participants.get(0).getServer()).playPlaylist("waves/" + evenType, "intro", false, participants);

        // Troll Config
        isTrollMode = trollMode;
        schizoTargets.clear();
        if (schizoList != null) schizoTargets.addAll(schizoList);

        // Notify Modes
        if (isTrollMode) {
            participants.forEach(p -> p.sendMessage(Text.literal("⚠ ALERTA: Modo TROLL Activado ⚠").formatted(Formatting.DARK_RED, Formatting.BOLD), false));
        }

        // Start Wave 1
        scheduleWave(startWave, totalWaves, difficulty);
    }
    
    // Legacy support for single player
    public static void startEvent(ServerPlayerEntity player, String evenType, int startWave, int totalWaves, int difficulty) {
        startEvent(Collections.singletonList(player), evenType, startWave, totalWaves, difficulty, false, Collections.emptyList());
    }

    private static void scheduleWave(int currentWave, int totalWaves, int difficulty) {
        if (!isEventActive) return;
        
        if (currentParticipants.isEmpty()) { 
             stopEvents(null); 
             return; 
        }

        MinecraftServer server = currentParticipants.get(0).getServer();
        if (server == null) return;

        if (currentWave > totalWaves) {
            server.execute(() -> {
                broadcastToParticipants(Text.literal("¡EVENTO COMPLETADO! Han sobrevivido a todas las oleadas.").formatted(Formatting.GREEN, Formatting.BOLD));
                // Restore players
                for (ServerPlayerEntity p : currentParticipants) {
                    if (eliminatedPlayers.contains(p.getUuid())) {
                        p.changeGameMode(net.minecraft.world.GameMode.SURVIVAL);
                        p.teleport((ServerWorld)p.getWorld(), p.getX(), p.getWorld().getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, (int)p.getX(), (int)p.getZ()), p.getZ(), 0, 0);
                    }
                    com.ldgd2.masterbridge.utils.RewardManager.generateRewardsForGroup((ServerWorld)p.getWorld(), List.of(p));
                }
            });
            isEventActive = false;
            return;
        }

        server.execute(() -> {
            broadcastToParticipants(Text.literal("⚔ INICIANDO OLEADA " + currentWave + "/" + totalWaves).formatted(Formatting.RED, Formatting.BOLD));
            broadcastToParticipants(Text.literal("Eliminen a todos los enemigos para avanzar.").formatted(Formatting.YELLOW));

            // Spawn mobs depending on event type
            spawnWaveMobs(currentEventType, difficulty + (currentWave - 1)); 
        });
        
        // Start monitoring loop for this wave
        monitorLoop(currentWave, totalWaves, difficulty);
    }

    private static BlockPos findSafeSpawnLocation(ServerWorld world, BlockPos center, int range) {
        for (int i = 0; i < 10; i++) {
            double angle = Math.random() * 2 * Math.PI;
            double r = 5 + Math.random() * range; // Min 5 blocks away
            int x = center.getX() + (int)(r * Math.cos(angle));
            int z = center.getZ() + (int)(r * Math.sin(angle));
            
            // Search vertically around player's Y level
            // We search from -8 to +8 relative to center Y to find valid ground
            for (int y = -8; y <= 8; y++) {
                 BlockPos pos = new BlockPos(x, center.getY() + y, z);
                 if (world.getBlockState(pos).isAir() && 
                     world.getBlockState(pos.up()).isAir() && 
                     !world.getBlockState(pos.down()).isAir() && world.getBlockState(pos.down()).getCollisionShape(world, pos.down()) != net.minecraft.util.shape.VoxelShapes.empty()) {
                     return pos;
                 }
            }
        }
        // Fallback: If no safe spot found nearby, try surface but might be far above.
        // Better fallback: Just spawn at center (Player pos) + slight offset, assuming player is in valid spot.
        return center;
    }

    private static void spawnWaveMobs(String type, int count) {
        if (currentParticipants.isEmpty()) return;
        ServerWorld world = (ServerWorld) currentParticipants.get(0).getWorld();

        for (int i = 0; i < count; i++) {
            // Target random participant
            ServerPlayerEntity target = currentParticipants.get((int)(Math.random() * currentParticipants.size()));
            if (target.isSpectator()) continue; // Skip spectators if possible, or spawn anyway

            BlockPos safePos = findSafeSpawnLocation(world, target.getBlockPos(), 15);
            double x = safePos.getX() + 0.5;
            double y = safePos.getY();
            double z = safePos.getZ() + 0.5;
             
             Entity entity = null;
             
             switch (type.toLowerCase()) {
                 case "invasion":
                 case "admin_pve": // Admin abuse PvE support
                     if (Math.random() < 0.2) entity = net.minecraft.entity.EntityType.EVOKER.create(world);
                     else if (Math.random() < 0.4) entity = net.minecraft.entity.EntityType.PILLAGER.create(world);
                     else entity = net.minecraft.entity.EntityType.VINDICATOR.create(world);
                     break;
                 case "apocalypse": {
                     double r = Math.random();
                     if (r < 0.3) entity = net.minecraft.entity.EntityType.ZOMBIE.create(world);
                     else if (r < 0.5) entity = net.minecraft.entity.EntityType.SKELETON.create(world);
                     else if (r < 0.7) entity = net.minecraft.entity.EntityType.CREEPER.create(world);
                     else if (r < 0.85) entity = net.minecraft.entity.EntityType.SPIDER.create(world);
                     else entity = net.minecraft.entity.EntityType.WITCH.create(world);
                     break;
                 }
                 case "wildanimals": {
                     double r = Math.random();
                     if (r < 0.2) entity = net.minecraft.entity.EntityType.COW.create(world); // Passive?
                     else if (r < 0.4) entity = net.minecraft.entity.EntityType.PIG.create(world);
                     else if (r < 0.6) entity = net.minecraft.entity.EntityType.SHEEP.create(world);
                     else if (r < 0.8) entity = net.minecraft.entity.EntityType.CHICKEN.create(world);
                     else entity = net.minecraft.entity.EntityType.POLAR_BEAR.create(world);
                     break;
                 }
                 case "meteor":
                     if (Math.random() < 0.6) entity = net.minecraft.entity.EntityType.PHANTOM.create(world);
                     else entity = net.minecraft.entity.EntityType.BLAZE.create(world);
                     break;

                 case "darkness":
                     if (Math.random() < 0.5) entity = net.minecraft.entity.EntityType.SPIDER.create(world);
                     else entity = net.minecraft.entity.EntityType.SKELETON.create(world);
                     
                     if (entity != null) {
                         entity.setGlowing(true);
                         if (entity instanceof LivingEntity le) {
                             le.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.INVISIBILITY, 9999, 0, false, false));
                             // Ensure glowing is permanent and visible
                             le.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.GLOWING, 9999, 0, false, false, false));
                         }
                     }
                     break;
                 case "chicken":
                     Entity chicken = net.minecraft.entity.EntityType.CHICKEN.create(world);
                     if (chicken != null) {
                        entity = chicken; // Primary entity tracked
                        
                        // Jockey
                        MobEntity jockey;
                        if (Math.random() < 0.1) jockey = net.minecraft.entity.EntityType.CREEPER.create(world);
                        else {
                            jockey = net.minecraft.entity.EntityType.ZOMBIE.create(world);
                            ((net.minecraft.entity.mob.ZombieEntity)jockey).setBaby(true);
                        }
                        
                        if (jockey != null) {
                            jockey.refreshPositionAndAngles(x, y, z, 0, 0);
                            chicken.refreshPositionAndAngles(x, y, z, 0, 0);
                            // We need to spawn both
                            world.spawnEntity(chicken);
                            world.spawnEntity(jockey);
                            jockey.startRiding(chicken);
                            
                            // Track jockey too? Yes if we want kill requirement
                            activeWaveEntities.add(jockey.getUuid());
                        }
                     }
                     break;
                 case "anvil":
                     if (Math.random() < 0.1) entity = net.minecraft.entity.EntityType.IRON_GOLEM.create(world);
                     else {
                         entity = net.minecraft.entity.EntityType.ZOMBIE.create(world);
                         if (entity != null) {
                             ((LivingEntity)entity).equipStack(net.minecraft.entity.EquipmentSlot.HEAD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.ANVIL));
                             ((LivingEntity)entity).equipStack(net.minecraft.entity.EquipmentSlot.CHEST, new net.minecraft.item.ItemStack(net.minecraft.item.Items.IRON_CHESTPLATE));
                         }
                     }
                     break;
                 default:
                     entity = net.minecraft.entity.EntityType.ZOMBIE.create(world);
             }

             if (entity != null && !activeWaveEntities.contains(entity.getUuid())) { // Check logic above for manual spawns
                 entity.refreshPositionAndAngles(x, y, z, (float)(Math.random() * 360), 0);
                 
                 if (entity instanceof MobEntity) {
                     ((MobEntity) entity).setTarget(target);
                 }

                 world.spawnEntity(entity);
                 activeWaveEntities.add(entity.getUuid());
             }
        }
    }

    private static void monitorLoop(int currentWave, int totalWaves, int difficulty) {
        scheduler.schedule(() -> {
            if (!isEventActive) return;
            if (currentParticipants.isEmpty()) return;

            MinecraftServer server = currentParticipants.get(0).getServer();
            if (server == null) return;

            server.execute(() -> {
                ServerWorld world = (ServerWorld) currentParticipants.get(0).getWorld();
                
                // TROLL TICK (Separate from game logic)
                if ((isTrollMode || !schizoTargets.isEmpty()) && Math.random() < 0.1) { // 10% chance per second
                    // Troll Trigger
                    if (isTrollMode && Math.random() < 0.3) {
                         ServerPlayerEntity target = currentParticipants.get((int)(Math.random() * currentParticipants.size()));
                         if (!target.isSpectator()) com.ldgd2.masterbridge.troll.TrollManager.getInstance().triggerRandomTroll(target);
                    }
                    
                    // Schizo Trigger
                    if (!schizoTargets.isEmpty() && Math.random() < 0.4) {
                        // Pick a schizo target
                        for (ServerPlayerEntity p : currentParticipants) {
                             if (!p.isSpectator() && (schizoTargets.contains("all") || schizoTargets.contains(p.getName().getString()))) {
                                  // One per tick max
                                  com.ldgd2.masterbridge.troll.TrollManager.getInstance().spawnSchizoMob(p);
                                  break;
                             }
                        }
                    }
                }
                
                // Tick Schizo Manager
                com.ldgd2.masterbridge.troll.TrollManager.getInstance().tick();
                
                // 1. Check Players (Death/Spectator logic)
                int aliveCount = 0;
                for (ServerPlayerEntity p : currentParticipants) {
                    if (p.isDisconnected()) {
                         // Remove? Or keep as eliminated?
                         continue;
                    }
                    
                    boolean active = !eliminatedPlayers.contains(p.getUuid());
                    
                    if (p.isDead() || p.getHealth() <= 0) {
                        if (active) {
                            eliminatedPlayers.add(p.getUuid());
                            p.sendMessage(Text.literal("☠ Has muerto. Pasando a modo Espectador...").formatted(Formatting.RED), false);
                        }
                    } else if (eliminatedPlayers.contains(p.getUuid())) {
                        // Enforce Spectator if they respawned
                        if (!p.isSpectator()) {
                            p.changeGameMode(net.minecraft.world.GameMode.SPECTATOR);
                        }
                    } else {
                        aliveCount++;
                    }
                }
                
                if (aliveCount == 0) {
                     // GAME OVER
                     broadcastToParticipants(Text.literal("☠ TODOS LOS JUGADORES HAN MUERTO. FIN DEL JUEGO.").formatted(Formatting.DARK_RED, Formatting.BOLD));
                     
                     // Reset everyone
                     for (ServerPlayerEntity p : currentParticipants) {
                         p.changeGameMode(net.minecraft.world.GameMode.SURVIVAL); 
                         p.teleport(world, p.getX(), world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, (int)p.getX(), (int)p.getZ()), p.getZ(), 0, 0);
                     }
                     stopEvents(server); // Despawn everything immediately
                     return;
                }

                // 2. Check Mobs
                Iterator<UUID> it = activeWaveEntities.iterator();
                while (it.hasNext()) {
                    UUID uuid = it.next();
                    Entity e = world.getEntity(uuid);
                    if (e == null || !e.isAlive()) {
                        it.remove();
                    }
                }

                int remaining = activeWaveEntities.size();
                if (remaining == 0) {
                    broadcastToParticipants(Text.literal("✅ OLEADA COMPLETADA").formatted(Formatting.GREEN));
                    
                    new Thread(() -> {
                        try { Thread.sleep(5000); } catch (InterruptedException ignored) {}
                        scheduleWave(currentWave + 1, totalWaves, difficulty);
                    }).start();
                    
                } else {
                    if (remaining < 5 || remaining % 5 == 0) {
                         // Spam reduction
                         // broadcastToParticipants(Text.literal("Enemigos restantes: " + remaining).formatted(Formatting.YELLOW));
                    }
                    monitorLoop(currentWave, totalWaves, difficulty);
                }
                // Continued logic within server thread
                // 3. Environmental Hazards
                if ("meteor".equalsIgnoreCase(currentEventType)) {
                    // Random fireball rain
                    if (Math.random() < 0.3) { // 30% chance per second
                         for (ServerPlayerEntity p : currentParticipants) {
                             if (!p.isSpectator()) {
                                 net.minecraft.entity.projectile.FireballEntity fb = new net.minecraft.entity.projectile.FireballEntity(world, p, new net.minecraft.util.math.Vec3d(0, -5, 0), 1);
                                 fb.refreshPositionAndAngles(p.getX() + (Math.random()*10-5), p.getY() + 40, p.getZ() + (Math.random()*10-5), 0, 90);
                                 world.spawnEntity(fb);
                             }
                         }
                    }
                } else if ("darkness".equalsIgnoreCase(currentEventType)) {
                    // Re-apply Blindness
                    for (ServerPlayerEntity p : currentParticipants) {
                        if (!p.isSpectator() && !p.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.BLINDNESS)) {
                             p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.BLINDNESS, 200, 0, false, false, false));
                        }
                    }
                } else if ("chicken".equalsIgnoreCase(currentEventType)) {
                    // Speed for all chickens/zombies
                    for(UUID id : activeWaveEntities) {
                        Entity e = world.getEntity(id);
                        if (e instanceof LivingEntity le) {
                             le.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SPEED, 40, 1, false, false, false));
                        }
                    }
                } else if ("anvil".equalsIgnoreCase(currentEventType)) {
                    // Falling Anvils
                     for (ServerPlayerEntity p : currentParticipants) {
                         if (!p.isSpectator() && Math.random() < 0.4) {
                             BlockPos dropPos = p.getBlockPos().up(15);
                             net.minecraft.entity.FallingBlockEntity anvil = net.minecraft.entity.FallingBlockEntity.spawnFromBlock(world, dropPos, net.minecraft.block.Blocks.ANVIL.getDefaultState());
                             anvil.setHurtEntities(2.0f, 40); 
                             world.spawnEntity(anvil);
                         }
                         
                         // CLEANUP: Remove anvils on ground or as blocks to prevent lag
                         // 1. Scan specific entities
                         List<net.minecraft.entity.FallingBlockEntity> falling = world.getEntitiesByClass(net.minecraft.entity.FallingBlockEntity.class, p.getBoundingBox().expand(30, 20, 30), e -> true);
                         for(net.minecraft.entity.FallingBlockEntity f : falling) {
                             if (f.isOnGround()) f.discard();
                         }
                         
                         // 2. Scan blocks nearby (Lightweight scan)
                         if (server.getTicks() % 20 == 0) { // Every second
                              BlockPos center = p.getBlockPos();
                              BlockPos.iterate(center.add(-10, -3, -10), center.add(10, 3, 10)).forEach(pos -> {
                                  if (world.getBlockState(pos).isOf(net.minecraft.block.Blocks.ANVIL) || world.getBlockState(pos).isOf(net.minecraft.block.Blocks.DAMAGED_ANVIL) || world.getBlockState(pos).isOf(net.minecraft.block.Blocks.CHIPPED_ANVIL)) {
                                      world.setBlockState(pos, net.minecraft.block.Blocks.AIR.getDefaultState());
                                      world.spawnParticles(net.minecraft.particle.ParticleTypes.CLOUD, pos.getX()+0.5, pos.getY()+0.5, pos.getZ()+0.5, 5, 0.2, 0.2, 0.2, 0.05);
                                  }
                              });
                         }
                     }
                }

            });
        }, 1, TimeUnit.SECONDS); 
    }
    
    private static void broadcastToParticipants(Text message) {
        for (ServerPlayerEntity p : currentParticipants) {
            p.sendMessage(message, false);
        }
    }
    
    public static void stopEvents(MinecraftServer server) {
        isEventActive = false;
        // Reset Troll Config
        isTrollMode = false;
        schizoTargets.clear();
        if (server != null) {
             server.execute(() -> {
                for (ServerWorld world : server.getWorlds()) {
                    List<Entity> toRemove = new ArrayList<>();
                    
                    // 1. Remove Tracked Entities
                    Iterator<UUID> it = activeWaveEntities.iterator();
                    while (it.hasNext()) {
                         UUID uuid = it.next();
                         Entity entity = world.getEntity(uuid);
                         if (entity != null) {
                             entity.discard();
                             it.remove();
                         }
                    }
                    activeWaveEntities.clear(); // Ensure cleared
                    
                    // 2. Remove Event Side-Effects (Vexes, Fangs, Projectiles, Drops)
                    // We scan loaded entities for cleanup
                    for (Entity e : world.iterateEntities()) {
                        if (e instanceof net.minecraft.entity.mob.VexEntity || 
                            e instanceof net.minecraft.entity.mob.EvokerFangsEntity ||
                            e instanceof net.minecraft.entity.TntEntity ||
                            e instanceof net.minecraft.entity.FallingBlockEntity ||
                            (e instanceof net.minecraft.entity.projectile.ProjectileEntity && !(e instanceof net.minecraft.entity.projectile.FishingBobberEntity))) {
                             toRemove.add(e);
                        }
                    }
                    
                    toRemove.forEach(Entity::discard);
                }
             });
        }
    }
}
