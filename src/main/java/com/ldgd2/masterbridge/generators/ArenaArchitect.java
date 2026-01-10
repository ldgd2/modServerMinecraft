package com.ldgd2.masterbridge.generators;

import com.ldgd2.masterbridge.generators.themes.*;
import com.ldgd2.masterbridge.generators.utils.ArchitectUtils;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public class ArenaArchitect {

    private static final Map<String, StructureTheme> THEMES = new HashMap<>();
    private static final Random RANDOM = new Random();

    static {
        registerTheme(new PostApocalypticTheme());
        registerTheme(new CityTheme());
        registerTheme(new WarzoneTheme());
        registerTheme(new SpaceTheme());
        registerTheme(new UndergroundTheme());
        registerTheme(new MazeTheme());
        registerTheme(new MedievalTheme());
        registerTheme(new FantasyTheme());
        registerTheme(new NetherFortressTheme());
        
        // New Advanced Themes
        registerTheme(new SteampunkTheme());
        registerTheme(new CrystalPeaksTheme());
        registerTheme(new AbyssTheme());
        registerTheme(new DiscoTheme());
        registerTheme(new AliveTheme());
    }

    public static void registerTheme(StructureTheme theme) {
        THEMES.put(theme.getName().toUpperCase(), theme);
    }

    public static void buildEpicArena(ServerWorld world, BlockPos center, int radius) {
        // Pick random theme
        Object[] keys = THEMES.keySet().toArray();
        String randomKey = (String) keys[RANDOM.nextInt(keys.length)];
        buildArena(world, center, radius, randomKey);
    }

    public static void buildArena(ServerWorld world, BlockPos center, int radius, String themeName) {
        System.out.println("Generating arena with theme: " + themeName);
        StructureTheme theme = THEMES.getOrDefault(themeName.toUpperCase(), THEMES.get("MEDIEVAL")); // Default fallback
        
        // 1. Clear Area
        clearArena(world, center, radius + 5);
        
        // 2. Build Theme
        if (theme != null) {
            theme.build(world, center, radius);
        }
        
        // 3. Add Common Boundaries (Glass Dome or Barrier Walls if not handled by theme)
        ArchitectUtils.drawCylinderWalls(world, center, radius + 1, 10, Blocks.BARRIER.getDefaultState());
    }

    public static void clearArena(ServerWorld world, BlockPos center, int radius) {
        int effectiveRadius = radius + 5;
        for (int x = -effectiveRadius; x <= effectiveRadius; x++) {
            for (int z = -effectiveRadius; z <= effectiveRadius; z++) {
                if (x*x + z*z <= effectiveRadius*effectiveRadius) {
                    for (int y = -10; y < 30; y++) {
                        world.setBlockState(center.add(x, y, z), Blocks.AIR.getDefaultState());
                    }
                }
            }
        }
    }
    
    // Legacy support wrappers
    public static void buildRandomArena(ServerWorld world, BlockPos center, int radius) {
        buildEpicArena(world, center, radius);
    }
    
    public static void createPlatform(ServerWorld world, BlockPos center, int radius, Block block) {
         ArchitectUtils.fillCircle(world, center, radius, block.getDefaultState());
    }
    
    public static void spawnLootChest(ServerWorld world, BlockPos pos) {
        // Basic delegation - kept for compatibility
        world.setBlockState(pos, Blocks.CHEST.getDefaultState());
        // Populating logic would go here
    }
}