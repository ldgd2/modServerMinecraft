package com.ldgd2.masterbridge.client.cinematic.data;

import java.util.Map;

/**
 * Configuration for cinematic shaders.
 * Only used when client has the companion mod installed.
 */
public record ShaderConfig(
    String shaderName,           // Identifier like "masterbridge:drama_red"
    float intensity,             // 0.0 to 1.0
    Map<String, Float> uniforms  // Custom shader parameters (e.g., "redThreshold" -> 1.8f)
) {
    /**
     * Sin City effect - Black & white with only red colors preserved
     */
    public static final ShaderConfig SIN_CITY = new ShaderConfig(
        "masterbridge:drama_red",
        1.0f,
        Map.of(
            "redThreshold", 1.8f,      // How much red must dominate other colors
            "saturationBoost", 1.2f,   // Boost red saturation for drama
            "minRedValue", 0.3f        // Minimum red value to be considered "red"
        )
    );
    
    /**
     * VHS tape effect - Scanlines, chromatic aberration, noise
     */
    public static final ShaderConfig VHS = new ShaderConfig(
        "masterbridge:vhs",
        0.8f,
        Map.of(
            "scanlineIntensity", 0.5f,
            "noiseAmount", 0.3f,
            "chromaticAberration", 0.02f,
            "vignetteStrength", 0.6f
        )
    );
    
    /**
     * Bodycam / Found footage effect
     */
    public static final ShaderConfig BODYCAM = new ShaderConfig(
        "masterbridge:bodycam",
        0.7f,
        Map.of(
            "grainAmount", 0.4f,
            "vignetteStrength", 0.8f,
            "desaturation", 0.3f
        )
    );
    
    /**
     * Grayscale (for dramatic moments)
     */
    public static final ShaderConfig GRAYSCALE = new ShaderConfig(
        "masterbridge:grayscale",
        1.0f,
        Map.of()
    );
    
    /**
     * Create a custom shader config
     */
    public static ShaderConfig custom(String shaderName, float intensity) {
        return new ShaderConfig(shaderName, intensity, Map.of());
    }
    
    /**
     * Create a shader config with custom uniforms
     */
    public static ShaderConfig withUniforms(String shaderName, float intensity, Map<String, Float> uniforms) {
        return new ShaderConfig(shaderName, intensity, uniforms);
    }
}
