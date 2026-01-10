package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.generators.ArenaArchitect;
import net.minecraft.block.Blocks;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

public class MinefieldManager {

    private static final AtomicBoolean active = new AtomicBoolean(false);
    private static final List<ServerPlayerEntity> participants = new ArrayList<>();
    private static BlockPos arenaCenter;
    private static final Set<BlockPos> mines = new HashSet<>();
    private static final Set<BlockPos> safePath = new HashSet<>();
    
    // Grid Config
    private static final int ROWS = 10;
    private static final int COLS = 5;
    private static final int TILE_SIZE = 2; // 2x2 tiles

    public static void startEvent(ServerPlayerEntity host, List<ServerPlayerEntity> players) {
        if (active.get()) return;
        active.set(true);
        participants.clear();
        participants.addAll(players);
        
        ServerWorld world = (ServerWorld) host.getWorld();
        arenaCenter = host.getBlockPos().add(0, 50, 0); // Sky arena
        
        world.getServer().execute(() -> {
            // Music: Intro
            com.ldgd2.masterbridge.music.MidiMusicSystem.getInstance(host.getServer()).playPlaylist("minigames/minefield", "intro", false);
            
            // 1. Build Arena
            ArenaArchitect.buildEpicArena(world, arenaCenter, 30); // Build arena with radius 30
            generateMines(world);
            
            // 2. Prep Players
            for(ServerPlayerEntity p : players) {
                p.changeGameMode(GameMode.ADVENTURE);
                p.getInventory().clear();
                // Teleport to Start Platform
                p.teleport(world, arenaCenter.getX(), arenaCenter.getY() + 1, arenaCenter.getZ() - 2, 0, 0);
            }
            
            // 3. Intro cinematic
            com.ldgd2.masterbridge.cinematic.CinematicScenes.playMinefieldIntro(host, players, arenaCenter, () -> {
                 // Music: Gameplay
                 com.ldgd2.masterbridge.music.MidiMusicSystem.getInstance(host.getServer()).playPlaylist("minigames/minefield", "gameplay", true);
                 
                 // Start Game Logic after intro
                new Thread(() -> {
                    try {
                         // Phase 1: Reveal Path
                         broadcast("👁 ¡MEMORIZA EL CAMINO! Tienes 5 segundos.", Formatting.GOLD);
                         revealPath(world, true);
                         Thread.sleep(5000);
                         
                         // Phase 2: Hide
                         broadcast("🙈 ¡CAMINO OCULTO! ¡CRUZA!", Formatting.RED);
                         revealPath(world, false);
                         
                         // Phase 3: Game Loop
                         gameLoop(world);
                         
                    } catch (InterruptedException e) {}
                }).start();
            });
        });
    }

