package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.generators.ArenaArchitect;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import net.minecraft.enchantment.Enchantments;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class BridgeWarsManager {

    private static final AtomicBoolean active = new AtomicBoolean(false);
    private static final List<ServerPlayerEntity> participants = new ArrayList<>();
    private static BlockPos arenaCenter;
    
    public static void startEvent(ServerPlayerEntity host, List<ServerPlayerEntity> players) {
        if (active.get()) return;
        active.set(true);
        participants.clear();
        participants.addAll(players);
        
        ServerWorld world = (ServerWorld) host.getWorld();
        arenaCenter = host.getBlockPos().add(0, 50, 0); 
        
        world.getServer().execute(() -> {
            // Music: Intro
            com.ldgd2.masterbridge.music.MidiMusicSystem.getInstance(host.getServer()).playPlaylist("minigames/bridgewars", "intro", false);
            
            ArenaArchitect.buildEpicArena(world, arenaCenter, 30); // Build arena with radius 30
            
            // Distribute players to islands (4 islands max for now? Or just random spawn on center island?)
            // Let's spawn them on the 4 corners of the star/cross structure.
            List<BlockPos> spawns = new ArrayList<>();
            spawns.add(arenaCenter.add(20, 1, 0));
            spawns.add(arenaCenter.add(-20, 1, 0));
            spawns.add(arenaCenter.add(0, 1, 20));
            spawns.add(arenaCenter.add(0, 1, -20));
            
            int spawnIdx = 0;
            for(ServerPlayerEntity p : players) {
                p.changeGameMode(GameMode.ADVENTURE);
                p.getInventory().clear();
                
                // Give Stick
                ItemStack stick = new ItemStack(Items.STICK);
                stick.addEnchantment(p.getRegistryManager().getWrapperOrThrow(net.minecraft.registry.RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.KNOCKBACK), 2);
                p.getInventory().insertStack(stick);
                
                BlockPos s = spawns.get(spawnIdx % spawns.size());
                p.teleport(world, s.getX() + 0.5, s.getY(), s.getZ() + 0.5, 0, 0);
                spawnIdx++;
            }
            
            com.ldgd2.masterbridge.cinematic.CinematicScenes.playBridgeWarsIntro(host, players, arenaCenter, () -> {
                 // Music: Gameplay
                 com.ldgd2.masterbridge.music.MidiMusicSystem.getInstance(host.getServer()).playPlaylist("minigames/bridgewars", "gameplay", true);
                 new Thread(() -> gameLoop(world)).start();
            });
        });
    }

    private static void gameLoop(ServerWorld world) {
        try {
            while(active.get()) {
                Thread.sleep(1000);
                
                world.getServer().execute(() -> {
                    long alive = participants.stream().filter(p -> !p.isSpectator()).count();
                    
                    for(ServerPlayerEntity p : participants) {
                         if (p.isSpectator()) continue;
                         
                         if (p.getY() < arenaCenter.getY() - 20) {
                             eliminate(p, world);
                         }
                    }
                    
                    if (alive <= 1 && participants.size() > 1) { // 1 winner
                        active.set(false);
                         ServerPlayerEntity winner = participants.stream().filter(p -> !p.isSpectator()).findFirst().orElse(null);
                        if (winner != null) endGame(winner);
                        else cleanup(world);
                    }
                });
            }
        } catch (Exception e) {}
    }
    
    private static void eliminate(ServerPlayerEntity p, ServerWorld world) {
        broadcast(p.getName().getString() + " cayó al vacío.", Formatting.RED);
        p.changeGameMode(GameMode.SPECTATOR);
        p.teleport(world, arenaCenter.getX(), arenaCenter.getY() + 10, arenaCenter.getZ(), 0, 0);
    }
    
    private static void endGame(ServerPlayerEntity winner) {
        broadcast("🏆 GANADOR: " + winner.getName().getString(), Formatting.GOLD);
        ServerWorld world = (ServerWorld) winner.getWorld();
        cleanup(world);
    }
    
    private static void broadcast(String msg, Formatting fmt) {
        participants.forEach(p -> p.sendMessage(Text.literal(msg).formatted(fmt), false));
    }

    private static void cleanup(ServerWorld world) {
        com.ldgd2.masterbridge.music.MidiMusicSystem.getInstance(world.getServer()).stopWithFade(40);
        world.getServer().execute(() -> {
            ArenaArchitect.clearArena(world, arenaCenter, 50);
            participants.forEach(p -> {
                p.changeGameMode(GameMode.SURVIVAL);
                p.getInventory().clear();
                p.teleport(world, arenaCenter.getX(), 100, arenaCenter.getZ(), 0, 0);
            });
        });
    }
}
