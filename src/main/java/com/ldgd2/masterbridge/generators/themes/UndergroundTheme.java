package com.ldgd2.masterbridge.generators.themes;

import com.ldgd2.masterbridge.generators.utils.ArchitectUtils;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

public class UndergroundTheme implements StructureTheme {
    @Override
    public void build(ServerWorld world, BlockPos center, int radius) {
        // 1. Stone Floor
        ArchitectUtils.fillCircle(world, center.down(), radius, Blocks.STONE.getDefaultState());
        
        // 2. Ores
        ArchitectUtils.replaceBlock(world, center.down(), radius, Blocks.STONE, Blocks.COAL_ORE, 0.1f);
        ArchitectUtils.replaceBlock(world, center.down(), radius, Blocks.STONE, Blocks.IRON_ORE, 0.05f);
        ArchitectUtils.replaceBlock(world, center.down(), radius, Blocks.STONE, Blocks.GOLD_ORE, 0.02f);
        
        // 3. Stalagmites (Dripstone)
        java.util.Random rand = new java.util.Random();
        for(int i=0; i<20; i++) {
             int x = rand.nextInt(radius*2) - radius;
             int z = rand.nextInt(radius*2) - radius;
             if (x*x+z*z <= radius*radius) {
                 BlockPos rock = center.add(x, 0, z);
                 int h = rand.nextInt(3) + 1;
                 ArchitectUtils.fillCylinder(world, rock, 1, h, Blocks.POINTED_DRIPSTONE.getDefaultState());
             }
        }
        
        // 4. Lava Pool
        ArchitectUtils.fillCircle(world, center.add(5, -1, 5), 3, Blocks.LAVA.getDefaultState());
    }
}
