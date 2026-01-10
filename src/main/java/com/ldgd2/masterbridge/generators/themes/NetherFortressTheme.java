package com.ldgd2.masterbridge.generators.themes;

import com.ldgd2.masterbridge.generators.utils.ArchitectUtils;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

public class NetherFortressTheme implements StructureTheme {
    @Override
    public void build(ServerWorld world, BlockPos center, int radius) {
        // 1. Nether Brick Floor
        ArchitectUtils.fillCircle(world, center.down(), radius, Blocks.NETHER_BRICKS.getDefaultState());
        
        // 2. Lava Moat
        ArchitectUtils.drawCircle(world, center.down(), radius - 2, Blocks.LAVA.getDefaultState());
        ArchitectUtils.drawCircle(world, center.down(), radius - 3, Blocks.LAVA.getDefaultState());
        
        // 3. Pillars
        for(int i=0; i<360; i+=45) {
             double rad = Math.toRadians(i);
             int x = (int)(Math.cos(rad) * (radius-5));
             int z = (int)(Math.sin(rad) * (radius-5));
             BlockPos pillar = center.add(x, 0, z);
             ArchitectUtils.fillCylinder(world, pillar, 1, 5, Blocks.RED_NETHER_BRICKS.getDefaultState());
             world.setBlockState(pillar.up(5), Blocks.NETHERRACK.getDefaultState());
             world.setBlockState(pillar.up(6), Blocks.FIRE.getDefaultState());
        }

        // 4. Soul Sand patches
        ArchitectUtils.replaceBlock(world, center.down(), radius, Blocks.NETHER_BRICKS, Blocks.SOUL_SAND, 0.2f);
        ArchitectUtils.replaceBlock(world, center.down(), radius, Blocks.NETHER_BRICKS, Blocks.MAGMA_BLOCK, 0.1f);
    }
}
