package com.ldgd2.masterbridge.generators.themes;

import com.ldgd2.masterbridge.generators.utils.ArchitectUtils;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.Random;

/**
 * AliveTheme - Inspired by Daft Punk's Alive 2007 tour
 * Features: Geometric triangles, neon RGB lighting, reflective floors, 
 * honeycomb LED walls, pyramid stages, and futuristic club aesthetics
 */
public class AliveTheme implements StructureTheme {

    private static final Random random = new Random();

    @Override
    public void build(ServerWorld world, BlockPos center, int radius) {
        // 1. REFLECTIVE FLOOR - Glossy black with neon accent lines
        buildReflectiveFloor(world, center, radius);
        
        // 2. CENTRAL PYRAMID STAGE - Main DJ booth
        buildCentralPyramid(world, center.up(), 8);
        
        // 3. TRIANGLE HONEYCOMB WALLS - Surrounding 360°
        buildTriangleWalls(world, center, radius);
        
        // 4. LIGHT COLUMNS - Vertical neon beams at key positions
        buildLightColumns(world, center, radius);
        
        // 5. ELEVATED PLATFORMS - Side stages
        buildSidePlatforms(world, center, radius);
        
        // 6. NEON ACCENT LINES - Floor grid pattern
        buildNeonGridLines(world, center, radius);
        
        // 7. CEILING LIGHTS - Overhead geometric patterns
        buildCeilingGeometry(world, center.up(18), radius);
    }
    
    /**
     * Creates a reflective floor with depth and glossy finish
     */
    private void buildReflectiveFloor(ServerWorld world, BlockPos center, int radius) {
        // Main reflective surface - black glass
        ArchitectUtils.fillCircle(world, center.down(), radius, Blocks.BLACK_STAINED_GLASS.getDefaultState());
        
        // Depth layers for reflection effect
        ArchitectUtils.fillCircle(world, center.down(2), radius, Blocks.BLACK_CONCRETE.getDefaultState());
        ArchitectUtils.fillCircle(world, center.down(3), radius, Blocks.OBSIDIAN.getDefaultState());
        
        // Glowing under-layer for ambient glow
        for (int i = 0; i < 360; i += 30) {
            double rad = Math.toRadians(i);
            int dist = radius - 3;
            int x = (int)(Math.cos(rad) * dist);
            int z = (int)(Math.sin(rad) * dist);
            world.setBlockState(center.down(2).add(x, 0, z), Blocks.SEA_LANTERN.getDefaultState());
        }
    }
    
    /**
     * Builds the central pyramid stage inspired by the iconic Daft Punk pyramid
     */
    private void buildCentralPyramid(ServerWorld world, BlockPos center, int size) {
        for (int y = 0; y < size; y++) {
            int currentSize = size - y;
            
            for (int x = -currentSize; x <= currentSize; x++) {
                for (int z = -currentSize; z <= currentSize; z++) {
                    boolean isEdge = (Math.abs(x) == currentSize || Math.abs(z) == currentSize);
                    boolean isCorner = (Math.abs(x) == currentSize && Math.abs(z) == currentSize);
                    BlockPos pos = center.up(y).add(x, 0, z);
                    
                    if (isCorner) {
                        // Corners - Bright white quartz pillars
                        world.setBlockState(pos, Blocks.QUARTZ_PILLAR.getDefaultState());
                    } else if (isEdge) {
                        // Edges - White structure with embedded lights
                        if ((x + z + y) % 3 == 0) {
                            world.setBlockState(pos, Blocks.SEA_LANTERN.getDefaultState());
                        } else {
                            world.setBlockState(pos, Blocks.QUARTZ_BLOCK.getDefaultState());
                        }
                    } else if (y == size - 1) {
                        // Top platform - DJ booth
                        world.setBlockState(pos, Blocks.GLOWSTONE.getDefaultState());
                    } else {
                        // Interior - Screens/panels (magma = red glow effect)
                        if (random.nextInt(3) == 0) {
                            world.setBlockState(pos, Blocks.MAGMA_BLOCK.getDefaultState());
                        }
                    }
                }
            }
        }
        
        // DJ booth elements - Controls at the top
        world.setBlockState(center.up(size), Blocks.BEACON.getDefaultState());
        world.setBlockState(center.up(size + 1), Blocks.GLOWSTONE.getDefaultState());
    }
    
