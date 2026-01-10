package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.generators.ArenaArchitect;
import com.ldgd2.masterbridge.utils.InventoryManager;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.block.Blocks;
import net.minecraft.entity.projectile.thrown.SnowballEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.world.GameMode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public class SpleggManager {

    private static final AtomicBoolean active = new AtomicBoolean(false);
    private static final List<ServerPlayerEntity> participants = new ArrayList<>();
    private static final Map<UUID, GlobalPos> originalPositions = new ConcurrentHashMap<>();
    private static BlockPos arenaCenter;
    
    public static void init() {
         // Projectile Hit Logic needs Mixin or Entity check in Tick loop.
         // Simpler: UseItem callback to launch custom Snowball, track it?
         // Fabric doesn't have a direct "ProjectileHitBlockEvent" in standard API easily without mixin.
         // Alternative: Loop over all snowballs in world near arena. 
         // Or just give them a "SpleggGun" (Shovel) and Raycast?
         // Raycast is instant. Snowball has travel time (fun).
         
         // Let's us Raycast for simplicity and performance, OR just check projectiles in loop.
         // Let's do Raycast Instant Shot "Laser Spleef" style physically, but visually launch snowball?
         // Actually, let's use UseItemCallback to launch a snowball, and tick logic to check its collision.
         
         UseItemCallback.EVENT.register((player, world, hand) -> {
             if (!active.get() || !participants.contains(player)) return TypedActionResult.pass(ItemStack.EMPTY);
             ItemStack held = player.getStackInHand(hand);
             if (held.getItem() == Items.IRON_SHOVEL) {
                 SnowballEntity snow = new SnowballEntity(world, player);
                 // Store ref?
                 // Just let it fly. We need to handle impact.
                 // We can use a World Tick event to check specifically these snowballs?
                 // Or easier: Just use Spleef Logic but instant raycast for now to guarantee functionality without mixins.
                 
                 // Let's launch snowball for visual, but raycast for effect? No, desync.
                 // Okay, I'll add a simple tick loop that checks projectiles near arena.
                 
                 snow.setVelocity(player, player.getPitch(), player.getYaw(), 0.0F, 1.5F, 1.0F);
                 world.spawnEntity(snow);
                 return TypedActionResult.success(held);
             }
             return TypedActionResult.pass(held);
         });
    }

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
            ArenaArchitect.clearArena(world, arenaCenter, 30);
            com.ldgd2.masterbridge.events.SpleefManager.buildSpleefLayers(world, arenaCenter, 20); // Reuse Spleef layers
            
            for(ServerPlayerEntity p : players) {
                p.changeGameMode(GameMode.ADVENTURE);
                p.getInventory().clear();
                ItemStack gun = new ItemStack(Items.IRON_SHOVEL);
                gun.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, Text.literal("Splegg Gun").formatted(Formatting.AQUA));
                p.getInventory().main.set(0, gun);
                p.teleport(world, arenaCenter.getX(), arenaCenter.getY() + 1, arenaCenter.getZ(), 0, 0);
            }
            
            com.ldgd2.masterbridge.cinematic.CinematicScenes.playSpleggIntro(host, players, () -> {
                 startGameLoop(world);
            });
        });
    }
    
    private static void startGameLoop(ServerWorld world) {
        new Thread(() -> {
            while(active.get() && !participants.isEmpty()) {
                try { Thread.sleep(50); } catch (Exception e) {}
                
                world.getServer().execute(() -> {
                    // 1. Manually check snowballs impacting blocks
                    // Get entities type snowball
                    List<SnowballEntity> snowballs = world.getEntitiesByClass(SnowballEntity.class, new net.minecraft.util.math.Box(arenaCenter.getX(), arenaCenter.getY(), arenaCenter.getZ(), arenaCenter.getX()+1, arenaCenter.getY()+1, arenaCenter.getZ()+1).expand(40), e -> true);
                    for(SnowballEntity s : snowballs) {
                        try {
                            net.minecraft.util.hit.HitResult hit = s.raycast(2.0, 0, false); // Check close range collision
                            if (hit.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK) {
                                BlockPos pos = ((net.minecraft.util.hit.BlockHitResult)hit).getBlockPos();
                                if (!world.getBlockState(pos).isAir()) {
                                    world.breakBlock(pos, false);
                                    s.discard();
                                }
                            }
                        } catch(Exception e) {}
                    }
                    
                    // 2. Eliminate Falling Players
                     for(ServerPlayerEntity p : participants) {
                         if (!p.isSpectator() && p.getY() < arenaCenter.getY() - 10) {
                             p.changeGameMode(GameMode.SPECTATOR);
                             p.sendMessage(Text.literal("¡Caíste!").formatted(Formatting.RED), false);
                         }
                     }
                     
                     // Win Check
                    long alive = participants.stream().filter(p -> !p.isSpectator()).count();
                    if (alive <= 1) {
                         endGame(participants.stream().filter(p -> !p.isSpectator()).findFirst().orElse(null));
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
            winner.getServer().getPlayerManager().broadcast(Text.literal("🏆 GANADOR SPLEGG: " + winner.getName().getString()).formatted(Formatting.GOLD, Formatting.BOLD), false);
        }
        
        ServerWorld world = (ServerWorld) participants.get(0).getWorld();
        new Thread(() -> {
            try { Thread.sleep(3000); } catch (Exception e) {}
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
        }).start();
    }
}
