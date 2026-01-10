package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.generators.ArenaArchitect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicBoolean;

public class SimonSaysManager {

    private static final AtomicBoolean active = new AtomicBoolean(false);
    private static final List<ServerPlayerEntity> participants = new ArrayList<>();
    private static BlockPos arenaCenter;
    
    private enum Action {
        SNEAK("¡AGÁCHATE!", "Shift"),
        LOOK_UP("¡MIRA AL CIELO!", "Mirar Arriba"),
        LOOK_DOWN("¡MIRA AL SUELO!", "Mirar Abajo"),
        STOP("¡CONGELADOS!", "No Moverse"),
        RUN("¡CORRE!", "Moverse"),
        SPIN("¡GIRA!", "Girar"); // Hard to detect easily? Maybe just check yaw change.
        
        String msg;
        String desc;
        Action(String msg, String desc) { this.msg = msg; this.desc = desc; }
    }

    public static void startEvent(ServerPlayerEntity host, List<ServerPlayerEntity> players) {
        if (active.get()) return;
        active.set(true);
        participants.clear();
        participants.addAll(players);
        
        ServerWorld world = (ServerWorld) host.getWorld();
        arenaCenter = host.getBlockPos().add(0, 50, 0);
        
        world.getServer().execute(() -> {
            // Music: Intro
            com.ldgd2.masterbridge.music.MidiMusicSystem.getInstance(host.getServer()).playPlaylist("minigames/simon", "intro", false);
            
            ArenaArchitect.buildEpicArena(world, arenaCenter, 20); // Use epic arena instead of specific Simon arena
            
            for(ServerPlayerEntity p : players) {
                p.changeGameMode(GameMode.ADVENTURE);
                p.getInventory().clear();
                p.teleport(world, arenaCenter.getX(), arenaCenter.getY() + 1, arenaCenter.getZ(), 0, 0);
            }
            
            com.ldgd2.masterbridge.cinematic.CinematicScenes.playSimonSaysIntro(host, players, arenaCenter, () -> {
                 // Music: Gameplay
                 com.ldgd2.masterbridge.music.MidiMusicSystem.getInstance(host.getServer()).playPlaylist("minigames/simon", "gameplay", true);
                 new Thread(() -> gameLoop(world)).start();
            });
        });
    }

    private static void gameLoop(ServerWorld world) {
        try {
            int round = 1;
            Random rand = new Random();
            
            while(active.get() && participants.size() > 1) { // Play until 1 winner? Or just endless?
                Thread.sleep(2000);
                
                // Setup Round
                boolean isSimon = rand.nextBoolean(); // 50/50
                // Bias towards "Simon Says" to keep it moving?
                if (Math.random() > 0.3) isSimon = true; 
                
                Action action = Action.values()[rand.nextInt(Action.values().length)];
                
                String prefix = isSimon ? "Simón dice: " : "";
                Formatting fmt = isSimon ? Formatting.GREEN : Formatting.RED;
                
                // Announce
                broadcastTitle(prefix + action.msg, fmt);
                speak(world, isSimon);
                
                // Tracking Start State
                Map<ServerPlayerEntity, Vec3d> startPos = new HashMap<>();
                Map<ServerPlayerEntity, Float> startYaw = new HashMap<>();
                world.getServer().execute(() -> {
                     participants.forEach(p -> {
                         startPos.put(p, p.getPos());
                         startYaw.put(p, p.getYaw());
                     });
                });
                
                // Wait 3s
                for(int i=3; i>0; i--) {
                    broadcastActionbar("Tiempo: " + i, Formatting.YELLOW);
                    Thread.sleep(1000);
                }
                
                // Check
                final boolean simon = isSimon;
                world.getServer().execute(() -> {
                    List<ServerPlayerEntity> fail = new ArrayList<>();
                    
                    for(ServerPlayerEntity p : participants) {
                        if (p.isSpectator()) continue;
                        
                        boolean didIt = checkAction(p, action, startPos.get(p), startYaw.get(p));
                        
                        if (simon) {
                            if (!didIt) fail.add(p);
                        } else {
                            if (didIt) fail.add(p);
                        }
                    }
                    
                    fail.forEach(p -> eliminate(p, world));
                });
                
                long alive = participants.stream().filter(p -> !p.isSpectator()).count();
                if (alive <= 1) {
                    active.set(false);
                    ServerPlayerEntity winner = participants.stream().filter(p -> !p.isSpectator()).findFirst().orElse(null);
                    if (winner != null) endGame(winner);
                    else cleanup(world);
                }
            }
        } catch (Exception e) {}
    }
    
    private static boolean checkAction(ServerPlayerEntity p, Action act, Vec3d start, float startYaw) {
        switch(act) {
            case SNEAK: return p.isSneaking();
            case LOOK_UP: return p.getPitch() < -60;
            case LOOK_DOWN: return p.getPitch() > 60;
            case STOP: return p.getPos().squaredDistanceTo(start) < 0.01;
            case RUN: return p.getPos().squaredDistanceTo(start) > 0.5; // Moved at least 0.7 blocks
            case SPIN: return Math.abs(p.getYaw() - startYaw) > 45; 
            default: return false;
        }
    }
    
    private static void eliminate(ServerPlayerEntity p, ServerWorld world) {
        broadcast(p.getName().getString() + " falló.", Formatting.RED);
        p.changeGameMode(GameMode.SPECTATOR);
        world.playSound(null, p.getX(), p.getY(), p.getZ(), net.minecraft.sound.SoundEvents.ENTITY_VILLAGER_NO, net.minecraft.sound.SoundCategory.PLAYERS, 1f, 1f);
    }
    
    private static void endGame(ServerPlayerEntity winner) {
        broadcast("🏆 GANADOR: " + winner.getName().getString(), Formatting.GOLD);
        ServerWorld world = (ServerWorld) winner.getWorld();
        cleanup(world);
    }
    
    private static void broadcast(String msg, Formatting fmt) {
        participants.forEach(p -> p.sendMessage(Text.literal(msg).formatted(fmt), false));
    }
    
    private static void broadcastTitle(String msg, Formatting fmt) {
        // ... packet logic or simple title command
        participants.forEach(p -> {
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(Text.literal(msg).formatted(fmt, Formatting.BOLD)));
        });
    }

    private static void broadcastActionbar(String msg, Formatting fmt) {
         participants.forEach(p -> {
            p.sendMessage(Text.literal(msg).formatted(fmt), true);
        });
    }
    
    private static void speak(ServerWorld world, boolean simon) {
         // Sound effect
         net.minecraft.sound.SoundEvent s = simon ? net.minecraft.sound.SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP : net.minecraft.sound.SoundEvents.ENTITY_VILLAGER_AMBIENT;
         participants.forEach(p -> p.playSound(s, 1f, simon ? 1.5f : 0.5f));
    }

    private static void cleanup(ServerWorld world) {
        com.ldgd2.masterbridge.music.MidiMusicSystem.getInstance(world.getServer()).stopWithFade(40);
        world.getServer().execute(() -> {
            ArenaArchitect.clearArena(world, arenaCenter, 20);
            participants.forEach(p -> {
                p.changeGameMode(GameMode.SURVIVAL);
                p.teleport(world, arenaCenter.getX(), 100, arenaCenter.getZ(), 0, 0);
            });
        });
    }
}
