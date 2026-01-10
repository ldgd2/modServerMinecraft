package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.generators.ArenaArchitect;
import com.ldgd2.masterbridge.utils.InventoryManager;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class SpleefManager {

    private static BlockPos arenaCenter;
    private static final AtomicBoolean active = new AtomicBoolean(false);
    private static final List<ServerPlayerEntity> participants = new ArrayList<>();

    public static void startSpleef(ServerPlayerEntity host, List<ServerPlayerEntity> players) {
        if (active.get()) {
            host.sendMessage(Text.literal("¡Ya hay un juego activo!").formatted(Formatting.RED), false);
            return;
        }

        active.set(true);
        participants.clear();
        participants.addAll(players);
        
        ServerWorld world = (ServerWorld) host.getWorld();
        arenaCenter = host.getBlockPos().add(0, 50, 0); // Up in the air? or local. Let's do local but cleared.
        arenaCenter = new BlockPos(arenaCenter.getX(), 100, arenaCenter.getZ()); // Fixed height for safety

        host.sendMessage(Text.literal("🔨 Generando Arena Spleef...").formatted(Formatting.YELLOW), true);

        // 1. Build Arena
        world.getServer().execute(() -> {
            ArenaArchitect.clearArena(world, arenaCenter, 25);
            buildSpleefLayers(world, arenaCenter, 20);
            
            // 2. Teleport & Prep
            for (ServerPlayerEntity p : players) {
                p.changeGameMode(GameMode.ADVENTURE);
                p.getInventory().clear();
                p.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.RESISTANCE);
                
                // Give Shovel
                ItemStack shovel = new ItemStack(Items.DIAMOND_SHOVEL);
                shovel.addEnchantment(p.getRegistryManager().getWrapperOrThrow(net.minecraft.registry.RegistryKeys.ENCHANTMENT).getOrThrow(net.minecraft.enchantment.Enchantments.EFFICIENCY), 5);
                shovel.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("Destructora").formatted(Formatting.GOLD));
                
                p.getInventory().main.set(0, shovel);
                p.teleport(world, arenaCenter.getX(), arenaCenter.getY() + 1, arenaCenter.getZ(), 0, 0);
            }
            
            // 3. Cinematic -> Start
            com.ldgd2.masterbridge.cinematic.CinematicScenes.playSpleefIntro(host, players, () -> {
                 world.getServer().execute(() -> {
                     for(ServerPlayerEntity p : players) p.sendMessage(Text.literal("¡A ROMPER!").formatted(Formatting.GREEN, Formatting.BOLD), true);
                     startGameLoop(world);
                 });
            });
        });
    }

    public static void buildSpleefLayers(ServerWorld world, BlockPos center, int radius) {
        // Lava floor (death pit)
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                if (x*x + z*z <= radius*radius) {
                    world.setBlockState(center.add(x, -5, z), Blocks.LAVA.getDefaultState());
                    
                    // Snow Layer 1
                    world.setBlockState(center.add(x, 0, z), Blocks.SNOW_BLOCK.getDefaultState());
                    
                    // Snow Layer 2 (Optional, for now just 1)
                    // world.setBlockState(center.add(x, 5, z), Blocks.SNOW_BLOCK.getDefaultState());
                }
            }
        }
        // Walls
         for (int i = 0; i < 360; i++) {
            for(int y = -5; y < 5; y++) {
                double rad = Math.toRadians(i);
                int x = (int) (Math.cos(rad) * (radius+1));
                int z = (int) (Math.sin(rad) * (radius+1));
                world.setBlockState(center.add(x, y, z), Blocks.GLASS.getDefaultState());
            }
         }
    }

    private static void startGameLoop(ServerWorld world) {
        new Thread(() -> {
            while (active.get() && !participants.isEmpty()) {
                try { Thread.sleep(200); } catch (Exception e) {}
                
                List<ServerPlayerEntity> survivors = new ArrayList<>();
                
                world.getServer().execute(() -> {
                    for (ServerPlayerEntity p : participants) {
                        if (p.isDisconnected()) continue;
                        
                        // Check Death (Y level or Lava)
                        if (p.getY() < arenaCenter.getY() - 2 || p.isInFluid()) {
                            // ELIMINATED
                            p.changeGameMode(GameMode.SPECTATOR);
                            p.teleport(world, arenaCenter.getX(), arenaCenter.getY() + 10, arenaCenter.getZ(), 0, 0);
                            world.getServer().getPlayerManager().broadcast(Text.literal("💀 " + p.getName().getString() + " ha caído.").formatted(Formatting.RED), false);
                        } else {
                            if (!p.isSpectator()) survivors.add(p);
                        }
                    }
                    
                    // Check Win Condition
                    if (survivors.size() <= 1 && participants.size() > 1) { // Normal case
                        endGame(survivors.isEmpty() ? null : survivors.get(0));
                    } else if (survivors.isEmpty() && participants.size() == 1) { // Training detection
                         // Keep going? Or end logic? 
                    }
                });
                
                world.getServer().execute(() -> {
                    // Refill shovels just in case
                    for(ServerPlayerEntity p : survivors) {
                        if (!p.getMainHandStack().isOf(Items.DIAMOND_SHOVEL)) {
                             ItemStack shovel = new ItemStack(Items.DIAMOND_SHOVEL);
                             shovel.addEnchantment(p.getRegistryManager().getWrapperOrThrow(net.minecraft.registry.RegistryKeys.ENCHANTMENT).getOrThrow(net.minecraft.enchantment.Enchantments.EFFICIENCY), 5);
                             p.getInventory().main.set(0, shovel);
                        }
                    }
                });
            }
        }).start();
    }

    private static void endGame(ServerPlayerEntity winner) {
        active.set(false);
        if (winner != null) {
            winner.getServer().getPlayerManager().broadcast(Text.literal("🏆 ¡GANADOR SPLEEF: " + winner.getName().getString() + "!").formatted(Formatting.GOLD, Formatting.BOLD), false);
        } else {
             // Tie
        }
        
        // Cleanup delay
         try { Thread.sleep(3000); } catch (Exception e) {}
        
        // Restore
        ServerWorld world = (ServerWorld) (winner != null ? winner.getWorld() : participants.get(0).getWorld());
        world.getServer().execute(() -> {
            for (ServerPlayerEntity p : participants) {
                p.changeGameMode(GameMode.SURVIVAL);
                p.getInventory().clear();
                InventoryManager.restoreInventory(p);
                // Teleport down (safe)
                BlockPos safe = world.getTopPosition(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, new BlockPos((int)p.getX(), 0, (int)p.getZ()));
                if (safe.getY() < 60) safe = safe.withY(70);
                p.teleport(world, p.getX(), safe.getY() + 1, p.getZ(), p.getYaw(), 0);
            }
            
            ArenaArchitect.clearArena(world, arenaCenter, 25);
        });
    }

    // Register simple event handler for instant break
    public static void init() {
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
            if (!active.get()) return true;
            if (!participants.contains(player)) return true;
            
            if (state.isOf(Blocks.SNOW_BLOCK)) {
                 world.setBlockState(pos, Blocks.AIR.getDefaultState());
                 // Don't drop item
                 return false; // Cancel default drop logic, we handled removal
            }
            return false; // Prevent breaking other blocks (Glass/Lava)
        });
        
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
             if (active.get() && participants.contains(player) && participants.contains(entity)) {
                 return ActionResult.FAIL; // No PvP damage allowed
             }
             return ActionResult.PASS;
        });
    }
}
