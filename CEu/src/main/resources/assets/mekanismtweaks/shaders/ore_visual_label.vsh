#version 120

uniform vec3 eyes;
uniform vec3 origin;
uniform vec3 right;
uniform vec3 down;
uniform float textAlpha;
uniform float widths[12];

varying vec2 at;
varying vec4 name;
varying float tenths;
varying float alpha;

float shown(vec4 cluster);
vec4 place(vec3 fromCamera);

void main() {
    alpha = textAlpha * shown(gl_Vertex);
    float distance = length(gl_Vertex.xyz - eyes);
    tenths = floor(distance * 10.0 + 0.5);

    float width = gl_MultiTexCoord0.z + widths[10] + widths[11];
    int left = int(tenths);
    for (int digits = 0; digits < 2 || left > 0; digits++) {
        width += widths[left - left / 10 * 10];
        left /= 10;
    }

    name = gl_MultiTexCoord0;
    at = vec2(mix(-1.0, width + 2.0, gl_Color.r), gl_Color.g * 9.0);
    vec2 offset = clamp(distance * 0.0015 + 0.018, 0.018, 0.035) * vec2(at.x - floor(width * 0.5), at.y);
    gl_Position = alpha == 0.0 ? vec4(0.0, 0.0, 2.0, 1.0) : place(origin + gl_Vertex.xyz + right * offset.x + down * offset.y);
}
