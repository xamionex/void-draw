#version 330
#extension GL_ARB_separate_shader_objects : require

// The "solid" layer of Minecraft, which clear blocks are in (see SkyBlocks).

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:texture_sampling.glsl>
#include <minecraft:terrainglobals.glsl>
#include <paintedvoid:look.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;
layout(location = 4) in float chunkVisibility;

layout(location = 0) out vec4 fragColor;

void main() {
    vec2 pixel = 1.0 / vec2(TextureSize);
    float alpha = (UseRgss == 1 ? sampleRGSS(Sampler0, texCoord0, pixel) : sampleNearest(Sampler0, texCoord0, pixel)).a;
    if (alpha < ALPHA_CUTOUT) discard;

    if (Looks[0] == LOOK_INVISIBLE) {
        fragColor = vec4(0.0);
        return;
    }
    float fog = total_fog_value(sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
    fragColor = look_terrain(inverse(ProjMat * ModelViewMat), vertexColor.rgb);
    fragColor.a *= (1.0 - look_fog(fog)) * chunkVisibility;
}
