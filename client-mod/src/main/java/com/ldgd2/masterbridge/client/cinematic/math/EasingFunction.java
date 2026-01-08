package com.ldgd2.masterbridge.client.cinematic.math;

/**
 * Easing functions for smooth camera transitions.
 * Each function takes a value t (0.0 to 1.0) and returns an eased value.
 */
public enum EasingFunction {
    LINEAR {
        @Override
        public double apply(double t) {
            return t;
        }
    },
    EASE_IN_QUAD {
        @Override
        public double apply(double t) {
            return t * t;
        }
    },
    EASE_OUT_QUAD {
        @Override
        public double apply(double t) {
            return t * (2 - t);
        }
    },
    EASE_IN_OUT_QUAD {
        @Override
        public double apply(double t) {
            return t < 0.5 ? 2 * t * t : -1 + (4 - 2 * t) * t;
        }
    },
    EASE_IN_CUBIC {
        @Override
        public double apply(double t) {
            return t * t * t;
        }
    },
    EASE_OUT_CUBIC {
        @Override
        public double apply(double t) {
            double t1 = t - 1;
            return t1 * t1 * t1 + 1;
        }
    },
    EASE_IN_OUT_CUBIC {
        @Override
        public double apply(double t) {
            return t < 0.5 ? 4 * t * t * t : (t - 1) * (2 * t - 2) * (2 * t - 2) + 1;
        }
    },
    EASE_IN_QUART {
        @Override
        public double apply(double t) {
            return t * t * t * t;
        }
    },
    EASE_OUT_QUART {
        @Override
        public double apply(double t) {
            double t1 = t - 1;
            return 1 - t1 * t1 * t1 * t1;
        }
    },
    EASE_IN_OUT_QUART {
        @Override
        public double apply(double t) {
            double t1 = t - 1;
            return t < 0.5 ? 8 * t * t * t * t : 1 - 8 * t1 * t1 * t1 * t1;
        }
    },
    SMOOTH_STEP {
        @Override
        public double apply(double t) {
            return t * t * (3 - 2 * t);
        }
    },
    SMOOTHER_STEP {
        @Override
        public double apply(double t) {
            return t * t * t * (t * (t * 6 - 15) + 10);
        }
    };

    /**
     * Apply the easing function to the input value
     * @param t Progress value from 0.0 to 1.0
     * @return Eased value
     */
    public abstract double apply(double t);
}
