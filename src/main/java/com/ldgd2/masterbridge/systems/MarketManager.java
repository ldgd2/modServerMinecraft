package com.ldgd2.masterbridge.systems;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.WanderingTraderEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;

import java.util.*;

public class MarketManager {

    private static final Random random = new Random();
    private static long nextEventTime = -1;
    private static final List<Item> HOT_ITEMS = new ArrayList<>();
    // Cooldown in ticks (e.g., 3 Minecraft days = 72000 ticks)
    private static final int EVENT_INTERVAL = 72000; 

    public static void init(MinecraftServer server) {
        // Simple tick counter for basic scheduling
        // In a real usage, we should save/load this from NBT or JSON
        
        ServerTickEvents.END_SERVER_TICK.register(s -> {
            if (nextEventTime == -1) {
                scheduleNextEvent(s.getOverworld().getTime());
            }
            
            long currentTime = s.getOverworld().getTime();
            
            // Forecast Announcements (1 day before)
            if (nextEventTime - currentTime == 24000) {
                 broadcastForecast(s);
            }
            
            // Trigger Event
            if (currentTime >= nextEventTime) {
                triggerMarketEvent(s);
                scheduleNextEvent(currentTime);
            }
        });
    }

    private static void scheduleNextEvent(long currentTime) {
        // Randomly add 0-2 days variance
        nextEventTime = currentTime + EVENT_INTERVAL + (random.nextInt(48000)); 
        generateHotItems();
        System.out.println("[MarketManager] Next event scheduled for tick: " + nextEventTime);
    }
    
    private static void generateHotItems() {
        HOT_ITEMS.clear();
        // Common items that players might have tons of
        List<Item> pool = Arrays.asList(Items.DIRT, Items.COBBLESTONE, Items.GRAVEL, Items.ROTTEN_FLESH, Items.WHEAT_SEEDS, Items.ANDESITE, Items.DIORITE, Items.GRANITE, Items.OAK_LOG, Items.COAL);
        
        int count = 3 + random.nextInt(3); // 3 to 5 items
        for(int i=0; i<count; i++) {
            Item item = pool.get(random.nextInt(pool.size()));
            if (!HOT_ITEMS.contains(item)) HOT_ITEMS.add(item);
        }
    }

    private static void broadcastForecast(MinecraftServer server) {
        if (HOT_ITEMS.isEmpty()) generateHotItems();
        String itemNames = HOT_ITEMS.get(0).getName().getString(); // Just mention one for rumor
        server.getPlayerManager().broadcast(Text.literal("📉 [MECADO] Rumor: Se espera que el valor de " + itemNames + " suba drásticamente pronto...").formatted(Formatting.AQUA, Formatting.ITALIC), false);
    }

    public static void triggerMarketEvent(MinecraftServer server) {
        server.getPlayerManager().broadcast(Text.literal("💰 ¡EL MERCADO NEGRO ESTÁ ABIERTO! 💰").formatted(Formatting.GOLD, Formatting.BOLD), false);
        server.getPlayerManager().broadcast(Text.literal("Un comerciante misterioso busca materiales comunes...").formatted(Formatting.YELLOW), false);

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            spawnTraderNear(player);
        }
    }

    private static void spawnTraderNear(ServerPlayerEntity player) {
        WanderingTraderEntity trader = EntityType.WANDERING_TRADER.create(player.getServerWorld());
        if (trader != null) {
            trader.refreshPositionAndAngles(player.getX() + 2, player.getY(), player.getZ() + 2, 0, 0);
            trader.setCustomName(Text.literal("Comerciante del Mercado Negro").formatted(Formatting.DARK_PURPLE));
            trader.setCustomNameVisible(true);
            
            // Generate Custom Trades
            TradeOfferList offers = new TradeOfferList();
            
            // 1. BUYS (Hot Items -> Emeralds)
            for (Item item : HOT_ITEMS) {
                // Determine Tier/Price dynamically or fixed
                int amount = 64;
                int emeralds = 1;
                
                if (item == Items.OAK_LOG || item == Items.COAL) { amount = 32; emeralds = 3; }
                
                offers.add(new TradeOffer(
                    new net.minecraft.village.TradedItem(item, amount),
                    new ItemStack(Items.EMERALD, emeralds),
                    10, 5, 0.05f
                ));
            }
            
            // 2. SELLS (Emeralds -> OP Items)
            offers.add(new TradeOffer(new net.minecraft.village.TradedItem(Items.EMERALD, 15), new ItemStack(Items.DIAMOND_CHESTPLATE), 3, 10, 0.05f));
            offers.add(new TradeOffer(new net.minecraft.village.TradedItem(Items.EMERALD, 32), new ItemStack(Items.ENCHANTED_GOLDEN_APPLE), 3, 10, 0.05f));
            
            // trader.setOffers(offers); // setOffers is generic field not setter?
            // trader.offers = offers; // Accessor?
            // Usually we do:
            // trader.getOffers().addAll(offers);
            // But we want to REPLACE.
            // trader.getOffers().clear(); trader.getOffers().addAll(offers);
            // Check if getOffers() returns null or creates new. It likely creates new if null.
            // But wait, WanderingTraderEntity might not expose setter.
            // AbstractMerchantEntity has `getOffers()`.
            // Let's try reflection-less approach:
            
            net.minecraft.village.TradeOfferList merchantOffers = trader.getOffers();
            if (merchantOffers != null) {
                merchantOffers.clear();
                merchantOffers.addAll(offers);
            }
            
            player.getServerWorld().spawnEntity(trader);
            
            // Despawn logic (simple thread or rely on vanilla despawn if persistent is false)
            // But wadering traders naturally despawn. Let's force it after 3 mins.
            new Thread(() -> {
                try { Thread.sleep(180000); } catch (InterruptedException e) {}
                if (!trader.isRemoved()) trader.discard();
            }).start();
        }
    }

    public static String getStatusInfo(long worldTime) {
        long ticksLeft = nextEventTime - worldTime;
        long minutesLeft = ticksLeft / 1200; // 20 ticks * 60 sec
        if (ticksLeft < 0) return "¡Evento Activo ahora mismo!";
        return "Próximo mercado en aprox. " + minutesLeft + " minutos reales.";
    }
}
