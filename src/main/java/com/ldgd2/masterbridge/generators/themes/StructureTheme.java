package com.ldgd2.masterbridge.generators.themes;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

public interface StructureTheme {
    /**
     * Builds the main arena structure.
     * @param world The server world.
     * @param center The center position of the arena.
     * @param radius The radius of the arena.
     */
    void build(ServerWorld world, BlockPos center, int radius);

    /**
     * Optional: Gets a name for this theme.
     */
    default String getName() {
        return this.getClass().getSimpleName().replace("Theme", "");
    }
}
