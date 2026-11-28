#version 150

// The view rendered from the other end of the portal, sampled at this pixel's screen position (a real window).
uniform sampler2D Sampler0;
uniform vec2 ScreenSize;

in vec4 vertexColor;

out vec4 fragColor;

void main() {
    vec3 c = texture(Sampler0, gl_FragCoord.xy / ScreenSize).rgb;
    fragColor = vec4(mix(c, vertexColor.rgb, 1.0 - vertexColor.a), 1.0);
}
