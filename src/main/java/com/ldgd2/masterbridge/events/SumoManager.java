package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.generators.ArenaArchitect;
import com.ldgd2.masterbridge.utils.InventoryManager;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class SumoManager {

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
        arenaCenter = host.getBlockPos().add(0, 50, 0);
        
        world.getServer().execute(() -> {
            ArenaArchitect.clearArena(world, arenaCenter, 20);
            
            // Platform
            int radius = 6;
            for(int x = -radius; x<=radius; x++) {
                for(int z = -radius; z<=radius; z++) {
                    if (x*x + z*z <= radius*radius) {
                        world.setBlockState(arenaCenter.add(x, 0, z), Blocks.WHITE_CONCRETE.getDefaultState());
                        if (x*x + z*z > (radius-1)*(radius-1))
                             world.setBlockState(arenaCenter.add(x, 0, z), Blocks.RED_CONCRETE.getDefaultState()); // Edge
                    }
                }
            }
            
            // Kit
            for(ServerPlayerEntity p : players) {
                p.changeGameMode(GameMode.ADVENTURE);
                p.getInventory().clear();
                p.clearStatusEffects();
                
                ItemStack stick = new ItemStack(Items.STICK);
                stick.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("Empujador").formatted(Formatting.RED));
                stick.addEnchantment(p.getRegistryManager().getWrapperOrThrow(net.minecraft.registry.RegistryKeys.ENCHANTMENT).getOrThrow(net.minecraft.enchantment.Enchantments.KNOCKBACK), 2);
                
                p.getInventory().main.set(0, stick);
                p.teleport(world, arenaCenter.getX(), arenaCenter.getY() + 1, arenaCenter.getZ(), 0, 0);
            }
             
            com.ldgd2.masterbridge.cinematic.CinematicScenes.playSumoIntro(host, players, () -> {
                 host.getServer().getPlayerManager().broadcast(Text.literal("¡SUMO! Empuja a los demás.").formatted(Formatting.GOLD, Formatting.BOLD), false);
                 startGameLoop(world);
            });
        });
    }
    
    private static void startGameLoop(ServerWorld world) {
        new Thread(() -> {
            while(active.get() && !participants.isEmpty()) {
                try { Thread.sleep(200); } catch (Exception e) {}
                
                world.getServer().execute(() -> {
                    long aliveCount = 0;
                     for(ServerPlayerEntity p : participants) {
                        if (p.isDisconnected()) continue;
                        
                        if (p.getY() < arenaCenter.getY() - 5) {
                            if (!p.isSpectator()) {
                                p.changeGameMode(GameMode.SPECTATOR);
                                p.sendMessage(Text.literal("¡Caíste!").formatted(Formatting.RED), true);
                                world.getServer().getPlayerManager().broadcast(Text.literal("🥋 " + p.getName().getString() + " fue empujado.").formatted(Formatting.YELLOW), false);
                            }
                        } else {
                            if (!p.isSpectator()) aliveCount++;
                        }
                     }
                     
                     if (aliveCount <= 1 && participants.size() > 1) {
                         ServerPlayerEntity winner = participants.stream().filter(p -> !p.isSpectator()).findFirst().orElse(null);
                         endGame(winner);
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
            winner.getServer().getPlayerManager().broadcast(Text.literal("🏆 GANADOR SUMO: " + winner.getName().getString()).formatted(Formatting.GOLD, Formatting.BOLD), false);
        }
        
        ServerWorld world = (ServerWorld) participants.get(0).getWorld();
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
            ArenaArchitect.clearArena(world, arenaCenter, 20);
        });
    }
    
    public static void init() {}
}
