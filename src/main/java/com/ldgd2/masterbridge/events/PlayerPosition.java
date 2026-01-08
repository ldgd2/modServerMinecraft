package com.ldgd2.masterbridge.events;

import net.minecraft.registry.RegistryKey;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Clase inmutable que almacena la posición completa de un jugador.
 * Incluye coordenadas, dimensión y orientación.
 */
public class PlayerPosition {
    
    private final Vec3d position;
    private final RegistryKey<World> world;
    private final float yaw;
    private final float pitch;
    
    public PlayerPosition(Vec3d position, RegistryKey<World> world, float yaw, float pitch) {
        this.position = position;
        this.world = world;
        this.yaw = yaw;
        this.pitch = pitch;
    }
    
    public Vec3d getPosition() {
        return position;
    }
    
    public double getX() {
        return position.x;
    }
    
    public double getY() {
        return position.y;
    }
    
    public double getZ() {
        return position.z;
    }
    
    public RegistryKey<World> getWorld() {
        return world;
    }
    
    public float getYaw() {
        return yaw;
    }
    
    public float getPitch() {
        return pitch;
    }
    
    @Override
    public String toString() {
        return String.format("PlayerPosition{pos=(%.2f, %.2f, %.2f), world=%s, yaw=%.2f, pitch=%.2f}",
            position.x, position.y, position.z, world.getValue(), yaw, pitch);
    }
}
