package com.ldgd2.masterbridge.generators.themes;

import com.ldgd2.masterbridge.generators.utils.ArchitectUtils;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

public class FantasyTheme implements StructureTheme {
    @Override
    public void build(ServerWorld world, BlockPos center, int radius) {
        // 1. Pastel Floor
        ArchitectUtils.fillCircle(world, center.down(), radius, Blocks.PINK_CONCRETE_POWDER.getDefaultState());
        ArchitectUtils.drawCircle(world, center.down(), radius, Blocks.PURPUR_BLOCK.getDefaultState());
        
        // 2. Giant Mushrooms / Trees
        java.util.Random rand = new java.util.Random();
        for(int i=0; i<6; i++) {
             int x = rand.nextInt(radius*2) - radius;
             int z = rand.nextInt(radius*2) - radius;
             if (x*x + z*z < (radius-2)*(radius-2)) {
                 BlockPos stem = center.add(x, 0, z);
                 ArchitectUtils.fillCylinder(world, stem, 1, 4, Blocks.MUSHROOM_STEM.getDefaultState());
                 ArchitectUtils.fillCircle(world, stem.up(4), 3, Blocks.RED_MUSHROOM_BLOCK.getDefaultState());
             }
        }
        
        // 3. Floating Crystals
        for(int i=0; i<3; i++) {
             int x = rand.nextInt(radius*2) - radius;
             int z = rand.nextInt(radius*2) - radius;
             BlockPos crystal = center.add(x, 8, z);
             ArchitectUtils.fillCube(world, crystal, crystal.add(1, 2, 1), Blocks.AMETHYST_BLOCK.getDefaultState());
             world.setBlockState(crystal.down(), Blocks.END_ROD.getDefaultState()); // Levitating effect
        }
    }
}
