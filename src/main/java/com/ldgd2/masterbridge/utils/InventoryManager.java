package com.ldgd2.masterbridge.utils;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.collection.DefaultedList;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class InventoryManager {

    private static final Map<UUID, Map<String, DefaultedList<ItemStack>>> savedInventories = new HashMap<>();

    public static void saveAndClearInventory(ServerPlayerEntity player) {
        UUID uuid = player.getUuid();
        Map<String, DefaultedList<ItemStack>> playerData = new HashMap<>();

        // 1. Clona y guarda el inventario principal
        DefaultedList<ItemStack> main = DefaultedList.ofSize(player.getInventory().main.size(), ItemStack.EMPTY);
        for (int i = 0; i < player.getInventory().main.size(); i++) {
            main.set(i, player.getInventory().main.get(i).copy());
        }
        playerData.put("main", main);

        // 2. Clona y guarda armadura
        DefaultedList<ItemStack> armor = DefaultedList.ofSize(player.getInventory().armor.size(), ItemStack.EMPTY);
        for (int i = 0; i < player.getInventory().armor.size(); i++) {
            armor.set(i, player.getInventory().armor.get(i).copy());
        }
        playerData.put("armor", armor);

        // 3. Clona y guarda offhand
        DefaultedList<ItemStack> offhand = DefaultedList.ofSize(player.getInventory().offHand.size(), ItemStack.EMPTY);
        for (int i = 0; i < player.getInventory().offHand.size(); i++) {
            offhand.set(i, player.getInventory().offHand.get(i).copy());
        }
        playerData.put("offhand", offhand);

        savedInventories.put(uuid, playerData);

        // 4. Limpiar Inventario
        player.getInventory().clear();
    }

    public static void restoreInventory(ServerPlayerEntity player) {
        UUID uuid = player.getUuid();
        if (!savedInventories.containsKey(uuid)) return;

        Map<String, DefaultedList<ItemStack>> data = savedInventories.get(uuid);
        
        // Limpiar lo que tenga ahora (loot de pvp)
        player.getInventory().clear();

        // Restaurar Main
        DefaultedList<ItemStack> main = data.get("main");
        for (int i = 0; i < main.size(); i++) {
            player.getInventory().main.set(i, main.get(i).copy());
        }

        // Restaurar Armor
        DefaultedList<ItemStack> armor = data.get("armor");
        for (int i = 0; i < armor.size(); i++) {
            player.getInventory().armor.set(i, armor.get(i).copy());
        }

        // Restaurar Offhand
        DefaultedList<ItemStack> offhand = data.get("offhand");
        for (int i = 0; i < offhand.size(); i++) {
            player.getInventory().offHand.set(i, offhand.get(i).copy());
        }
        
        // Sincronizar cambios con cliente
        player.playerScreenHandler.sendContentUpdates();

        // Borrar guardado
        savedInventories.remove(uuid);
    }
}
