$input a_position, a_color0, a_texcoord0, a_indices, a_normal
#ifdef INSTANCING
    $input i_data1, i_data2, i_data3
#endif

$output v_clipPosition, v_color0, v_fog, v_light, v_texcoord0, v_texcoords, v_worldPos, v_entExtra, v_envPack0, v_envPack1, v_envPack2, v_envPack3

#include <bgfx_shader.sh>
#include <MinecraftRenderer.Materials/DynamicUtil.dragonh>
#include <MinecraftRenderer.Materials/FogUtil.dragonh>
#include <MinecraftRenderer.Materials/TAAUtil.dragonh>
#include <MinecraftRenderer.Materials/BannerUtil.dragonh>
#include <libraries/env_pack.glsl>

uniform vec4 OverlayColor;
uniform vec4 TileLightColor;
uniform vec4 TileLightIntensity;
uniform vec4 FogColor;
uniform vec4 FogControl;
uniform vec4 UVAnimation;
uniform vec4 TimeOfDay;
uniform vec4 CameraPosition;
uniform mat4 Bones[8];
uniform vec4 BannerColors[7];
uniform vec4 BannerUVOffsetsAndScales[7];

void main() {
    mat4 World = u_model[0];
    World = mul(World, Bones[clamp(int(a_indices + 0.5), 0, 7)]);

    vec3 worldPosition;
    vec3 worldNormal;
#ifdef INSTANCING
    mat4 model;
    model[0] = vec4(i_data1.x, i_data2.x, i_data3.x, 0.0);
    model[1] = vec4(i_data1.y, i_data2.y, i_data3.y, 0.0);
    model[2] = vec4(i_data1.z, i_data2.z, i_data3.z, 0.0);
    model[3] = vec4(i_data1.w, i_data2.w, i_data3.w, 1.0);
    worldPosition = instMul(model, vec4(a_position, 1.0)).xyz;
    worldNormal = instMul(model, vec4(a_normal.xyz, 0.0)).xyz;
#else
    worldPosition = mul(World, vec4(a_position, 1.0)).xyz;
    worldNormal = mul(World, vec4(a_normal.xyz, 0.0)).xyz;
#endif
    worldNormal.y *= TileLightColor.a;

    vec4 position = jitterVertexPosition(worldPosition);

#if defined(DEPTH_ONLY) || defined(DEPTH_ONLY_OPAQUE) || defined(DEPTH_ONLY_ALPHA_TEST)
    v_texcoord0 = vec2_splat(0.0);
    v_texcoords = vec4_splat(0.0);
    v_color0 = vec4_splat(0.0);
    v_clipPosition = vec4_splat(0.0);
    v_fog = vec4_splat(0.0);
    v_light = vec4_splat(0.0);
    v_worldPos = vec3_splat(0.0);
    v_entExtra = vec4_splat(0.0);
    v_envPack0 = vec4_splat(0.0);
    v_envPack1 = vec4_splat(0.0);
    v_envPack2 = vec4_splat(0.0);
    v_envPack3 = vec4_splat(0.0);
    gl_Position = position;
#else
    vec2 texcoord0 = applyUvAnimation(a_texcoord0, UVAnimation);
    int frameIndex = clamp(int(a_color0.w * 255.0), 0, 6);
    vec4 texcoords = calculateBannerUVs(texcoord0, BannerUVOffsetsAndScales[frameIndex], BannerUVOffsetsAndScales[0]);
    vec4 color = getBannerColor(frameIndex, BannerColors[frameIndex], a_color0);

    bool isUI = (u_proj[3][3] == 1.0) || (FogControl.z <= 0.0) || (FogControl.x >= FogControl.y);
    if (isUI) {
        float lightIntensity = calculateLightIntensity(World, vec4(a_normal.xyz, 0.0), TileLightColor);
        vec3 uiLight = lightIntensity * TileLightColor.rgb;
        if (dot(uiLight, uiLight) < 1e-4) {
            uiLight = vec3_splat(0.85);
        }
        v_texcoord0 = texcoord0;
        v_texcoords = texcoords;
        v_color0 = color;
        v_clipPosition = vec4(worldNormal, 0.0);
        v_fog = vec4_splat(0.0);
        v_light = vec4(uiLight.r, uiLight.g, -1.0, uiLight.b);
        v_worldPos = worldPosition;
        v_entExtra = vec4(uiLight, -1.0);
        v_envPack0 = vec4_splat(0.0);
        v_envPack1 = vec4_splat(0.0);
        v_envPack2 = vec4_splat(0.0);
        v_envPack3 = vec4_splat(0.0);
        gl_Position = position;
    } else {
        float expectedFogX = 0.029 + (0.09 * FogControl.y * FogControl.y);
        bool netherCtrl = (FogControl.x > 0.02 && FogControl.x < 0.15 && abs(FogControl.x - expectedFogX) < 0.035);
        bool underLava = (FogControl.x == 0.0 && FogColor.b < 0.01 && FogColor.r > 0.15);
        bool isNether = (netherCtrl || underLava);
        bool isEnd = (abs(FogColor.r - FogColor.b) < 0.06 && (FogColor.r - FogColor.g > 0.15 || (FogColor.g < 0.02 && FogColor.r > 0.04)));
        float dimension = isNether ? 1.0 : (isEnd ? 2.0 : 0.0);

        float rainFactor = dimension < 0.5 ? detectRain(FogControl.xyz) : 0.0;

        float cameraDepth = position.z;
        float fogIntensity = (FogControl.z > 0.0 && FogControl.y > FogControl.x) ? calculateFogIntensity(cameraDepth, FogControl.z, FogControl.x, FogControl.y) : 0.0;
        bool isUnderwater = (FogControl.x == 0.0 && FogControl.y > 0.01 && FogControl.y < 0.85 && (FogColor.b > FogColor.r || FogColor.g > FogColor.r)) && !isNether && !isEnd;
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
        if (dimension > 0.5) {
            exposure = 1.0;
            scotopicBase = 0.0;
        }

        vec2 lightmapUV = resolveEntityLightmap(TileLightIntensity, TileLightColor, p0, rainFactor);
        vec4 light = vec4(lightmapUV, dimension, rainFactor);

        v_texcoord0 = texcoord0;
        v_texcoords = texcoords;
        v_color0 = color;
        v_clipPosition = vec4(worldNormal, twVis);
        v_fog = fog;
        v_light = light;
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
