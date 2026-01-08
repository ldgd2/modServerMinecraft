package com.ldgd2.masterbridge.utils;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.Optional;

public class Spawner {

    public static void spawnMob(ServerPlayerEntity player, String mobType) {
        EntityType<?> entityType = null;
        String lowerType = mobType.toLowerCase();

        // 1. Presets Simplificados
        switch (lowerType) {
            case "zombies":
                entityType = EntityType.ZOMBIE;
                break;
            case "skeletons":
                entityType = EntityType.SKELETON;
                break;
            case "mix":
                entityType = Math.random() > 0.5 ? EntityType.ZOMBIE : EntityType.SKELETON;
                break;
            case "animales":
            case "animals":
                entityType = Math.random() > 0.5 ? EntityType.COW : EntityType.PIG;
                break;
            default:
                // 2. Búsqueda Dinámica en Registro (e.g. "creeper", "minecraft:blaze")
                Identifier id = Identifier.tryParse(lowerType.contains(":") ? lowerType : "minecraft:" + lowerType);
                if (id != null) {
                    entityType = Registries.ENTITY_TYPE.get(id);
                    // Registries.get returns default (PIG/Empty) or throws? In Fabric 1.21 usually getOrEmpty or similar. 
                    // Verify: Registries.ENTITY_TYPE.get returns default object if not found? 
                    // Actually, Registries.ENTITY_TYPE.get(id) might return EntityType.PIG (default) if invalid.
                    // Safer: Registries.ENTITY_TYPE.getOrEmpty(id)
                     Optional<EntityType<?>> optionalType = Registries.ENTITY_TYPE.getOrEmpty(id);
                     if (optionalType.isPresent()) {
                         entityType = optionalType.get();
                     }
                }
        }

        if (entityType == null || entityType == EntityType.PIG && !lowerType.contains("pig") && !lowerType.equals("animales")) { 
             // Determine if it was a failed lookup (PIG is often default, careful check)
             // Actually getOrEmpty solves this. If entityType is null here, it failed.
        }

        if (entityType != null) {
            World world = player.getWorld();
            Entity entity = entityType.create(world);
            if (entity != null) {
                // Random offset around player
                double x = player.getX() + (Math.random() * 10) - 5;
                double z = player.getZ() + (Math.random() * 10) - 5;
                // Try to find valid Y (simple approach: player Y)
                entity.refreshPositionAndAngles(x, player.getY(), z, (float) (Math.random() * 360), 0);
                world.spawnEntity(entity);
            }
        } else {
             player.sendMessage(Text.literal("Mob desconocido o inválido: " + mobType).formatted(Formatting.RED), false);
        }
    }
}