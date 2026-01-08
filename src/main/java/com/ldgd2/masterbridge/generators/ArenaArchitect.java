package com.ldgd2.masterbridge.generators;

import com.ldgd2.masterbridge.utils.LootGenerator;
import com.ldgd2.masterbridge.utils.LootGenerator.Tier;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.Random;

public class ArenaArchitect {

    public enum ArenaTheme {
        VOID(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRYING_OBSIDIAN, Blocks.BARRIER, Blocks.SOUL_LANTERN),
        HEAVEN(Blocks.QUARTZ_BRICKS, Blocks.GOLD_BLOCK, Blocks.WHITE_STAINED_GLASS, Blocks.SHROOMLIGHT),
        HELL(Blocks.NETHER_BRICKS, Blocks.RED_NETHER_BRICKS, Blocks.RED_STAINED_GLASS, Blocks.GLOWSTONE),
        ICE(Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.SEA_LANTERN),
        OCEAN(Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE, Blocks.CYAN_STAINED_GLASS, Blocks.SEA_LANTERN);

        final BlockState floor, accent, wall, light;

        ArenaTheme(Block f, Block a, Block w, Block l) {
            this.floor = f.getDefaultState();
            this.accent = a.getDefaultState();
            this.wall = w.getDefaultState();
            this.light = l.getDefaultState();
        }
    }

    public static void buildEpicArena(ServerWorld world, BlockPos center, int radius) {
        // 1. Limpiar Área
        clearArena(world, center, radius + 5);

        // 2. Elegir Tema
        ArenaTheme theme = ArenaTheme.values()[new Random().nextInt(ArenaTheme.values().length)];

        // 3. Suelo Base (Círculo)
        fillCircle(world, center.down(), radius, theme.floor);

        // 4. Paredes Altas (Obsidian/Barrier + Theme)
        for (int y = 0; y < 10; y++) {
            // Pared física para evitar salir
            drawCircle(world, center.up(y), radius, (y < 3) ? theme.wall : Blocks.BARRIER.getDefaultState()); 
            
            // Anillo decorativo
            if (y == 5) {
                drawCircle(world, center.up(y), radius, theme.light);
            }
        }

        // 5. Gradas para Espectadores (Anillo superior exterior)
        int standRadius = radius + 3;
        int standY = 12; 
        // Plataforma anillo
        fillRing(world, center.up(standY), radius + 1, standRadius, theme.floor);
        // Barandilla
        drawCircle(world, center.up(standY + 1), radius + 1, Blocks.TINTED_GLASS.getDefaultState());
        drawCircle(world, center.up(standY + 1), standRadius, Blocks.TINTED_GLASS.getDefaultState());

        // 6. Decoración Interior
        // Pilares aleatorios
        for (int i = 0; i < 4; i++) {
            double angle = i * Math.PI / 2 + (Math.PI / 4);
            int dist = radius / 2;
            int px = center.getX() + (int)(dist * Math.cos(angle));
            int pz = center.getZ() + (int)(dist * Math.sin(angle));
            BlockPos pillarPos = new BlockPos(px, center.getY(), pz);
            
            world.setBlockState(pillarPos, theme.accent);
            world.setBlockState(pillarPos.up(), theme.light);
        }
    }

    // Método legacy para compatibilidad
    public static void buildRandomArena(ServerWorld world, BlockPos center, int radius) {
        buildEpicArena(world, center, radius);
    }

    public static void spawnLootChest(ServerWorld world, BlockPos pos) {
        world.setBlockState(pos, Blocks.CHEST.getDefaultState());
        BlockEntity be = world.getBlockEntity(pos);
        if (be instanceof net.minecraft.block.entity.LootableContainerBlockEntity container) {
            java.util.List<net.minecraft.item.ItemStack> gear = LootGenerator.getCombatGear(Tier.TIER_1, world);
            for(int i=0; i<gear.size() && i<container.size(); i++) container.setStack(i, gear.get(i));
        }
    }

