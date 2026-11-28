#version 150

// The view rendered from the other end of the portal, sampled at this pixel's screen position (a real window).
uniform sampler2D Sampler0;
uniform vec2 ScreenSize;
uniform float GameTime;

in vec4 vertexColor;

out vec4 fragColor;

void main() {
    // space ripples near the rim (vertexColor.a goes from ~0.25 at the rim to 1 in the middle)
    float rim = 1.0 - vertexColor.a;
    float t = GameTime * 1200.0;
    vec2 uv = gl_FragCoord.xy / ScreenSize;
    uv += rim * 0.012 * vec2(sin(gl_FragCoord.y * 0.045 + t * 2.3), cos(gl_FragCoord.x * 0.05 - t * 1.9));
    vec3 c = texture(Sampler0, uv).rgb;
    // faint chromatic fringe at the edge
    float r = texture(Sampler0, uv + vec2(rim * 0.004, 0.0)).r;
    float b = texture(Sampler0, uv - vec2(rim * 0.004, 0.0)).b;
    c = vec3(r, c.g, b);
    fragColor = vec4(mix(c, vertexColor.rgb, rim * 0.8), 1.0);
}
