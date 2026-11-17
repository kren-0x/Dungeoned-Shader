$input a_position, a_normal, a_texcoord0, a_color0
#ifdef INSTANCING
    $input i_data1, i_data2, i_data3
#endif

$output v_clipPosition, v_color0, v_fog, v_light, v_texcoord0, v_worldPos, v_glintUV, v_entExtra, v_envPack0, v_envPack1, v_envPack2, v_envPack3

#include <bgfx_shader.sh>
#include <MinecraftRenderer.Materials/DynamicUtil.dragonh>
#include <MinecraftRenderer.Materials/FogUtil.dragonh>
#include <MinecraftRenderer.Materials/TAAUtil.dragonh>
#include <MinecraftRenderer.Materials/GlintUtil.dragonh>
#include <libraries/env_pack.glsl>

uniform vec4 FogControl;
uniform vec4 OverlayColor;
uniform vec4 FogColor;
uniform vec4 TileLightColor;
uniform vec4 TileLightIntensity;
uniform vec4 UVAnimation;
uniform vec4 UVScale;
uniform vec4 TimeOfDay;
uniform vec4 CameraPosition;

void main() {
    mat4 World = u_model[0];

    vec3 worldPosition;
    vec3 worldNormal;
#ifdef INSTANCING
    mat4 model = mtxFromCols(i_data1, i_data2, i_data3, vec4(0.0, 0.0, 0.0, 1.0));
    worldPosition = instMul(model, vec4(a_position, 1.0)).xyz;
    worldNormal = instMul(model, vec4(a_normal.xyz, 0.0)).xyz;
#else
    worldPosition = mul(World, vec4(a_position, 1.0)).xyz;
    worldNormal = mul(World, vec4(a_normal.xyz, 0.0)).xyz;
#endif
    worldNormal.y *= TileLightColor.a;

    vec4 position = jitterVertexPosition(worldPosition);

#if defined(DEPTH_ONLY)
    v_color0 = vec4_splat(0.0);
    v_texcoord0 = vec2_splat(0.0);
    v_clipPosition = vec4_splat(0.0);
    v_fog = vec4_splat(0.0);
    v_light = vec4_splat(0.0);
    v_glintUV = vec4_splat(0.0);
    v_worldPos = vec3_splat(0.0);
    v_entExtra = vec4_splat(0.0);
    v_envPack0 = vec4_splat(0.0);
    v_envPack1 = vec4_splat(0.0);
    v_envPack2 = vec4_splat(0.0);
    v_envPack3 = vec4_splat(0.0);
    gl_Position = position;
#else
    uvec2 uv0_16 = uvec2(round(a_texcoord0 * 65535.0));
    vec2 unpackedUV = vec2(float((uv0_16.x & 32767u) << uint(1)), float((uv0_16.y & 32767u) << uint(1))) * 1.525902189314365386962890625e-05;
    unpackedUV.x += 3.0517578125e-05 * ((2.0 * float((uv0_16.x & 32768u) >> uint(15))) - 1.0);
    unpackedUV.y += 3.0517578125e-05 * ((2.0 * float((uv0_16.y & 32768u) >> uint(15))) - 1.0);

    vec2 layer1UV = calculateLayerUV(unpackedUV, UVAnimation.x, UVAnimation.z, UVScale.xy);
    vec2 layer2UV = calculateLayerUV(unpackedUV, UVAnimation.y, UVAnimation.w, UVScale.xy);
    vec4 layerUV = vec4(layer1UV, layer2UV);
    bool isUI = (u_proj[3][3] == 1.0) || (FogControl.z <= 0.0) || (FogControl.x >= FogControl.y);
    if (isUI) {
        float lightIntensity = calculateLightIntensity(World, vec4(a_normal.xyz, 0.0), TileLightColor);
        lightIntensity += OverlayColor.a * 0.35;
        vec3 uiLight = lightIntensity * TileLightColor.rgb;
        if (dot(uiLight, uiLight) < 1e-4) {
            uiLight = vec3_splat(0.85);
        }
        v_color0 = a_color0;
        v_texcoord0 = a_texcoord0;
        v_clipPosition = vec4(worldNormal, 0.0);
        v_fog = vec4_splat(0.0);
        v_light = vec4(uiLight.r, uiLight.g, -1.0, uiLight.b);
        v_glintUV = layerUV;
        v_worldPos = worldPosition;
        v_entExtra = vec4(uiLight, -1.0);
        v_envPack0 = vec4_splat(0.0);
        v_envPack1 = vec4_splat(0.0);
        v_envPack2 = vec4_splat(0.0);
        v_envPack3 = vec4_splat(0.0);
        gl_Position = position;
    } else {
        float rainFactor = detectRain(FogControl.xyz);

        float cameraDepth = position.z;
        float fogIntensity = (FogControl.z > 0.0 && FogControl.y > FogControl.x) ? calculateFogIntensity(cameraDepth, FogControl.z, FogControl.x, FogControl.y) : 0.0;
        bool isUnderwater = (FogControl.x == 0.0 && FogControl.y > 0.01 && FogControl.y < 0.85 && (FogColor.b > FogColor.r || FogColor.g > FogColor.r));
        vec4 fog = vec4(FogColor.rgb, isUnderwater ? (-1.0 - fogIntensity) : fogIntensity);

        vec4 p0;
        vec4 p1;
        vec4 p2;
        vec4 p3;
        float exposure;
        float scotopicBase;
        float groundFogDensity;
        float sunFresnel;
        float twVis;
        packEnvVaryings(
            TimeOfDay.x, rainFactor,
            p0, p1, p2, p3,
            exposure, scotopicBase, groundFogDensity, sunFresnel, twVis
        );

        vec2 lightmapUV = resolveEntityLightmap(TileLightIntensity, TileLightColor, p0, rainFactor);
        vec4 light = vec4(lightmapUV, TileLightColor.a, rainFactor);

        v_color0 = a_color0;
        v_texcoord0 = a_texcoord0;
        v_clipPosition = vec4(worldNormal, twVis);
        v_fog = fog;
        v_light = light;
        v_glintUV = layerUV;
        v_worldPos = worldPosition + CameraPosition.xyz;
        v_entExtra = vec4(exposure, scotopicBase, groundFogDensity, sunFresnel);
        v_envPack0 = p0;
        v_envPack1 = p1;
        v_envPack2 = p2;
        v_envPack3 = p3;
        gl_Position = position;
    }
#endif
}
