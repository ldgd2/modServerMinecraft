package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.generators.ArenaArchitect;
import com.ldgd2.masterbridge.utils.InventoryManager;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.VindicatorEntity;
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

public class SpecialEventManager {

    private static final AtomicBoolean active = new AtomicBoolean(false);
    private static volatile BlockPos lastArenaCenter = null;

    public static boolean isEventActive() {
        return active.get();
    }

    // --- CORE EVENT LOGIC ---
    public static void startAdminAbuseEvent(ServerPlayerEntity admin, List<ServerPlayerEntity> participants, List<ServerPlayerEntity> fighters, String modeArg) {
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
             startLootRoomPhase(world, arenaPos, participants, fighters, modeArg, admin);
        } else {
             if (!"pvp".equalsIgnoreCase(modeArg)) broadcastToArena(participants, "🔥 ¡MALA SUERTE! A pelear con lo que tengan.");
             startCinematicPhase(world, arenaPos, participants, fighters, modeArg, admin);
        }
    }

    private static void startLootRoomPhase(ServerWorld world, BlockPos arenaPos, List<ServerPlayerEntity> participants, List<ServerPlayerEntity> fighters, String modeArg, ServerPlayerEntity admin) {
        BlockPos lootRoomPos = arenaPos.add(50, 0, 0); // Side room
        ArenaArchitect.buildSuppliesRoom(world, lootRoomPos);
        
        fighters.forEach(f -> {
            f.teleport(world, lootRoomPos.getX(), lootRoomPos.getY() + 1, lootRoomPos.getZ(), 0, 0);
            f.changeGameMode(GameMode.ADVENTURE);
            f.sendMessage(Text.literal("🎁 Tienes 30 segundos. Pisa el VERDE para ir a la arena.").formatted(Formatting.GREEN), false);
        });

        // Monitor Trigger
        new Thread(() -> {
            long start = System.currentTimeMillis();
            boolean allReady = false;
            while (!allReady && System.currentTimeMillis() - start < 45000 && active.get()) { // 45s max
                try { Thread.sleep(500); } catch (InterruptedException e) {}
                
                final boolean[] someoneReady = {false};
                world.getServer().execute(() -> {
                    for (ServerPlayerEntity f : fighters) {
                        if (world.getBlockState(f.getBlockPos().down()).getBlock() == net.minecraft.block.Blocks.LIME_CONCRETE) {
                            f.sendMessage(Text.literal("✔ ¡Estás listo!").formatted(Formatting.GREEN), true);
                            someoneReady[0] = true; 
                        }
                    }
                });
                
                if (someoneReady[0]) {
                    try { Thread.sleep(3000); } catch (Exception e){}
                    allReady = true;
                }
            }
            
            if (!active.get()) return;

            // Cleanup & Go
             world.getServer().execute(() -> {
                 ArenaArchitect.clearArena(world, lootRoomPos, 5); // Clean room
                 startCinematicPhase(world, arenaPos, participants, fighters, modeArg, admin);
             });
        }).start();
    }

    private static void startCinematicPhase(ServerWorld world, BlockPos arenaPos, List<ServerPlayerEntity> participants, List<ServerPlayerEntity> fighters, String modeArg, ServerPlayerEntity admin) {
         fighters.forEach(f -> f.teleport(world, arenaPos.getX(), arenaPos.getY()+1, arenaPos.getZ(), 0, 0));
        
         com.ldgd2.masterbridge.controllers.CinematicDirector.playAdminAbuseIntro(admin, fighters, arenaPos, () -> {
             startCombatPhase(world, arenaPos, fighters, modeArg, admin);
         });
    }

    private static void startCombatPhase(ServerWorld world, BlockPos arenaPos, List<ServerPlayerEntity> fighters, String modeArg, ServerPlayerEntity admin) {
        // Mover Luchadores a la Arena Realmente (Post-Cinematica)
        fighters.forEach(f -> {
            f.changeGameMode(GameMode.ADVENTURE);
            f.teleport(world, arenaPos.getX(), arenaPos.getY() + 1, arenaPos.getZ(), 0, 0);
            f.setHealth(f.getMaxHealth());
            f.getHungerManager().setFoodLevel(20);
        });

        // 3. Lógica del Modo
        if ("pvp".equalsIgnoreCase(modeArg)) {
            startPvPMode(world, arenaPos, fighters, admin);
        } else {
            // Asumir PvE (Waves)
            int waves = 5;
            try { waves = Integer.parseInt(modeArg); } catch (NumberFormatException e) { waves = 5; } // Default 5 oleadas
            startPvEMode(world, arenaPos, fighters, waves, admin);
        }
    }

    private static void startPvPMode(ServerWorld world, BlockPos center, List<ServerPlayerEntity> fighters, ServerPlayerEntity admin) {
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
                monitorPvPEnd(world, fighters);
                
            } catch (InterruptedException e) {}
        }).start();
    }

    private static void monitorPvPEnd(ServerWorld world, List<ServerPlayerEntity> fighters) {
         new Thread(() -> {
            boolean fighting = true;
            while(fighting) {
                try { Thread.sleep(1000); } catch (Exception e) {}
                
                if (!active.get()) return;

                // Enforce Spectator for Dead Players
                world.getServer().execute(() -> {
                    for (ServerPlayerEntity p : fighters) {
                         if (!p.isSpectator() && (p.isDead() || p.getHealth() <= 0)) {
                             p.changeGameMode(GameMode.SPECTATOR);
                             p.sendMessage(Text.literal("Has sido eliminado. Modo Espectador.").formatted(Formatting.RED), false);
                         }
                    }
                });

                List<ServerPlayerEntity> alive = fighters.stream().filter(p -> p.isAlive() && !p.isSpectator()).toList();
                
                if (alive.size() <= 1) {
                    fighting = false;
                    world.getServer().execute(() -> {
                        ServerPlayerEntity winner = alive.isEmpty() ? null : alive.get(0);
                        String winMsg = (winner != null) ? "¡GANADOR: " + winner.getName().getString() + "!" : "¡EMPATE!";
                        world.getServer().getPlayerManager().broadcast(Text.literal("🏆 " + winMsg).formatted(Formatting.GOLD, Formatting.BOLD), false);
                        
                        // Premios
                        if (winner != null) {
                             com.ldgd2.masterbridge.utils.RewardManager.generateRewardsForGroup(world, List.of(winner));
                        }
                        
                        // Restaurar
                        endEvent(world, fighters, true);
                    });
                }
            }
         }).start();
    }

    private static void startPvEMode(ServerWorld world, BlockPos center, List<ServerPlayerEntity> fighters, int waves, ServerPlayerEntity admin) {
        broadcastToArena(fighters, "🛡 MODO OLEADAS: Sobrevivan a " + waves + " rondas.");
        world.getServer().execute(() -> {
             com.ldgd2.masterbridge.events.WaveManager.startEvent(fighters, "admin_pve", 1, waves, 5);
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
        if (active.getAndSet(false)) {
             cleanupArena(world);
        }
    }

    public static void stopEvent() {
         active.set(false);
         // Rely on manual cleanup or endEvent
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
        
        cleanupArena(world);
    }
    
    private static void cleanupArena(ServerWorld world) {
        if (lastArenaCenter != null) {
             ArenaArchitect.clearArena(world, lastArenaCenter, 35); 
             
             // Remove mobs, custom entities AND the Administrator NPC
             net.minecraft.util.math.Box box = new net.minecraft.util.math.Box(lastArenaCenter).expand(40, 40, 40);
             List<net.minecraft.entity.Entity> nearby = world.getOtherEntities(null, box);
             
             for (net.minecraft.entity.Entity e : nearby) {
                 // Check if it's our admin
                 if (e.getCustomName() != null && e.getCustomName().getString().equals("Administrator")) {
                     e.discard();
                     continue;
                 }
                 
                 if (e.getType() == EntityType.VEX || e.getType() == EntityType.EVOKER_FANGS || e instanceof net.minecraft.entity.mob.Monster) {
                     e.discard();
                 }
                 if (e.getType() == EntityType.ITEM) e.discard();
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
        startAdminAbuseEvent(player, List.of(player), List.of(player), "5");
    }
    public static void scareUltimateAuraColiseum(ServerPlayerEntity player) {
        // Mapping simple
        startAdminAbuseEvent(player, List.of(player), List.of(player), "pvp");
    }
}