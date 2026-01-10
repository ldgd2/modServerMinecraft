package com.ldgd2.masterbridge.generators.themes;

import com.ldgd2.masterbridge.generators.utils.ArchitectUtils;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

public class CityTheme implements StructureTheme {

    @Override
    public void build(ServerWorld world, BlockPos center, int radius) {
        // 1. Asphalt Base
        ArchitectUtils.fillCircle(world, center.down(), radius, Blocks.CYAN_TERRACOTTA.getDefaultState()); // Dark Grey-ish
        
        // 2. Roads (Cross shape)
        int roadWidth = 6;
        ArchitectUtils.fillCube(world, center.add(-radius, -1, -roadWidth/2), center.add(radius, -1, roadWidth/2), Blocks.BLACK_CONCRETE.getDefaultState());
        ArchitectUtils.fillCube(world, center.add(-roadWidth/2, -1, -radius), center.add(roadWidth/2, -1, radius), Blocks.BLACK_CONCRETE.getDefaultState());
        
        // 3. Road Lines (White/Yellow)
        for(int x = -radius; x < radius; x += 4) {
             world.setBlockState(center.add(x, -1, 0), Blocks.WHITE_CONCRETE.getDefaultState());
        }
        for(int z = -radius; z < radius; z += 4) {
             world.setBlockState(center.add(0, -1, z), Blocks.WHITE_CONCRETE.getDefaultState());
        }

        // 4. Buildings (Simple Skyscrapers)
        // quadrant 1
        buildSkyscraper(world, center.add(10, 0, 10), 10, Blocks.GRAY_CONCRETE.getDefaultState());
        // quadrant 2
        buildSkyscraper(world, center.add(-15, 0, 10), 15, Blocks.WHITE_CONCRETE.getDefaultState());
        // quadrant 3
        buildSkyscraper(world, center.add(-10, 0, -15), 12, Blocks.LIGHT_GRAY_CONCRETE.getDefaultState());
        // quadrant 4 (Park)
        ArchitectUtils.fillCircle(world, center.add(12, 0, -12), 6, Blocks.GRASS_BLOCK.getDefaultState());
        world.setBlockState(center.add(12, 1, -12), Blocks.OAK_SAPLING.getDefaultState());
    }

    private void buildSkyscraper(ServerWorld world, BlockPos pos, int height, net.minecraft.block.BlockState mat) {
        ArchitectUtils.fillCylinder(world, pos, 4, height, mat);
        ArchitectUtils.fillCylinder(world, pos, 3, height, Blocks.AIR.getDefaultState()); // Hollow
        // Windows
        for(int y=1; y<height; y+=3) {
            ArchitectUtils.drawCylinderWalls(world, pos.up(y), 4, 1, Blocks.GLASS.getDefaultState());
        }
    }
}
