package com.ldgd2.masterbridge.client.cinematic;

import com.ldgd2.masterbridge.client.cinematic.data.*;
import com.ldgd2.masterbridge.client.cinematic.math.*;
import com.ldgd2.masterbridge.client.cinematic.effects.EffectTrigger;
import net.minecraft.util.math.Vec3d;

/**
 * Represents an active cinematic being played on the client.
 * Handles smooth interpolation between keyframes at 60+ FPS.
 */
public class ActiveClientCinematic {
    private final CinematicPath path;
    private final long startTimeMs;
    private final long durationMs;
    
    public ActiveClientCinematic(CinematicPath path, long startTimeMs) {
        this.path = path;
        this.startTimeMs = startTimeMs;
        this.durationMs = (long) (path.getTotalDurationSeconds() * 1000);
    }
    
    /**
     * Gets the current camera state based on elapsed time.
     * This runs at client FPS (60+) for smooth interpolation.
     */
    public CameraState getCurrentCameraState() {
        return getCurrentCameraState(0f);
    }

    /**
     * Gets the current camera state based on elapsed time.
     * This runs at client FPS (60+) for smooth interpolation.
     * @param tickDelta Time since last tick (0.0 to 1.0) - currently unused as we use wall clock time
     */
    public CameraState getCurrentCameraState(float tickDelta) {
        long elapsedMs = System.currentTimeMillis() - startTimeMs;
        double progress = (double) elapsedMs / durationMs;
        progress = Math.min(progress, 1.0);
        
        // Find which keyframe segment we're in
        long totalTicks = 0;
        Keyframe previousFrame = path.keyframes().get(0);
        
        for (int i = 1; i < path.keyframes().size(); i++) {
            Keyframe currentFrame = path.keyframes().get(i);
            long segmentDuration = currentFrame.durationTicks();
            
            double segmentProgressTicks = progress * path.getTotalDurationTicks();
            
            if (segmentProgressTicks <= totalTicks + segmentDuration) {
                // We're in this segment
                double t = (segmentProgressTicks - totalTicks) / segmentDuration;
                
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
                
                return new CameraState(
                    position.x, position.y, position.z,
                    yaw, pitch, roll, fov,
                    java.util.Map.of()
                );
            }
            
            totalTicks += segmentDuration;
            previousFrame = currentFrame;
        }
        
        // Return last keyframe if we've reached the end
        Keyframe lastFrame = path.keyframes().get(path.keyframes().size() - 1);
        return new CameraState(
            lastFrame.x(), lastFrame.y(), lastFrame.z(),
            lastFrame.yaw(), lastFrame.pitch(), lastFrame.roll(), lastFrame.fov(),
            java.util.Map.of()
        );
    }
    
    /**
     * Gets the current shader configuration (if any)
     */
    public ShaderConfig getCurrentShader() {
        long elapsedMs = System.currentTimeMillis() - startTimeMs;
        double progress = (double) elapsedMs / durationMs;
        
        long totalTicks = 0;
        for (Keyframe frame : path.keyframes()) {
            if (progress * path.getTotalDurationTicks() <= totalTicks + frame.durationTicks()) {
                return frame.shader();
            }
            totalTicks += frame.durationTicks();
        }
        
        return null;
    }
    
    /**
     * Checks if the cinematic has completed
     */
    public boolean isComplete() {
        long elapsedMs = System.currentTimeMillis() - startTimeMs;
        return elapsedMs >= durationMs;
    }
    
    /**
     * Gets the cinematic path
     */
    public CinematicPath getPath() {
        return path;
    }
}
