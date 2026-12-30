#version 120

uniform sampler2D letters;
uniform vec2 lettersSize;
uniform float advances[12]; // Of the digits, the decimal separator and the m.
uniform float places[12];

varying vec2 at;
varying vec4 name; // Where the ore's name is, its width, and twice its advance.
varying float tenths;
varying float alpha;

void main() {
    vec2 letter = name.xy + at;
    float x = at.x - name.w * 0.5;
    if (x >= 0.0) {
        int number = int(tenths + 0.5), place = 10;
        while (number / place >= 10) place *= 10;
        int glyph = 11;
        while (place > 0) {
            int digit = number / place;
            digit -= digit / 10 * 10;
            if (x < advances[digit]) {
                glyph = digit;
                break;
            }
            x -= advances[digit];
            if (place == 10) {
                if (x < advances[10]) {
                    glyph = 10;
                    break;
                }
                x -= advances[10];
            }
            place /= 10;
        }
        letter = vec2(places[glyph] + x, at.y);
    }
    float weight = 25600.0 / max(tenths * tenths, 100.0); // As large as the label looks, by one 16 blocks away.
    gl_FragColor = vec4(texture2D(letters, letter / lettersSize).a * alpha * weight, weight, 0.0, 1.0);
}
