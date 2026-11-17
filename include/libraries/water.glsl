#ifndef LIBRARIES_WATER_GLSL
#define LIBRARIES_WATER_GLSL

#include <libraries/common.glsl>

MP vec2 waterGrad(HP vec2 p, MP float dist, HP float time) {
    if (dist >= 100.0) {
        return vec2_splat(0.0);
    }
    HP float t = time * 0.50;
    HP vec2 phase1 = vec2(
        dot(p, vec2(0.7071, 0.7071)) * 0.55 + t * 0.70,
        dot(p, vec2(-0.60, 0.80)) * 0.95 - t * 0.85
    );
    HP vec2 phase2 = vec2(
        dot(p, vec2(0.45, -0.89)) * 1.45 + t * 1.10,
        dot(p, vec2(-0.89, -0.45)) * 2.10 - t * 1.30
    );
    MP vec2 s1 = fastSin2(fract(phase1 * 0.15915494) * 6.2831853);
    MP vec2 s2 = fastSin2(fract(phase2 * 0.15915494) * 6.2831853);
    MP vec2 g = vec2(0.7071, 0.7071) * (0.0055 * s1.x)
              + vec2(-0.60, 0.80) * (0.0035 * s1.y)
              + vec2(0.45, -0.89) * (0.0018 * s2.x)
              + vec2(-0.89, -0.45) * (0.0010 * s2.y);
    return g * (1.0 - smoothstep(30.0, 95.0, dist));
}

MP vec3 waterSurfaceNormal(HP vec3 q, MP vec3 nOut, MP float dist, HP float time) {
    if (dist >= 100.0) {
        return nOut;
    }
    if (nOut.y > 0.5) {
        MP vec2 g = waterGrad(q.xz, dist, time);
        MP vec3 wn = vec3(-g.x, 1.0, -g.y);
        return wn * inversesqrt(dot(wn, wn));
    }
    bool xFace = abs(nOut.x) > 0.5;
    HP vec2 uv = xFace ? vec2(q.z, q.y) : vec2(q.x, q.y);
    uv += xFace ? 13.0 * nOut.x : 29.0 * nOut.z;
    MP vec2 g = waterGrad(uv, dist, time) * 0.5;
    MP vec3 t1 = xFace ? vec3(0.0, 0.0, 1.0) : vec3(1.0, 0.0, 0.0);
    MP vec3 wn = nOut - g.x * t1 - g.y * vec3(0.0, 1.0, 0.0);
    return wn * inversesqrt(dot(wn, wn));
}

MP vec2 evalRainRippleLayer(HP vec2 p, HP float t, HP vec2 offset, HP float scale, HP float speed) {
    HP vec2 coord = p * scale + offset;
    HP vec2 cell = floor(coord);
    HP vec2 f = coord - cell - vec2_splat(0.5);

    HP vec2 h = fract(sin(vec2(dot(cell, vec2(127.1, 311.7)), dot(cell, vec2(269.5, 183.3)))) * 43758.5453);
    HP vec2 dropPos = (h - vec2_splat(0.5)) * 0.45;
    HP vec2 dPos = f - dropPos;
    HP float dist = length(dPos);

    HP float prog = fract(t * speed + h.x * 2.37 + h.y * 1.63);
    HP float radius = prog * 0.45;
    HP float x = dist - radius;

    if (x < 0.01 && dist > 1e-4) {
        HP float fade = (1.0 - prog) * min(prog * 10.0, 1.0);
        HP float wave = sin(x * 50.0) * exp(x * 16.0) * fade;
        return (dPos / dist) * wave;
    }
    return vec2_splat(0.0);
}

MP vec2 evalRainRipple(HP vec2 pos, HP float time) {
    MP vec2 r1 = evalRainRippleLayer(pos, time, vec2(0.0, 0.0), 1.2, 1.4);
    MP vec2 r2 = evalRainRippleLayer(pos, time, vec2(0.37, 0.59), 1.7, 1.9);
    MP vec2 r3 = evalRainRippleLayer(pos, time, vec2(0.71, 0.28), 0.95, 1.1);
    return (r1 + r2 + r3) * 0.35;
}

#endif
