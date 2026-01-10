package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.generators.ArenaArchitect;
import com.ldgd2.masterbridge.utils.InventoryManager;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes; // 1.21 Fix
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.world.GameMode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public class TNTTagManager {

    private static final AtomicBoolean active = new AtomicBoolean(false);
    private static final List<ServerPlayerEntity> participants = new ArrayList<>();
    private static final Map<UUID, GlobalPos> originalPositions = new ConcurrentHashMap<>();
    private static BlockPos arenaCenter;
    
    private static UUID currentTagger;
    private static int roundTime = 15;
    
    public static void init() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!active.get() || hand != Hand.MAIN_HAND) return ActionResult.PASS;
            if (!(player instanceof ServerPlayerEntity attacker) || !(entity instanceof ServerPlayerEntity victim)) return ActionResult.PASS;
            if (!participants.contains(attacker) || !participants.contains(victim)) return ActionResult.PASS;
            
            // Logic: Pass TNT
            if (attacker.getUuid().equals(currentTagger)) {
                setTagger(victim);
                attacker.sendMessage(Text.literal("¡Pasaste la TNT!").formatted(Formatting.GREEN), true);
                victim.sendMessage(Text.literal("¡TIENES LA TNT! CORRE!").formatted(Formatting.RED, Formatting.BOLD), true);
                world.playSound(null, attacker.getBlockPos(), net.minecraft.sound.SoundEvents.ENTITY_TNT_PRIMED, net.minecraft.sound.SoundCategory.PLAYERS, 1f, 1f);
                return ActionResult.SUCCESS; // Cancel damage? Or allow knockback? Allow knockback usually fun.
            }
            
            return ActionResult.PASS;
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
            ArenaArchitect.createPlatform(world, arenaCenter, 20, Blocks.SANDSTONE);
            // ArenaArchitect.createWalls(world, arenaCenter, 20, 5, Blocks.BARRIER); // Method not available - walls handled by theme
            
            // Prep
            for(ServerPlayerEntity p : players) {
                p.changeGameMode(GameMode.ADVENTURE);
                p.getInventory().clear();
                p.teleport(world, arenaCenter.getX(), arenaCenter.getY() + 1, arenaCenter.getZ(), 0, 0);
            }
            
             com.ldgd2.masterbridge.cinematic.CinematicScenes.playTNTTagIntro(host, players, () -> {
                 startRoundLoop(world);
            });
        });
    }
    
    private static void setTagger(ServerPlayerEntity p) {
        currentTagger = p.getUuid();
        // Visual
        ItemStack tnt = new ItemStack(Items.TNT);
        tnt.set(DataComponentTypes.CUSTOM_NAME, Text.literal("BOMBA").formatted(Formatting.RED));
        
        for(ServerPlayerEntity part : participants) {
            part.getInventory().armor.set(3, ItemStack.EMPTY); // Clear helmets
            if (part.getUuid().equals(currentTagger)) {
                part.getInventory().armor.set(3, tnt); // TNT Hat
                part.sendMessage(Text.literal("💣 ¡TIENES LA TNT!").formatted(Formatting.RED), true);
            }
        }
    }
    
    private static void startRoundLoop(ServerWorld world) {
        new Thread(() -> {
            while(active.get() && participants.size() > 1) {
                // New Round Setup
                roundTime = 15;
                // Pick random tagger from remaining
                List<ServerPlayerEntity> alive = participants.stream().filter(p -> !p.isSpectator()).toList();
                if (alive.size() <= 1) { endGame(alive.stream().findFirst().orElse(null)); return; }
                
                final ServerPlayerEntity firstTagger = alive.get(new java.util.Random().nextInt(alive.size()));
                world.getServer().execute(() -> setTagger(firstTagger));
                
                // Countdown Loop
                while(roundTime > 0 && active.get()) {
                    try { Thread.sleep(1000); } catch (Exception e) {}
                    roundTime--;
                    final int t = roundTime;
                    world.getServer().execute(() -> {
                         participants.forEach(p -> p.sendMessage(Text.literal("Explosión en: " + t).formatted(t <= 5 ? Formatting.RED : Formatting.YELLOW), true));
                         if (t <= 5) world.playSound(null, arenaCenter, net.minecraft.sound.SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), net.minecraft.sound.SoundCategory.PLAYERS, 1f, 2f);
                    });
                }
                
                if (!active.get()) break;
                
                // Boom
                world.getServer().execute(() -> {
                    ServerPlayerEntity victim = world.getServer().getPlayerManager().getPlayer(currentTagger);
                    if (victim != null && participants.contains(victim)) {
                        world.createExplosion(null, victim.getX(), victim.getY(), victim.getZ(), 0f, ServerWorld.ExplosionSourceType.NONE); // Visual explosion
                        victim.kill(); // Or spectator
                        victim.changeGameMode(GameMode.SPECTATOR);
                        participants.forEach(p -> p.sendMessage(Text.literal("☠ " + victim.getName().getString() + " explotó!").formatted(Formatting.RED), false));
                    }
                });
                
                try { Thread.sleep(3000); } catch(Exception e){} // Delay between rounds
            }
            
            // Check winner
             List<ServerPlayerEntity> alive = participants.stream().filter(p -> !p.isSpectator()).toList();
             if (active.get() && !alive.isEmpty()) endGame(alive.get(0));
             else if (active.get()) endGame(null);
             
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
            winner.getServer().getPlayerManager().broadcast(Text.literal("🏆 GANADOR TNT TAG: " + winner.getName().getString()).formatted(Formatting.GOLD, Formatting.BOLD), false);
        }
        
        ServerWorld world = (ServerWorld) participants.get(0).getWorld();
        world.getServer().execute(() -> {
            participants.forEach(p -> {
                 p.changeGameMode(GameMode.SURVIVAL);
                 p.getInventory().clear();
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
}
