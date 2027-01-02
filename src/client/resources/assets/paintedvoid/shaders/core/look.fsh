#version 330
//? if >=26.3
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:projection.glsl>
//? if <1.21.6
/*#include <paintedvoid:uniforms.glsl>*/
#include <paintedvoid:look.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec3 viewPosition;
layout(location = 2) in vec2 fogDistance;
layout(location = 3) in vec3 vertexLight;
layout(location = 4) in vec4 overlayColor;

layout(location = 0) out vec4 fragColor;

void main() {
    vec2 size = vec2(textureSize(Sampler0, 0));
#ifdef ATLAS
    // The whole part says where the sprite starts, see PaintedItems.
    vec2 tile = (fract(texCoord0) * size - floor(texCoord0)) / 16.0;
    float alpha = textureLod(Sampler0, fract(texCoord0), 0.0).a;
#else
    vec2 tile = texCoord0 * size / 16.0;
    float alpha = texture(Sampler0, texCoord0).a;
#endif
    if (alpha < 0.1) discard;

    int look = Looks[LOOK_INDEX];
    // There's no camera in menus.
    bool flatView = ProjMat[2][3] == 0.0;
    vec2 screen = flatView ? gl_FragCoord.xy / 256.0 : gl_FragCoord.xy / ScreenAndTime.xy;
    vec3 dir = flatView ? normalize(vec3(gl_FragCoord.x / 300.0 - 2.0, 1.2, gl_FragCoord.y / 300.0 - 1.0)) : normalize(mat3(ViewToWorld) * viewPosition);
    vec4 color = look_color(look, screen, dir, tile);
    if (look_is_lit(look)) color.rgb *= vertexLight;
    //? if >=1.21.6 {
    float fog = look_fog(total_fog_value(fogDistance.x, fogDistance.y, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd));
    //?} else
    /*float fog = look_fog(look_fog_value(fogDistance.x));*/

#ifdef OPAQUE
    // The sky isn't behind items, so they bring their own.
    if (look == LOOK_INVISIBLE) color = vec4(mix(SkyHorizon.rgb, SkyTop.rgb, flatView ? 0.7 : smoothstep(-0.1, 0.5, dir.y)), 1.0);
    if (color.a < 0.1) discard;
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
    fragColor = vec4(mix(color.rgb, FogColor.rgb, fog * FogColor.a), 1.0);
#else
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
    fragColor = vec4(color.rgb, color.a * (1.0 - fog));
#endif
}