    private static void generateMines(ServerWorld world) {
        mines.clear();
        safePath.clear();
        
        // Simple Random Path generation (Start center bottom -> Top)
        int currentCol = COLS / 2;
        
        // For each row, pick a safe tile connected to previous
        for (int row = 0; row < ROWS; row++) {
            // Add current tile to safe path
            addTileToSet(row, currentCol, safePath);
            
            // Move: 0=Left, 1=Stay, 2=Right
            // Must stay within bounds
            List<Integer> validMoves = new ArrayList<>();
            validMoves.add(0); // Stay
            if (currentCol > 0) validMoves.add(-1); // Left
            if (currentCol < COLS - 1) validMoves.add(1); // Right
            
            int move = validMoves.get(new java.util.Random().nextInt(validMoves.size()));
            currentCol += move;
        }
        
        // Fill the rest with mines (or random mines)
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
                if (!isTileInSet(row, col, safePath)) {
                    // It's not the safe path, so it's a mine? 
                    // Or 50% chance? User said "Algunas explotan".
                    // Let's make EVERYTHING not on safe path a mine for "Memory" mode.
                    addTileToSet(row, col, mines);
                }
            }
        }
    }
    
    private static void addTileToSet(int row, int col, Set<BlockPos> set) {
        // A "Tile" is TILE_SIZE x TILE_SIZE blocks
        int startX = arenaCenter.getX() - (COLS * TILE_SIZE / 2) + (col * TILE_SIZE);
        int startZ = arenaCenter.getZ() + (row * TILE_SIZE);
        
        for (int x = 0; x < TILE_SIZE; x++) {
            for (int z = 0; z < TILE_SIZE; z++) {
                set.add(new BlockPos(startX + x, arenaCenter.getY(), startZ + z));
            }
        }
    }
    
    private static boolean isTileInSet(int row, int col, Set<BlockPos> set) {
        int startX = arenaCenter.getX() - (COLS * TILE_SIZE / 2) + (col * TILE_SIZE);
        int startZ = arenaCenter.getZ() + (row * TILE_SIZE);
        return set.contains(new BlockPos(startX, arenaCenter.getY(), startZ));
    }

    private static void revealPath(ServerWorld world, boolean show) {
        world.getServer().execute(() -> {
            safePath.forEach(pos -> {
                 world.setBlockState(pos, show ? Blocks.EMERALD_BLOCK.getDefaultState() : Blocks.IRON_BLOCK.getDefaultState());
            });
            mines.forEach(pos -> {
                 world.setBlockState(pos, show ? Blocks.REDSTONE_BLOCK.getDefaultState() : Blocks.IRON_BLOCK.getDefaultState());
            });
        });
    }

    private static void gameLoop(ServerWorld world) {
        while(active.get()) {
            try {
                Thread.sleep(200); // 5 ticks
                
                world.getServer().execute(() -> {
                    List<ServerPlayerEntity> winners = new ArrayList<>();
                    
                    for(ServerPlayerEntity p : participants) {
                        if (p.isSpectator()) continue;
                        
                        BlockPos pos = p.getBlockPos().down();
                        
                        // Check Mine
                        if (mines.contains(pos)) {
                            eliminate(p, world);
                        }
                        
                        // Check Win (Past the last row)
                        int endZ = arenaCenter.getZ() + (ROWS * TILE_SIZE);
                        if (p.getZ() >= endZ) {
                            winners.add(p);
                        }
                    }
                    
                    if (!winners.isEmpty()) {
                        active.set(false);
                        endGame(winners.get(0));
                    }
                    
                    // Check if all dead
                    long alive = participants.stream().filter(p -> !p.isSpectator()).count();
                    if (alive == 0) {
                        active.set(false);
                        broadcast("☠ TODOS HAN MUERTO", Formatting.RED);
                        cleanup(world);
                    }
                });
                
            } catch (Exception e) {}
        }
    }
    
    private static void eliminate(ServerPlayerEntity p, ServerWorld world) {
        p.changeGameMode(GameMode.SPECTATOR);
        world.createExplosion(null, p.getX(), p.getY(), p.getZ(), 2.0f, net.minecraft.world.World.ExplosionSourceType.NONE);
        broadcast(p.getName().getString() + " pisó una mina.", Formatting.RED);
    }
    
    private static void endGame(ServerPlayerEntity winner) {
        broadcast("🏆 GANADOR: " + winner.getName().getString(), Formatting.GOLD);
        ServerWorld world = (ServerWorld) winner.getWorld();
        cleanup(world);
    }
    
    private static void cleanup(ServerWorld world) {
        com.ldgd2.masterbridge.music.MidiMusicSystem.getInstance(world.getServer()).stopWithFade(40);
        world.getServer().execute(() -> {
            ArenaArchitect.clearArena(world, arenaCenter, 50);
            participants.forEach(p -> {
                p.changeGameMode(GameMode.SURVIVAL);
                p.teleport(world, arenaCenter.getX(), 100, arenaCenter.getZ(), 0, 0); // TODO: restore precise pos
            });
        });
    }

    private static void broadcast(String msg, Formatting fmt) {
        participants.forEach(p -> p.sendMessage(Text.literal(msg).formatted(fmt), false));
    }
    
    public static void stop() {
        active.set(false);
        // cleanup needs world ref, usually stored or passed. 
        // For simple impl, we rely on natural cleanup or new event overwrite.
    }
}
