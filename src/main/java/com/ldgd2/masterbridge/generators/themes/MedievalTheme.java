package com.ldgd2.masterbridge.generators.themes;

import com.ldgd2.masterbridge.generators.utils.ArchitectUtils;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

public class MedievalTheme implements StructureTheme {

    @Override
    public void build(ServerWorld world, BlockPos center, int radius) {
        // 1. Cobblestone/Stone Brick Floor
        ArchitectUtils.fillCircle(world, center.down(), radius, Blocks.STONE_BRICKS.getDefaultState());
        ArchitectUtils.replaceBlock(world, center.down(), radius, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, 0.3f);
        
        // 2. Castle Walls
        ArchitectUtils.drawCylinderWalls(world, center, radius, 6, Blocks.STONE_BRICKS.getDefaultState());
        // Crenellations
        for(int i=0; i<360; i+=15) {
             double rad = Math.toRadians(i);
             int x = (int)(Math.cos(rad) * radius);
             int z = (int)(Math.sin(rad) * radius);
             world.setBlockState(center.add(x, 6, z), Blocks.STONE_BRICK_SLAB.getDefaultState());
        }

        // 3. Central Market Stall
        BlockPos stall = center.add(5, 0, 5);
        ArchitectUtils.fillCube(world, stall, stall.add(0, 2, 0), Blocks.OAK_FENCE.getDefaultState());
        ArchitectUtils.fillCube(world, stall.add(-1, 3, -1), stall.add(1, 3, 1), Blocks.RED_WOOL.getDefaultState()); // Roof
        
        // 4. Torches/Fire
        world.setBlockState(center.add(radius-2, 1, 0), Blocks.CAMPFIRE.getDefaultState());
        world.setBlockState(center.add(-(radius-2), 1, 0), Blocks.CAMPFIRE.getDefaultState());
    }
}
