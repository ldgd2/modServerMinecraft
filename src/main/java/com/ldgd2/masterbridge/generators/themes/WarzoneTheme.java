package com.ldgd2.masterbridge.generators.themes;

import com.ldgd2.masterbridge.generators.utils.ArchitectUtils;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

public class WarzoneTheme implements StructureTheme {
    @Override
    public void build(ServerWorld world, BlockPos center, int radius) {
        // 1. Muddy Ground
        ArchitectUtils.fillCircle(world, center.down(), radius, Blocks.BROWN_TERRACOTTA.getDefaultState());
        ArchitectUtils.replaceBlock(world, center.down(), radius, Blocks.BROWN_TERRACOTTA, Blocks.DIRT, 0.5f);
        
        // 2. Trenches (Dug out)
        for(int z = -radius; z < radius; z+=8) {
             ArchitectUtils.fillCube(world, center.add(-radius, -2, z), center.add(radius, -1, z+2), Blocks.AIR.getDefaultState());
             // Walkways in trench
             ArchitectUtils.fillCube(world, center.add(-radius, -2, z), center.add(radius, -2, z+2), Blocks.SPRUCE_PLANKS.getDefaultState());
        }
        
        // 3. Barbwire (Cobwebs/Fences)
        for(int z = -radius + 4; z < radius; z+=8) {
             ArchitectUtils.fillCube(world, center.add(-radius, 0, z), center.add(radius, 0, z), Blocks.COBWEB.getDefaultState());
        }
        
        // 4. Bunkers
        ArchitectUtils.fillCube(world, center.add(-3, 0, -3), center.add(3, 3, 3), Blocks.OBSIDIAN.getDefaultState());
        ArchitectUtils.fillCube(world, center.add(-2, 1, -2), center.add(2, 2, 2), Blocks.AIR.getDefaultState()); // Inside
        world.setBlockState(center.add(0, 1, 3), Blocks.AIR.getDefaultState()); // Door
    }
}
