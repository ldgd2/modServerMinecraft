package com.ldgd2.masterbridge.generators.themes;

import com.ldgd2.masterbridge.generators.utils.ArchitectUtils;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.Random;

public class DiscoTheme implements StructureTheme {

    private static final Random random = new Random();

    @Override
    public void build(ServerWorld world, BlockPos center, int radius) {
        // 1. Black Box Envelope
        // Floor: Black Concrete (Glossy/Dark)
        ArchitectUtils.fillCircle(world, center.down(), radius, Blocks.BLACK_CONCRETE.getDefaultState());
        
        // Walls: Black Concrete to absorb light
        int height = 15; // High ceiling as requested
        ArchitectUtils.drawCylinderWalls(world, center.down(), radius, height, Blocks.BLACK_CONCRETE.getDefaultState());
        
        // Ceiling: Black Concrete
        ArchitectUtils.fillCircle(world, center.up(height), radius, Blocks.BLACK_CONCRETE.getDefaultState());

        // 2. Ceiling Light Beams (Chaotic organized)
        generateCeilingLights(world, center.up(height - 1), radius);
        
        // 3. Decorations
        // Entrance / Floor details could be added here
    }

    private void generateCeilingLights(ServerWorld world, BlockPos ceilingCenter, int radius) {
        int beams = 8 + random.nextInt(5);
        for (int i = 0; i < beams; i++) {
            // Random start point within radius
            int angleStart = random.nextInt(360);
            int distStart = random.nextInt(radius - 2);
            double radStart = Math.toRadians(angleStart);
            int x1 = (int) (Math.cos(radStart) * distStart);
            int z1 = (int) (Math.sin(radStart) * distStart);
            
            // Random direction/length
            int length = 10 + random.nextInt(15);
            int angleDir = random.nextInt(360);
            double radDir = Math.toRadians(angleDir);
            
            BlockPos startPos = ceilingCenter.add(x1, 0, z1);
            
            // Draw beam
            for (int l = 0; l < length; l++) {
                int xOff = (int) (Math.cos(radDir) * l);
                int zOff = (int) (Math.sin(radDir) * l);
                
                // Stair-stepping for diagonals
                BlockPos beamPos = startPos.add(xOff, 0, zOff);
                
                // Check bounds roughly
                if (beamPos.getSquaredDistance(ceilingCenter) < (radius * radius)) {
                    // Main light: End Rod (Thin) or Red Stained Glass + Sea Lantern (Thick)
                    if (random.nextBoolean()) {
                        world.setBlockState(beamPos, Blocks.END_ROD.getDefaultState());
                    } else {
                        world.setBlockState(beamPos, Blocks.RED_STAINED_GLASS.getDefaultState());
                        world.setBlockState(beamPos.up(), Blocks.SEA_LANTERN.getDefaultState());
                    }
                }
            }
        }
    }
}
