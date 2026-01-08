package com.ldgd2.masterbridge.client.cinematic.data;

import java.util.Map;

/**
 * Represents the complete state of the cinematic camera at a specific moment.
 * Includes position, rotation (including roll for client mod), FOV, and effect parameters.
 */
public record CameraState(
    double x, 
    double y, 
    double z,
    float yaw, 
    float pitch, 
    float roll,      // Z-axis rotation (Dutch angle) - Only used with client mod
    float fov,       // Field of view - Only used with client mod
    Map<String, Object> effects  // Additional effect parameters (shader data, etc.)
) {
    /**
     * Creates a vanilla-compatible camera state (no roll, standard FOV)
     */
    public static CameraState vanilla(double x, double y, double z, float yaw, float pitch) {
        return new CameraState(x, y, z, yaw, pitch, 0f, 70f, Map.of());
    }
    
    /**
     * Creates a camera state with roll (for client mod)
     */
    public static CameraState withRoll(double x, double y, double z, float yaw, float pitch, float roll) {
        return new CameraState(x, y, z, yaw, pitch, roll, 70f, Map.of());
    }
    
    /**
     * Creates a camera state with custom FOV (for client mod - dolly zoom)
     */
    public static CameraState withFOV(double x, double y, double z, float yaw, float pitch, float fov) {
        return new CameraState(x, y, z, yaw, pitch, 0f, fov, Map.of());
    }
    
    /**
     * Creates a full cinematic camera state with all parameters
     */
    public static CameraState cinematic(double x, double y, double z, float yaw, float pitch, 
                                       float roll, float fov, Map<String, Object> effects) {
        return new CameraState(x, y, z, yaw, pitch, roll, fov, effects);
    }
}
