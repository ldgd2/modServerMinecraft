package com.ldgd2.masterbridge.cinematic;

import com.ldgd2.masterbridge.cinematic.effects.EffectTrigger;
import com.ldgd2.masterbridge.cinematic.math.BezierCurve;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents an active cinematic currently playing for a specific player.
 * Handles interpolation between keyframes and effect triggering.
 */
public class ActiveCinematic {
    private final CinematicPath path;
    private final PlayerState originalState;
    private final boolean hasClientMod;
    private final long startTick;
    
    private int currentKeyframeIndex;
    private long keyframeStartTick;
    private final List<Integer> triggeredEffects;  // Track which effects have been triggered
    
    public ActiveCinematic(CinematicPath path, PlayerState originalState, boolean hasClientMod, long currentTick) {
        this.path = path;
        this.originalState = originalState;
        this.hasClientMod = hasClientMod;
        this.startTick = currentTick;
        this.currentKeyframeIndex = 0;
        this.keyframeStartTick = currentTick;
        this.triggeredEffects = new ArrayList<>();
    }
    
    /**
     * Interpolates the camera state for the current tick
     */
    public CameraState interpolate(long currentTick) {
        long elapsedTicks = currentTick - startTick;
        
        // Find which keyframe segment we're in
        long totalElapsed = 0;
        Keyframe previousFrame = path.keyframes().get(0);
        
        for (int i = 1; i < path.keyframes().size(); i++) {
            Keyframe currentFrame = path.keyframes().get(i);
            long segmentDuration = currentFrame.durationTicks();
            
            if (elapsedTicks <= totalElapsed + segmentDuration) {
                // We're in this segment
                double t = (double)(elapsedTicks - totalElapsed) / segmentDuration;
                
                // Apply easing function
                double easedT = currentFrame.easing().apply(t);
                
                // Interpolate position
                Vec3d startPos = new Vec3d(previousFrame.x(), previousFrame.y(), previousFrame.z());
                Vec3d endPos = new Vec3d(currentFrame.x(), currentFrame.y(), currentFrame.z());
                Vec3d position = BezierCurve.lerpVec3d(startPos, endPos, easedT);
                
                // Interpolate rotation using spherical lerp for smoother rotation
                float yaw = BezierCurve.slerpAngle(previousFrame.yaw(), currentFrame.yaw(), easedT);
                float pitch = BezierCurve.slerpAngle(previousFrame.pitch(), currentFrame.pitch(), easedT);
                float roll = (float) BezierCurve.lerp(previousFrame.roll(), currentFrame.roll(), easedT);
                float fov = (float) BezierCurve.lerp(previousFrame.fov(), currentFrame.fov(), easedT);
                
                // Shader blending logic
                java.util.Map<String, Object> effects = new java.util.HashMap<>();
                ShaderConfig prevShader = previousFrame.shader();
                ShaderConfig currShader = currentFrame.shader();
                
                if (prevShader != null && currShader != null && prevShader.shaderName().equals(currShader.shaderName())) {
                    // Same shader - interpolate intensity
                    float intensity = (float) BezierCurve.lerp(prevShader.intensity(), currShader.intensity(), easedT);
                    effects.put("shader", prevShader.shaderName());
                    effects.put("intensity", intensity);
                    
                    // Blend uniforms (simplified: only float values)
                    for (java.util.Map.Entry<String, Float> entry : currShader.uniforms().entrySet()) {
                        String key = entry.getKey();
                        if (prevShader.uniforms().containsKey(key)) {
                            float val1 = prevShader.uniforms().get(key);
                            float val2 = entry.getValue();
                            effects.put(key, BezierCurve.lerp(val1, val2, easedT));
                        } else {
                            effects.put(key, entry.getValue());
                        }
                    }
                } else {
                    // Different shaders - cut transition at 50%
                    if (easedT >= 0.5) {
                        if (currShader != null) {
                            effects.put("shader", currShader.shaderName());
                            effects.put("intensity", currShader.intensity());
                            effects.putAll(currShader.uniforms());
                        }
                    } else {
                        if (prevShader != null) {
                            effects.put("shader", prevShader.shaderName());
                            effects.put("intensity", prevShader.intensity());
                            effects.putAll(prevShader.uniforms());
                        }
                    }
                }

                return new CameraState(
                    position.x, position.y, position.z,
                    yaw, pitch, roll, fov,
                    effects
                );
            }
            
            totalElapsed += segmentDuration;
            previousFrame = currentFrame;
        }
        
        // We've reached the end - return last keyframe
        Keyframe lastFrame = path.keyframes().get(path.keyframes().size() - 1);
        return new CameraState(
            lastFrame.x(), lastFrame.y(), lastFrame.z(),
            lastFrame.yaw(), lastFrame.pitch(), lastFrame.roll(), lastFrame.fov(),
            java.util.Map.of()
        );
    }
    
    /**
     * Gets effects that should be triggered at this tick
     */
    public List<EffectTrigger> getEffectsToTrigger(long currentTick) {
        List<EffectTrigger> effectsToTrigger = new ArrayList<>();
        long elapsedTicks = currentTick - startTick;
        long totalElapsed = 0;
        
        for (int i = 0; i < path.keyframes().size(); i++) {
            Keyframe frame = path.keyframes().get(i);
            
            // Check if we've just reached this keyframe
            if (elapsedTicks >= totalElapsed && elapsedTicks < totalElapsed + 1) {
                // We're at the start of this keyframe
                if (!triggeredEffects.contains(i)) {
                    effectsToTrigger.addAll(frame.effects());
                    triggeredEffects.add(i);
                }
            }
            
            totalElapsed += frame.durationTicks();
        }
        
        return effectsToTrigger;
    }
    
    /**
     * Checks if the cinematic has completed
     */
    public boolean isComplete(long currentTick) {
        long elapsedTicks = currentTick - startTick;
        return elapsedTicks >= path.getTotalDurationTicks();
    }
    
    /**
     * Gets the original player state for restoration
     */
    public PlayerState getOriginalState() {
        return originalState;
    }
    
    /**
     * Whether the player has the client mod installed
     */
    public boolean hasClientMod() {
        return hasClientMod;
    }
    
    /**
     * Gets the cinematic path
     */
    public CinematicPath getPath() {
        return path;
    }
}
