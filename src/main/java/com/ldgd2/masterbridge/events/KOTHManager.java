package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.generators.ArenaArchitect;
import com.ldgd2.masterbridge.utils.InventoryManager;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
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

public class KOTHManager {

    private static final AtomicBoolean active = new AtomicBoolean(false);
    private static final List<ServerPlayerEntity> participants = new ArrayList<>();
    private static final Map<UUID, GlobalPos> originalPositions = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> scores = new ConcurrentHashMap<>();
    private static BlockPos arenaCenter;
    
    public static void startEvent(ServerPlayerEntity host, List<ServerPlayerEntity> players) {
        if (active.get()) return;
        active.set(true);
        participants.clear();
        participants.addAll(players);
        originalPositions.clear();
        scores.clear();
        for(ServerPlayerEntity p : players) {
            originalPositions.put(p.getUuid(), GlobalPos.create(p.getWorld().getRegistryKey(), p.getBlockPos()));
            scores.put(p.getUuid(), 0);
        }
        
        ServerWorld world = (ServerWorld) host.getWorld();
        arenaCenter = host.getBlockPos().add(0, 50, 0);

        world.getServer().execute(() -> {
            ArenaArchitect.clearArena(world, arenaCenter, 30);
            ArenaArchitect.createPlatform(world, arenaCenter, 15, Blocks.STONE_BRICKS);
            // Hill
            ArenaArchitect.createPlatform(world, arenaCenter, 4, Blocks.GOLD_BLOCK);
            
            // Kit & TP
            for(ServerPlayerEntity p : players) {
                p.changeGameMode(GameMode.ADVENTURE);
                p.getInventory().clear();
                
                ItemStack stick = new ItemStack(Items.STICK);
                stick.set(DataComponentTypes.CUSTOM_NAME, Text.literal("King's Scepter").formatted(Formatting.GOLD));
                stick.addEnchantment(p.getRegistryManager().getWrapperOrThrow(net.minecraft.registry.RegistryKeys.ENCHANTMENT).getOrThrow(net.minecraft.enchantment.Enchantments.KNOCKBACK), 2);
                p.getInventory().main.set(0, stick);
                
                p.teleport(world, arenaCenter.getX() + 10, arenaCenter.getY() + 1, arenaCenter.getZ(), 0, 0);
            }
            
            com.ldgd2.masterbridge.cinematic.CinematicScenes.playKOTHIntro(host, players, () -> {
                 startGameLoop(world);
            });
        });
    }
    
    private static void startGameLoop(ServerWorld world) {
        new Thread(() -> {
            while(active.get()) {
                try { Thread.sleep(1000); } catch (Exception e) {}
                
                world.getServer().execute(() -> {
                    // Check Hill
                    for(ServerPlayerEntity p : participants) {
                        if (p.isSpectator()) continue;
                        // Hill Radius 4
                        double dist = p.getPos().distanceTo(arenaCenter.toCenterPos());
                        if (dist <= 4.5 && p.getY() >= arenaCenter.getY()) {
                            int s = scores.getOrDefault(p.getUuid(), 0) + 5;
                            scores.put(p.getUuid(), s);
                            p.sendMessage(Text.literal("Capturando: " + s + "%").formatted(Formatting.GREEN), true);
                            
                            if (s >= 100) {
                                endGame(p);
                                return;
                            }
                        }
                    }
                    
                    // Kill Fallers
                    for(ServerPlayerEntity p : participants) {
                         if (p.getY() < arenaCenter.getY() - 10 && !p.isSpectator()) {
                             p.teleport(world, arenaCenter.getX(), arenaCenter.getY() + 5, arenaCenter.getZ(), 0, 0); // Respawn
                             // Or eliminate? KOTH usually respawns.
                         }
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
            winner.getServer().getPlayerManager().broadcast(Text.literal("🏆 REY DE LA COLINA: " + winner.getName().getString()).formatted(Formatting.GOLD, Formatting.BOLD), false);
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
            ArenaArchitect.clearArena(world, arenaCenter, 30);
        });
    }
    
    public static void init() {}
}
