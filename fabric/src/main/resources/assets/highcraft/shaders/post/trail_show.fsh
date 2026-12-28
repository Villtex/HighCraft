#version 330
#extension GL_ARB_separate_shader_objects : require

// HighCraft - lays the trails over the sharp picture, light ones shine through.

uniform sampler2D InSampler;
uniform sampler2D HistorySampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform TrailConfig {
    vec4 Trail; // x: strength, y: how much of the old picture is left after this frame
};

layout(location = 0) out vec4 fragColor;

void main() {
    vec3 col = texture(InSampler, texCoord).rgb;
    vec3 old = texture(HistorySampler, texCoord).rgb;
    col = mix(col, old, 0.4 * Trail.x);
    col += max(old - col, 0.0) * 0.5 * Trail.x;
    fragColor = vec4(col, 1.0);
}
