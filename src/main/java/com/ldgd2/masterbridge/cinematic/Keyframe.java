package com.ldgd2.masterbridge.cinematic;

import com.ldgd2.masterbridge.cinematic.math.EasingFunction;
import com.ldgd2.masterbridge.cinematic.effects.EffectTrigger;

import java.util.List;

import org.jetbrains.annotations.Nullable;

/**
 * Represents a single keyframe in a cinematic path.
 * A keyframe defines the camera position, rotation, and effects at a specific point in the animation.
 */
public record Keyframe(
    // Position in world coordinates
    double x, 
    double y, 
    double z,
    
    // Rotation angles in degrees
    float yaw,    // Horizontal rotation (0-360)
    float pitch,  // Vertical rotation (-90 to 90)
    float roll,   // Z-axis tilt (Dutch angle) - Only used with client mod
    
    // Camera properties (Client mod only)
    float fov,    // Field of view (default: 70)
    
    // Timing
    long durationTicks,  // How long to take reaching this keyframe from previous one (20 ticks = 1 second)
    EasingFunction easing,  // Easing function for smooth transition
    
    // Effects to trigger when reaching this keyframe
    List<EffectTrigger> effects,
    
    // Shader to apply (Client mod only)
    @Nullable ShaderConfig shader
) {
    /**
     * Creates a simple keyframe with only position and rotation
     */
    public static Keyframe simple(double x, double y, double z, float yaw, float pitch, long durationTicks) {
        return new Keyframe(
            x, y, z,
            yaw, pitch, 0f,
            70f,
            durationTicks,
            EasingFunction.LINEAR,
            List.of(),
            null
        );
    }
    
    /**
     * Creates a keyframe with roll (for client mod)
     */
    public static Keyframe withRoll(double x, double y, double z, float yaw, float pitch, float roll, 
                                   long durationTicks, EasingFunction easing) {
        return new Keyframe(
            x, y, z,
            yaw, pitch, roll,
            70f,
            durationTicks,
            easing,
            List.of(),
            null
        );
    }
    
    /**
     * Creates a keyframe with custom FOV (for dolly zoom effects)
     */
    public static Keyframe withFOV(double x, double y, double z, float yaw, float pitch, float fov,
                                  long durationTicks, EasingFunction easing) {
        return new Keyframe(
            x, y, z,
            yaw, pitch, 0f,
            fov,
            durationTicks,
            easing,
            List.of(),
            null
        );
    }
    
    /**
     * Creates a complete cinematic keyframe with all parameters
     */
    public static Keyframe cinematic(double x, double y, double z, float yaw, float pitch, float roll, float fov,
                                    long durationTicks, EasingFunction easing, 
                                    List<EffectTrigger> effects, @Nullable ShaderConfig shader) {
        return new Keyframe(x, y, z, yaw, pitch, roll, fov, durationTicks, easing, effects, shader);
    }
    
    /**
     * Converts this keyframe to a vanilla-compatible version (no roll, FOV, shader)
     * Used when client doesn't have the companion mod
     */
    public Keyframe toVanilla() {
        return new Keyframe(
            x, y, z,
            yaw, pitch, 0f,
            70f,
            durationTicks,
            easing,
            effects,  // Effects still work in vanilla mode
            null      // No shader
        );
    }
    
    /**
     * Gets duration in seconds
     */
    public double getDurationSeconds() {
        return durationTicks / 20.0;
    }
}
