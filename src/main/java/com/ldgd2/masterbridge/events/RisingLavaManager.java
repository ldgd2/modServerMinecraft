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
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public class RisingLavaManager {

    private static final AtomicBoolean active = new AtomicBoolean(false);
    private static final List<ServerPlayerEntity> participants = new ArrayList<>();
    private static final Map<UUID, GlobalPos> originalPositions = new ConcurrentHashMap<>();
    private static BlockPos arenaCenter;
    private static int lavaLevel;
    
    public static void startEvent(ServerPlayerEntity host, List<ServerPlayerEntity> players) {
        if (active.get()) return;
        active.set(true);
        participants.clear();
        participants.addAll(players);
        originalPositions.clear();
        for(ServerPlayerEntity p : players) originalPositions.put(p.getUuid(), GlobalPos.create(p.getWorld().getRegistryKey(), p.getBlockPos()));
        
        ServerWorld world = (ServerWorld) host.getWorld();
        arenaCenter = host.getBlockPos().add(0, 50, 0);
        lavaLevel = arenaCenter.getY();
        
        world.getServer().execute(() -> {
            ArenaArchitect.clearArena(world, arenaCenter, 30);
            generateTower(world);
            
            // Teleport
            for(ServerPlayerEntity p : players) {
                p.changeGameMode(GameMode.ADVENTURE);
                p.getInventory().clear();
                p.teleport(world, arenaCenter.getX(), arenaCenter.getY() + 1, arenaCenter.getZ(), 0, 0);
            }
            
            com.ldgd2.masterbridge.cinematic.CinematicScenes.playRisingLavaIntro(host, players, () -> {
                 startGameLoop(world);
            });
        });
    }
    
    private static void generateTower(ServerWorld world) {
        int radius = 8;
        int height = 50;
        
        // Walls (Glass)
        for(int y=0; y<height; y++) {
            for(int x=-radius; x<=radius; x++) {
                for(int z=-radius; z<=radius; z++) {
                     if (x*x + z*z >= (radius-1)*(radius-1) && x*x + z*z <= radius*radius) {
                         world.setBlockState(arenaCenter.add(x, y, z), Blocks.GLASS.getDefaultState());
                     }
                }
            }
        }
        
        // Floor
        for(int x=-radius; x<=radius; x++) {
            for(int z=-radius; z<=radius; z++) {
                if (x*x + z*z <= radius*radius) {
                    world.setBlockState(arenaCenter.add(x, 0, z), Blocks.OBSIDIAN.getDefaultState());
                }
            }
        }
        
        // Parkour Platforms
        java.util.Random rand = new java.util.Random();
        for(int y=2; y<height; y+=3) { // Ever 3 blocks
             // Spawn 2-3 platforms per level
             for(int i=0; i<3; i++) {
                 int x = rand.nextInt(radius*2) - radius;
                 int z = rand.nextInt(radius*2) - radius;
                 if (x*x + z*z < (radius-1)*(radius-1)) {
                     world.setBlockState(arenaCenter.add(x, y, z), Blocks.STONE.getDefaultState());
                 }
             }
        }
        // Top Platform
        world.setBlockState(arenaCenter.add(0, height-1, 0), Blocks.GOLD_BLOCK.getDefaultState());
    }
    
    private static void startGameLoop(ServerWorld world) {
        new Thread(() -> {
            int tick = 0;
            while(active.get() && !participants.isEmpty()) {
                try { Thread.sleep(50); } catch (Exception e) {}
                tick++;
                
                final int t = tick;
                world.getServer().execute(() -> {
                    // Rise Lava every 20 ticks (1 sec)
                    if (t % 20 == 0) {
                        lavaLevel++;
                        if (lavaLevel < arenaCenter.getY() + 50) {
                            int r = 8;
                            for(int x=-r; x<=r; x++) {
                                for(int z=-r; z<=r; z++) {
                                    if (x*x + z*z < (r-1)*(r-1)) {
                                        world.setBlockState(new BlockPos(arenaCenter.getX()+x, lavaLevel, arenaCenter.getZ()+z), Blocks.LAVA.getDefaultState());
                                    }
                                }
                            }
                            participants.forEach(p -> p.sendMessage(Text.literal("🔥 ¡La lava sube!").formatted(Formatting.RED), true));
                        }
                    }
                    
                    List<ServerPlayerEntity> alive = new ArrayList<>();
                    for(ServerPlayerEntity p : participants) {
                        if (p.isDisconnected()) continue;
                        if (p.isInLava() || p.getY() <= lavaLevel) {
                             if (!p.isSpectator()) {
                                 p.changeGameMode(GameMode.SPECTATOR);
                                 p.sendMessage(Text.literal("¡Te quemaste!").formatted(Formatting.RED), false);
                             }
                        } else {
                            if (!p.isSpectator()) alive.add(p);
                        }
                        
                        // Check Win (Top)
                        if (p.getY() >= arenaCenter.getY() + 48) {
                            endGame(p);
                            return; // Loop Break
                        }
                    }
                    
                    if (alive.isEmpty() && participants.size() > 0) {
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
            winner.getServer().getPlayerManager().broadcast(Text.literal("🏆 GANADOR RISING LAVA: " + winner.getName().getString()).formatted(Formatting.GOLD, Formatting.BOLD), false);
        }
        
        ServerWorld world = (ServerWorld) participants.get(0).getWorld();
        new Thread(() -> {
            try { Thread.sleep(3000); } catch (Exception e) {}
            world.getServer().execute(() -> {
                participants.forEach(p -> {
                    p.changeGameMode(GameMode.SURVIVAL);
                    p.extinguish();
                    InventoryManager.restoreInventory(p);
                    
                    GlobalPos origin = originalPositions.get(p.getUuid());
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
    
    public static void init() {}
}
