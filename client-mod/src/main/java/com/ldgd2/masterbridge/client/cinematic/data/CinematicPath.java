package com.ldgd2.masterbridge.client.cinematic.data;

import java.util.List;

/**
 * Represents a complete cinematic camera path consisting of multiple keyframes.
 */
public record CinematicPath(
    String name,                  // Unique identifier for this path
    List<Keyframe> keyframes,     // List of keyframes defining the camera movement
    boolean loop                  // Whether the path should loop when it reaches the end
) {
    /**
     * Gets the total duration of the entire path in ticks
     */
    public long getTotalDurationTicks() {
        return keyframes.stream()
            .mapToLong(Keyframe::durationTicks)
            .sum();
    }
    
    /**
     * Gets the total duration in seconds
     */
    public double getTotalDurationSeconds() {
        return getTotalDurationTicks() / 20.0;
    }
    
    /**
     * Gets the number of keyframes in this path
     */
    public int size() {
        return keyframes.size();
    }
    
    /**
     * Creates a simple linear path between two points
     */
    public static CinematicPath createLinear(String name, Keyframe start, Keyframe end) {
        return new CinematicPath(name, List.of(start, end), false);
    }
    
    /**
     * Validates that the path has at least 2 keyframes
     */
    public boolean isValid() {
        return keyframes != null && keyframes.size() >= 2;
    }
}
