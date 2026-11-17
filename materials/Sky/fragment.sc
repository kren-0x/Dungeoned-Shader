#ifndef INSTANCING
$input v_worldPos, v_extra, v_skyPack0, v_skyPack1, v_skyPack2, v_skyPack3, v_skyPack4, v_skyPack5, v_skyPack6, v_skyPack7, v_skyPack8, v_skyPack9
#endif

#include <bgfx_shader.sh>
#define NO_LEGACY_SHADING
#include <libraries/sky.glsl>

#ifndef INSTANCING
uniform vec4 TimeOfDay;
uniform vec4 ViewPositionAndTime;
uniform vec4 CameraPosition;
#endif

void main() {
#ifndef INSTANCING
    vec3 worldPos = v_worldPos.xyz;
    MP float exposure = v_worldPos.w;
    float isUnderwater = v_extra.x;
    float rainFactor = v_extra.y;
    float time = ViewPositionAndTime.w;
    if (time < 0.001) {
        time = v_extra.z;
    }
    MP float scotopic = v_extra.w;
    float cloudTime = TimeOfDay.x * 1200.0;

    MP vec3 sunDir = v_skyPack0.xyz;
    MP float dayFactor = v_skyPack0.w;
    MP vec3 horAnti = v_skyPack1.xyz;
    MP float goldenFactor = v_skyPack1.w;
    MP vec3 horSun = v_skyPack2.xyz;
    MP float nightFactor = v_skyPack2.w;
    MP vec3 midAnti = v_skyPack3.xyz;
    MP float sunFresnel = v_skyPack3.w;
    MP vec3 midSun = v_skyPack4.xyz;
    MP vec3 skyZenith = v_skyPack5.xyz;
    MP vec3 activeCol = v_skyPack6.xyz;
    MP vec3 cloudLit = v_skyPack7.xyz;
    MP vec3 cloudShade = v_skyPack8.xyz;
    MP vec3 cloudRim = v_skyPack9.xyz;
    MP vec3 fogAP1 = vec3(v_skyPack5.w, v_skyPack6.w, v_skyPack7.w);

    MP vec3 sunGlow = mix(DAY_SUN_GLOW_AP1, GOLD_SUN_GLOW_AP1, goldenFactor)
                    * mix(1.20, 1.85, goldenFactor)
                    * smoothstep(-0.16, 0.12, sunDir.y) * (1.0 - rainFactor * 0.92);
    MP vec3 moonGlow = MOON_GLOW_BASE_AP1 * nightFactor * 0.25 * (1.0 - rainFactor * 0.92);

    MP float sunGoldWeight = smoothstep(0.0, 0.60, goldenFactor);
    MP vec3 sunDiscCol = fromSRGB(mix(vec3(1.0, 1.0, 1.0), vec3(1.0, 0.78, 0.28), sunGoldWeight)) * mix(4.5, 4.0, sunGoldWeight);
    MP vec3 sunRight = normalize(cross(sunDir, vec3(0.0, 1.0, 0.0)));
    MP vec3 sunUp = cross(sunRight, sunDir);

    gl_FragColor = evaluateSkyPrecomputed(
        worldPos,
        CameraPosition.xyz,
        time,
        cloudTime,
        isUnderwater,
        rainFactor,
        exposure,
        scotopic,
        sunDir,
        dayFactor,
        goldenFactor,
        nightFactor,
        horAnti,
        horSun,
        midAnti,
        midSun,
        skyZenith,
        sunGlow,
        moonGlow,
        activeCol,
        cloudLit,
        cloudShade,
        cloudRim,
        sunDiscCol,
        sunRight,
        sunUp,
        fogAP1,
        sunFresnel
    );
#else
    gl_FragColor = vec4_splat(0.0);
#endif
}
