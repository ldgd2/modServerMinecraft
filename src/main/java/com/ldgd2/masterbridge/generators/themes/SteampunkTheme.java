package com.ldgd2.masterbridge.generators.themes;

import com.ldgd2.masterbridge.generators.utils.ArchitectUtils;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.Random;

public class SteampunkTheme implements StructureTheme {

    private static final Random random = new Random();

    @Override
    public void build(ServerWorld world, BlockPos center, int radius) {
        // 1. Industrial Floor
        ArchitectUtils.fillCircle(world, center.down(), radius, Blocks.POLISHED_ANDESITE.getDefaultState());
        ArchitectUtils.replaceBlock(world, center.down(), radius, Blocks.POLISHED_ANDESITE, Blocks.COBBLESTONE, 0.3f);
        ArchitectUtils.replaceBlock(world, center.down(), radius, Blocks.POLISHED_ANDESITE, Blocks.ANDESITE, 0.2f);

        // 2. Generate Structures
        int structureCount = 2 + random.nextInt(3);
        for (int i = 0; i < structureCount; i++) {
            double angle = random.nextDouble() * 2 * Math.PI;
            int dist = random.nextInt(radius - 10) + 5;
            int x = (int) (Math.cos(angle) * dist);
            int z = (int) (Math.sin(angle) * dist);
            BlockPos pos = center.add(x, 0, z);

            if (random.nextBoolean()) {
                buildGearTower(world, pos);
            } else {
                buildMagmaBoiler(world, pos);
            }
        }
        
        // 3. Central Feature - Massive Gear
        buildGearTower(world, center);
    }

    private void buildGearTower(ServerWorld world, BlockPos center) {
        int height = 10 + random.nextInt(10);
        
        // Central Core
        ArchitectUtils.fillCylinder(world, center, 2, height, Blocks.GLASS.getDefaultState());
        ArchitectUtils.fillCylinder(world, center, 1, height, Blocks.LAVA.getDefaultState());
        
        // Platforms (Gears)
        for (int y = 0; y < height; y += 4) {
             BlockPos platformCenter = center.up(y);
             int gearRadius = 4 + random.nextInt(3);
             
             // Gear Body
             ArchitectUtils.fillCircle(world, platformCenter, gearRadius, Blocks.COPPER_BLOCK.getDefaultState());
             // Teeth
             for(int deg=0; deg<360; deg+=45) {
                 double rad = Math.toRadians(deg);
                 int tx = (int)(Math.cos(rad) * (gearRadius+1));
                 int tz = (int)(Math.sin(rad) * (gearRadius+1));
                 world.setBlockState(platformCenter.add(tx, 0, tz), Blocks.GRINDSTONE.getDefaultState());
             }
             
             // Smoke Stacks
             if (y == height - 4 || y == 0) {
                 world.setBlockState(platformCenter.add(2, 1, 2), Blocks.CAMPFIRE.getDefaultState());
             }
        }
        
        // Chains connecting up
        for(int y=0; y<height; y++) {
            if (world.getBlockState(center.add(3, y, 3)).isAir()) {
                world.setBlockState(center.add(3, y, 3), Blocks.CHAIN.getDefaultState());
            }
        }
    }

    private void buildMagmaBoiler(ServerWorld world, BlockPos center) {
        int radius = 4 + random.nextInt(2);
        // Semi-buried sphere
        ArchitectUtils.generateSphere(world, center, radius, Blocks.BRICKS.getDefaultState());
        
        // Fill inside with lava/magma
        ArchitectUtils.generateSphere(world, center, radius - 1, Blocks.MAGMA_BLOCK.getDefaultState());
        
        // Pipes (Lightning Rods)
        world.setBlockState(center.up(radius), Blocks.LIGHTNING_ROD.getDefaultState());
        world.setBlockState(center.up(radius+1), Blocks.LIGHTNING_ROD.getDefaultState());
        
        // Windows
        world.setBlockState(center.add(radius, 0, 0), Blocks.ORANGE_STAINED_GLASS.getDefaultState());
        world.setBlockState(center.add(-radius, 0, 0), Blocks.ORANGE_STAINED_GLASS.getDefaultState());
    }
}
