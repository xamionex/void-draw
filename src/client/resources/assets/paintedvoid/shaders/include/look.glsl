// What unpainted things look like, see Look and LookUniforms.

layout(std140) uniform VoidPaintLook {
    mat4 ViewToWorld;
    vec4 SkyTop;
    vec4 SkyHorizon;
    // The position of the camera, starting over every 2 blocks, and how far the world border has moved.
    vec4 CameraTile;
    // The size of the window, and the time of the end portal.
    vec4 ScreenAndTime;
    // For blocks, mobs and items.
    ivec4 Looks;
    // From the screen to the world around the camera, only for models.
    mat4 ClipToWorld;
};

// All pictures in one, see LookUniforms.
uniform sampler2D VoidPaintSheet;

const int LOOK_INVISIBLE = 0;
const int LOOK_DAY = 1;
const int LOOK_NIGHT = 2;
const int LOOK_VOID = 3;
const int LOOK_END_PORTAL = 4;
const int LOOK_MISSING = 5;
const int LOOK_BORDER_BLUE = 6;
const int LOOK_BORDER_RED = 7;
const int LOOK_BORDER_GREEN = 8;
const int LOOK_CUSTOM = 9;

// These get darker in the shade, all others glow.
bool look_is_lit(int look) {
    return look >= LOOK_CUSTOM || look == LOOK_MISSING;
}

vec4 look_picture(ivec2 origin, int size, vec2 uv) {
    return texelFetch(VoidPaintSheet, origin + min(ivec2(fract(uv) * float(size)), ivec2(size - 1)), 0);
}

// Takes several samples, so that small pixels in the distance do not flicker.
vec4 look_smooth(ivec2 origin, int size, vec2 uv) {
    vec2 dx = dFdx(uv), dy = dFdy(uv);
    vec4 sum = vec4(0.0);
    for (int i = 0; i < 4; i++) {
        vec2 at = vec2(float(i % 2), float(i / 2)) * 0.5 - 0.25;
        vec4 color = look_picture(origin, size, uv + dx * at.x + dy * at.y);
        sum += vec4(color.rgb * color.a, color.a);
    }
    return sum.a > 0.0 ? vec4(sum.rgb / sum.a, sum.a * 0.25) : vec4(0.0);
}

float look_random(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.x + p.y) * p.z);
}

// The sun or the moon.
vec3 look_in_sky(ivec2 origin, vec3 middle, vec3 dir) {
    float ahead = dot(dir, middle);
    if (ahead <= 0.0) return vec3(0.0);
    vec3 right = normalize(cross(vec3(0.0, 1.0, 0.0), middle));
    vec2 at = vec2(dot(dir, right), dot(dir, cross(middle, right))) / ahead / 0.4 + 0.5;
    return all(greaterThan(at, vec2(0.0))) && all(lessThan(at, vec2(1.0))) ? look_picture(origin, 32, at).rgb : vec3(0.0);
}

vec3 look_night(vec3 dir) {
    vec3 color = mix(vec3(0.030, 0.036, 0.070), vec3(0.004, 0.005, 0.014), smoothstep(-0.2, 0.7, dir.y));

    // Square stars on the sides of a cube around the camera.
    vec3 size = abs(dir);
    vec3 side = size.x > size.y && size.x > size.z ? vec3(dir.yz / size.x, dir.x > 0.0 ? 1.0 : 2.0)
            : size.y > size.z ? vec3(dir.xz / size.y, dir.y > 0.0 ? 3.0 : 4.0) : vec3(dir.xy / size.z, dir.z > 0.0 ? 5.0 : 6.0);
    vec2 grid = (side.xy + 1.0) * 26.0;
    vec3 cell = vec3(floor(grid), side.z * 71.0);
    if (look_random(cell) > 0.72) {
        float radius = 0.05 + 0.08 * look_random(cell + 11.0);
        vec2 center = vec2(look_random(cell + 23.0), look_random(cell + 37.0)) * 0.7 + 0.15;
        vec2 away = abs(fract(grid) - center);
        if (max(away.x, away.y) < radius) color += vec3(0.35 + 0.6 * look_random(cell + 53.0));
    }

    return min(color + look_in_sky(ivec2(256, 144), normalize(vec3(-0.6, 0.75, 0.3)), dir), vec3(1.0));
}

vec3 look_day(vec3 dir) {
    vec3 color = mix(vec3(0.75, 0.85, 1.0), vec3(0.47, 0.65, 1.0), smoothstep(-0.1, 0.5, dir.y));
    return min(color + look_in_sky(ivec2(288, 144), normalize(vec3(0.6, 0.75, -0.3)), dir), vec3(1.0));
}

