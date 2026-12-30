#version 120

uniform vec3 origin;
uniform vec4 fallbackColor;

float shown(vec4 cluster);
vec4 place(vec3 fromCamera);

void main() {
    vec4 color = gl_Color.a == 0.0 ? fallbackColor : gl_Color;
    gl_FrontColor = vec4(color.rgb, color.a * shown(gl_Vertex));
    vec3 corner = gl_MultiTexCoord0.xyz * 0.5; // In half blocks from the cluster's center.
    gl_Position = gl_FrontColor.a == 0.0 ? vec4(0.0, 0.0, 2.0, 1.0) : place(origin + gl_Vertex.xyz + corner + sign(corner) * 0.002);
}
