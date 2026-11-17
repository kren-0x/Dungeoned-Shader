$input v_color0, v_fog, v_occlusionHeight, v_occlusionUV, v_texcoord0, v_worldPos

#include <bgfx_shader.sh>
#include <MinecraftRenderer.Materials/FogUtil.dragonh>

uniform vec4 OcclusionHeightOffset;

SAMPLER2D_AUTOREG(s_WeatherTexture);
SAMPLER2D_AUTOREG(s_OcclusionTexture);
SAMPLER2D_AUTOREG(s_LightingTexture);

float getOcclusionHeight(const vec4 occlSample) {
    return occlSample.g + (occlSample.b * 255.0) - (OcclusionHeightOffset.x * (1.0 / 255.0));
}

float getOcclusionLuminance(const vec4 occlSample) {
    return occlSample.r;
}

bool isOccluded(const vec2 occlUV, const float occlHeight, const float occlHeightThreshold) {
#if defined(NO_OCCLUSION)
    return false;
#else
    #if defined(FLIP_OCCLUSION)
    return occlUV.x >= 0.0 && occlUV.x <= 1.0 && occlUV.y >= 0.0 && occlUV.y <= 1.0 && occlHeight > occlHeightThreshold;
    #else
    return occlUV.x >= 0.0 && occlUV.x <= 1.0 && occlUV.y >= 0.0 && occlUV.y <= 1.0 && occlHeight < occlHeightThreshold;
    #endif
#endif
}

void main() {
    vec4 diffuse = texture2D(s_WeatherTexture, v_texcoord0);
    vec4 occlSample = texture2D(s_OcclusionTexture, v_occlusionUV);

    float occlLum = getOcclusionLuminance(occlSample);
    float occlHeightThreshold = getOcclusionHeight(occlSample);

    if (isOccluded(v_occlusionUV, v_occlusionHeight, occlHeightThreshold)) {
        diffuse.a = 0.0;
    } else {
        float mixAmount = clamp((v_occlusionHeight - occlHeightThreshold) * 25.0, 0.0, 1.0);
        float uvX = occlLum - (mixAmount * occlLum);
        vec2 lightingUV = vec2(clamp(uvX, 0.0, 1.0), 1.0);
        vec3 light = texture2D(s_LightingTexture, lightingUV).rgb;

        diffuse.rgb *= light;
        diffuse.rgb = applyFog(diffuse.rgb, v_fog.rgb, v_fog.a);
    }

    gl_FragColor = diffuse;
}
