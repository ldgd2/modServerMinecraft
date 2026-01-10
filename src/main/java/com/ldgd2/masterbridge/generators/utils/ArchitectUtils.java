package com.ldgd2.masterbridge.generators.utils;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.Random;

public class ArchitectUtils {

    private static final Random random = new Random();

    public static void fillCircle(ServerWorld world, BlockPos center, int radius, BlockState state) {
        int rSq = radius * radius;
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                if (x * x + z * z <= rSq) {
                    world.setBlockState(center.add(x, 0, z), state);
                }
            }
        }
    }

    public static void drawCircle(ServerWorld world, BlockPos center, int radius, BlockState state) {
        int rSq = radius * radius;
        int innerRsQ = (radius - 1) * (radius - 1);
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                int dist = x * x + z * z;
                if (dist <= rSq && dist > innerRsQ) {
                    world.setBlockState(center.add(x, 0, z), state);
                }
            }
        }
    }
    
    public static void fillCylinder(ServerWorld world, BlockPos baseCenter, int radius, int height, BlockState state) {
        for(int y=0; y<height; y++) {
            fillCircle(world, baseCenter.up(y), radius, state);
        }
    }
    
    public static void drawCylinderWalls(ServerWorld world, BlockPos baseCenter, int radius, int height, BlockState state) {
        for(int y=0; y<height; y++) {
            drawCircle(world, baseCenter.up(y), radius, state);
        }
    }

    public static void fillCube(ServerWorld world, BlockPos min, BlockPos max, BlockState state) {
        BlockPos.iterate(min, max).forEach(pos -> world.setBlockState(pos, state));
    }

    // Advanced Shapes

    public static void buildDome(ServerWorld world, BlockPos center, int radius, BlockState state) {
        int rSq = radius * radius;
        for (int x = -radius; x <= radius; x++) {
            for (int y = 0; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x * x + y * y + z * z <= rSq && x * x + y * y + z * z >= (radius - 1) * (radius - 1)) {
                        world.setBlockState(center.up(y).add(x, 0, z), state);
                    }
                }
            }
        }
    }

    // Degradation/Ruins logic
    public static void degradeSurface(ServerWorld world, BlockPos center, int radius, float chance) {
        int rSq = radius * radius;
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                if (x * x + z * z <= rSq) {
                    if (random.nextFloat() < chance) {
                        BlockPos pos = center.add(x, 0, z);
                        if (!world.getBlockState(pos).isAir()) {
                            if (random.nextBoolean()) {
                                world.setBlockState(pos, Blocks.AIR.getDefaultState()); // Hole
                            } else {
                                world.setBlockState(pos, Blocks.COBBLESTONE_SLAB.getDefaultState()); // Crack/Rubble
                            }
                        }
                    }
                }
            }
        }
    }

    public static void replaceBlock(ServerWorld world, BlockPos center, int radius, Block target, Block replacement, float chance) {
        int rSq = radius * radius;
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                 if (x*x + z*z <= rSq) {
                     BlockPos pos = center.add(x,0,z);
                     if (world.getBlockState(pos).getBlock() == target && random.nextFloat() < chance) {
                         world.setBlockState(pos, replacement.getDefaultState());
                     }
                 }
            }
        }
    }

    // New Advanced Shapes for Themes

    public static void generateSphere(ServerWorld world, BlockPos center, int radius, BlockState state) {
        int rSq = radius * radius;
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x * x + y * y + z * z <= rSq) {
                        world.setBlockState(center.add(x, y, z), state);
                    }
                }
            }
        }
    }

    public static void generateSpike(ServerWorld world, BlockPos base, int height, BlockState material) {
        for (int y = 0; y < height; y++) {
            int currentRadius = Math.max(1, (height - y) / 3);
            fillCircle(world, base.up(y), currentRadius, material);
        }
        // Tip
        world.setBlockState(base.up(height), material);
    }

    public static void generateSunkenRing(ServerWorld world, BlockPos center, int outerRadius, BlockState borderMaterial) {
        int levels = 5;
        for (int i = 0; i < levels; i++) {
            int currentRadius = outerRadius - (i * 2);
            if (currentRadius <= 0) break;
            
            // Draw ring floor at decreasing height
            int yOffset = -i;
            drawCircle(world, center.add(0, yOffset, 0), currentRadius, borderMaterial);
            
            // Fill below to avoid floating rings
             for (int x = -currentRadius; x <= currentRadius; x++) {
                for (int z = -currentRadius; z <= currentRadius; z++) {
                    if (x*x + z*z <= currentRadius*currentRadius && x*x + z*z > (currentRadius-1)*(currentRadius-1)) {
                         for(int yDown = 1; yDown < 5; yDown++) {
                             world.setBlockState(center.add(x, yOffset - yDown, z), borderMaterial);
                         }
                    }
                }
            }
        }
    }
}
