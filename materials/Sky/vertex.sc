#ifndef INSTANCING
$input a_color0, a_position
$output v_worldPos, v_extra, v_skyPack0, v_skyPack1, v_skyPack2, v_skyPack3, v_skyPack4, v_skyPack5, v_skyPack6, v_skyPack7, v_skyPack8, v_skyPack9
#endif

#include <bgfx_shader.sh>
#include <libraries/env_pack.glsl>

#ifndef INSTANCING
uniform vec4 FogColor;
uniform vec4 FogAndDistanceControl;
uniform vec4 ViewPositionAndTime;
uniform vec4 TimeOfDay;
#endif

void main() {
#ifndef INSTANCING
    vec4 pos = vec4(a_position.xzy, 1.0);
    pos.xy = 2.0 * clamp(pos.xy, -0.5, 0.5);
    vec4 wp = mul(u_invViewProj, vec4(pos.xy, 0.5, 1.0));
    vec3 worldPos = wp.w < 0.0 ? -wp.xyz : wp.xyz;

    bool under = (FogAndDistanceControl.x == 0.0 && FogAndDistanceControl.y < 0.85 && (FogColor.b > FogColor.r || FogColor.g > FogColor.r));
    float rain = 0.0;
    if (!under) {
        rain = detectRain(FogAndDistanceControl.xyz);
    }

    float time = ViewPositionAndTime.w;
    if (time < 0.001) {
        time = TimeOfDay.x * 1200.0;
    }

    vec3 sunDir;
    vec3 moonDir;
    calculateSunParams(TimeOfDay.x, sunDir, moonDir);
    EnvLight env = getEnv(time, sunDir, moonDir, rain);

    float sceneL = meterLuminance(env);
    float exposure = evalExposure(sceneL);
    float scotopic = env.nightFactor * (1.0 - env.goldenFactor) * (1.0 - smoothstep(0.06, 0.30, sceneL));
    scotopic *= (1.0 - rain * 0.4);

    float goldMix = smoothstep(0.0, 0.70, env.goldenFactor) * (1.0 - rain);
    vec3 baseHorizon = mix(env.skyHorizon, env.ambTop, rain * 0.85);
    vec3 horAnti = mix(baseHorizon, env.twAntiHor, goldMix);
    vec3 horSun = mix(baseHorizon, env.twSunHor, goldMix);
    vec3 midAnti = mix(env.skyMid, env.twAntiMid, goldMix);
    vec3 midSun = mix(env.skyMid, env.twSunMid, goldMix);

    float sunGoldWeight = smoothstep(0.0, 0.60, env.goldenFactor);
    vec3 sunDiscSRGB = mix(vec3(1.0, 1.0, 1.0), vec3(1.0, 0.78, 0.28), sunGoldWeight);
    vec3 sunDiscCol = fromSRGB(sunDiscSRGB) * mix(4.5, 4.0, sunGoldWeight);

    vec3 sunRight = normalize(cross(sunDir, vec3(0.0, 1.0, 0.0)));
    vec3 sunUp = cross(sunRight, sunDir);
    vec3 fogAP1 = fromSRGB(FogColor.rgb);
    float sunFresnel = 1.0 - fresnelWater(max(env.activeDir.y, 0.0));
    float twVis = smoothstep(-0.18, 0.03, sunDir.y);

    v_worldPos = vec4(worldPos, exposure);
    v_extra = vec4(under ? 1.0 : 0.0, rain, time, scotopic);

    v_skyPack0 = vec4(sunDir, env.dayFactor);
    v_skyPack1 = vec4(horAnti, env.goldenFactor);
    v_skyPack2 = vec4(horSun, env.nightFactor);
    v_skyPack3 = vec4(midAnti, sunFresnel);
    v_skyPack4 = vec4(midSun, twVis);
    v_skyPack5 = vec4(env.skyZenith, fogAP1.x);
    v_skyPack6 = vec4(env.activeCol, fogAP1.y);
    v_skyPack7 = vec4(env.cloudLit, fogAP1.z);
    v_skyPack8 = vec4(env.cloudShade, 0.0);
    v_skyPack9 = vec4(env.cloudRim, 0.0);

    gl_Position = pos;
#else
    gl_Position = vec4_splat(0.0);
#endif
}
