package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.generators.ArenaArchitect;
import com.ldgd2.masterbridge.utils.InventoryManager;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.vehicle.MinecartEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.world.GameMode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public class MusicalMinecartsManager {

    private static final AtomicBoolean active = new AtomicBoolean(false);
    private static final List<ServerPlayerEntity> participants = new ArrayList<>();
    private static final Map<UUID, GlobalPos> originalPositions = new ConcurrentHashMap<>();
    private static BlockPos arenaCenter;
    
    public static void startEvent(ServerPlayerEntity host, List<ServerPlayerEntity> players) {
        if (active.get()) return;
        active.set(true);
        participants.clear();
        participants.addAll(players);
        originalPositions.clear();
        for(ServerPlayerEntity p : players) originalPositions.put(p.getUuid(), GlobalPos.create(p.getWorld().getRegistryKey(), p.getBlockPos()));
        
        ServerWorld world = (ServerWorld) host.getWorld();
        arenaCenter = host.getBlockPos().add(0, 50, 0);

        world.getServer().execute(() -> {
            ArenaArchitect.clearArena(world, arenaCenter, 30);
            ArenaArchitect.createPlatform(world, arenaCenter, 20, Blocks.QUARTZ_PILLAR);
            
            for(ServerPlayerEntity p : players) {
                p.changeGameMode(GameMode.ADVENTURE);
                p.getInventory().clear();
                p.teleport(world, arenaCenter.getX(), arenaCenter.getY() + 1, arenaCenter.getZ(), 0, 0);
            }
            
            com.ldgd2.masterbridge.cinematic.CinematicScenes.playMusicalIntro(host, players, () -> {
                 startGameLoop(world);
            });
        });
    }
    
    private static void startGameLoop(ServerWorld world) {
        new Thread(() -> {
            // Need audio. Using Note Blocks for simplicity or random sound.
            while(active.get() && participants.size() > 1) {
                world.getServer().execute(() -> participants.forEach(p -> p.sendMessage(Text.literal("🎵 ¡Bailad! 🎵").formatted(Formatting.LIGHT_PURPLE), true)));
                
                // 1. Music Phase (Random duration 5-15s)
                long dur = 5000 + new java.util.Random().nextInt(10000);
                long end = System.currentTimeMillis() + dur;
                while(System.currentTimeMillis() < end && active.get()) {
                     // Play note particle/sound
                }
                
                if (!active.get()) break;
                
                // 2. Stop! Spawn Carts
                world.getServer().execute(() -> {
                    participants.forEach(p -> p.sendMessage(Text.literal("🛑 ¡SIÉNTATE! 🛑").formatted(Formatting.RED, Formatting.BOLD), true));
                    // Spawn N-1 carts
                    long alive = participants.stream().filter(p -> !p.isSpectator()).count();
                    if (alive <= 1) return;
                    
                    int carts = (int)alive - 1;
                    for(int i=0; i<carts; i++) {
                         double a = (Math.PI * 2 * i) / carts;
                         double r = 5.0;
                         double x = arenaCenter.getX() + 0.5 + Math.cos(a)*r;
                         double z = arenaCenter.getZ() + 0.5 + Math.sin(a)*r;
                         MinecartEntity m = new MinecartEntity(world, x, arenaCenter.getY() + 1, z);
                         world.spawnEntity(m);
                    }
                });
                
                // 3. Wait for scramble
                try { Thread.sleep(5000); } catch(Exception e){}
                
                // 4. Eliminate
                world.getServer().execute(() -> {
                    List<ServerPlayerEntity> eliminated = new ArrayList<>();
                    for(ServerPlayerEntity p : participants) {
                        if (p.isSpectator()) continue;
                        if (!p.hasVehicle() || !(p.getVehicle() instanceof MinecartEntity)) {
                             p.changeGameMode(GameMode.SPECTATOR);
                             p.sendMessage(Text.literal("¡Te quedaste sin silla!").formatted(Formatting.RED), false);
                             eliminated.add(p);
                        } else {
                            p.stopRiding(); // Dismount survivors
                        }
                    }
                    // Remove carts
                    world.getEntitiesByType(EntityType.MINECART, new net.minecraft.util.math.Box(arenaCenter).expand(30), e -> true)
                        .forEach(e -> e.discard());
                    
                    if (participants.stream().noneMatch(p -> !p.isSpectator())) endGame(null); // Everyone out?
                     long left = participants.stream().filter(p -> !p.isSpectator()).count();
                     if (left == 1) endGame(participants.stream().filter(p -> !p.isSpectator()).findFirst().get());
                });
                try { Thread.sleep(2000); } catch(Exception e){}
            }
             if (active.get() && participants.size() == 1) endGame(participants.get(0));
            
        }).start();
    }

    public static void stop() {
        if (active.get()) {
            active.set(false);
            endGame(null);
        }
    }

    private static void endGame(ServerPlayerEntity winner) {
        active.set(false);
        if (winner != null) {
            winner.getServer().getPlayerManager().broadcast(Text.literal("🏆 GANADOR SILLAS MUSICALES: " + winner.getName().getString()).formatted(Formatting.GOLD, Formatting.BOLD), false);
        }
        
        ServerWorld world = (ServerWorld) participants.get(0).getWorld();
        world.getServer().execute(() -> {
            participants.forEach(p -> {
                 p.changeGameMode(GameMode.SURVIVAL);
                 p.stopRiding();
                 InventoryManager.restoreInventory(p);
                 
                  GlobalPos origin = originalPositions.get(p.getUuid());
                if (origin != null) {
                    ServerWorld originWorld = world.getServer().getWorld(origin.dimension());
                    if (originWorld != null) {
                        p.teleport(originWorld, origin.pos().getX(), origin.pos().getY(), origin.pos().getZ(), 0, 0);
                    }
                }
            });
            ArenaArchitect.clearArena(world, arenaCenter, 30);
        });
    }
    
    public static void init() {}
}
