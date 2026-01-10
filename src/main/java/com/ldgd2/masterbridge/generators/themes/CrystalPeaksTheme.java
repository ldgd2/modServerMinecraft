package com.ldgd2.masterbridge.generators.themes;

import com.ldgd2.masterbridge.generators.utils.ArchitectUtils;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.Random;

public class CrystalPeaksTheme implements StructureTheme {

    private static final Random random = new Random();

    @Override
    public void build(ServerWorld world, BlockPos center, int radius) {
        // 1. Icy/Snowy Floor
        ArchitectUtils.fillCircle(world, center.down(), radius, Blocks.PACKED_ICE.getDefaultState());
        ArchitectUtils.replaceBlock(world, center.down(), radius, Blocks.PACKED_ICE, Blocks.BLUE_ICE, 0.4f);
        ArchitectUtils.replaceBlock(world, center.down(), radius, Blocks.PACKED_ICE, Blocks.SNOW_BLOCK, 0.2f);

        // 2. Generate Structures
        int structureCount = 3 + random.nextInt(4);
        for (int i = 0; i < structureCount; i++) {
            double angle = random.nextDouble() * 2 * Math.PI;
            int dist = random.nextInt(radius - 8) + 4;
            int x = (int) (Math.cos(angle) * dist);
            int z = (int) (Math.sin(angle) * dist);
            BlockPos pos = center.add(x, 0, z);

            if (random.nextFloat() > 0.7f) {
                buildFrostShrine(world, pos);
            } else {
                buildPrismSpike(world, pos);
            }
        }
        
        // 3. Central Shrine
        buildFrostShrine(world, center);
    }

    private void buildFrostShrine(ServerWorld world, BlockPos center) {
        // Pillars
        int height = 6 + random.nextInt(4);
        ArchitectUtils.fillCylinder(world, center.add(2, 0, 2), 1, height, Blocks.QUARTZ_PILLAR.getDefaultState());
        ArchitectUtils.fillCylinder(world, center.add(-2, 0, 2), 1, height, Blocks.QUARTZ_PILLAR.getDefaultState());
        ArchitectUtils.fillCylinder(world, center.add(2, 0, -2), 1, height, Blocks.QUARTZ_PILLAR.getDefaultState());
        ArchitectUtils.fillCylinder(world, center.add(-2, 0, -2), 1, height, Blocks.QUARTZ_PILLAR.getDefaultState());
        
        // Roof
        ArchitectUtils.fillCube(world, center.add(-3, height, -3), center.add(3, height, 3), Blocks.BLUE_ICE.getDefaultState());
        
        // Central Crystal
        world.setBlockState(center.up(2), Blocks.AMETHYST_BLOCK.getDefaultState());
        world.setBlockState(center.up(3), Blocks.AMETHYST_CLUSTER.getDefaultState());
        world.setBlockState(center.up(1), Blocks.END_ROD.getDefaultState());
    }

    private void buildPrismSpike(ServerWorld world, BlockPos center) {
        int height = 5 + random.nextInt(5);
        if (random.nextBoolean()) {
            ArchitectUtils.generateSpike(world, center, height, Blocks.AMETHYST_BLOCK.getDefaultState());
        } else {
            ArchitectUtils.generateSpike(world, center, height, Blocks.CALCITE.getDefaultState());
        }
        
        // Surround with some glass
        world.setBlockState(center.up(), Blocks.TINTED_GLASS.getDefaultState());
    }
}
