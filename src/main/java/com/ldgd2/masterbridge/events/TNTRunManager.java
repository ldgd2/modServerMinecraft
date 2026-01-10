package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.generators.ArenaArchitect;
import com.ldgd2.masterbridge.utils.InventoryManager;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class TNTRunManager {

    private static final AtomicBoolean active = new AtomicBoolean(false);
    private static final List<ServerPlayerEntity> participants = new ArrayList<>();
    private static BlockPos arenaCenter;
    private static final java.util.Map<java.util.UUID, net.minecraft.util.math.GlobalPos> originalPositions = new java.util.concurrent.ConcurrentHashMap<>();
    
    public static void startEvent(ServerPlayerEntity host, List<ServerPlayerEntity> players) {
        if (active.get()) return;
        active.set(true);
        participants.clear();
        participants.addAll(players);
        originalPositions.clear();
        for(ServerPlayerEntity p : players) originalPositions.put(p.getUuid(), net.minecraft.util.math.GlobalPos.create(p.getWorld().getRegistryKey(), p.getBlockPos()));
        
        ServerWorld world = (ServerWorld) host.getWorld();
        arenaCenter = host.getBlockPos().add(0, 50, 0); // Sky Arena
        
        // 1. Generate Arena (3 Layers)
        world.getServer().execute(() -> {
            // Music: Intro
            com.ldgd2.masterbridge.music.MidiMusicSystem.getInstance(host.getServer()).playPlaylist("minigames/tntrun", "intro", false);
            
            ArenaArchitect.clearArena(world, arenaCenter, 30);
            
            int radius = 15;
            int[] yOffsets = {0, -10, -20};
            
            for (int yOff : yOffsets) {
                BlockPos layerCenter = arenaCenter.add(0, yOff, 0);
                for (int x = -radius; x <= radius; x++) {
                    for (int z = -radius; z <= radius; z++) {
                        if (x*x + z*z <= radius*radius) {
                             world.setBlockState(layerCenter.add(x, 0, z), Blocks.SAND.getDefaultState());
                             world.setBlockState(layerCenter.add(x, -1, z), Blocks.TNT.getDefaultState());
                        }
                    }
                }
            }
            
            // Teleport
            for(ServerPlayerEntity p : players) {
                p.changeGameMode(GameMode.ADVENTURE);
                p.getInventory().clear();
                p.teleport(world, arenaCenter.getX(), arenaCenter.getY() + 1, arenaCenter.getZ(), 0, 0);
            }
            
            // Intro
            com.ldgd2.masterbridge.cinematic.CinematicScenes.playTNTRunIntro(host, players, () -> {
                // Music: Gameplay
                com.ldgd2.masterbridge.music.MidiMusicSystem.getInstance(host.getServer()).playPlaylist("minigames/tntrun", "gameplay", true);
                startGameLoop(world);
            });
        });
    }
    
    private static void startGameLoop(ServerWorld world) {
        new Thread(() -> {
            while(active.get() && !participants.isEmpty()) {
                try { Thread.sleep(50); } catch (Exception e) {} // 1 tick check approx
                
                world.getServer().execute(() -> {
                    List<ServerPlayerEntity> alive = new ArrayList<>();
                    
                    for(ServerPlayerEntity p : participants) {
                        if (p.isDisconnected()) continue;
                        
                        // Check Fall
                        if (p.getY() < arenaCenter.getY() - 30) {
                            if (!p.isSpectator()) {
                                p.changeGameMode(GameMode.SPECTATOR);
                                p.sendMessage(Text.literal("¡Eliminado!").formatted(Formatting.RED), true);
                                world.getServer().getPlayerManager().broadcast(Text.literal("🧨 " + p.getName().getString() + " cayó al vacío.").formatted(Formatting.RED), false);
                            }
                        } else {
                            if (!p.isSpectator()) {
                                alive.add(p);
                                handleBlockDecay(world, p);
                            }
                        }
                    }
                    
                    if (alive.size() <= 1 && participants.size() > 1) {
                         endGame(alive.isEmpty() ? null : alive.get(0));
                    }
                });
            }
        }).start();
    }
    
    private static void handleBlockDecay(ServerWorld world, ServerPlayerEntity p) {
        BlockPos pos = p.getBlockPos().down();
        BlockState state = world.getBlockState(pos);
        
        if (state.isOf(Blocks.SAND) || state.isOf(Blocks.GRAVEL)) {
            // Schedule removal
            new Thread(() -> {
                try { Thread.sleep(400); } catch (Exception e) {}
                world.getServer().execute(() -> {
                    if (world.getBlockState(pos).isOf(Blocks.SAND) || world.getBlockState(pos).isOf(Blocks.GRAVEL)) {
                         world.setBlockState(pos, Blocks.AIR.getDefaultState());
                         world.setBlockState(pos.down(), Blocks.AIR.getDefaultState()); // TNT
                         // Sound
                         // world.playSound(null, pos, net.minecraft.sound.SoundEvents.BLOCK_SAND_BREAK, net.minecraft.sound.SoundCategory.BLOCKS, 1f, 1f);
                    }
                });
            }).start();
        }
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
            winner.getServer().getPlayerManager().broadcast(Text.literal("🏆 GANADOR TNT RUN: " + winner.getName().getString()).formatted(Formatting.GOLD, Formatting.BOLD), false);
        }
        
        // Cleanup
        ServerWorld world = (ServerWorld) participants.get(0).getWorld();
        com.ldgd2.masterbridge.music.MidiMusicSystem.getInstance(world.getServer()).stopWithFade(40);
        new Thread(() -> {
            try { Thread.sleep(3000); } catch (Exception e) {}
            world.getServer().execute(() -> {
                participants.forEach(p -> {
                    p.changeGameMode(GameMode.SURVIVAL);
                    InventoryManager.restoreInventory(p);
                    
                    net.minecraft.util.math.GlobalPos origin = originalPositions.get(p.getUuid());
                    if (origin != null) {
                        ServerWorld originWorld = world.getServer().getWorld(origin.dimension());
                        if (originWorld != null) {
                            p.teleport(originWorld, origin.pos().getX(), origin.pos().getY(), origin.pos().getZ(), 0, 0);
                        }
                    }
                });
                ArenaArchitect.clearArena(world, arenaCenter, 35);
            });
        }).start();
    }
    
    public static void init() { } // No events needed yet
}
