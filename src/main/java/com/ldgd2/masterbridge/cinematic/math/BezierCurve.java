package com.ldgd2.masterbridge.cinematic.math;

import net.minecraft.util.math.Vec3d;

/**
 * Bézier curve interpolation for smooth camera paths.
 * Provides cubic Bézier interpolation (4 control points) for cinematic camera movements.
 */
public class BezierCurve {
    
    /**
     * Cubic Bézier interpolation between 4 control points
     * 
     * @param t Progress (0.0 to 1.0)
     * @param p0 Start point
     * @param p1 First control point (influences start direction)
     * @param p2 Second control point (influences end direction)
     * @param p3 End point
     * @return Interpolated position
     */
    public static Vec3d cubicBezier(double t, Vec3d p0, Vec3d p1, Vec3d p2, Vec3d p3) {
        t = Math.clamp(t, 0.0, 1.0);
        
        double u = 1 - t;
        double tt = t * t;
        double uu = u * u;
        double uuu = uu * u;
        double ttt = tt * t;
        
        // B(t) = (1-t)³P₀ + 3(1-t)²tP₁ + 3(1-t)t²P₂ + t³P₃
        Vec3d result = p0.multiply(uuu)
                         .add(p1.multiply(3 * uu * t))
                         .add(p2.multiply(3 * u * tt))
                         .add(p3.multiply(ttt));
        
        return result;
    }
    
    /**
     * Quadratic Bézier interpolation between 3 control points
     * Simpler curve, useful for less complex paths
     * 
     * @param t Progress (0.0 to 1.0)
     * @param p0 Start point
     * @param p1 Control point
     * @param p2 End point
     * @return Interpolated position
     */
    public static Vec3d quadraticBezier(double t, Vec3d p0, Vec3d p1, Vec3d p2) {
        t = Math.clamp(t, 0.0, 1.0);
        
        double u = 1 - t;
        double uu = u * u;
        double tt = t * t;
        
        // B(t) = (1-t)²P₀ + 2(1-t)tP₁ + t²P₂
        Vec3d result = p0.multiply(uu)
                         .add(p1.multiply(2 * u * t))
                         .add(p2.multiply(tt));
        
        return result;
    }
    
    /**
     * Calculate the tangent (direction) of the cubic Bézier curve at point t
     * Useful for calculating camera rotation to look along the path
     * 
     * @param t Progress (0.0 to 1.0)
     * @param p0 Start point
     * @param p1 First control point
     * @param p2 Second control point
     * @param p3 End point
     * @return Normalized direction vector (tangent)
     */
    public static Vec3d tangent(double t, Vec3d p0, Vec3d p1, Vec3d p2, Vec3d p3) {
        t = Math.clamp(t, 0.0, 1.0);
        
        double u = 1 - t;
        double uu = u * u;
        double tt = t * t;
        
        // B'(t) = 3(1-t)²(P₁-P₀) + 6(1-t)t(P₂-P₁) + 3t²(P₃-P₂)
        Vec3d result = p1.subtract(p0).multiply(3 * uu)
                         .add(p2.subtract(p1).multiply(6 * u * t))
                         .add(p3.subtract(p2).multiply(3 * tt));
        
        return result.normalize();
    }
    
    /**
     * Calculate yaw and pitch from a direction vector
     * Useful for making camera look along the path direction
     * 
     * @param direction Direction vector (should be normalized)
     * @return float array [yaw, pitch] in degrees
     */
    public static float[] directionToRotation(Vec3d direction) {
        double x = direction.x;
        double y = direction.y;
        double z = direction.z;
        
        // Calculate yaw (horizontal rotation)
        float yaw = (float) Math.toDegrees(Math.atan2(-x, z));
        
        // Calculate pitch (vertical rotation)
        double horizontalDistance = Math.sqrt(x * x + z * z);
        float pitch = (float) Math.toDegrees(Math.atan2(-y, horizontalDistance));
        
        return new float[]{yaw, pitch};
    }
    
    /**
     * Simple linear interpolation (lerp) for cases where Bézier is overkill
     * 
     * @param start Start value
     * @param end End value
     * @param t Progress (0.0 to 1.0)
     * @return Interpolated value
     */
    public static double lerp(double start, double end, double t) {
        return start + (end - start) * Math.clamp(t, 0.0, 1.0);
    }
    
    /**
     * Lerp between two Vec3d positions
     */
    public static Vec3d lerpVec3d(Vec3d start, Vec3d end, double t) {
        return new Vec3d(
            lerp(start.x, end.x, t),
            lerp(start.y, end.y, t),
            lerp(start.z, end.z, t)
        );
    }
    
    /**
     * Spherical linear interpolation (slerp) for smooth rotation interpolation
     * Better than linear interpolation for angles
     * 
     * @param startYaw Start yaw
     * @param endYaw End yaw
     * @param t Progress (0.0 to 1.0)
     * @return Interpolated yaw
     */
    public static float slerpAngle(float startYaw, float endYaw, double t) {
        // Normalize angles to -180 to 180
        startYaw = normalizeAngle(startYaw);
        endYaw = normalizeAngle(endYaw);
        
        // Find shortest rotation direction
        float diff = endYaw - startYaw;
        if (diff > 180) {
            diff -= 360;
        } else if (diff < -180) {
            diff += 360;
        }
        
        return normalizeAngle(startYaw + diff * (float)t);
    }
    
    /**
     * Normalize angle to -180 to 180 range
     */
    private static float normalizeAngle(float angle) {
        angle = angle % 360;
        if (angle > 180) {
            angle -= 360;
        } else if (angle < -180) {
            angle += 360;
        }
        return angle;
    }
}
