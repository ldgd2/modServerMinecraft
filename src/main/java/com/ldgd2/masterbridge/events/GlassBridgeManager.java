package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.generators.ArenaArchitect;
import com.ldgd2.masterbridge.utils.InventoryManager;
import net.minecraft.block.Blocks;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.world.GameMode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public class GlassBridgeManager {

    private static final AtomicBoolean active = new AtomicBoolean(false);
    private static final List<ServerPlayerEntity> participants = new ArrayList<>();
    private static final Map<UUID, GlobalPos> originalPositions = new ConcurrentHashMap<>();
    private static BlockPos arenaCenter;
    private static final Set<BlockPos> trapBlocks = new HashSet<>();
    private static BlockPos finishLine;
    
    public static void startEvent(ServerPlayerEntity host, List<ServerPlayerEntity> players) {
        if (active.get()) return;
        active.set(true);
        participants.clear();
        participants.addAll(players);
        originalPositions.clear();
        for(ServerPlayerEntity p : players) originalPositions.put(p.getUuid(), GlobalPos.create(p.getWorld().getRegistryKey(), p.getBlockPos()));
        
        ServerWorld world = (ServerWorld) host.getWorld();
        arenaCenter = host.getBlockPos().add(0, 50, 0);
        trapBlocks.clear();
        
        world.getServer().execute(() -> {
            ArenaArchitect.clearArena(world, arenaCenter, 40);
            generateBridge(world);
            
            // Teleport
            for(ServerPlayerEntity p : players) {
                p.changeGameMode(GameMode.ADVENTURE);
                p.getInventory().clear();
                p.teleport(world, arenaCenter.getX(), arenaCenter.getY() + 1, arenaCenter.getZ(), 0, 0);
            }
            
            com.ldgd2.masterbridge.cinematic.CinematicScenes.playGlassBridgeIntro(host, players, () -> {
                 startGameLoop(world);
            });
        });
    }
    
    private static void generateBridge(ServerWorld world) {
        Random rand = new Random();
        int steps = 18;
        
        // Starting Platform
        for(int x=-2; x<=2; x++) {
             for(int z=-2; z<=2; z++) {
                 world.setBlockState(arenaCenter.add(x, 0, z), Blocks.QUARTZ_BLOCK.getDefaultState());
             }
        }
        
        // Bridge
        // Direction +Z
        int zStart = 3;
        for(int i=0; i<steps; i++) {
             int z = zStart + (i * 2); // Gap of 1? No, continuous panels usually. Let's do step every 2 blocks.
             
             BlockPos left = arenaCenter.add(-2, 0, z);
             BlockPos right = arenaCenter.add(2, 0, z);
             
             // Connector rails
             world.setBlockState(arenaCenter.add(-3, 0, z), Blocks.IRON_BARS.getDefaultState());
             world.setBlockState(arenaCenter.add(3, 0, z), Blocks.IRON_BARS.getDefaultState());
             // Support beams
             world.setBlockState(arenaCenter.add(0, -1, z), Blocks.GRAY_CONCRETE.getDefaultState()); // Central beam
             
             // Glass Panels
             world.setBlockState(left, Blocks.GLASS.getDefaultState());
             world.setBlockState(right, Blocks.GLASS.getDefaultState());
             
             // Pick trap
             if (rand.nextBoolean()) {
                 trapBlocks.add(left);
             } else {
                 trapBlocks.add(right);
             }
        }
        
        finishLine = arenaCenter.add(0, 0, zStart + (steps*2) + 2);
        // End Platform
        for(int x=-2; x<=2; x++) {
             for(int z=0; z<=4; z++) {
                 world.setBlockState(finishLine.add(x, 0, z), Blocks.QUARTZ_BLOCK.getDefaultState());
             }
        }
    }
    
    private static void startGameLoop(ServerWorld world) {
        new Thread(() -> {
            while(active.get() && !participants.isEmpty()) {
                try { Thread.sleep(50); } catch (Exception e) {}
                
                world.getServer().execute(() -> {
                    for(ServerPlayerEntity p : participants) {
                        if (p.isSpectator() || p.isDisconnected()) continue;
                        
                        // Check Trap
                        BlockPos under = p.getBlockPos().down();
                        if (trapBlocks.contains(under)) {
                             // Break Glass
                             world.setBlockState(under, Blocks.AIR.getDefaultState());
                             world.playSound(null, under, net.minecraft.sound.SoundEvents.BLOCK_GLASS_BREAK, net.minecraft.sound.SoundCategory.BLOCKS, 1f, 1f);
                             trapBlocks.remove(under); // Prevent spam
                             p.sendMessage(Text.literal("¡Cristal Falso!").formatted(Formatting.RED), true);
                        }
                        
                        // Check Fall
                        if (p.getY() < arenaCenter.getY() - 20) {
                            if (!p.isSpectator()) {
                                p.changeGameMode(GameMode.SPECTATOR);
                            }
                        }
                        
                        // Check Win
                        if (p.getZ() >= finishLine.getZ()) {
                            endGame(p);
                            return;
                        }
                    }
                    
                    long alive = participants.stream().filter(p -> !p.isSpectator()).count();
                    if (alive == 0 && participants.size() > 0) {
                        endGame(null);
                    }
                });
            }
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
            winner.getServer().getPlayerManager().broadcast(Text.literal("🏆 GANADOR GLASS BRIDGE: " + winner.getName().getString()).formatted(Formatting.GOLD, Formatting.BOLD), false);
        }
        
        ServerWorld world = (ServerWorld) participants.get(0).getWorld();
        new Thread(() -> {
            try { Thread.sleep(3000); } catch (Exception e) {}
            world.getServer().execute(() -> {
                participants.forEach(p -> {
                    p.changeGameMode(GameMode.SURVIVAL);
                    InventoryManager.restoreInventory(p);
                    
                    GlobalPos origin = originalPositions.get(p.getUuid());
                    if (origin != null) {
                        ServerWorld originWorld = world.getServer().getWorld(origin.dimension());
                        if (originWorld != null) {
                            p.teleport(originWorld, origin.pos().getX(), origin.pos().getY(), origin.pos().getZ(), 0, 0);
                        }
                    }
                });
                ArenaArchitect.clearArena(world, arenaCenter, 50);
            });
        }).start();
    }
    
    public static void init() {}
}
