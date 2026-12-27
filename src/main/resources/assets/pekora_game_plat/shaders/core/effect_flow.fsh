#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform vec3 Flow;

in vec2 texCoord;
in vec4 vertexColor;
out vec4 fragColor;

void main() {
    // Periodic in U, so wrapping a band around the horizon leaves no seam.
    vec2 p = 6.2831853 * texCoord;
    vec2 drift = vec2(sin(p.y * 4.0 + Flow.x) + cos(p.x * 3.0 - Flow.x),
                      cos(p.x * 5.0 + Flow.x) + sin(p.y * 3.0 - Flow.x));
    vec2 uv = texCoord + drift * Flow.y;
    vec4 texel = texture(Sampler0, uv);
    if (texel.a < 0.003) discard;
    vec2 pixel = 1.6 / vec2(textureSize(Sampler0, 0));
    vec3 fringe = texture(Sampler0, uv + pixel).rgb + texture(Sampler0, uv - pixel).rgb;
    float shine = smoothstep(0.33, 0.93, max(texel.b, fringe.b * 0.5));
    vec3 lit = texel.rgb + Flow.z * shine * (fringe * 0.22 + vec3(0.13, 0.20, 0.44));
    fragColor = vec4(lit, texel.a) * vertexColor * ColorModulator;
}
