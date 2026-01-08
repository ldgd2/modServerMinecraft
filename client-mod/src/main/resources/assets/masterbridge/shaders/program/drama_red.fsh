#version 150

uniform sampler2D DiffuseSampler;
uniform float Intensity;
uniform float RedThreshold;
uniform float SaturationBoost;
uniform float MinRedValue;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec4 color = texture(DiffuseSampler, texCoord);
    
    // Calculate if this pixel is "red enough"
    float redDominance = color.r / max(max(color.g, color.b), 0.001);
    bool isRed = redDominance > RedThreshold && color.r > MinRedValue;
    
    if (isRed) {
        // Keep red, but boost saturation
        vec3 boosted = vec3(
            color.r * SaturationBoost,
            color.g * 0.5,
            color.b * 0.5
        );
        fragColor = vec4(boosted, color.a) * Intensity + color * (1.0 - Intensity);
    } else {
        // Convert to grayscale
        float gray = dot(color.rgb, vec3(0.299, 0.587, 0.114));
        vec3 grayscale = vec3(gray);
        fragColor = vec4(grayscale, color.a) * Intensity + color * (1.0 - Intensity);
    }
}
