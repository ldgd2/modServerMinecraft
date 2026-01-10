package com.ldgd2.masterbridge.generators.themes;

import com.ldgd2.masterbridge.generators.utils.ArchitectUtils;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.Random;

public class PostApocalypticTheme implements StructureTheme {

    @Override
    public void build(ServerWorld world, BlockPos center, int radius) {
        Random rand = new Random();
        
        // 1. Ruined Floor
        ArchitectUtils.fillCircle(world, center.down(), radius, Blocks.COARSE_DIRT.getDefaultState());
        ArchitectUtils.fillCircle(world, center.down(), radius - 5, Blocks.COBBLESTONE.getDefaultState());
        
        // 2. Degradation
        ArchitectUtils.replaceBlock(world, center.down(), radius, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, 0.4f);
        ArchitectUtils.replaceBlock(world, center.down(), radius, Blocks.COBBLESTONE, Blocks.GRAVEL, 0.2f);
        ArchitectUtils.degradeSurface(world, center.down(), radius, 0.1f); // Holes

        // 3. Debris Piles
        for(int i=0; i<10; i++) {
             int x = rand.nextInt(radius*2) - radius;
             int z = rand.nextInt(radius*2) - radius;
             if (x*x + z*z <= radius*radius) {
                 BlockPos pile = center.add(x, 0, z);
                 ArchitectUtils.fillCylinder(world, pile, 2, 2, Blocks.IRON_BARS.getDefaultState());
                 world.setBlockState(pile.up(2), Blocks.LANTERN.getDefaultState());
             }
        }

        // 4. Ruined Walls
        ArchitectUtils.drawCylinderWalls(world, center, radius, 8, Blocks.STONE_BRICKS.getDefaultState());
        ArchitectUtils.replaceBlock(world, center, radius + 1, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, 0.5f);
        ArchitectUtils.degradeSurface(world, center, radius, 0.3f); // Huge holes in walls
    }
}
