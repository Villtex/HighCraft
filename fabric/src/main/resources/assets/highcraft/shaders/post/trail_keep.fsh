#version 330
#extension GL_ARB_separate_shader_objects : require

// HighCraft - what the eye still sees of the last frames: a slowly fading mean of the pictures.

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
    vec3 difference = col - old;
    // at least one step of the 8 bits, or a rest of the old picture would stay for good
    vec3 change = sign(difference) * min(abs(difference), max(abs(difference) * (1.0 - Trail.y), vec3(1.0 / 255.0)));
    fragColor = vec4(old + change, 1.0);
}
