package com.ldgd2.masterbridge.generators.themes;

import com.ldgd2.masterbridge.generators.utils.ArchitectUtils;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.Random;

public class AbyssTheme implements StructureTheme {

    private static final Random random = new Random();

    @Override
    public void build(ServerWorld world, BlockPos center, int radius) {
        // 1. Dark Organic Floor
        ArchitectUtils.fillCircle(world, center.down(), radius, Blocks.SCULK.getDefaultState());
        ArchitectUtils.replaceBlock(world, center.down(), radius, Blocks.SCULK, Blocks.OBSIDIAN, 0.2f);

        // 2. Generate Structures
        int structureCount = 2 + random.nextInt(3);
        for (int i = 0; i < structureCount; i++) {
            double angle = random.nextDouble() * 2 * Math.PI;
            int dist = random.nextInt(radius - 10) + 5;
            int x = (int) (Math.cos(angle) * dist);
            int z = (int) (Math.sin(angle) * dist);
            BlockPos pos = center.add(x, 0, z);

            buildGuardiansHeart(world, pos);
        }
        
        // Center piece
        buildGuardiansHeart(world, center);
    }

    private void buildGuardiansHeart(ServerWorld world, BlockPos center) {
        // Organic Core
        ArchitectUtils.generateSphere(world, center.up(2), 2, Blocks.SCULK.getDefaultState());
        
        // Ribs (Bone Blocks)
        for(int y=0; y<5; y++) {
            world.setBlockState(center.add(3, y, 0), Blocks.BONE_BLOCK.getDefaultState());
            world.setBlockState(center.add(-3, y, 0), Blocks.BONE_BLOCK.getDefaultState());
            world.setBlockState(center.add(0, y, 3), Blocks.BONE_BLOCK.getDefaultState());
            world.setBlockState(center.add(0, y, -3), Blocks.BONE_BLOCK.getDefaultState());
        }
        
        // Arching over
        world.setBlockState(center.add(2, 5, 0), Blocks.BONE_BLOCK.getDefaultState());
        world.setBlockState(center.add(-2, 5, 0), Blocks.BONE_BLOCK.getDefaultState());
        
        // Sensors
        world.setBlockState(center.up(5), Blocks.SCULK_SENSOR.getDefaultState());
        
        // Shrieker decoration
        world.setBlockState(center.add(1, 0, 1), Blocks.SCULK_SHRIEKER.getDefaultState());
    }
}
