#version 120

uniform vec3 eyes;
uniform vec3 look;
uniform float time;

/** How much of a cluster shows, from when it appears and how near it is to where the player looks. */
float shown(vec4 cluster) {
    vec3 target = cluster.xyz - eyes;
    float focus = max(0.0, dot(look, target) / max(length(target), 0.0001));
    focus *= focus;
    return clamp((time - cluster.w) / 500.0, 0.0, 1.0) * (0.45 + focus * focus * 0.55);
}

/** On the screen however far, not cut off along the plane where the camera's view ends. */
vec4 place(vec3 fromCamera) {
    vec4 position = gl_ModelViewProjectionMatrix * vec4(fromCamera, 1.0);
    position.z = min(position.z, position.w);
    return position;
}