    /**
     * Creates 360° triangle honeycomb LED walls with dynamic RGB colors
     */
    private void buildTriangleWalls(ServerWorld world, BlockPos center, int radius) {
        int wallHeight = 16;
        int wallDistance = radius - 3;
        
        // Build walls in 4 cardinal directions
        int[][] directions = {{0, 1}, {1, 0}, {0, -1}, {-1, 0}}; // N, E, S, W
        
        for (int[] dir : directions) {
            BlockPos wallCenter = center.add(dir[0] * wallDistance, 0, dir[1] * wallDistance);
            buildHoneycombPanel(world, wallCenter, dir[0] != 0, wallHeight, radius / 2);
        }
    }
    
    /**
     * Builds a single honeycomb LED panel with triangle pattern
     */
    private void buildHoneycombPanel(ServerWorld world, BlockPos center, boolean isXOriented, int height, int width) {
        for (int x = -width; x <= width; x++) {
            for (int y = 0; y < height; y++) {
                BlockPos pos = isXOriented 
                    ? center.add(0, y, x) 
                    : center.add(x, y, 0);
                
                // Triangle grid pattern
                int pattern = (Math.abs(x) + y) % 6;
                
                if (pattern == 0 || pattern == 3) {
                    // Grid lines - black frame
                    world.setBlockState(pos, Blocks.BLACK_CONCRETE.getDefaultState());
                } else {
                    // LED triangles - alternating colors
                    Block glassColor;
                    int colorChoice = ((x / 2) + (y / 2)) % 3;
                    
                    switch (colorChoice) {
                        case 0:
                            glassColor = Blocks.RED_STAINED_GLASS;
                            break;
                        case 1:
                            glassColor = Blocks.BLUE_STAINED_GLASS;
                            break;
                        default:
                            glassColor = Blocks.PURPLE_STAINED_GLASS;
                    }
                    
                    // Light source behind glass
                    world.setBlockState(pos, Blocks.REDSTONE_LAMP.getDefaultState());
                    
                    // Colored glass overlay
                    BlockPos glassPos = isXOriented 
                        ? pos.add(center.getX() > pos.getX() ? 1 : -1, 0, 0)
                        : pos.add(0, 0, center.getZ() > pos.getZ() ? 1 : -1);
                    
                    world.setBlockState(glassPos, glassColor.getDefaultState());
                }
            }
        }
    }
    
    /**
     * Creates vertical neon light columns at strategic positions
     */
    private void buildLightColumns(ServerWorld world, BlockPos center, int radius) {
        int columnHeight = 15;
        int[] angles = {45, 135, 225, 315}; // Diagonal positions
        
        for (int angle : angles) {
            double rad = Math.toRadians(angle);
            int dist = radius / 2;
            int x = (int)(Math.cos(rad) * dist);
            int z = (int)(Math.sin(rad) * dist);
            
            BlockPos columnBase = center.add(x, 0, z);
            
            // Alternating color pattern going up
            for (int y = 0; y < columnHeight; y++) {
                Block lightBlock;
                if (y % 4 < 2) {
                    lightBlock = Blocks.SEA_LANTERN;
                } else {
                    lightBlock = y % 2 == 0 ? Blocks.REDSTONE_LAMP : Blocks.GLOWSTONE;
                }
                
                world.setBlockState(columnBase.up(y), lightBlock.getDefaultState());
                
                // Glass casing
                world.setBlockState(columnBase.up(y).north(), Blocks.CYAN_STAINED_GLASS.getDefaultState());
                world.setBlockState(columnBase.up(y).south(), Blocks.CYAN_STAINED_GLASS.getDefaultState());
                world.setBlockState(columnBase.up(y).east(), Blocks.CYAN_STAINED_GLASS.getDefaultState());
                world.setBlockState(columnBase.up(y).west(), Blocks.CYAN_STAINED_GLASS.getDefaultState());
            }
        }
    }
    
