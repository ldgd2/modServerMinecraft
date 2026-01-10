package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.generators.ArenaArchitect;
import com.ldgd2.masterbridge.utils.InventoryManager;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import net.minecraft.component.DataComponentTypes;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicBoolean;

public class BlockPartyManager {

    private static final AtomicBoolean active = new AtomicBoolean(false);
    private static final List<ServerPlayerEntity> participants = new ArrayList<>();
    private static BlockPos arenaCenter;
    private static final java.util.Map<java.util.UUID, net.minecraft.util.math.GlobalPos> originalPositions = new java.util.concurrent.ConcurrentHashMap<>();
    
    private static final Block[] COLORS = {
        Blocks.RED_TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.YELLOW_TERRACOTTA,
        Blocks.LIME_TERRACOTTA, Blocks.BLUE_TERRACOTTA, Blocks.PURPLE_TERRACOTTA,
        Blocks.MAGENTA_TERRACOTTA, Blocks.CYAN_TERRACOTTA, Blocks.PINK_TERRACOTTA
    };
    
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
            // Music: Intro
            com.ldgd2.masterbridge.music.MidiMusicSystem.getInstance(host.getServer()).playPlaylist("minigames/blockparty", "intro", false);
            
            ArenaArchitect.clearArena(world, arenaCenter, 25);
            generateFloor(world);
            
             // Teleport
            for(ServerPlayerEntity p : players) {
                p.changeGameMode(GameMode.ADVENTURE);
                p.getInventory().clear();
                p.teleport(world, arenaCenter.getX(), arenaCenter.getY() + 1, arenaCenter.getZ(), 0, 0);
            }
            
