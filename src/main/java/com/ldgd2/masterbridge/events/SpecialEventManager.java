package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.generators.ArenaArchitect;
import com.ldgd2.masterbridge.utils.InventoryManager;
import net.minecraft.entity.EntityType;

import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import com.ldgd2.masterbridge.cinematic.CinematicScenes;

public class SpecialEventManager {

    private static final AtomicBoolean active = new AtomicBoolean(false);
    private static volatile BlockPos lastArenaCenter = null;
    private static final List<ServerPlayerEntity> currentParticipants = java.util.Collections.synchronizedList(new ArrayList<>());

    public static boolean isEventActive() {
        return active.get();
    }

    // --- CORE EVENT LOGIC ---
    public static void startAdminAbuseEvent(ServerPlayerEntity admin, List<ServerPlayerEntity> participants, List<ServerPlayerEntity> fighters, String modeArg, boolean trollMode, List<String> schizoTargets) {
        if (active.get()) {
            admin.sendMessage(Text.literal("Ya hay un evento activo.").formatted(Formatting.RED), false);
            return;
        }
        active.set(true);
        
        ServerWorld world = (ServerWorld) admin.getWorld();
        // Generar Arena en el CIELO (Y=200) para no molestar
        BlockPos arenaPos = new BlockPos((int)admin.getX(), 200, (int)admin.getZ());
        lastArenaCenter = arenaPos;
        
        admin.sendMessage(Text.literal("Construyendo Arena Épica...").formatted(Formatting.GOLD), false);
        ArenaArchitect.buildEpicArena(world, arenaPos, 25); // Radio 25

        // Separar Espectadores (Participantes que NO son luchadores)
        List<ServerPlayerEntity> spectators = new ArrayList<>(participants);
        spectators.removeAll(fighters);
        
        synchronized(currentParticipants) {
            currentParticipants.clear();
            currentParticipants.addAll(participants);
        }

        // 1. Mover Espectadores a las Gradas
        for (ServerPlayerEntity spec : spectators) {
            spec.changeGameMode(GameMode.SPECTATOR);
            spec.teleport(world, arenaPos.getX(), arenaPos.getY() + 15, arenaPos.getZ(), 0, 0);
            spec.sendMessage(Text.literal("Estás en modo ESPECTADOR.").formatted(Formatting.GRAY), false);
        }

        // 2. Spawn and Configure Admin NPC
        ZombieEntity adminNPC = EntityType.ZOMBIE.create(world);
        if (adminNPC != null) {
            adminNPC.refreshPositionAndAngles(arenaPos.getX() + 0.5, arenaPos.getY() + 1, arenaPos.getZ() + 0.5, 180, 0);
            adminNPC.setCustomName(Text.literal("Administrator").formatted(Formatting.RED, Formatting.BOLD));
            adminNPC.setCustomNameVisible(true);
            adminNPC.setAiDisabled(true);
            adminNPC.setSilent(true);
            adminNPC.setInvulnerable(true);
            adminNPC.setPersistent();
            // Equip something iconic if needed, but skin is key
            adminNPC.equipStack(net.minecraft.entity.EquipmentSlot.HEAD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.GOLDEN_HELMET));
            world.spawnEntity(adminNPC);
            
            // 3. Send Skin Update Packet
            // Using ID "masterbridge:textures/skin/admin.png" or similar as agreed.
            // This path must be valid in the resource pack.
            String skinPath = "minecraft:textures/skin/admin.png"; // Example path inside RP
            participants.forEach(p -> {
                 com.ldgd2.masterbridge.network.NetworkRegistry.sendToPlayer(p, new com.ldgd2.masterbridge.network.SkinUpdateS2CPacket(adminNPC.getUuid(), skinPath));
            });
        }
        
        // 4. Send Resource Pack (General Assets)
        com.ldgd2.masterbridge.utils.ResourcePackManager.regeneratePack(8085); 
        com.ldgd2.masterbridge.utils.ResourcePackManager.sendPack(admin);
        participants.forEach(p -> com.ldgd2.masterbridge.utils.ResourcePackManager.sendPack(p));

        // 5. Ruleta de la Suerte (Solo PvE)
        boolean generous = false;
        if (!"pvp".equalsIgnoreCase(modeArg)) {
             generous = Math.random() < 0.5; // 50%
             broadcastToArena(participants, "🎲 Girando la Ruleta de la Generosidad...");
        }

