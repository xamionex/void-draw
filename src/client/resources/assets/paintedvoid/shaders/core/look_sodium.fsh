#version 460 core

// The same as look_terrain.fsh for the chunks of Sodium. Before 26.2, SodiumLook makes one.

//? if >=26.2
#include <sodium:globals.glsl>
//? if >=26.2
#include <sodium:fog.glsl>
#include <paintedvoid:look.glsl>

layout(location = 0) in vec4 v_Color;
layout(location = 1) in vec2 v_TexCoord;
layout(location = 2) in vec2 v_FragDistance;
//? if <26.3 {
/*#ifdef OLD_FADE_NAME
#define v_fadeFactor fadeFactor
#endif
*///?}
layout(location = 3) in float v_fadeFactor;

uniform sampler2D u_BlockTex;

layout(location = 0) out vec4 fragColor;

void main() {
    vec2 center = (floor(v_TexCoord / u_TexelSize) + 0.5) * u_TexelSize;
    if (textureGrad(u_BlockTex, center, dFdx(v_TexCoord), dFdy(v_TexCoord)).a < ALPHA_CUTOUT) discard;

    if (Looks[0] == LOOK_INVISIBLE) {
        fragColor = vec4(0.0);
        return;
    }
    float fog = total_fog_value(v_FragDistance.y, v_FragDistance.x, u_EnvironmentFog.x, u_EnvironmentFog.y, u_RenderFog.x, u_RenderFog.y);
    fragColor = look_terrain(inverse(u_ProjectionMatrix * u_ModelViewMatrix), v_Color.rgb);
    fragColor.a *= (1.0 - look_fog(fog)) * v_fadeFactor;
}
