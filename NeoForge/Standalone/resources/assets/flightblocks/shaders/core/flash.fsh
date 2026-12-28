#version 150

// One short-lived point light over the finished picture. The surface comes from the depth buffer.
uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;
uniform mat4 InvMat;
uniform vec3 LightPos;
uniform vec3 LightColor;
uniform float Radius;

in vec2 uv;
out vec4 fragColor;

void main() {
    float depth = texture(DepthSampler, uv).r;
    if (depth >= 1.0) discard;
    vec4 view = InvMat * vec4(vec3(uv, depth) * 2.0 - 1.0, 1.0);
    vec3 pos = view.xyz / view.w;
    vec3 ray = LightPos - pos;
    float dist = length(ray);
    if (dist >= Radius) discard;
    vec3 normal = cross(dFdx(pos), dFdy(pos));
    normal = dot(normal, normal) > 0.0 ? normalize(normal) : vec3(0.0, 1.0, 0.0);
    if (dot(normal, pos) > 0.0) normal = -normal;
    float facing = 0.28 + 0.72 * clamp(dot(normal, ray / max(dist, 0.001)), 0.0, 1.0);
    float edge = 1.0 - dist / Radius;
    float falloff = edge * edge / (1.0 + 9.0 * dist * dist / (Radius * Radius));
    vec3 scene = texture(SceneSampler, uv).rgb;
    fragColor = vec4(LightColor * facing * falloff * (scene * 3.4 + 0.07), 1.0);
}
