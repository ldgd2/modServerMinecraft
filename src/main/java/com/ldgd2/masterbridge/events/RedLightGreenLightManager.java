package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.generators.ArenaArchitect;
import com.ldgd2.masterbridge.utils.InventoryManager;
import net.minecraft.block.Blocks;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import net.minecraft.util.math.GlobalPos;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class RedLightGreenLightManager {

    private static final AtomicBoolean active = new AtomicBoolean(false);
    private static final List<ServerPlayerEntity> participants = new ArrayList<>();
    private static BlockPos startLinePos;
    private static BlockPos finishLinePos;
    
    private enum State { WAITING, GREEN, RED, FINISHED }
    private static final AtomicReference<State> currentState = new AtomicReference<>(State.WAITING);
    private static final Map<UUID, GlobalPos> ORIGINAL_POSITIONS = new ConcurrentHashMap<>();

    public static void startEvent(ServerPlayerEntity host, List<ServerPlayerEntity> players) {
        if (active.get()) return;
        
        // 1. Setup
        active.set(true);
        currentState.set(State.WAITING);
        participants.clear();
        participants.addAll(players);
        ORIGINAL_POSITIONS.clear();
        for(ServerPlayerEntity p : players) ORIGINAL_POSITIONS.put(p.getUuid(), GlobalPos.create(p.getWorld().getRegistryKey(), p.getBlockPos()));
        
        ServerWorld world = (ServerWorld) host.getWorld();
        BlockPos center = host.getBlockPos();
        
        // 2. Build Field (Long strip)
        // Length 50, Width 15
        int length = 50;
        int width = 15;
        
        startLinePos = center.add(0, 0, -length/2);
        finishLinePos = center.add(0, 0, length/2);
        
        world.getServer().execute(() -> {
            // Music: Intro
            com.ldgd2.masterbridge.music.MidiMusicSystem.getInstance(host.getServer()).playPlaylist("minigames/redlight", "intro", false);
            
            ArenaArchitect.clearArena(world, center, length/2 + 10);
            
            // Floor
            for(int x=-width/2; x<=width/2; x++) {
                for(int z=-length/2; z<=length/2; z++) {
                    world.setBlockState(center.add(x, -1, z), Blocks.SAND.getDefaultState());
                }
            }
            // Walls
            for(int z=-length/2; z<=length/2; z++) {
                world.setBlockState(center.add(width/2+1, 0, z), Blocks.OAK_FENCE.getDefaultState());
                world.setBlockState(center.add(-width/2-1, 0, z), Blocks.OAK_FENCE.getDefaultState());
            }
            
            // Lines
            for(int x=-width/2; x<=width/2; x++) {
                world.setBlockState(center.add(x, -1, -length/2), Blocks.RED_CONCRETE.getDefaultState()); // Start
                world.setBlockState(center.add(x, -1, length/2), Blocks.LIME_CONCRETE.getDefaultState()); // Finish
            }
            
            // Doll/Admin Stand at Finish
             world.setBlockState(finishLinePos.add(0, 1, 0), Blocks.SMOOTH_STONE_SLAB.getDefaultState());
        });
        
        // Prep players
        world.getServer().execute(() -> {
            for(ServerPlayerEntity p : players) {
                 p.changeGameMode(GameMode.ADVENTURE);
                 p.getInventory().clear();
                 p.teleport(world, startLinePos.getX() + 0.5, startLinePos.getY(), startLinePos.getZ(), 0, 0);
            }
            
            // Cinematic -> Start
            com.ldgd2.masterbridge.cinematic.CinematicScenes.playRedLightIntro(host, players, startLinePos, finishLinePos, () -> {
                 // Music: Gameplay
                 com.ldgd2.masterbridge.music.MidiMusicSystem.getInstance(host.getServer()).playPlaylist("minigames/redlight", "gameplay", true);
                 startGameLoop(world); 
            });
        }); 
    }
    
    private static void startGameLoop(ServerWorld world) {
        new Thread(() -> {
            try {
                Thread.sleep(3000); 
                broadcastTitle(world, "¡LUZ VERDE! 🟢", Formatting.GREEN);
                currentState.set(State.GREEN);
                
                while(active.get()) {
                    if (participants.isEmpty()) {
                        stopEvent();
                        return;
                    }
                    
                    // Game Logic loop
                    if (currentState.get() == State.GREEN) {
                        // Wait random time then switch to RED
                        Thread.sleep((long)(2000 + Math.random() * 3000));
                        broadcastTitle(world, "¡LUZ ROJA! 🔴", Formatting.RED);
                        currentState.set(State.RED);
                        
                        // Check movement after grace period
                        Thread.sleep(500); // 0.5s grace
                        checkMovement(world);
                        
                    } else if (currentState.get() == State.RED) {
                        // Wait random time then switch to GREEN
                        Thread.sleep((long)(2000 + Math.random() * 3000));
                        broadcastTitle(world, "¡LUZ VERDE! 🟢", Formatting.GREEN);
                        currentState.set(State.GREEN);
                        // Make sure we stop checking movement logic if thread based
                    }
                    
                    // Check winners
                   world.getServer().execute(() -> {
                       List<ServerPlayerEntity> winners = new ArrayList<>();
                       for(ServerPlayerEntity p : participants) {
                           if (p.getBlockPos().getZ() >= finishLinePos.getZ()) {
                               win(world, p);
                               winners.add(p);
                           }
                       }
                       participants.removeAll(winners);
                   });
                }
            } catch (Exception e) {}
        }).start();
        
        // Movement checker loop during RED
        new Thread(() -> {
             while(active.get()) {
                 try {
                     if (currentState.get() == State.RED) {
                         checkMovement(world); 
                     }
                     Thread.sleep(100);
                 } catch(Exception e){}
             }
        }).start();
    }
    
    private static void checkMovement(ServerWorld world) {
        world.getServer().execute(() -> {
            for(ServerPlayerEntity p : new ArrayList<>(participants)) {
                if (p.isSpectator()) continue;
                if (Math.abs(p.getVelocity().x) > 0.01 || Math.abs(p.getVelocity().z) > 0.01) {
                    // Eliminate
                    eliminate(world, p);
                }
            }
        });
    }

    private static void eliminate(ServerWorld world, ServerPlayerEntity p) {
        p.kill(); // Or spectator
        p.changeGameMode(GameMode.SPECTATOR);
        participants.remove(p);
        p.sendMessage(Text.literal("¡ELIMINADO!").formatted(Formatting.RED), true);
        world.playSound(null, p.getX(), p.getY(), p.getZ(), net.minecraft.sound.SoundEvents.ENTITY_GENERIC_EXPLODE.value(), net.minecraft.sound.SoundCategory.PLAYERS, 1f, 1f);
    }
    
    private static void win(ServerWorld world, ServerPlayerEntity p) {
        p.changeGameMode(GameMode.SPECTATOR); // Safe mode
        p.sendMessage(Text.literal("¡HAS LLEGADO! 🏁").formatted(Formatting.GREEN, Formatting.BOLD), false);
        world.getServer().getPlayerManager().broadcast(Text.literal("🏃 " + p.getName().getString() + " ha cruzado la meta!").formatted(Formatting.GREEN), false);
    }
    
    private static void broadcastTitle(ServerWorld world, String msg, Formatting color) {
        world.getServer().execute(() -> {
            for(ServerPlayerEntity p : participants) {
                p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(Text.literal(msg).formatted(color, Formatting.BOLD)));
            }
        });
    }

    public static void stopEvent() {
        active.set(false);
        currentState.set(State.WAITING);
        
        if (participants.isEmpty()) return;

        ServerWorld world = (ServerWorld) participants.get(0).getWorld(); 
        com.ldgd2.masterbridge.music.MidiMusicSystem.getInstance(world.getServer()).stopWithFade(40);

        for(ServerPlayerEntity p : participants) {
             GlobalPos origin = ORIGINAL_POSITIONS.get(p.getUuid());
             if (origin != null) {
                 ServerWorld originWorld = world.getServer().getWorld(origin.dimension());
                 if (originWorld != null) p.teleport(originWorld, origin.pos().getX(), origin.pos().getY(), origin.pos().getZ(), 0, 0);
             }
             p.changeGameMode(GameMode.SURVIVAL);
             InventoryManager.restoreInventory(p);
        }
        participants.clear();
        ORIGINAL_POSITIONS.clear();
    }
}
