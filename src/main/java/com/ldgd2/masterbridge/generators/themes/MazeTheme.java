package com.ldgd2.masterbridge.generators.themes;

import com.ldgd2.masterbridge.generators.utils.ArchitectUtils;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.Stack;

public class MazeTheme implements StructureTheme {
    @Override
    public void build(ServerWorld world, BlockPos center, int radius) {
        // 1. Base Floor
        ArchitectUtils.fillCircle(world, center.down(), radius, Blocks.MOSSY_STONE_BRICKS.getDefaultState());
        
        // 2. Maze Generation (Recursive Backtracker simplified)
        // Grid size: needs to be odd for walls
        int size = (radius * 2) / 2; // Approximate cell size 2 blocks
        if (size % 2 == 0) size++;
        
        boolean[][] maze = new boolean[size][size]; // true = path, false = wall
        // Initialize with walls
        
        Stack<int[]> stack = new Stack<>();
        int startX = 1, startY = 1;
        maze[startX][startY] = true;
        stack.push(new int[]{startX, startY});
        
        java.util.Random rand = new java.util.Random();
        int[][] directions = {{0, 2}, {2, 0}, {0, -2}, {-2, 0}};
        
        while (!stack.isEmpty()) {
            int[] current = stack.peek();
            int x = current[0];
            int y = current[1];
            
            // Find neighbors
            java.util.List<int[]> neighbors = new java.util.ArrayList<>();
            for(int[] dir : directions) {
                int nx = x + dir[0];
                int ny = y + dir[1];
                if (nx > 0 && nx < size-1 && ny > 0 && ny < size-1 && !maze[nx][ny]) {
                    neighbors.add(new int[]{nx, ny, dir[0]/2, dir[1]/2});
                }
            }
            
            if (!neighbors.isEmpty()) {
                int[] next = neighbors.get(rand.nextInt(neighbors.size()));
                maze[next[0]][next[1]] = true; // Mark neighbor
                maze[x + next[2]][y + next[3]] = true; // Mark wall between
                stack.push(new int[]{next[0], next[1]});
            } else {
                stack.pop();
            }
        }
        
        // 3. Render
        int startWorldX = center.getX() - size;
        int startWorldZ = center.getZ() - size;
        
        for(int x=0; x<size; x++) {
            for(int y=0; y<size; y++) {
                // If false (wall), build wall. But restrict to circle
                int wx = startWorldX + x*2;
                int wz = startWorldZ + y*2;
                double dist = Math.sqrt(Math.pow(wx - center.getX(), 2) + Math.pow(wz - center.getZ(), 2));
                
                if (dist < radius && !maze[x][y]) {
                     // Wall
                     ArchitectUtils.fillCube(world, new BlockPos(wx, center.getY(), wz), new BlockPos(wx+1, center.getY()+3, wz+1), Blocks.OAK_LEAVES.getDefaultState());
                }
            }
        }
    }
}
