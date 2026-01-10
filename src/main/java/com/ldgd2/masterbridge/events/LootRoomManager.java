package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.utils.LootGenerator;
import com.ldgd2.masterbridge.generators.ArenaArchitect;
import com.ldgd2.masterbridge.utils.InventoryManager;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.GameMode;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public class LootRoomManager {

    private static final Map<BlockPos, UUID> chestOwners = new ConcurrentHashMap<>();
    private static final List<UUID> textDisplayIds = new ArrayList<>(); // To clean up later if needed
    
    // Register this in MasterBridge.onInitialize()
    public static void init() {
        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (world.isClient) return ActionResult.PASS;
            
            BlockPos pos = hitResult.getBlockPos();
            if (chestOwners.containsKey(pos)) {
                UUID ownerId = chestOwners.get(pos);
                
                // Allow owner or creative mode admins
                if (player.getUuid().equals(ownerId) || player.isCreative()) {
                    return ActionResult.PASS;
                } else {
                    // "No seas rata" message
                    player.sendMessage(Text.literal("¡No seas rata 🐀! Ese cofre no es tuyo.")
                            .styled(style -> style.withColor(Formatting.RED).withBold(true)), true); // true = overlay/action bar
                    return ActionResult.FAIL;
                }
            }
            return ActionResult.PASS;
        });
    }

    public static void generateAndTeleport(ServerWorld world, BlockPos centerPos, List<ServerPlayerEntity> winners, Runnable onExitAction) {
        chestOwners.clear(); // Clear old protections
        // TODO: Clear old TextDisplays if possible, though they should be cleaned up with world cleanup
        
        int winnerCount = winners.size();
        int width = Math.max(7, winnerCount * 2 + 4); // Dynamic width
        int depth = 10;
        int height = 6;
        
        // Build Room (Simple box with Sea Lanterns)
        // Floor
        for (int x = -width/2; x <= width/2; x++) {
            for (int z = 0; z < depth; z++) {
                BlockPos p = centerPos.add(x, 0, z);
                world.setBlockState(p, Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());
                
                // Ceiling
                world.setBlockState(p.up(height), Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());
                
                // Lighting (Sea Lanters in floor corners/center)
                if ((Math.abs(x) == width/2 && z % 4 == 0) || (x==0 && z==depth/2)) {
                     world.setBlockState(p, Blocks.SEA_LANTERN.getDefaultState());
                     world.setBlockState(p.up(height), Blocks.SEA_LANTERN.getDefaultState());
                }
            }
        }
        
        // Walls
        for (int y = 1; y < height; y++) {
             for (int x = -width/2; x <= width/2; x++) {
                 world.setBlockState(centerPos.add(x, y, 0), Blocks.POLISHED_BLACKSTONE.getDefaultState()); // Back
                 world.setBlockState(centerPos.add(x, y, depth-1), Blocks.POLISHED_BLACKSTONE.getDefaultState()); // Front
             }
             for (int z = 0; z < depth; z++) {
                 world.setBlockState(centerPos.add(-width/2, y, z), Blocks.POLISHED_BLACKSTONE.getDefaultState()); // Left
                 world.setBlockState(centerPos.add(width/2, y, z), Blocks.POLISHED_BLACKSTONE.getDefaultState()); // Right
             }
        }

        // Exit Trigger (Green Carpet area at the end)
        BlockPos exitPos = centerPos.add(0, 1, depth - 2);
        world.setBlockState(exitPos, Blocks.LIME_CONCRETE.getDefaultState());
        world.setBlockState(exitPos.down(), Blocks.EMERALD_BLOCK.getDefaultState());
        
        // Spawn Floating Text for Exit
        spawnFloatingText(world, exitPos.up(2), "¡Pisa aquí para salir!", Formatting.GREEN);

        // Place Chests and Assign Owners
        int chestSpacing = Math.max(2, width / (winnerCount + 1));
        int startX = -width/2 + chestSpacing;
        
        for (int i = 0; i < winners.size(); i++) {
            ServerPlayerEntity player = winners.get(i);
            BlockPos chestPos = centerPos.add(startX + (i * chestSpacing), 1, 3);
            
            // 1. Place Chest
            world.setBlockState(chestPos, Blocks.CHEST.getDefaultState());
            
            // 2. Fill Loot (Basic random loot for now, or restoration of items)
            // TODO: Add actual loot tables or restore items if needed.
            // For now, let's put a "Winner's Trophy"
            BlockEntity be = world.getBlockEntity(chestPos);
            if (be instanceof LootableContainerBlockEntity chest) {
                // simple item manually placed? Or use LootTable. 
                // Let's just leave it empty for them to check, or you can add code to inject items.
            }
            
            // 3. Lock Chest
            chestOwners.put(chestPos, player.getUuid());
            
            // 4. Spawn Nametag (TextDisplay)
            spawnFloatingText(world, chestPos.up(), "Cofre de " + player.getName().getString(), Formatting.GOLD);
            
            // 5. Teleport Player
            player.changeGameMode(GameMode.ADVENTURE);
            player.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.INVISIBILITY); // Clear any lingering effects
            player.teleport(world, chestPos.getX(), chestPos.getY(), chestPos.getZ() + 2, 180, 0);
            player.sendMessage(Text.literal("¡Felicidades! Aquí tienes tu recompensa.").formatted(Formatting.GOLD), false);
        }
        
        // Start Exit Monitor
        startExitMonitor(world, exitPos, winners, onExitAction);
    }
    
    private static void spawnFloatingText(ServerWorld world, BlockPos pos, String text, Formatting color) {
        // Use AreaEffectCloud or ArmorStand as simple alternative if TextDisplay is too locked down?
        // No, DisplayEntity is best.
        // Let's use simple Custom Name on an interaction entity or Item Display?
        // Or just Reflection helper if really needed.
        // ACTUALLY: setCustomName(Text) is available on all entities.
        // TextDisplay uses that for the text!
        var display = EntityType.TEXT_DISPLAY.create(world);
        if (display != null) {
            display.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
            
            // Set text using standard Entity.setCustomName
            display.setCustomName(Text.literal(text).formatted(color));
            display.setCustomNameVisible(true);
            
            // We can't easily set Billboard or Background without accessors/mixins/NBT.
            // Using setCustomName is "safe" but might not look as good (will rotate with player but default background).
            // It defaults to Center billboard.
            // It has default background.
            // Good enough for now to avoid compilation errors.
            
            world.spawnEntity(display);
        }
    }
    
    private static void startExitMonitor(ServerWorld world, BlockPos exitPos, List<ServerPlayerEntity> players, Runnable onExitAction) {
        new Thread(() -> {
            AtomicBoolean active = new AtomicBoolean(true);
            while(active.get()) {
                try { Thread.sleep(500); } catch (InterruptedException e) {}
                
                world.getServer().execute(() -> {
                    if (!active.get()) return; 

                    boolean allExited = true;
                    for (ServerPlayerEntity p : players) {
                        if (p.isDisconnected()) continue;
                        
                        // ENFORCE ADVENTURE MODE (Anti-Bug)
                        if (p.interactionManager.getGameMode() == GameMode.SPECTATOR) {
                            p.changeGameMode(GameMode.ADVENTURE);
                        }

                        // Check distance to exit (3 block radius = 9.0 squared)
                        if (p.squaredDistanceTo(exitPos.toCenterPos()) < 9.0 || 
                            world.getBlockState(p.getBlockPos().down()).getBlock() == Blocks.LIME_CONCRETE) {
                            
                            // Player exited
                            p.sendMessage(Text.literal("Saliendo...").formatted(Formatting.GREEN), true);
                            
                            // Restore them
                            InventoryManager.restoreInventory(p);
                            teleportOut(p, world);
                        } else {
                            if (p.getY() > 0) allExited = false; // Player still in room
                        }
                    }
                    
                    if (allExited) {
                        onExitAction.run();
                        active.set(false);
                    }
                });
            }
        }).start();
    }
    
    public static void generatePreparationRoom(ServerWorld world, BlockPos centerPos, List<ServerPlayerEntity> fighters, Runnable onAllReady) {
        chestOwners.clear();
        
        int count = fighters.size();
        int width = Math.max(7, count * 3 + 4); 
        int depth = 10;
        int height = 6;
        
        // Build Room
        for (int x = -width/2; x <= width/2; x++) {
            for (int z = 0; z < depth; z++) {
                BlockPos p = centerPos.add(x, 0, z);
                world.setBlockState(p, Blocks.QUARTZ_BRICKS.getDefaultState());
                world.setBlockState(p.up(height), Blocks.SEA_LANTERN.getDefaultState());
                
                // Walls
                if (x == -width/2 || x == width/2 || z == 0 || z == depth-1) {
                    for(int y=1; y<height; y++) world.setBlockState(centerPos.add(x,y,z), Blocks.GRAY_CONCRETE.getDefaultState());
                }
            }
        }

        // Place Individual Stations (Chest + Green Carpet)
        int spacing = width / (count + 1);
        int startX = -width/2 + spacing;
        
        for (int i = 0; i < count; i++) {
            ServerPlayerEntity p = fighters.get(i);
            int xOffset = startX + (i * spacing);
            
            BlockPos chestPos = centerPos.add(xOffset, 1, 2);
            BlockPos standPos = centerPos.add(xOffset, 1, 6);
            
            // Chest
            world.setBlockState(chestPos, Blocks.CHEST.getDefaultState());
            chestOwners.put(chestPos, p.getUuid());
            spawnFloatingText(world, chestPos.up(), "Equipo de " + p.getName().getString(), Formatting.AQUA);
            
            // Fill Chest
            BlockEntity be = world.getBlockEntity(chestPos);
            if (be instanceof LootableContainerBlockEntity container) {
                List<net.minecraft.item.ItemStack> loot = com.ldgd2.masterbridge.utils.LootGenerator.getCombatGear(com.ldgd2.masterbridge.utils.LootGenerator.Tier.TIER_2, world);
                for (int slot = 0; slot < loot.size() && slot < container.size(); slot++) {
                    container.setStack(slot, loot.get(slot));
                }
            }
            
            // Stand Position (Green Carpet)
            world.setBlockState(standPos.down(), Blocks.LIME_CONCRETE.getDefaultState());
            spawnFloatingText(world, standPos.up(2), "¡Párate aquí!", Formatting.GREEN);
            
            // Teleport Player
            p.teleport(world, chestPos.getX(), chestPos.getY(), chestPos.getZ() + 1, 180, 0);
            p.sendMessage(Text.literal("⚔ PREPARACIÓN: Equípate y ve al cuadro verde.").formatted(Formatting.YELLOW), false);
        }
        
        monitorPreparationReady(world, centerPos, fighters, onAllReady);
    }

    private static void monitorPreparationReady(ServerWorld world, BlockPos center, List<ServerPlayerEntity> fighters, Runnable onAllReady) {
        new Thread(() -> {
            boolean waiting = true;
            while(waiting) {
                try { Thread.sleep(500); } catch (InterruptedException e) {}
                
                final int[] readyCount = {0};
                
                world.getServer().execute(() -> {
                    for (ServerPlayerEntity p : fighters) {
                         if (world.getBlockState(p.getBlockPos().down()).getBlock() == Blocks.LIME_CONCRETE) {
                             readyCount[0]++;
                         }
                    }
                    
                    // Action Bar Status
                    String status = readyCount[0] + "/" + fighters.size() + " Jugadores Listos";
                    Formatting color = (readyCount[0] == fighters.size()) ? Formatting.GREEN : Formatting.YELLOW;
                    
                    for(ServerPlayerEntity p : fighters) {
                        p.sendMessage(Text.literal(status).formatted(color), true);
                    }
                });
                
                if (readyCount[0] == fighters.size()) {
                    // Countdown
                    try {
                        for(int i=10; i>0; i--) {
                            final int sec = i;
                            world.getServer().execute(() -> {
                                for(ServerPlayerEntity p : fighters) {
                                    p.sendMessage(Text.literal("COMENZANDO EN " + sec).formatted(Formatting.RED, Formatting.BOLD), true);
                                    p.playSound(net.minecraft.sound.SoundEvents.BLOCK_NOTE_BLOCK_HAT.value(), 1f, 1f);
                                }
                            });
                            Thread.sleep(1000);
                        }
                    } catch (InterruptedException e) {}
                    
                    waiting = false;
                    world.getServer().execute(onAllReady);
                }
            }
        }).start();
    }

    private static void teleportOut(ServerPlayerEntity player, ServerWorld world) {
         BlockPos safe = world.getTopPosition(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, new BlockPos((int)player.getX(), 0, (int)player.getZ()));
         if (safe.getY() < 60) safe = safe.withY(70);
         player.teleport(world, player.getX(), safe.getY() + 1, player.getZ(), player.getYaw(), 0);
         player.changeGameMode(GameMode.SURVIVAL);
    }
}