    /**
     * Builds elevated side platforms for additional visual interest
     */
    private void buildSidePlatforms(ServerWorld world, BlockPos center, int radius) {
        int platformSize = 4;
        int platformHeight = 3;
        int[] positions = {-radius/2, radius/2};
        
        for (int xOff : positions) {
            for (int zOff : positions) {
                BlockPos platformCenter = center.add(xOff, platformHeight, zOff);
                
                // Platform base
                ArchitectUtils.fillCircle(world, platformCenter, platformSize, 
                    Blocks.QUARTZ_BLOCK.getDefaultState());
                
                // Rim with lights
                ArchitectUtils.drawCircle(world, platformCenter, platformSize, 
                    Blocks.SEA_LANTERN.getDefaultState());
                
                // Support pillars
                for (int y = 0; y < platformHeight; y++) {
                    world.setBlockState(platformCenter.down(y), Blocks.IRON_BLOCK.getDefaultState());
                }
            }
        }
    }
    
    /**
     * Creates neon grid lines on the floor
     */
    private void buildNeonGridLines(ServerWorld world, BlockPos center, int radius) {
        // Radial lines from center
        for (int i = 0; i < 360; i += 45) {
            double rad = Math.toRadians(i);
            for (int dist = 5; dist < radius - 2; dist += 3) {
                int x = (int)(Math.cos(rad) * dist);
                int z = (int)(Math.sin(rad) * dist);
                
                BlockPos linePos = center.add(x, 0, z);
                world.setBlockState(linePos.down(1), Blocks.SEA_LANTERN.getDefaultState());
            }
        }
        
        // Concentric circles
        for (int r = 10; r < radius; r += 8) {
            ArchitectUtils.drawCircle(world, center.down(1), r, Blocks.GLOWSTONE.getDefaultState());
        }
    }
    
    /**
     * Creates geometric ceiling patterns with lights
     */
    private void buildCeilingGeometry(ServerWorld world, BlockPos ceilingCenter, int radius) {
        // Main ceiling
        ArchitectUtils.fillCircle(world, ceilingCenter, radius, Blocks.BLACK_CONCRETE.getDefaultState());
        
        // Radial light beams from center
        for (int angle = 0; angle < 360; angle += 30) {
            double rad = Math.toRadians(angle);
            
            for (int dist = 0; dist < radius - 3; dist++) {
                int x = (int)(Math.cos(rad) * dist);
                int z = (int)(Math.sin(rad) * dist);
                
                BlockPos beamPos = ceilingCenter.add(x, 0, z);
                
                // Alternating pattern
                if (dist % 3 == 0) {
                    world.setBlockState(beamPos, Blocks.END_ROD.getDefaultState());
                } else if (dist % 3 == 1) {
                    Block coloredGlass = (angle / 60) % 2 == 0 
                        ? Blocks.RED_STAINED_GLASS 
                        : Blocks.BLUE_STAINED_GLASS;
                    world.setBlockState(beamPos, coloredGlass.getDefaultState());
                }
            }
        }
        
        // Central ceiling fixture
        buildCeilingFixture(world, ceilingCenter.down(3), 6);
    }
    
    /**
     * Creates a hanging geometric light fixture at the ceiling center
     */
    private void buildCeilingFixture(ServerWorld world, BlockPos center, int size) {
        // Inverted pyramid
        for (int y = 0; y < size; y++) {
            int currentSize = y + 1;
            
            for (int x = -currentSize; x <= currentSize; x++) {
                for (int z = -currentSize; z <= currentSize; z++) {
                    boolean isEdge = (Math.abs(x) == currentSize || Math.abs(z) == currentSize);
                    
                    if (isEdge) {
                        BlockPos pos = center.down(y).add(x, 0, z);
                        
                        if ((x + z) % 2 == 0) {
                            world.setBlockState(pos, Blocks.GLOWSTONE.getDefaultState());
                        } else {
                            world.setBlockState(pos, Blocks.MAGENTA_STAINED_GLASS.getDefaultState());
                        }
                    }
                }
            }
        }
    }
}
