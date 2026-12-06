#version 150

// Players on the far side of the portal (drawn on a clear background), laid over the tunnel: a little spectral,
// rippling near the rim and tinted violet as they reach it.
uniform sampler2D Sampler0;
uniform vec2 ScreenSize;
uniform float GameTime;

in vec4 vertexColor;

out vec4 fragColor;

void main() {
    float rim = 1.0 - vertexColor.a;
    float t = GameTime * 1200.0;
    vec2 uv = gl_FragCoord.xy / ScreenSize;
    uv += (0.002 + rim * 0.01) * vec2(sin(gl_FragCoord.y * 0.06 + t * 2.7), cos(gl_FragCoord.x * 0.05 - t * 2.1));
    vec4 c = texture(Sampler0, uv);
    if (c.a < 0.02) discard;
    float scan = 0.93 + 0.07 * sin(gl_FragCoord.y * 0.9 + t * 9.0);
    vec3 col = mix(c.rgb * scan, vec3(0.62, 0.48, 1.0), 0.12 + rim * 0.6);
    fragColor = vec4(col, c.a * (0.92 - rim * 0.7));
}
