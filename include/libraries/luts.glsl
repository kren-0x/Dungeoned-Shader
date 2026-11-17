#ifndef LIBRARIES_LUTS_GLSL
#define LIBRARIES_LUTS_GLSL

#include <libraries/color_spaces.glsl>

#if BGFX_SHADER_TYPE_FRAGMENT
SAMPLER2D_AUTOREG(s_DungeonedLUT);
SAMPLER2D_AUTOREG(s_DungeonedNoise);
SAMPLER2D_AUTOREG(s_DungeonedTonemap);
#endif

MP vec3 sampleTonemapDisplay(HP vec3 lin) {
#if BGFX_SHADER_TYPE_FRAGMENT
    HP vec3 u = lin / (lin + vec3_splat(0.5));
    return vec3(
        texture2DLod(s_DungeonedTonemap, vec2(u.r, 0.5), 0.0).r,
        texture2DLod(s_DungeonedTonemap, vec2(u.g, 0.5), 0.0).g,
        texture2DLod(s_DungeonedTonemap, vec2(u.b, 0.5), 0.0).b
    );
#else
    return tonemapLottes(lin);
#endif
}

#endif