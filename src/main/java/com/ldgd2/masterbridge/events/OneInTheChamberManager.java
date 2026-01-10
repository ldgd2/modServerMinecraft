package com.ldgd2.masterbridge.events;

import com.ldgd2.masterbridge.utils.InventoryManager;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.entity.damage.DamageSource;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public class OneInTheChamberManager {

    private static final AtomicBoolean active = new AtomicBoolean(false);
    private static final List<ServerPlayerEntity> participants = new ArrayList<>();
    private static final Map<ServerPlayerEntity, Integer> lives = new HashMap<>();

    public static void startEvent(ServerPlayerEntity host, List<ServerPlayerEntity> players) {
        if (active.get()) return;
        active.set(true);
        participants.clear();
        participants.addAll(players);
        lives.clear();
        
        for(ServerPlayerEntity p : players) lives.put(p, 3);
        
        ServerWorld world = (ServerWorld) host.getWorld();
        
        world.getServer().execute(() -> {
            for (ServerPlayerEntity p : players) {
                setupPlayer(p);
            }
            // Cinematic -> Start
            com.ldgd2.masterbridge.cinematic.CinematicScenes.playChamberIntro(host, players, () -> {
                 host.getServer().getPlayerManager().broadcast(Text.literal("¡FUEGO A DISCRECIÓN!").formatted(Formatting.RED, Formatting.BOLD), false);
            });
        });
        
        host.sendMessage(Text.literal("¡Evento iniciado!").formatted(Formatting.GREEN), false);
    }
    
    private static void setupPlayer(ServerPlayerEntity p) {
        p.changeGameMode(GameMode.ADVENTURE);
        p.getInventory().clear();
        p.clearStatusEffects();
        
        p.getInventory().main.set(0, new ItemStack(Items.WOODEN_SWORD));
        p.getInventory().main.set(1, new ItemStack(Items.BOW));
        p.getInventory().main.set(8, new ItemStack(Items.ARROW)); // 1 Arrow
        
        p.setHealth(20f);
        p.getHungerManager().setFoodLevel(20);
    }

    public static void handleKill(ServerPlayerEntity killer, ServerPlayerEntity victim) {
        if (!active.get() || !participants.contains(killer) || !participants.contains(victim)) return;
        
        // Killer logic: +1 Arrow
        killer.getInventory().insertStack(new ItemStack(Items.ARROW));
        killer.playSound(net.minecraft.sound.SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
        killer.sendMessage(Text.literal("+1 Flecha").formatted(Formatting.GREEN), true);
        
        // Victim logic: -1 Life
        int currentLives = lives.getOrDefault(victim, 0) - 1;
        lives.put(victim, currentLives);
        
        if (currentLives > 0) {
            victim.sendMessage(Text.literal("Te quedan " + currentLives + " vidas.").formatted(Formatting.RED), false);
            // Respawn logic handled by Minecraft usually, but we need to re-kit them on respawn.
            // We'll rely on PlayerRespawnEvent or manual tp.
        } else {
            victim.changeGameMode(GameMode.SPECTATOR);
            victim.sendMessage(Text.literal("Juego Terminado.").formatted(Formatting.DARK_RED, Formatting.BOLD), false);
            checkWin(killer.getServer());
        }
    }
    
    private static void checkWin(net.minecraft.server.MinecraftServer server) {
        List<ServerPlayerEntity> alive = new ArrayList<>();
        for (ServerPlayerEntity p : participants) {
            if (lives.getOrDefault(p, 0) > 0) alive.add(p);
        }
        
        if (alive.size() <= 1) {
            active.set(false);
            ServerPlayerEntity winner = alive.isEmpty() ? null : alive.get(0);
            if (winner != null) {
                server.getPlayerManager().broadcast(Text.literal("🏆 GANADOR OITC: " + winner.getName().getString()).formatted(Formatting.GOLD, Formatting.BOLD), false);
            }
            
            // Cleanup
            new Thread(() -> {
                try { Thread.sleep(3000); } catch (Exception e) {}
                server.execute(() -> {
                    for(ServerPlayerEntity p : participants) {
                        p.changeGameMode(GameMode.SURVIVAL);
                        p.getInventory().clear();
                        InventoryManager.restoreInventory(p);
                    }
                });
            }).start();
        }
    }

    // Call this from mixin or event handler when player takes damage
    public static boolean onDamage(ServerPlayerEntity victim, DamageSource source, float amount) {
        if (!active.get() || !participants.contains(victim)) return false;

        // Instant kill check
        // source.getSource() is likely the arrow or player
        // source.getAttacker() is the shooter/attacker
        
        if (amount > 0) {
            // Force 1000 damage for instant kill logic if it's PROJECTILE or maybe PLAYER_ATTACK (2 hits)
            // But user asked for "1 hit kill" (arrow) or "2 hits" (sword)
            
            if (source.isOf(net.minecraft.entity.damage.DamageTypes.ARROW)) {
                victim.setHealth(0); // INSTA KILL
                return true; // We handled it
            }
            
            // Sword 2 hits? Default damage is fine, swords do ~4 damage. 20 health = 5 hits.
            // Let's boost sword damage.
            if (source.isOf(net.minecraft.entity.damage.DamageTypes.PLAYER_ATTACK)) {
                 victim.damage(victim.getDamageSources().generic(), 10f); // Half health per hit
                 // Minecraft will handle the rest
            }
        }
        return false;
    }


    public static void init() {
        // Register Damage Event
        // Using ServerLivingEntityEvents.ALLOW_DAMAGE (Fabric API) or similar
        // Actually, AttackEntityCallback is for player attacks (left click), but we want projectile too.
        // Best match: ServerLivingEntityEvents.ALLOW_DAMAGE (Fabric)
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayerEntity victim) {
                if (onDamage(victim, source, amount)) {
                    // If true, we handled it (instant kill). Return true to allow? 
                    // Wait, if setHealth(0) is called, we don't need to block damage, just let it happen or return true.
                    return true;
                }
            }
            return true;
        });
        
        // Register Death Event to handle kills
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity victim && source.getAttacker() instanceof ServerPlayerEntity killer) {
                handleKill(killer, victim);
            }
        });
    }
}
