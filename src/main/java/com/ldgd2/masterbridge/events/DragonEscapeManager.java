package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.generators.ArenaArchitect;
import com.ldgd2.masterbridge.music.MidiMusicSystem;
import com.ldgd2.masterbridge.cinematic.CinematicScenes;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class DragonEscapeManager {

    private static final AtomicBoolean active = new AtomicBoolean(false);
    private static final List<ServerPlayerEntity> participants = new ArrayList<>();
    private static BlockPos arenaStart;
    private static int destroyerZ; // Current Z pos of the wall
    private static final int LENGTH = 100;
    
    public static void startEvent(ServerPlayerEntity host, List<ServerPlayerEntity> players) {
        if (active.get()) return;
        active.set(true);
        participants.clear();
        participants.addAll(players);
        
        ServerWorld world = (ServerWorld) host.getWorld();
        arenaStart = host.getBlockPos().add(0, 50, 0);
        destroyerZ = arenaStart.getZ() - 5;
        
        world.getServer().execute(() -> {
            // Music: Intro
            MidiMusicSystem.getInstance(host.getServer()).playPlaylist("minigames/dragonescape", "intro", false);

            // 1. Build Arena
            ArenaArchitect.buildEpicArena(world, arenaStart, 20); // Build arena with radius 20
            
            // 2. Prep Players
            for(ServerPlayerEntity p : players) {
                p.changeGameMode(GameMode.ADVENTURE);
                p.getInventory().clear();
                p.teleport(world, arenaStart.getX(), arenaStart.getY() + 1, arenaStart.getZ(), 0, 0);
            }
            
            // 3. Intro
            CinematicScenes.playDragonEscapeIntro(host, players, arenaStart, () -> {
                 // Music: Gameplay
                 MidiMusicSystem.getInstance(host.getServer()).playPlaylist("minigames/dragonescape", "gameplay", true);
                 startGameLoop(world);
            });
        });
    }

    private static void startGameLoop(ServerWorld world) {
        new Thread(() -> {
            broadcast("🐲 ¡CORRE! EL DRAGÓN VIENE...", Formatting.DARK_RED);
            try { Thread.sleep(3000); } catch (Exception e) {}
            broadcast("3...", Formatting.RED);
            try { Thread.sleep(1000); } catch (Exception e) {}
            broadcast("2...", Formatting.YELLOW);
            try { Thread.sleep(1000); } catch (Exception e) {}
            broadcast("1...", Formatting.GREEN);
            try { Thread.sleep(1000); } catch (Exception e) {}
            broadcast("¡YA!", Formatting.BOLD);
            
            while(active.get()) {
                try {
                    Thread.sleep(500); // 2 ticks per second speed increase? No, just loop interval.
                    
                    world.getServer().execute(() -> {
                        // Move Destroyer
                        destroyerZ++;
                        
                        // Visuals & Destruction
                        int width = 10;
                        for(int x = -width; x <= width; x++) {
                            for(int y = -5; y < 10; y++) {
                                BlockPos p = new BlockPos(arenaStart.getX() + x, arenaStart.getY() + y, destroyerZ);
                                // Destroy map behind
                                if (!world.getBlockState(p).isAir()) {
                                    world.breakBlock(p, false);
                                    world.spawnParticles(net.minecraft.particle.ParticleTypes.DRAGON_BREATH, p.getX()+0.5, p.getY()+0.5, p.getZ()+0.5, 1, 0, 0, 0, 0);
                                }
                            }
                            // Wall of particles
                             world.spawnParticles(net.minecraft.particle.ParticleTypes.FLAME, arenaStart.getX() + x, arenaStart.getY() + 2, destroyerZ, 1, 0, 0.5, 0, 0.05);
                        }
                        
                        // Check Players
                        List<ServerPlayerEntity> winners = new ArrayList<>();
                        long alive = 0;
                        
                        for(ServerPlayerEntity p : participants) {
                            if (p.isSpectator()) continue;
                            alive++;
                            
                            // Check Death (Fell or caught)
                            if (p.getZ() <= destroyerZ || p.getY() < arenaStart.getY() - 10) {
                                eliminate(p, world);
                            }
                            
                            // Check Win
                            if (p.getZ() >= arenaStart.getZ() + LENGTH) {
                                winners.add(p);
                            }
                             // boost
                            p.getHungerManager().setFoodLevel(20);
                        }
                        
                        if (!winners.isEmpty()) {
                            active.set(false);
                            endGame(winners.get(0));
                        } else if (alive == 0) {
                             active.set(false);
                             broadcast("☠ NADIE SOBREVIVIÓ", Formatting.RED);
                             cleanup(world);
                        }
                    });
                    
                } catch (Exception e) {}
            }
        }).start();
    }
    
    private static void eliminate(ServerPlayerEntity p, ServerWorld world) {
        p.changeGameMode(GameMode.SPECTATOR);
        p.sendMessage(Text.literal("¡Te atrapó el dragón!").formatted(Formatting.RED), true);
        world.playSound(null, p.getX(), p.getY(), p.getZ(), net.minecraft.sound.SoundEvents.ENTITY_ENDER_DRAGON_GROWL, net.minecraft.sound.SoundCategory.HOSTILE, 1f, 1f);
    }
    
    private static void endGame(ServerPlayerEntity winner) {
        broadcast("🏆 GANADOR: " + winner.getName().getString(), Formatting.GOLD);
        ServerWorld world = (ServerWorld) winner.getWorld();
        cleanup(world);
    }
    
    private static void cleanup(ServerWorld world) {
        MidiMusicSystem.getInstance(world.getServer()).stopWithFade(40);
        world.getServer().execute(() -> {
            ArenaArchitect.clearArena(world, arenaStart, 50); // Need to clear LONG strip
             // Hacky clear:
             for(int z=0; z<LENGTH+10; z+=10) {
                 ArenaArchitect.clearArena(world, arenaStart.add(0,0,z), 20);
             }
            
            participants.forEach(p -> {
                p.changeGameMode(GameMode.SURVIVAL);
                p.teleport(world, arenaStart.getX(), 100, arenaStart.getZ(), 0, 0);
            });
        });
    }

    private static void broadcast(String msg, Formatting fmt) {
        participants.forEach(p -> p.sendMessage(Text.literal(msg).formatted(fmt), false));
    }
    
    public static void stop() {
        active.set(false);
    }
}
