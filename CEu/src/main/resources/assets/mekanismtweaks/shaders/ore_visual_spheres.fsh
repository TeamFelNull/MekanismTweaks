#version 130

// Each sphere as MoreMekaSuitModules' ore_visual_scanner.fsh draws one. Where several overlap, only the brightest is added, as their sum would turn white.

uniform vec4 places[96]; // From the camera, and the radius.
uniform vec4 colors[96];
uniform int count;
uniform float zNear;
uniform float zFar;
uniform float aspect;
uniform sampler2D depthTex;

in vec3 ray;
in vec2 texCoord;

const float width = 10.0;
const float sharpness = 10.0;

float scanlines(vec2 uv) {
    return 1.0 - clamp(round(abs(fract(uv.t * 100.0) * 2.0)), 0.0, 1.0);
}

void main() {
    float depth = texture2D(depthTex, texCoord).r;
    float linearDepth = (2.0 + aspect) * zNear * zFar / (zFar + zNear - (2.0 * depth - 1.0) * (zFar - zNear));
    vec3 pos = linearDepth * ray;
    float lines = scanlines(texCoord);

    vec4 brightest = vec4(0.0);
    float most = 0.0;
    for (int i = 0; i < count && depth < 1.0; i++) {
        float dist = distance(pos, places[i].xyz), radius = places[i].w;
        if (dist >= radius || dist <= radius - width) continue;
        vec4 scanColor = colors[i];
        float diff = 1.0 - (radius - dist) / width;
        vec4 outerColor = vec4(min(scanColor.rgb * 1.45, vec3(1.0)), scanColor.a);
        vec4 midColor = vec4(scanColor.rgb * 0.8, scanColor.a);
        vec4 innerColor = vec4(scanColor.rgb * 0.35, scanColor.a);
        vec4 scanlineColor = vec4(min(scanColor.gbr * 1.2, vec3(1.0)), scanColor.a);
        vec4 color = (mix(innerColor, mix(midColor, outerColor, pow(diff, sharpness)), diff) + lines * scanlineColor) * diff;
        float brightness = dot(color.rgb, vec3(1.0)) * color.a;
        if (brightness <= most) continue;
        most = brightness;
        brightest = color;
    }
    gl_FragColor = brightest;
}
