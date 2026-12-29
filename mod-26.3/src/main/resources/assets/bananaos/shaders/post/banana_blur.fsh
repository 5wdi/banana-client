#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D PreviousSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform BananaBlurConfig {
    float Weight;
};

layout(location = 0) out vec4 fragColor;

void main() {
    vec3 now = texture(InSampler, texCoord).rgb;
    vec3 before = texture(PreviousSampler, texCoord).rgb;
    vec3 change = now - before;
    // Always moves on by at least one shade, or faint traces would stay on the screen forever.
    vec3 moved = max(abs(change) * (1.0 - Weight), min(abs(change), vec3(1.0 / 255.0)));
    fragColor = vec4(before + sign(change) * moved, 1.0);
}
