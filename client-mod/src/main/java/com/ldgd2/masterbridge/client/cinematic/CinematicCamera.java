package com.ldgd2.masterbridge.client.cinematic;

import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import net.minecraft.util.math.Vec3d;
import com.ldgd2.masterbridge.client.cinematic.data.CameraState;

/**
 * Handles cinematic camera control.
 * Mixins will use this to override camera position, rotation, roll, and FOV.
 */
public class CinematicCamera {
    private CameraState currentState;
    private boolean isActive;
    
    public CinematicCamera() {
        this.isActive = false;
    }
    
    /**
     * Applies a camera state (called by controller every frame)
     */
    public void applyCameraState(CameraState state) {
        this.currentState = state;
        this.isActive = true;
    }
    
    /**
     * Restores normal camera control
     */
    public void restoreControl() {
        this.isActive = false;
        this.currentState = null;
    }
    
    /**
     * Gets current camera state (for mixins)
     */
    public CameraState getCurrentState() {
        return currentState;
    }
    
    /**
     * Checks if cinematic camera is active (for mixins)
     */
    public boolean isActive() {
        return isActive;
    }
    
    /**
     * Gets camera X position
     */
    public double getX() {
        return isActive && currentState != null ? currentState.x() : 0;
    }
    
    /**
     * Gets camera Y position
     */
    public double getY() {
        return isActive && currentState != null ? currentState.y() : 0;
    }
    
    /**
     * Gets camera Z position
     */
    public double getZ() {
        return isActive && currentState != null ? currentState.z() : 0;
    }
    
    /**
     * Gets camera yaw
     */
    public float getYaw() {
        return isActive && currentState != null ? currentState.yaw() : 0;
    }
    
    /**
     * Gets camera pitch
     */
    public float getPitch() {
        return isActive && currentState != null ? currentState.pitch() : 0;
    }
    
    /**
     * Gets camera roll (Z-axis rotation)
     */
    public float getRoll() {
        return isActive && currentState != null ? currentState.roll() : 0;
    }
    
    /**
     * Gets camera FOV
     */
    public float getFov() {
        return isActive && currentState != null ? currentState.fov() : 70f;
    }
}
