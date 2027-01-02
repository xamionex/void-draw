#version 330
//? if >=26.3
#extension GL_ARB_separate_shader_objects : require

// The "solid" layer of Minecraft, which clear blocks are in (see SkyBlocks).

#include <minecraft:fog.glsl>
#include <minecraft:projection.glsl>
//? if >=1.21.11
#include <minecraft:globals.glsl>
//? if >=26.3
#include <minecraft:texture_sampling.glsl>
//? if >=26.3
#include <minecraft:terrainglobals.glsl>
//? if >=1.21.11 <26.3
/*#include <minecraft:chunksection.glsl>*/
//? if >=1.21.6 <1.21.11
/*#include <minecraft:dynamictransforms.glsl>*/
//? if <1.21.6
/*#include <paintedvoid:uniforms.glsl>*/
#include <paintedvoid:look.glsl>

uniform sampler2D Sampler0;

//? if >=1.21.6 {
layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
//?} else
/*in float vertexDistance;*/
layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;
//? if >=26.3
layout(location = 4) in float chunkVisibility;

layout(location = 0) out vec4 fragColor;

//? if >=1.21.11 <26.3 {
/*// The edges of see-through pixels have to be where the terrain.fsh of the game has them.
float look_alpha(vec2 uv, vec2 pixel) {
    vec2 du = dFdx(uv), dv = dFdy(uv), onScreen = sqrt(du * du + dv * dv);
    vec2 at = uv / pixel, middle = round(at) - 0.5;
    float nearest = textureGrad(Sampler0, (middle + clamp((at - middle - 0.5) * pixel / onScreen + 0.5, 0.0, 1.0)) * pixel, du, dv).a;
    if (UseRgss != 1) return nearest;
    float small = min(pixel.x, pixel.y), level = max(0.0, log2(sqrt(length(du) * length(dv)) / small));
    const vec2 places[4] = vec2[](vec2(0.125, 0.375), vec2(-0.125, -0.375), vec2(0.375, -0.125), vec2(-0.375, 0.125));
    float sum = 0.0;
    for (int i = 0; i < 4; i++) {
        vec2 place = uv + places[i] * pixel;
        sum += mix(textureLod(Sampler0, place, floor(level)).a, textureLod(Sampler0, place, floor(level) + 1.0).a, fract(level)) * 0.25;
    }
    return mix(nearest, sum, smoothstep(small, small * 2.0, max(onScreen.x, onScreen.y)));
}
*///?}

void main() {
    //? if >=26.3 {
    vec2 pixel = 1.0 / vec2(TextureSize);
    float alpha = (UseRgss == 1 ? sampleRGSS(Sampler0, texCoord0, pixel) : sampleNearest(Sampler0, texCoord0, pixel)).a;
    //?} else if >=1.21.11 {
    /*float alpha = look_alpha(texCoord0, 1.0 / vec2(TextureSize));
    *///?} else
    /*float alpha = texture(Sampler0, texCoord0).a;*/
    if (alpha < ALPHA_CUTOUT) discard;

    if (Looks[0] == LOOK_INVISIBLE) {
        fragColor = vec4(0.0);
        return;
    }
    //? if >=1.21.6 {
    float fog = total_fog_value(sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
    //?} else
    /*float fog = look_fog_value(vertexDistance);*/
    fragColor = look_terrain(inverse(ProjMat * ModelViewMat), vertexColor.rgb);
    fragColor.a *= 1.0 - look_fog(fog);
    //? if >=26.3 {
    fragColor.a *= chunkVisibility;
    //?} else if >=1.21.11
    /*fragColor.a *= ChunkVisibility;*/
}
