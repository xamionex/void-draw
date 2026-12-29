// Goes into copies of the programs of shader packs, see IrisLooks, which also fills in the names that start with LOOK_.
// Packs do their light themselves, so all looks are lit by them.

vec4 look_model(vec2 uv) {
    vec2 size = vec2(textureSize(LOOK_TEXTURE, 0));
    // The whole part says where the sprite starts, see PaintedItems.
    vec2 tile = LOOK_IS_ATLAS ? (fract(uv) * size - floor(uv)) / 16.0 : uv * size / 16.0;
    vec2 screen = gl_FragCoord.xy / ScreenAndTime.xy;
    vec4 ahead = ClipToWorld * vec4(screen * 2.0 - 1.0, 0.5, 1.0);
    return look_color(Looks[LOOK_INDEX], screen, normalize(ahead.xyz / ahead.w), tile);
}

vec4 look_instead(float alpha, vec2 uv) {
    vec4 color = LOOK_PLACE;
    // The sky can't show through single pixels here.
    if (color.a < 0.1) color.rgb = mix(SkyHorizon.rgb, SkyTop.rgb, 0.7);
    return vec4(color.rgb, alpha);
}

vec2 look_uv(vec2 uv) {
    return LOOK_IS_ATLAS ? fract(uv) : uv;
}

vec4 look_texture(vec2 uv) {
    return look_instead(LOOK_IS_ATLAS ? textureLod(LOOK_TEXTURE, look_uv(uv), 0.0).a : texture(LOOK_TEXTURE, uv).a, uv);
}

vec4 look_texture(vec2 uv, float bias) {
    return look_instead(LOOK_IS_ATLAS ? textureLod(LOOK_TEXTURE, look_uv(uv), 0.0).a : texture(LOOK_TEXTURE, uv, bias).a, uv);
}

vec4 look_textureLod(vec2 uv, float lod) {
    return look_instead(textureLod(LOOK_TEXTURE, look_uv(uv), lod).a, uv);
}

vec4 look_textureGrad(vec2 uv, vec2 dx, vec2 dy) {
    return look_instead(textureGrad(LOOK_TEXTURE, look_uv(uv), dx, dy).a, uv);
}

vec4 look_texelFetch(ivec2 pixel, int lod) {
    return look_instead(texelFetch(LOOK_TEXTURE, pixel, lod).a, (vec2(pixel) + 0.5) / vec2(textureSize(LOOK_TEXTURE, lod)));
}