// Two squares on each side of a block. Their edges are smooth in the distance, or they would flicker.
vec3 look_missing(vec2 tile) {
    vec2 at = tile * 2.0;
    vec2 width = max(abs(dFdx(at)), abs(dFdy(at))) + 0.001;
    vec2 edges = 2.0 * (abs(fract((at - 0.5 * width) * 0.5) - 0.5) - abs(fract((at + 0.5 * width) * 0.5) - 0.5)) / width;
    return vec3(1.0, 0.0, 1.0) * clamp(0.5 - 0.5 * edges.x * edges.y, 0.0, 1.0);
}

// The same as in the end portal of the game.
vec3 look_end_portal(vec2 screen) {
    const vec3[] COLORS = vec3[](
        vec3(0.022087, 0.098399, 0.110818), vec3(0.011892, 0.095924, 0.089485), vec3(0.027636, 0.101689, 0.100326), vec3(0.046564, 0.109883, 0.114838),
        vec3(0.064901, 0.117696, 0.097189), vec3(0.063761, 0.086895, 0.123646), vec3(0.084817, 0.111994, 0.166380), vec3(0.097489, 0.154120, 0.091064),
        vec3(0.106152, 0.131144, 0.195191), vec3(0.097721, 0.110188, 0.187229), vec3(0.133516, 0.138278, 0.148582), vec3(0.070006, 0.243332, 0.235792),
        vec3(0.196766, 0.142899, 0.214696), vec3(0.047281, 0.315338, 0.321970), vec3(0.204675, 0.390010, 0.302066)
    );
    vec3 color = look_picture(ivec2(256, 0), 128, screen).rgb * COLORS[0];
    for (int i = 0; i < 15; i++) {
        float layer = float(i + 1);
        float angle = radians((layer * layer * 4321.0 + layer * 9.0) * 2.0);
        float scale = (4.5 - layer / 4.0) * 2.0;
        vec2 at = screen * mat2(cos(angle), -sin(angle), sin(angle), cos(angle)) * scale;
        at += vec2(17.0 / layer, (2.0 + layer / 1.5) * ScreenAndTime.z * 1.5);
        color += look_picture(ivec2(0, 0), 256, at * 0.5 + 0.25).rgb * COLORS[i];
    }
    return color;
}

// @param dir where this pixel is, seen from the camera
// @param tile the place on the surface, in blocks
// @return clear where the sky shows
vec4 look_color(int look, vec2 screen, vec3 dir, vec2 tile) {
    if (look >= LOOK_CUSTOM) return look_smooth(ivec2(272 + 16 * (look - LOOK_CUSTOM), 128), 16, tile);
    if (look >= LOOK_BORDER_BLUE) {
        vec3 tint = look == LOOK_BORDER_BLUE ? vec3(0.125, 0.627, 1.0) : look == LOOK_BORDER_RED ? vec3(1.0, 0.188, 0.188) : vec3(0.251, 1.0, 0.502);
        vec4 stripes = look_smooth(ivec2(256, 128), 16, tile * 0.5 + CameraTile.w);
        return vec4(tint * mix(vec3(0.12), stripes.rgb, stripes.a), 1.0);
    }
    if (look == LOOK_END_PORTAL) return vec4(look_end_portal(screen), 1.0);
    if (look == LOOK_VOID) return vec4(0.0, 0.0, 0.0, 1.0);
    if (look == LOOK_NIGHT) return vec4(look_night(dir), 1.0);
    if (look == LOOK_DAY) return vec4(look_day(dir), 1.0);
    if (look == LOOK_MISSING) return vec4(look_missing(tile), 1.0);
    return vec4(0.0);
}

// The game always has a little fog, but nearby things have to keep their exact colors, or the void would not be black.
float look_fog(float fog) {
    return fog * fog * fog;
}

// @param inverseMatrix from the screen to the world around the camera
// @param light only for some looks, see look_is_lit
vec4 look_terrain(mat4 inverseMatrix, vec3 light) {
    int look = Looks[0];
    vec2 screen = gl_FragCoord.xy / ScreenAndTime.xy;
    //? if >=26.2 {
    float depth = gl_FragCoord.z;
    //?} else
    /*float depth = gl_FragCoord.z * 2.0 - 1.0;*/
    vec4 at = inverseMatrix * vec4(screen * 2.0 - 1.0, depth, 1.0);
    vec3 pos = at.xyz / at.w;
    vec3 normal = normalize(cross(dFdx(pos), dFdy(pos)));
    if (dot(normal, pos) > 0.0) normal = -normal;
    vec3 world = pos + CameraTile.xyz;
    vec3 size = abs(normal);
    vec2 tile;
    if (size.y > size.x && size.y > size.z) tile = vec2(world.x, normal.y > 0.0 ? world.z : -world.z);
    // Plants are as much on one axis as on the other, so one of them has to win.
    else if (size.x > size.z + 0.1) tile = vec2(normal.x > 0.0 ? -world.z : world.z, -world.y);
    else tile = vec2(normal.z > 0.0 ? world.x : -world.x, -world.y);
    vec4 color = look_color(look, screen, normalize(pos), tile);
    if (look_is_lit(look)) color.rgb *= light;
    return color;
}
