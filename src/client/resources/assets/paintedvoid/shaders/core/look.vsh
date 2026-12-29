#version 330
#extension GL_ARB_separate_shader_objects : require

// Models and items, see LookTypes.

#include <minecraft:light.glsl>
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:sample_lightmap.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;

uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

layout(location = 0) out vec2 texCoord0;
layout(location = 1) out vec3 viewPosition;
layout(location = 2) out vec2 fogDistance;
layout(location = 3) out vec3 vertexLight;
layout(location = 4) out vec4 overlayColor;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
#ifndef OPAQUE
    // A tiny bit further away than the painting on top of it, or both would flicker.
    gl_Position.z *= 0.99999;
#endif
    texCoord0 = UV0;
    viewPosition = (ModelViewMat * vec4(Position, 1.0)).xyz;
    fogDistance = vec2(fog_spherical_distance(Position), fog_cylindrical_distance(Position));
    vertexLight = minecraft_mix_light(Light0_Direction, Light1_Direction, Normal, vec4(1.0)).rgb * sample_lightmap(Sampler2, UV2).rgb;
    overlayColor = texelFetch(Sampler1, UV1, 0);
}
