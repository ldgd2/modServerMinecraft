package com.ldgd2.masterbridge.cinematic.math;

/**
 * Easing functions for smooth cinematic transitions.
 * Based on https://easings.net/
 */
public enum EasingFunction {
    /**
     * No easing, linear interpolation
     */
    LINEAR(t -> t),
    
    /**
     * Accelerating from zero velocity
     */
    EASE_IN_QUAD(t -> t * t),
    
    /**
     * Decelerating to zero velocity
     */
    EASE_OUT_QUAD(t -> t * (2 - t)),
    
    /**
     * Acceleration until halfway, then deceleration
     */
    EASE_IN_OUT_QUAD(t -> t < 0.5 ? 2 * t * t : -1 + (4 - 2 * t) * t),
    
    /**
     * Cubic easing in - accelerating from zero velocity
     */
    EASE_IN_CUBIC(t -> t * t * t),
    
    /**
     * Cubic easing out - decelerating to zero velocity
     */
    EASE_OUT_CUBIC(t -> {
        double f = t - 1;
        return f * f * f + 1;
    }),
    
    /**
     * Cubic easing in/out - acceleration until halfway, then deceleration
     */
    EASE_IN_OUT_CUBIC(t -> {
        if (t < 0.5) {
            return 4 * t * t * t;
        } else {
            return 1 - Math.pow(-2 * t + 2, 3) / 2;
        }
    }),
    
    /**
     * Quartic easing in - accelerating from zero velocity
     */
    EASE_IN_QUART(t -> t * t * t * t),
    
    /**
     * Quartic easing out - decelerating to zero velocity
     */
    EASE_OUT_QUART(t -> {
        double f = t - 1;
        return 1 - f * f * f * f;
    }),
    
    /**
     * Quintic easing in - accelerating from zero velocity
     */
    EASE_IN_QUINT(t -> t * t * t * t * t),
    
    /**
     * Quintic easing out - decelerating to zero velocity
     */
    EASE_OUT_QUINT(t -> {
        double f = t - 1;
        return 1 + f * f * f * f * f;
    }),
    
    /**
     * Elastic easing out - bouncy ending
     */
    EASE_OUT_ELASTIC(t -> {
        if (t == 0.0) return 0.0;
        if (t == 1.0) return 1.0;
        
        double c4 = (2 * Math.PI) / 3;
        return Math.pow(2, -10 * t) * Math.sin((t * 10 - 0.75) * c4) + 1;
    }),
    
    /**
     * Bounce easing out - bouncing ball effect
     */
    EASE_OUT_BOUNCE(t -> {
        double n1 = 7.5625;
        double d1 = 2.75;
        
        if (t < 1 / d1) {
            return n1 * t * t;
        } else if (t < 2 / d1) {
            t -= 1.5 / d1;
            return n1 * t * t + 0.75;
        } else if (t < 2.5 / d1) {
            t -= 2.25 / d1;
            return n1 * t * t + 0.9375;
        } else {
            t -= 2.625 / d1;
            return n1 * t * t + 0.984375;
        }
    });
    
    private final java.util.function.Function<Double, Double> function;
    
    EasingFunction(java.util.function.Function<Double, Double> function) {
        this.function = function;
    }
    
    /**
     * Applies the easing function to a value between 0.0 and 1.0
     * @param t Progress value (0.0 to 1.0)
     * @return Eased value (0.0 to 1.0)
     */
    public double apply(double t) {
        return function.apply(Math.clamp(t, 0.0, 1.0));
    }
    
    /**
     * Linearly interpolates between two values using this easing function
     * @param start Starting value
     * @param end Ending value
     * @param t Progress (0.0 to 1.0)
     * @return Interpolated value
     */
    public double lerp(double start, double end, double t) {
        double easedT = apply(t);
        return start + (end - start) * easedT;
    }
}