    public static void spawnSuppliesChest(ServerWorld world, BlockPos pos) {
        world.setBlockState(pos, Blocks.CHEST.getDefaultState());
        BlockEntity be = world.getBlockEntity(pos);
        if (be instanceof net.minecraft.block.entity.LootableContainerBlockEntity container) {
             // Fill with generic supplies (Food, Iron Armor, Potions)
             // We can use LootGenerator or manual here.
             // Let's rely on LootGenerator.fillPvPChest for now but maybe less overpowered?
             // User said: "armaduras, herramientas, pociones, comida... es aleatorio"
             java.util.List<net.minecraft.item.ItemStack> gear = LootGenerator.getCombatGear(Tier.TIER_2, world);
             for(int i=0; i<gear.size() && i<container.size(); i++) container.setStack(i, gear.get(i));
        }
    }

    public static void buildSuppliesRoom(ServerWorld world, BlockPos center) {
        // 5x5 room
        int radius = 3;
        // Floor & Ceiling
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                world.setBlockState(center.add(x, 0, z), Blocks.POLISHED_ANDESITE.getDefaultState());
                world.setBlockState(center.add(x, 4, z), Blocks.SEA_LANTERN.getDefaultState());
            }
        }
        // Walls
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                if (Math.abs(x) == radius || Math.abs(z) == radius) {
                    for (int y = 1; y < 4; y++) {
                         world.setBlockState(center.add(x, y, z), Blocks.QUARTZ_PILLAR.getDefaultState());
                    }
                } else {
                     // Air inside
                    for (int y = 1; y < 4; y++) {
                         world.setBlockState(center.add(x, y, z), Blocks.AIR.getDefaultState());
                    }
                }
            }
        }
        
        // Green Block (Trigger) at Center + 1 (just step on it?) No, floor center.
        world.setBlockState(center.add(0, 0, 0), Blocks.LIME_CONCRETE.getDefaultState());
        
        // Chests
        spawnSuppliesChest(world, center.add(2, 1, 0));
        spawnSuppliesChest(world, center.add(-2, 1, 0));
    }
    
    public static void clearArena(ServerWorld world, BlockPos center, int radius) {
         // Borrar cilindro hacia arriba, incluyendo gradas (radius + 5)
         int effectiveRadius = radius + 5;
         for (int x = -effectiveRadius; x <= effectiveRadius; x++) {
            for (int z = -effectiveRadius; z <= effectiveRadius; z++) {
                if (x*x + z*z <= effectiveRadius*effectiveRadius) {
                    for (int y = -5; y < 30; y++) {
                        world.setBlockState(center.add(x, y, z), Blocks.AIR.getDefaultState());
                    }
                }
            }
        }
    }

    private static void fillCircle(ServerWorld world, BlockPos center, int radius, BlockState state) {
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                if (x*x + z*z <= radius*radius) {
                     world.setBlockState(center.add(x, 0, z), state);
                }
            }
        }
    }

    private static void fillRing(ServerWorld world, BlockPos center, int innerRadius, int outerRadius, BlockState state) {
        for (int x = -outerRadius; x <= outerRadius; x++) {
            for (int z = -outerRadius; z <= outerRadius; z++) {
                double distSq = x*x + z*z;
                if (distSq <= outerRadius*outerRadius && distSq >= innerRadius*innerRadius) {
                     world.setBlockState(center.add(x, 0, z), state);
                }
            }
        }
    }

    private static void drawCircle(ServerWorld world, BlockPos center, int radius, BlockState state) {
         for (int i = 0; i < 360; i++) {
            double rad = Math.toRadians(i);
            int x = (int) (Math.cos(rad) * radius);
            int z = (int) (Math.sin(rad) * radius);
            world.setBlockState(center.add(x, 0, z), state);
         }
    }
}