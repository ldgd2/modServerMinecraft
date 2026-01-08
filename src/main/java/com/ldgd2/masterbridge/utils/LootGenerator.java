package com.ldgd2.masterbridge.utils;

import java.util.Random;

import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;

public class LootGenerator {

    private static final Random random = new Random();

    public static void fillPvPChest(Inventory chestInventory, ServerWorld world) {
        chestInventory.clear();
        
        // Cantidad de items aleatorios (3 a 8)
        int itemCount = 3 + random.nextInt(6);
        
        for (int i = 0; i < itemCount; i++) {
            int slot = random.nextInt(chestInventory.size());
            // Evitar sobrescribir si es posible, aunque da igual si sobrescribe
            chestInventory.setStack(slot, getRandomPvPItem(world));
        }
    }

    private static ItemStack getRandomPvPItem(ServerWorld world) {
        int roll = random.nextInt(100);

        // 1. ARMADURAS (30%)
        if (roll < 30) {
            return getRandomArmor();
        } 
        // 2. ARMAS (25%)
        else if (roll < 55) {
            return getRandomWeapon();
        }
        // 3. CONSUMIBLES (30%)
        else if (roll < 85) {
            return getRandomConsumable(world);
        }
        // 4. BLOQUES/VARIOS (15%)
        else {
            return getRandomUtility();
        }
    }

    private static ItemStack getRandomArmor() {
        ItemStack[] armors = {
            new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE),
            new ItemStack(Items.DIAMOND_BOOTS), new ItemStack(Items.GOLDEN_LEGGINGS),
            new ItemStack(Items.CHAINMAIL_CHESTPLATE), new ItemStack(Items.NETHERITE_HELMET), // Raro
            new ItemStack(Items.LEATHER_BOOTS)
        };
        return armors[random.nextInt(armors.length)];
    }

    private static ItemStack getRandomWeapon() {
        ItemStack[] weapons = {
            new ItemStack(Items.IRON_SWORD), new ItemStack(Items.STONE_AXE),
            new ItemStack(Items.BOW), new ItemStack(Items.CROSSBOW),
            new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.WOODEN_SWORD),
            new ItemStack(Items.TRIDENT), new ItemStack(Items.SHIELD) 
        };
        ItemStack weapon = weapons[random.nextInt(weapons.length)];
        
        // Munición si es arco
        if (weapon.getItem() == Items.BOW || weapon.getItem() == Items.CROSSBOW) {
            // Nota: Este método devuelve solo 1 item, así que la flecha tendría que salir en otro slot
            // O podríamos devolver el arco aquí y confiar en que el jugador tenga suerte y encuentre flechas
            // Para simplificar, devolvemos el arma tal cual.
        }
        return weapon;
    }

    private static ItemStack getRandomConsumable(ServerWorld world) {
        int r = random.nextInt(10);
        if (r < 3) return new ItemStack(Items.COOKED_BEEF, 1 + random.nextInt(3));
        if (r < 6) return new ItemStack(Items.GOLDEN_APPLE, 1);
        if (r < 8) {
             // Pociones
             ItemStack potion = new ItemStack(Items.SPLASH_POTION);
             // Simplificado, crear pociones correctamente es complejo en 1.21 con DataComponents
             // Usaremos items simples por ahora para evitar errores de compilación complejos
             return new ItemStack(Items.EXPERIENCE_BOTTLE, 2); 
        }
        return new ItemStack(Items.ENDER_PEARL, 1);
    }

    private static ItemStack getRandomUtility() { // "Cosas pedorras" o bloques
        ItemStack[] utils = {
            new ItemStack(Items.COBBLESTONE, 16),
            new ItemStack(Items.OAK_PLANKS, 16),
            new ItemStack(Items.WATER_BUCKET),
            new ItemStack(Items.LAVA_BUCKET),
            new ItemStack(Items.COBWEB, 2),
            new ItemStack(Items.TNT, 1)
        };
        return utils[random.nextInt(utils.length)];
    }
}
