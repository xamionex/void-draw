// What the game has in its own files from 1.21.6 on. Before that, there's only one kind of fog.
//? if <1.21.6 {
/*uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform float FogStart;
uniform float FogEnd;
uniform int FogShape;
uniform vec4 FogColor;
uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;

// Menus have no fog, and then only the start is very far away.
float look_fog_value(float vertexDistance) {
    return vertexDistance <= FogStart ? 0.0 : vertexDistance < FogEnd ? smoothstep(FogStart, FogEnd, vertexDistance) : 1.0;
}
*///?}
