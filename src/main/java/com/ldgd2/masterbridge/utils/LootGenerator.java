package com.ldgd2.masterbridge.utils;

import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class LootGenerator {

    private static final Random random = new Random();

    public enum Tier {
        TIER_1, // Iron / Chain
        TIER_2, // Diamond
        TIER_3, // Netherite / Enchanted
        OP      // God items
    }

    public static List<ItemStack> getCombatGear(Tier tier, ServerWorld world) {
        List<ItemStack> gear = new ArrayList<>();
        RegistryWrapper.Impl<net.minecraft.enchantment.Enchantment> enchantmentRegistry = world.getRegistryManager().getWrapperOrThrow(RegistryKeys.ENCHANTMENT);

        switch (tier) {
            case TIER_1 -> {
                gear.add(new ItemStack(Items.IRON_SWORD));
                gear.add(new ItemStack(Items.IRON_HELMET));
                gear.add(new ItemStack(Items.IRON_CHESTPLATE));
                gear.add(new ItemStack(Items.IRON_LEGGINGS));
                gear.add(new ItemStack(Items.IRON_BOOTS));
                gear.add(new ItemStack(Items.SHIELD));
                gear.add(new ItemStack(Items.COOKED_BEEF, 16));
                gear.add(new ItemStack(Items.BOW));
                gear.add(new ItemStack(Items.ARROW, 32));
            }
            case TIER_2 -> {
                gear.add(new ItemStack(Items.DIAMOND_SWORD));
                gear.add(new ItemStack(Items.DIAMOND_HELMET));
                gear.add(new ItemStack(Items.DIAMOND_CHESTPLATE));
                gear.add(new ItemStack(Items.DIAMOND_LEGGINGS));
                gear.add(new ItemStack(Items.DIAMOND_BOOTS));
                gear.add(new ItemStack(Items.SHIELD));
                gear.add(new ItemStack(Items.GOLDEN_APPLE, 5));
                gear.add(new ItemStack(Items.COOKED_BEEF, 32));
            }
            case TIER_3 -> {
                ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
                // Simple enchant logic (requires registry access in 1.21, simplifying for now or omitting)
                // sword.addEnchantment(...); 
                gear.add(sword);
                gear.add(new ItemStack(Items.NETHERITE_HELMET));
                gear.add(new ItemStack(Items.NETHERITE_CHESTPLATE));
                gear.add(new ItemStack(Items.NETHERITE_LEGGINGS));
                gear.add(new ItemStack(Items.NETHERITE_BOOTS));
                gear.add(new ItemStack(Items.GOLDEN_APPLE, 16));
                gear.add(new ItemStack(Items.TOTEM_OF_UNDYING));
            }
        }
        return gear;
    }
}
