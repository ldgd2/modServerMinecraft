package com.ldgd2.masterbridge.client.cinematic.math;

import net.minecraft.util.math.Vec3d;

/**
 * Cubic Bezier curve implementation for smooth camera paths
 */
public class BezierCurve {
    
    /**
     * Evaluates a cubic Bezier curve at parameter t
     * @param p0 Start point
     * @param p1 First control point
     * @param p2 Second control point
     * @param p3 End point
     * @param t Parameter (0.0 to 1.0)
     * @return Point on the curve
     */
    public static Vec3d cubic(Vec3d p0, Vec3d p1, Vec3d p2, Vec3d p3, double t) {
        double u = 1 - t;
        double tt = t * t;
        double uu = u * u;
        double uuu = uu * u;
        double ttt = tt * t;
        
        // B(t) = (1-t)³P₀ + 3(1-t)²tP₁ + 3(1-t)t²P₂ + t³P₃
        double x = uuu * p0.x + 3 * uu * t * p1.x + 3 * u * tt * p2.x + ttt * p3.x;
        double y = uuu * p0.y + 3 * uu * t * p1.y + 3 * u * tt * p2.y + ttt * p3.y;
        double z = uuu * p0.z + 3 * uu * t * p1.z + 3 * u * tt * p2.z + ttt * p3.z;
        
        return new Vec3d(x, y, z);
    }
    
    /**
     * Evaluates a quadratic Bezier curve at parameter t
     * @param p0 Start point
     * @param p1 Control point
     * @param p2 End point
     * @param t Parameter (0.0 to 1.0)
     * @return Point on the curve
     */
    public static Vec3d quadratic(Vec3d p0, Vec3d p1, Vec3d p2, double t) {
        double u = 1 - t;
        double tt = t * t;
        double uu = u * u;
        
        // B(t) = (1-t)²P₀ + 2(1-t)tP₁ + t²P₂
        double x = uu * p0.x + 2 * u * t * p1.x + tt * p2.x;
        double y = uu * p0.y + 2 * u * t * p1.y + tt * p2.y;
        double z = uu * p0.z + 2 * u * t * p1.z + tt * p2.z;
        
        return new Vec3d(x, y, z);
    }
    
    /**
     * Generates a smooth control point for a cubic Bezier curve
     * @param prev Previous keyframe position
     * @param current Current keyframe position
     * @param next Next keyframe position
     * @param tension Tension factor (0.0 = loose, 1.0 = tight)
     * @return Control point
     */
    public static Vec3d generateControlPoint(Vec3d prev, Vec3d current, Vec3d next, double tension) {
        Vec3d direction = next.subtract(prev).normalize();
        double distance = current.distanceTo(next) * tension;
        return current.add(direction.multiply(distance));
    }
    
    /**
     * Evaluates a 1D cubic Bezier curve
     * @param p0 Start value
     * @param p1 First control value
     * @param p2 Second control value
     * @param p3 End value
     * @param t Parameter (0.0 to 1.0)
     * @return Value on the curve
     */
    public static double cubic(double p0, double p1, double p2, double p3, double t) {
        double u = 1 - t;
        double tt = t * t;
        double uu = u * u;
        double uuu = uu * u;
        double ttt = tt * t;
        
        return uuu * p0 + 3 * uu * t * p1 + 3 * u * tt * p2 + ttt * p3;
    }
    
    /**
     * Evaluates a 1D quadratic Bezier curve
     * @param p0 Start value
     * @param p1 Control value
     * @param p2 End value
     * @param t Parameter (0.0 to 1.0)
     * @return Value on the curve
     */
    public static double quadratic(double p0, double p1, double p2, double t) {
        double u = 1 - t;
        double tt = t * t;
        double uu = u * u;
        
        return uu * p0 + 2 * u * t * p1 + tt * p2;
    }
    
    /**
     * Linear interpolation for angles (handles wrapping)
     * @param from Start angle
     * @param to End angle
     * @param t Parameter (0.0 to 1.0)
     * @return Interpolated angle
     */
    public static float lerpAngle(float from, float to, double t) {
        float delta = ((to - from) % 360 + 540) % 360 - 180;
        return (float) (from + delta * t);
    }
    
    /**
     * Spherical linear interpolation for angles (alias for lerpAngle)
     */
    public static float slerpAngle(float from, float to, double t) {
        return lerpAngle(from, to, t);
    }
    
    /**
     * Linear interpolation for doubles
     */
    public static double lerp(double start, double end, double t) {
        return start + (end - start) * t;
    }
    
    /**
     * Linear interpolation for vectors
     */
    public static Vec3d lerpVec3d(Vec3d start, Vec3d end, double t) {
        return start.lerp(end, t);
    }
}