        if (generous && !"pvp".equalsIgnoreCase(modeArg)) {
             broadcastToArena(participants, "✨ ¡SUERTE! El Admin se siente generoso.");
             // startLootRoomPhase(world, arenaPos, participants, fighters, modeArg, admin); // OLD
        } else {
             if (!"pvp".equalsIgnoreCase(modeArg)) broadcastToArena(participants, "🔥 ¡MALA SUERTE! A pelear con lo que tengan.");
             // startCinematicPhase(world, arenaPos, participants, fighters, modeArg, admin); // OLD
        }
        
        // NEW FLOW: Intro -> Prep Room -> Combat
        BlockPos prepRoomPos = arenaPos.add(100, 0, 0);
        
        // Define Prep Room Step
        Runnable startPrep = () -> {
             com.ldgd2.masterbridge.events.LootRoomManager.generatePreparationRoom(world, prepRoomPos, fighters, () -> {
                  // On All Ready -> Start Cinematic/Combat (Round 1)
                  startCinematicPhase(world, arenaPos, participants, fighters, modeArg, admin, trollMode, schizoTargets);
             });
        };

        // Play Admin Intro First
        com.ldgd2.masterbridge.cinematic.CinematicScenes.playAdminAbuseIntro(admin, participants, arenaPos, startPrep);
    }

    // startLootRoomPhase REMOVED/DEPRECATED
    // private static void startLootRoomPhase(...) { ... }

    private static void startCinematicPhase(ServerWorld world, BlockPos arenaPos, List<ServerPlayerEntity> participants, List<ServerPlayerEntity> fighters, String modeArg, ServerPlayerEntity admin, boolean trollMode, List<String> schizoTargets) {
         fighters.forEach(f -> f.teleport(world, arenaPos.getX(), arenaPos.getY()+1, arenaPos.getZ(), 0, 0));
        
        // ROUND 1 LOGIC / PvE
        if (!"pvp".equalsIgnoreCase(modeArg)) {
            // Spawn Enemies
            List<net.minecraft.entity.Entity> enemies = new ArrayList<>();
            for(int i=0; i<3; i++) {
                net.minecraft.entity.mob.ZombieEntity zombie = net.minecraft.entity.EntityType.ZOMBIE.create(world);
                zombie.refreshPositionAndAngles(arenaPos.getX() + 5 + i, arenaPos.getY()+1, arenaPos.getZ() + 5 + i, 0, 0);
                world.spawnEntity(zombie);
                enemies.add(zombie);
            }
            
            // SLOW MOTION (SELECTIVE) & INTRO
            final List<net.minecraft.entity.Entity> finalEnemies = enemies;
            world.getServer().execute(() -> {
                 // Apply Slowness to Players and Mobs
                 net.minecraft.entity.effect.StatusEffectInstance slow = new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SLOWNESS, 80, 4, false, false, false);
                 net.minecraft.entity.effect.StatusEffectInstance fatigue = new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.MINING_FATIGUE, 80, 4, false, false, false);
                 
                 for(net.minecraft.entity.Entity e : finalEnemies) {
                     if(e instanceof net.minecraft.entity.LivingEntity le) {
                         le.addStatusEffect(slow);
                         le.addStatusEffect(fatigue);
                     }
                 }
                 for(ServerPlayerEntity p : participants) {
                     p.addStatusEffect(slow);
                 }
            });
            
            // Cinematic Cam for all
            participants.forEach(p -> {
                 // Trigger Client Cinematic (Static Point looking at enemies)
                 // For now, simpler: Just text and slowmo
                 p.sendMessage(Text.literal("🎥 ENFOQUE ENEMIGO").formatted(Formatting.GRAY, Formatting.ITALIC), true);
            });
            
            new Thread(() -> {
                try {
                    // Show "RONDA 1" during slowmo
                    world.getServer().execute(() -> {
                        participants.forEach(p -> {
                            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(Text.literal("RONDA 1").formatted(Formatting.RED, Formatting.BOLD)));
                            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.SubtitleS2CPacket(Text.literal("Prepara tu arma...").formatted(Formatting.YELLOW)));
                        });
                    });
                    
                    Thread.sleep(3000); // 3 seconds Real Time
                    
                    // Resume Normal Speed (Effects wear off or we clear them)
                    world.getServer().execute(() -> {
                         // Clear effects explicitly ensuring clean state
                         for(net.minecraft.entity.Entity e : finalEnemies) {
                             if(e instanceof net.minecraft.entity.LivingEntity le) {
                                 le.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS);
                                 le.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.MINING_FATIGUE);
                             }
                         }
                         participants.forEach(p -> {
                            p.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS);
                            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(Text.literal("¡A PELEAR!").formatted(Formatting.GOLD, Formatting.BOLD)));
                            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.ClearTitleS2CPacket(false));
                         });
                         startCombatPhase(world, arenaPos, participants, fighters, modeArg, admin, trollMode, schizoTargets);
                    });
                    
                } catch (Exception e) {}
            }).start();
            
        } else {
            // PvP Simple Intro
            participants.forEach(p -> {
                 p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(Text.literal("PVP").formatted(Formatting.DARK_RED, Formatting.BOLD)));
                 p.sendMessage(Text.literal("¡A PELEAR!").formatted(Formatting.RED, Formatting.BOLD), false);
            });
             startCombatPhase(world, arenaPos, participants, fighters, modeArg, admin, trollMode, schizoTargets);
        }
    }

    private static void startCombatPhase(ServerWorld world, BlockPos arenaPos, List<ServerPlayerEntity> allParticipants, List<ServerPlayerEntity> fighters, String modeArg, ServerPlayerEntity admin, boolean trollMode, List<String> schizoTargets) {
        // Mover Luchadores a la Arena Realmente (Post-Cinematica)
        fighters.forEach(f -> {
            f.changeGameMode(GameMode.ADVENTURE);
            f.teleport(world, arenaPos.getX(), arenaPos.getY() + 1, arenaPos.getZ(), 0, 0);
            f.setHealth(f.getMaxHealth());
            f.getHungerManager().setFoodLevel(20);
        });

        // 3. Lógica del Modo
        if ("pvp".equalsIgnoreCase(modeArg)) {
            startPvPMode(world, arenaPos, allParticipants, fighters, admin, trollMode, schizoTargets);
        } else {
            // Asumir PvE (Waves)
            int waves = 5;
            if (!modeArg.equalsIgnoreCase("pve")) {
                 try { waves = Integer.parseInt(modeArg); } catch (NumberFormatException e) { waves = 5; }
            }
            startPvEMode(world, arenaPos, fighters, waves, admin, trollMode, schizoTargets);
        }
    }

    private static void startPvPMode(ServerWorld world, BlockPos center, List<ServerPlayerEntity> allParticipants, List<ServerPlayerEntity> fighters, ServerPlayerEntity admin, boolean trollMode, List<String> schizoTargets) {
        // A. Preparar Inventarios y Cofres
        fighters.forEach(f -> {
            InventoryManager.saveAndClearInventory(f);
            f.sendMessage(Text.literal("⚔ MODO PVP: Inventario guardado. ¡Busca items en los cofres!").formatted(Formatting.RED, Formatting.BOLD), false);
        });

        // Spawnear 8 Cofres Random en la arena
        for (int i = 0; i < 8; i++) {
            double angle = Math.random() * 2 * Math.PI;
            int r = (int) (Math.random() * 15);
            BlockPos chestPos = center.add((int)(Math.cos(angle)*r), 1, (int)(Math.sin(angle)*r));
            ArenaArchitect.spawnLootChest(world, chestPos);
        }

        // B. Teletransportar a lados opuestos (Solo si son 2, si son mas, random)
        if (fighters.size() == 2) {
            fighters.get(0).teleport(world, center.getX() + 15, center.getY() + 1, center.getZ(), 90, 0);
            fighters.get(1).teleport(world, center.getX() - 15, center.getY() + 1, center.getZ(), -90, 0);
        } else {
            // Spread players
            fighters.forEach(f -> f.teleport(world, center.getX() + (Math.random()*20-10), center.getY()+1, center.getZ() + (Math.random()*20-10), 0, 0));
        }

        // C. Cuenta atrás y Start
        broadcastToArena(fighters, "¡PVP COMIENZA EN 5 SEGUNDOS!");
        new Thread(() -> {
            try {
                Thread.sleep(5000);
                world.getServer().execute(() -> {
                     broadcastToArena(fighters, "¡¡A PELEAR!!");
                     // Fix: Ensure GameRule access is correct.
                     world.getGameRules().get(GameRules.KEEP_INVENTORY).set(true, world.getServer()); 
                });
                
                // Monitorizacíon simple de fin de juego (Polling)
                monitorPvPEnd(world, allParticipants, fighters, trollMode, schizoTargets);
                
            } catch (InterruptedException e) {}
        }).start();
    }

    private static void monitorPvPEnd(ServerWorld world, List<ServerPlayerEntity> allParticipants, List<ServerPlayerEntity> fighters, boolean trollMode, List<String> schizoTargets) {
         new Thread(() -> {
            // Wait a bit before starting monitoring to allow game to settle
            try { Thread.sleep(2000); } catch (Exception e) {}
             
            final AtomicBoolean fighting = new AtomicBoolean(true);
            
            while(fighting.get() && active.get()) {
                try { Thread.sleep(1000); } catch (Exception e) {}
                
                if (!active.get()) break;

                // Move ALL logic to Server Thread to prevent concurrent modification exceptions and crashes
                world.getServer().execute(() -> {
                     if (!active.get()) {
                         fighting.set(false);
                         return;
                     }

                     // 1. TROLL TICK
                     if ((trollMode || (schizoTargets != null && !schizoTargets.isEmpty())) && Math.random() < 0.1) {
                        try {
                            if (trollMode && Math.random() < 0.3) {
                                List<ServerPlayerEntity> targets = fighters.stream().filter(p -> p.isAlive() && !p.isSpectator()).toList();
                                if (!targets.isEmpty()) {
                                    ServerPlayerEntity target = targets.get((int)(Math.random() * targets.size()));
                                    com.ldgd2.masterbridge.troll.TrollManager.getInstance().triggerRandomTroll(target);
                                }
                            }
                            if (schizoTargets != null && !schizoTargets.isEmpty() && Math.random() < 0.4) {
                                List<ServerPlayerEntity> targets = fighters.stream().filter(p -> p.isAlive() && !p.isSpectator()).toList();
                                for (ServerPlayerEntity p : targets) {
                                    if (schizoTargets.contains("all") || schizoTargets.contains(p.getName().getString())) {
                                        com.ldgd2.masterbridge.troll.TrollManager.getInstance().spawnSchizoMob(p);
                                        break; 
                                    }
                                }
                            }
                        } catch (Exception e) { e.printStackTrace(); }
                        com.ldgd2.masterbridge.troll.TrollManager.getInstance().tick();
                     }

                     // 2. Enforce Spectator for Dead Players
                     for (ServerPlayerEntity p : fighters) {
                         if (!p.isSpectator() && (p.isDead() || p.getHealth() <= 0)) {
                             p.changeGameMode(GameMode.SPECTATOR);
                             p.sendMessage(Text.literal("Has sido eliminado. Modo Espectador.").formatted(Formatting.RED), false);
                         }
                     }

                     // 3. Check Win Condition
                     // Safe strictly on server thread
                     List<ServerPlayerEntity> alive = fighters.stream().filter(p -> p.isAlive() && !p.isSpectator()).toList();
                     
                     if (alive.size() <= 1) {
                         fighting.set(false); // Stop the loop
                         
                         ServerPlayerEntity winner = alive.isEmpty() ? null : alive.get(0);
                         String winMsg = (winner != null) ? "¡GANADOR: " + winner.getName().getString() + "!" : "¡EMPATE!";
                         world.getServer().getPlayerManager().broadcast(Text.literal("🏆 " + winMsg).formatted(Formatting.GOLD, Formatting.BOLD), false);
                         
                         // Premios y Loot Room
                         if (winner != null) {
                              com.ldgd2.masterbridge.utils.RewardManager.generateRewardsForGroup(world, List.of(winner));
                              
                              // Send Winner to Loot Room
                              com.ldgd2.masterbridge.events.LootRoomManager.generateAndTeleport(world, lastArenaCenter, List.of(winner), () -> {
                                  cleanupArena(world);
                              });
                              
                              // Handle Losers AND Spectators (Everyone except winner)
                              List<ServerPlayerEntity> others = new ArrayList<>(allParticipants);
                              others.remove(winner);
                              endEvent(world, others, true);
                              
                         } else {
                              // Tie or everyone died, reset all
                              endEvent(world, allParticipants, true);
                         }
                     }
                });
            }
         }).start();
    }

    private static void startPvEMode(ServerWorld world, BlockPos center, List<ServerPlayerEntity> fighters, int waves, ServerPlayerEntity admin, boolean trollMode, List<String> schizoTargets) {
        broadcastToArena(fighters, "🛡 MODO OLEADAS: Sobrevivan a " + waves + " rondas.");
        world.getServer().execute(() -> {
             com.ldgd2.masterbridge.events.WaveManager.startEvent(fighters, "admin_pve", 1, waves, 5, trollMode, schizoTargets);
        });
    }
    
    private static void spawnWaveMobs(ServerWorld world, BlockPos center, int count) {
        for(int i=0; i<count; i++) {
             ZombieEntity z = EntityType.ZOMBIE.create(world);
             z.refreshPositionAndAngles(center.getX()+(Math.random()*10-5), center.getY()+1, center.getZ()+(Math.random()*10-5), 0, 0);
             world.spawnEntity(z);
        }
    }

    public static void stopEvent(ServerWorld world) {
        stopEvent(); // Delegate to main stop logic
    }

    public static void stopEvent() {
        if (active.getAndSet(false)) {
            // Restore all tracked participants
            synchronized(currentParticipants) {
                if (!currentParticipants.isEmpty()) {
                     // Check if world is null from first participant
                    ServerWorld world = (ServerWorld) currentParticipants.get(0).getWorld();
                    
                    for (ServerPlayerEntity p : currentParticipants) {
                        if (p.isDisconnected()) continue;
                        
                        p.changeGameMode(GameMode.SURVIVAL);
                        p.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS);
                        p.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.MINING_FATIGUE);
                        p.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.BLINDNESS);
                        p.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.DARKNESS);
                        p.getInventory().clear(); // Safety clear before restore if verified? Or just restore.
                        // Ideally we should restore inventory here if we saved it! 
                        // But verifying if they were in PvP or PvE is hard without state. 
                        // Safe bet: If they have no items, try restore.
                        if (p.getInventory().isEmpty()) {
                             InventoryManager.restoreInventory(p);
                        }

                        // Teleport to safe ground
                        BlockPos safe = world.getTopPosition(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, new BlockPos((int)p.getX(), 0, (int)p.getZ()));
                        if (safe.getY() < 60) safe = safe.withY(70); // Fallback
                        p.teleport(world, p.getX(), safe.getY() + 1, p.getZ(), p.getYaw(), 0);
                        
                        p.sendMessage(Text.literal("⚠ Evento cancelado forzosamente.").formatted(Formatting.YELLOW), false);
                    }
                    currentParticipants.clear();
                    
                    // Cleanup structures
                    cleanupArena(world);
                }
            }
        }
    }

    private static void endEvent(ServerWorld world, List<ServerPlayerEntity> fighters, boolean isPvP) {
        active.set(false);
        fighters.forEach(f -> {
            f.changeGameMode(GameMode.SURVIVAL);
            if (isPvP) {
                InventoryManager.restoreInventory(f);
                f.sendMessage(Text.literal("Inventario restaurado.").formatted(Formatting.GREEN), false);
            }
            // Teleport to Ground safely
            BlockPos safe = world.getTopPosition(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, new BlockPos((int)f.getX(), 0, (int)f.getZ()));
            if (safe.getY() < 60) safe = safe.withY(70);
            f.teleport(world, f.getX(), safe.getY() + 1, f.getZ(), f.getYaw(), 0);
        });
        
        synchronized(currentParticipants) {
            currentParticipants.clear();
        }
        
        cleanupArena(world);
    }
    
    private static void cleanupArena(ServerWorld world) {
        if (lastArenaCenter != null && world != null) {
             ArenaArchitect.clearArena(world, lastArenaCenter, 35); 
             
             // Remove ALL non-player entities in the zone (Aggressive Cleanup)
             net.minecraft.util.math.Box box = new net.minecraft.util.math.Box(lastArenaCenter).expand(50, 50, 50);
             List<net.minecraft.entity.Entity> nearby = world.getOtherEntities(null, box);
             
             for (net.minecraft.entity.Entity e : nearby) {
                 if (!(e instanceof ServerPlayerEntity)) {
                     e.discard(); // Bye bye everything else (mobs, items, text displays, dropped items)
                 }
             }
             
             lastArenaCenter = null;
        }
    }

    private static void broadcastToArena(List<ServerPlayerEntity> players, String msg) {
        players.forEach(p -> p.sendMessage(Text.literal(msg).formatted(Formatting.YELLOW), true));
    }

    // --- LEGACY/COMPATIBILITY METHODS ---
    public static void scareAdminColiseum(ServerPlayerEntity player) {
        // Mapping simple for legacy calls
        startAdminAbuseEvent(player, List.of(player), List.of(player), "5", false, java.util.Collections.emptyList());
    }
    public static void scareUltimateAuraColiseum(ServerPlayerEntity player) {
        // Mapping simple
        startAdminAbuseEvent(player, List.of(player), List.of(player), "pvp", false, java.util.Collections.emptyList());
    }
}