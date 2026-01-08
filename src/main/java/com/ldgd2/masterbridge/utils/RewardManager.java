package com.ldgd2.masterbridge.utils;

import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

import java.util.Random;

public class RewardManager {

    private static final Random random = new Random();

    public static void generateRewardRoom(ServerWorld world, ServerPlayerEntity player) {
        // Create a platform at fixed high Y or relative? High Y is safer.
        BlockPos center = player.getBlockPos().add(0, 50, 0);
        if (center.getY() > 300) center = new BlockPos(center.getX(), 300, center.getZ());
        
        // 1. Build Platform (Glass 5x5)
        for(int x=-2; x<=2; x++) {
            for(int z=-2; z<=2; z++) {
                world.setBlockState(center.add(x, -1, z), Blocks.GLASS.getDefaultState());
            }
        }
        
        // 2. Spawn Reward Chest
        BlockPos chestPos = center;
        world.setBlockState(chestPos, Blocks.CHEST.getDefaultState());
        
        // 3. Fill Chest
        if (world.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
            fillChestWithLoot(chest);
        }

        // 4. Teleport Player
        player.teleport(world, center.getX() + 0.5, center.getY(), center.getZ() + 0.5, 0, 0);
        player.sendMessage(Text.literal("¡BIENVENIDO A LA SALA DEL TESORO!").formatted(Formatting.GOLD, Formatting.BOLD), false);
    }
    
    // Support for multiple winners (Spread them out)
    public static void generateRewardsForGroup(ServerWorld world, java.util.List<ServerPlayerEntity> winners) {
        BlockPos center = winners.get(0).getBlockPos().add(0, 50, 0);
        if (center.getY() > 300) center = new BlockPos(center.getX(), 300, center.getZ());

        // Build larger platform
        int size = winners.size() * 2 + 2;
        for(int x=-size; x<=size; x++) {
            for(int z=-size; z<=size; z++) {
                 world.setBlockState(center.add(x, -1, z), Blocks.QUARTZ_BLOCK.getDefaultState());
            }
        }
        
        // Individual Chests
        int i = 0;
        for (ServerPlayerEntity p : winners) {
             BlockPos pPos = center.add((i - winners.size()/2)*3, 0, 0);
             BlockPos chestPos = pPos.add(0, 0, -2);
             
             world.setBlockState(chestPos, Blocks.CHEST.getDefaultState());
             if (world.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
                 fillChestWithLoot(chest);
             }
             
             p.teleport(world, pPos.getX()+0.5, pPos.getY(), pPos.getZ()+0.5, 0, 0);
             p.sendMessage(Text.literal("¡Tu recompensa te espera!").formatted(Formatting.GREEN), false);
             i++;
        }
    }

    private static void fillChestWithLoot(ChestBlockEntity chest) {
        // Slot 12, 13, 14 (Center rows)
        
        // 1. OP Item (One slot) - 10% God, 90% High
        ItemStack opItem = (random.nextDouble() < 0.10) ? getGodTierItem() : getHighTierItem();
        chest.setStack(11, opItem);
        
        // 2. Rare Item (One slot)
        chest.setStack(13, getRareItem());
        
        // 3. Common Items (Two slots)
        chest.setStack(15, getCommonItem());
        chest.setStack(4, getCommonItem()); // Random slot
    }

    private static ItemStack getGodTierItem() {
        ItemStack[] items = {
            new ItemStack(Items.NETHERITE_SWORD),
            new ItemStack(Items.NETHERITE_CHESTPLATE),
            new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 3),
            new ItemStack(Items.TOTEM_OF_UNDYING),
            new ItemStack(Items.BEACON)
        };
        return items[random.nextInt(items.length)];
    }

    private static ItemStack getHighTierItem() {
         ItemStack[] items = {
            new ItemStack(Items.DIAMOND_SWORD),
            new ItemStack(Items.DIAMOND_CHESTPLATE),
            new ItemStack(Items.GOLDEN_APPLE, 5),
            new ItemStack(Items.TRIDENT),
            new ItemStack(Items.NETHERITE_INGOT)
        };
        return items[random.nextInt(items.length)];
    }

    private static ItemStack getRareItem() {
         ItemStack[] items = {
            new ItemStack(Items.DIAMOND, 3),
            new ItemStack(Items.EMERALD_BLOCK),
            new ItemStack(Items.EXPERIENCE_BOTTLE, 16),
            new ItemStack(Items.ANVIL),
            new ItemStack(Items.ENDER_PEARL, 8)
        };
        return items[random.nextInt(items.length)];
    }

    private static ItemStack getCommonItem() {
         ItemStack[] items = {
            new ItemStack(Items.COOKED_BEEF, 16),
            new ItemStack(Items.GOLDEN_CARROT, 8),
            new ItemStack(Items.IRON_INGOT, 8),
            new ItemStack(Items.ARROW, 32),
            new ItemStack(Items.OAK_LOG, 32)
        };
        return items[random.nextInt(items.length)];
    }
}
