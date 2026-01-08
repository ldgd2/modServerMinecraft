#version 150

uniform sampler2D DiffuseSampler;
uniform float Intensity;
uniform float ScanlineIntensity;
uniform float NoiseAmount;
uniform float ChromaticAberration;
uniform float VignetteStrength;
uniform float Time;

in vec2 texCoord;
out vec4 fragColor;

// Random noise function
float random(vec2 co) {
    return fract(sin(dot(co.xy, vec2(12.9898, 78.233))) * 43758.5453);
}

void main() {
    vec2 uv = texCoord;
    
    // Chromatic aberration
    float offset = ChromaticAberration;
    vec4 color;
    color.r = texture(DiffuseSampler, uv + vec2(offset, 0.0)).r;
    color.g = texture(DiffuseSampler, uv).g;
    color.b = texture(DiffuseSampler, uv - vec2(offset, 0.0)).b;
    color.a = texture(DiffuseSampler, uv).a;
    
    // Scanlines
    float scanline = sin(uv.y * 800.0) * 0.5 + 0.5;
    color.rgb *= 1.0 - (scanline * ScanlineIntensity);
    
    // VHS noise
    float noise = random(vec2(uv.y * Time, uv.x * Time)) * NoiseAmount;
    color.rgb += vec3(noise);
    
    // Vignette
    vec2 center = uv - 0.5;
    float vignette = 1.0 - dot(center, center) * VignetteStrength;
    color.rgb *= vignette;
    
    // Apply intensity
    vec4 original = texture(DiffuseSampler, texCoord);
    fragColor = color * Intensity + original * (1.0 - Intensity);
}
