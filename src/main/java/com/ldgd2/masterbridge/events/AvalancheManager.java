package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.generators.ArenaArchitect;
import com.ldgd2.masterbridge.utils.InventoryManager;
import net.minecraft.block.Blocks;
import net.minecraft.entity.FallingBlockEntity;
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

public class AvalancheManager {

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
            ArenaArchitect.clearArena(world, arenaCenter, 40);
            generateSlope(world);
            
            for(ServerPlayerEntity p : players) {
                p.changeGameMode(GameMode.ADVENTURE);
                p.getInventory().clear();
                p.teleport(world, arenaCenter.getX(), arenaCenter.getY() + 1, arenaCenter.getZ() + 10, 0, 0); // Bottom
            }
            
            com.ldgd2.masterbridge.cinematic.CinematicScenes.playAvalancheIntro(host, players, () -> {
                 startGameLoop(world);
            });
        });
    }
    
    private static void generateSlope(ServerWorld world) {
        // Simple ramp: 20x20 width, length 30, height difference 15.
        // Or flat arena with stuff falling from sky? User said "Avalanche" -> Slope usually.
        // Let's do a wide slope.
        for(int z=0; z<30; z++) {
            for(int x=-10; x<=10; x++) {
                int y = z / 2; // Slope up
                world.setBlockState(arenaCenter.add(x, y, z), Blocks.PACKED_ICE.getDefaultState());
                // Walls
                if(x==-10 || x==10) world.setBlockState(arenaCenter.add(x, y+1, z), Blocks.BEDROCK.getDefaultState());
            }
        }
        // Spawn/Safe zone at z=10 (bottom is z=0)
    }
    
    private static void startGameLoop(ServerWorld world) {
        new Thread(() -> {
            int wave = 0;
            while(active.get() && !participants.isEmpty()) {
                try { Thread.sleep(200); } catch (Exception e) {}
                
                world.getServer().execute(() -> {
                    // Spawn Debris at Top
                    java.util.Random rand = new java.util.Random();
                     int amount = 3 + (participants.size() / 2);
                     for(int i=0; i<amount; i++) {
                         int x = rand.nextInt(20) - 10;
                         BlockPos spawn = arenaCenter.add(x, 20, 25); // Top of slope + air
                         FallingBlockEntity.spawnFromBlock(world, spawn, rand.nextBoolean() ? Blocks.SNOW_BLOCK.getDefaultState() : Blocks.ANVIL.getDefaultState());
                     }
                     
                     // Eliminate squashed?
                     // FallingBlockEntity damages automatically.
                     // Check dead
                    long alive = participants.stream().filter(p -> !p.isSpectator() && !p.isDead()).count();
                    if (alive == 0) endGame(null);
                    // Single winner? Or survival time?
                    // Let's settle for Last Man Standing
                    if (alive == 1) endGame(participants.stream().filter(p -> !p.isSpectator()).findFirst().get());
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
            winner.getServer().getPlayerManager().broadcast(Text.literal("🏆 SOBREVIVIENTE AVALANCHA: " + winner.getName().getString()).formatted(Formatting.GOLD, Formatting.BOLD), false);
        }
        
        ServerWorld world = (ServerWorld) participants.get(0).getWorld();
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
            ArenaArchitect.clearArena(world, arenaCenter, 40);
        });
    }
    
    public static void init() {}
}
