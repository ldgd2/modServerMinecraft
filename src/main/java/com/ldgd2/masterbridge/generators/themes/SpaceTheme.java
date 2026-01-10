package com.ldgd2.masterbridge.generators.themes;

import com.ldgd2.masterbridge.generators.utils.ArchitectUtils;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.Random;

public class SpaceTheme implements StructureTheme {

    @Override
    public void build(ServerWorld world, BlockPos center, int radius) {
        // 1. Glass Floor (Invisible-ish)
        ArchitectUtils.fillCircle(world, center.down(), radius, Blocks.BLACK_STAINED_GLASS.getDefaultState());
        
        // 2. Stars/Grid
        for(int i=0; i<50; i++) {
             int x = new Random().nextInt(radius*2) - radius;
             int z = new Random().nextInt(radius*2) - radius;
             if (x*x + z*z <= radius*radius) {
                 world.setBlockState(center.add(x, -1, z), Blocks.SEA_LANTERN.getDefaultState());
             }
        }
        
        // 3. Floating Asteroids
        Random rand = new Random();
        for(int i=0; i<8; i++) {
            int x = rand.nextInt(radius*2) - radius;
            int z = rand.nextInt(radius*2) - radius;
            int y = rand.nextInt(10) + 5;
            BlockPos asteroidPos = center.add(x, y, z);
            ArchitectUtils.fillCircle(world, asteroidPos, 2, Blocks.END_STONE.getDefaultState());
            ArchitectUtils.fillCircle(world, asteroidPos.up(), 1, Blocks.END_STONE.getDefaultState());
            ArchitectUtils.fillCircle(world, asteroidPos.down(), 1, Blocks.END_STONE.getDefaultState());
        }

        // 4. Central Space Station Hub
        ArchitectUtils.fillCylinder(world, center, 3, 1, Blocks.IRON_BLOCK.getDefaultState());
        ArchitectUtils.fillCylinder(world, center.up(), 2, 5, Blocks.QUARTZ_PILLAR.getDefaultState());
        world.setBlockState(center.up(6), Blocks.BEACON.getDefaultState());
    }
}
