#version 120

uniform sampler2D labels; // How much of each label there is times its weight, added up, and the weights.
uniform vec3 color;

void main() {
    vec4 sums = texture2D(labels, gl_TexCoord[0].st);
    gl_FragColor = sums.g == 0.0 ? vec4(0.0) : vec4(color, 1.0) * (sums.r / sums.g);
}
