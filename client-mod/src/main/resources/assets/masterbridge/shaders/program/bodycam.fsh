#version 150

uniform sampler2D DiffuseSampler;
uniform float Intensity;
uniform float GrainAmount;
uniform float VignetteStrength;
uniform float Desaturation;
uniform float Time;

in vec2 texCoord;
out vec4 fragColor;

// Random noise function
float random(vec2 co) {
    return fract(sin(dot(co.xy, vec2(12.9898, 78.233))) * 43758.5453);
}

void main() {
    vec4 color = texture(DiffuseSampler, texCoord);
    
    // Film grain
    float grain = (random(texCoord * Time) - 0.5) * GrainAmount;
    color.rgb += vec3(grain);
    
    // Desaturation (slight color reduction for bodycam look)
    float gray = dot(color.rgb, vec3(0.299, 0.587, 0.114));
    color.rgb = mix(color.rgb, vec3(gray), Desaturation);
    
    // Vignette (darker edges)
    vec2 center = texCoord - 0.5;
    float vignette = 1.0 - dot(center, center) * VignetteStrength;
    color.rgb *= vignette;
    
    // Apply intensity
    vec4 original = texture(DiffuseSampler, texCoord);
    fragColor = color * Intensity + original * (1.0 - Intensity);
}