            com.ldgd2.masterbridge.cinematic.CinematicScenes.playBlockPartyIntro(host, players, () -> {
                 // Music: Gameplay
                 com.ldgd2.masterbridge.music.MidiMusicSystem.getInstance(host.getServer()).playPlaylist("minigames/blockparty", "gameplay", true);
                 startRounds(world);
            });
        });
    }
    
    private static void generateFloor(ServerWorld world) {
        int radius = 10;
        Random rand = new Random();
        for(int x = -radius; x<=radius; x++) {
             for(int z = -radius; z<=radius; z++) {
                 world.setBlockState(arenaCenter.add(x, 0, z), COLORS[rand.nextInt(COLORS.length)].getDefaultState());
             }
        }
        // Walls
        for(int x = -radius-1; x<=radius+1; x++) {
            world.setBlockState(arenaCenter.add(x, 0, -radius-1), Blocks.TINTED_GLASS.getDefaultState());
            world.setBlockState(arenaCenter.add(x, 0, radius+1), Blocks.TINTED_GLASS.getDefaultState());
        }
         for(int z = -radius-1; z<=radius+1; z++) {
            world.setBlockState(arenaCenter.add(-radius-1, 0, z), Blocks.TINTED_GLASS.getDefaultState());
            world.setBlockState(arenaCenter.add(radius+1, 0, z), Blocks.TINTED_GLASS.getDefaultState());
        }
    }
    
    private static void startRounds(ServerWorld world) {
        new Thread(() -> {
            int round = 1;
            float timeToStand = 5.0f;
            
            while(active.get() && round <= 15) {
                try {
                    // 1. Pick Color
                    Block targetBlock = COLORS[new Random().nextInt(COLORS.length)];
                    String colorName = targetBlock.getName().getString().replace(" Terracotta", "").toUpperCase();
                    Formatting colorFmt = getColorFormat(targetBlock);
                    
                    // 2. Announce (Music plays)
                    int finalRound = round;
                    world.getServer().execute(() -> {
                        ItemStack item = new ItemStack(targetBlock.asItem());
                        item.set(DataComponentTypes.CUSTOM_NAME, Text.literal(colorName).formatted(colorFmt, Formatting.BOLD));
                        
                        for(ServerPlayerEntity p : participants) {
                             p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(Text.literal(colorName).formatted(colorFmt, Formatting.BOLD)));
                             p.getInventory().setStack(0, item);
                             p.getInventory().selectedSlot = 0;
                             p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.SubtitleS2CPacket(Text.literal("Round " + finalRound).formatted(Formatting.GOLD)));
                             p.playSound(net.minecraft.sound.SoundEvents.BLOCK_NOTE_BLOCK_HARP.value(), 1f, 1.5f);
                        }
                    });
                    
                    // Wait
                    Thread.sleep((long)(timeToStand * 1000));
                    
                    // 3. Remove Floor
                    world.getServer().execute(() -> {
                         int radius = 10;
                         for(int x = -radius; x<=radius; x++) {
                             for(int z = -radius; z<=radius; z++) {
                                 BlockPos p = arenaCenter.add(x, 0, z);
                                 if (!world.getBlockState(p).isOf(targetBlock)) {
                                     world.setBlockState(p, Blocks.AIR.getDefaultState());
                                 }
                             }
                         }
                         // Sound
                         participants.forEach(p -> p.playSound(net.minecraft.sound.SoundEvents.BLOCK_GLASS_BREAK, 1f, 1f));
                    });
                    
                    Thread.sleep(3000); // Wait for fallers
                    
                    // 4. Checking Eliminations
                    world.getServer().execute(() -> {
                         for(ServerPlayerEntity p : participants) {
                             if (p.getY() < arenaCenter.getY() - 10) {
                                 if (!p.isSpectator()) {
                                     p.changeGameMode(GameMode.SPECTATOR);
                                     p.sendMessage(Text.literal("¡Eliminado!").formatted(Formatting.RED), true);
                                 }
                             }
                         }
                         // Restore Floor
                         generateFloor(world);
                    });
                    
                    // Prepare Next Round
                    round++;
                    timeToStand = Math.max(1.5f, timeToStand - 0.3f); // Speed up
                    
                    long alive = participants.stream().filter(p -> !p.isSpectator() && !p.isDisconnected()).count();
                    if (alive <= 0 || (alive == 1 && participants.size() > 1)) {
                         active.set(false);
                         ServerPlayerEntity winner = participants.stream().filter(p -> !p.isSpectator() && !p.isDisconnected()).findFirst().orElse(null);
                         endGame(winner);
                         return; // Break
                    }
                    
                } catch (Exception e) {}
            }
        }).start();
    }
    
    private static Formatting getColorFormat(Block b) {
        if (b == Blocks.RED_TERRACOTTA) return Formatting.RED;
        if (b == Blocks.BLUE_TERRACOTTA) return Formatting.BLUE;
        if (b == Blocks.LIME_TERRACOTTA) return Formatting.GREEN;
        if (b == Blocks.YELLOW_TERRACOTTA) return Formatting.YELLOW;
        if (b == Blocks.PURPLE_TERRACOTTA) return Formatting.DARK_PURPLE;
        if (b == Blocks.MAGENTA_TERRACOTTA) return Formatting.LIGHT_PURPLE;
        if (b == Blocks.PINK_TERRACOTTA) return Formatting.LIGHT_PURPLE;
        if (b == Blocks.CYAN_TERRACOTTA) return Formatting.AQUA;
        if (b == Blocks.ORANGE_TERRACOTTA) return Formatting.GOLD;
        return Formatting.WHITE;
    }

    public static void stop() {
        if (active.get()) {
            active.set(false);
            endGame(null);
        }
    }

    private static void endGame(ServerPlayerEntity winner) {
        if (winner != null) {
            winner.getServer().getPlayerManager().broadcast(Text.literal("🏆 GANADOR BLOCK PARTY: " + winner.getName().getString()).formatted(Formatting.GOLD, Formatting.BOLD), false);
        }
        // Cleanup
        ServerWorld world = (ServerWorld) participants.get(0).getWorld();
        com.ldgd2.masterbridge.music.MidiMusicSystem.getInstance(world.getServer()).stopWithFade(40);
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
            ArenaArchitect.clearArena(world, arenaCenter, 25);
        });
    }
    
    public static void init() {}
}
