import HeroArt

extension ToyShader {
    /// The Harbour's sky and sea. One for the whole app, compiled once (ADR-0146 §5).
    static let sea = ToyShader(source: seaShader, passes: [Pass("sea", vertex: "whole", fragment: "harbour")])
}

let seaShader = """
#include <metal_stdlib>
using namespace metal;

struct Look {
    float2 size, texels;
    float4 finger, hint, beam;
    float horizon, time, night, unit;
    float cell, count, turn, spare;
};
struct Light { float4 place, color; };
struct Dot { float4 at [[position]]; float2 uv; };

vertex Dot whole(uint i [[vertex_id]]) {
    float2 p = float2((i << 1) & 2, i & 2);
    return { float4(p * float2(2, -2) + float2(-1, 1), 0, 1), p };
}

static float3 hex(uint c) { return float3((c >> 16) & 255, (c >> 8) & 255, c & 255) / 255.0; }

static float chance(float2 p) {
    float3 q = fract(float3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}
static float cloudy(float2 p) {
    float2 i = floor(p), f = fract(p);
    f = f * f * (3 - 2 * f);
    return mix(mix(chance(i), chance(i + float2(1, 0)), f.x), mix(chance(i + float2(0, 1)), chance(i + 1), f.x), f.y);
}

// A soft surface out of four linear readings.
static float4 smoothRead(texture2d<float> t, float2 p) {
    constexpr sampler s(filter::linear, address::clamp_to_edge);
    float2 size = float2(t.get_width(), t.get_height());
    p -= 0.5;
    float2 f = fract(p), i = p - f;
    float2 f2 = f * f, f3 = f2 * f;
    float2 w0 = (1 - f) * (1 - f) * (1 - f) / 6, w1 = (4 - 6 * f2 + 3 * f3) / 6;
    float2 w2 = (1 + 3 * f + 3 * f2 - 3 * f3) / 6, w3 = f3 / 6;
    float2 g0 = w0 + w1, g1 = w2 + w3;
    float2 a = (i - 0.5 + w1 / g0) / size, b = (i + 1.5 + w3 / g1) / size;
    return (t.sample(s, a) * g0.x + t.sample(s, float2(b.x, a.y)) * g1.x) * g0.y
        + (t.sample(s, float2(a.x, b.y)) * g0.x + t.sample(s, b) * g1.x) * g1.y;
}

static float3 steps(float3 a, float3 b, float3 c, float3 d, float3 e, float t) {
    float3 r = mix(a, b, smoothstep(0.0, 0.3, t));
    r = mix(r, c, smoothstep(0.22, 0.6, t));
    r = mix(r, d, smoothstep(0.5, 0.84, t));
    return mix(r, e, smoothstep(0.78, 1.0, t));
}

static float3 air(float2 p, constant Look &k) {
    float t = saturate(p.y / k.horizon);
    float3 dusk = steps(hex(0x1B2150), hex(0x3F3578), hex(0x7E4786), hex(0xC9667C), hex(0xF2A06A), t);
    float3 night = steps(hex(0x090E2C), hex(0x121A45), hex(0x272C63), hex(0x4A3D74), hex(0x8A5A72), t);
    float3 c = mix(dusk, night, k.night);
    float2 sun = (p - float2(k.size.x * 0.5, k.horizon)) / float2(250, 110) / k.unit;
    c += hex(0xFFC27A) * exp(-dot(sun, sun) * 1.7) * mix(0.42, 0.14, k.night);
    float drift = k.time * 0.006;
    float bank = cloudy(float2(p.x / 120 / k.unit + drift, p.y / 13 / k.unit)) * 0.62
        + cloudy(float2(p.x / 47 / k.unit - drift, p.y / 6 / k.unit + 9)) * 0.38;
    float bright = smoothstep(0.52, 0.86, bank) * smoothstep(0.15, 0.6, t);
    return mix(c, mix(hex(0xF7A58C), hex(0x5A4A80), max(k.night, 1 - t)), bright * 0.42);
}

// How high the far and the near hills stand at x.
static float2 hills(float x, constant Look &k) {
    float w = k.size.x, q = x / k.unit;
    float gap = smoothstep(0.30, 0.56, x / w) * (1 - smoothstep(0.62, 0.84, x / w));
    float far = (33 + 11 * sin(q * 0.014 + 0.6) + 5 * sin(q * 0.037)) * (1 - gap);
    float near = (19 + 7 * sin(q * 0.021 + 2.2) + 3 * sin(q * 0.061 + 1)) * (1 - smoothstep(0.1, 0.44, x / w));
    near = max(near, (13 + 5 * sin(q * 0.03)) * smoothstep(0.82, 1.0, x / w));
    return float2(far, near) * k.unit;
}

static float3 land(float2 p, float3 sky, float soft, constant Look &k) {
    float2 high = hills(p.x, k);
    float up = k.horizon - p.y;
    float3 far = mix(hex(0x6A4A7C), hex(0x2A2A58), k.night), near = mix(hex(0x43386A), hex(0x1C1F47), k.night);
    // Lighter at its foot, where the mist lies.
    float mist = exp(-max(0.0, up) / (9 * k.unit)) * 0.3;
    float3 c = mix(sky, mix(far, hex(0xB97F8F), mist * (1 - 0.6 * k.night)), smoothstep(soft, -soft, up - high.x));
    return mix(c, mix(near, hex(0x8C6488), mist * (1 - 0.6 * k.night)), smoothstep(soft, -soft, up - high.y));
}

static float2 breeze(float2 p, float s, constant Look &k) {
    float z = 1 / (0.34 + s);
    float2 q = float2((p.x - k.size.x * 0.5) / k.unit * z * 0.015, z * 8);
    float2 g = 0;
    float t = k.time;
    const float4 waves[8] = { float4(0.30, 0.95, 3.1, 0.9), float4(-0.45, 0.89, 4.3, 1.15), float4(0.75, 0.66, 5.2, 1.3),
        float4(-0.85, 0.52, 6.7, 1.6), float4(0.12, 0.99, 8.3, 1.9), float4(0.55, -0.83, 11.0, 2.3),
        float4(0.35, 0.94, 17.0, 2.6), float4(-0.62, 0.78, 25.0, 3.1) };
    for (int i = 0; i < 8; i++) {
        float4 w = waves[i];
        float wander = 1.4 * sin(dot(q, float2(0.7, -0.4)) + i * 1.7 + t * 0.1);
        g += w.xy * cos(dot(w.xy, q) * w.z + t * w.w + i * 2.1 + wander) * (1.15 / w.z + 0.04)
            * (i < 6 ? 1.0 : smoothstep(0.1, 0.5, s));
    }
    return g * mix(0.26, 1.0, smoothstep(0.0, 0.5, s));
}

fragment float4 harbour(Dot in [[stage_in]], constant Look &k [[buffer(0)]], constant Light *lights [[buffer(1)]],
                        texture2d<float> surface [[texture(0)]]) {
    float2 p = in.uv * k.size;
    float u = k.unit;
    int count = int(k.count);
    float3 c;
    float lamp = k.beam.z;
    if (p.y < k.horizon) {
        c = land(p, air(p, k), 0.6, k);
        // The beam goes round: long to the sides, short towards us.
        float side = cos(k.turn), toUs = sin(k.turn);
        float2 q = p - k.beam.xy, way = normalize(float2(side, 0.05 + 0.1 * toUs));
        float along = dot(q, way), off = abs(q.x * way.y - q.y * way.x);
        float reach = (60 + 330 * abs(side)) * u, wide = 3 * u + max(0.0, along) * (0.1 + 0.07 * max(0.0, toUs));
        float ray = smoothstep(0.0, 14 * u, along) * exp(-max(0.0, along) / reach * 1.9) * exp(-off * off / (wide * wide) * 1.6);
        c += hex(0xFFE9B0) * ray * lamp * 0.5 * smoothstep(0.02, 0.4, abs(side));
        // His light, in the air.
        float d = length(p - k.finger.xy) / (64 * u);
        c += hex(0xFFC56E) * k.finger.z * (0.34 * exp(-d * d * 1.6) + 0.07 * exp(-d));
    } else {
        float s = (p.y - k.horizon) / max(1.0, k.size.y - k.horizon);
        float4 water = smoothRead(surface, float2(p.x, p.y - k.horizon) / k.cell + 0.5);
        float2 small = breeze(p, s, k);
        float2 tilt = small * 0.17 + water.zw * float2(1.7, 2.1);
        float near = 0.4 + 0.6 * s;

        // What is above, upside down, and broken by the waves.
        float down = p.y - k.horizon;
        float2 up = float2(p.x + tilt.x * (30 + 80 * s) * u, k.horizon - abs(down * 0.62 + tilt.y * (14 + 120 * s) * u) - 0.5);
        float3 mirror = land(up, air(up, k), (3 + 8 * s) * u, k);
        float3 deep = mix(mix(hex(0x54497F), hex(0x1C2A5C), smoothstep(0.0, 0.8, s)),
                          mix(hex(0x232857), hex(0x0E1846), smoothstep(0.0, 0.8, s)), k.night * 0.85);
        float glance = mix(0.82, 0.30, smoothstep(0.0, 0.75, s)) + clamp(-tilt.y, -0.25, 0.5) * 0.4;
        c = mix(deep, mirror, saturate(glance));
        // The backs of the waves are dark and their faces catch the sky.
        c *= 1 + clamp(-tilt.y * 0.55, -0.35, 0.4);
        c += mix(hex(0xE79A90), hex(0x6670B8), k.night) * smoothstep(0.07, 0.5, -tilt.y) * 0.27 * near;

        // The last of the sun.
        float path = exp(-pow((p.x - k.size.x * 0.5 + tilt.x * 120 * u) / ((34 + 70 * s) * u), 2.0));
        c += hex(0xFFC08A) * path * smoothstep(0.02, 0.2, -tilt.y + 0.05) * exp(-s * 2.6) * mix(0.5, 0.14, k.night);

        // His light: it lies on the water, comes up through it and shines on every slope that faces it.
        for (int i = 0; i < 2; i++) {
            float4 f = i == 0 ? k.finger : k.hint;
            if (f.z < 0.004) continue;
            float size = u * (0.4 + 0.6 * saturate((f.y - k.horizon) / (k.size.y - k.horizon)));
            float2 q = (p - f.xy + tilt * float2(15, 11) * u) / size * float2(1, 1.6);
            float d = length(q);
            float2 away = normalize((p - f.xy) * float2(1, 1.6) + 0.001);
            float core = exp(-d * d / 520), body = exp(-d * d / 4200), wide = exp(-d / 84);
            float faces = dot(water.zw * float2(1.5, 2.4) + small * 0.09, away);
            // It takes the blue out of the water first, so that gold stays gold.
            c *= 1 - min(1.0, f.z) * (body * 0.85 + wide * 0.35) * float3(0.10, 0.36, 0.78);
            c += f.z * (hex(0xFFE29A) * core * 0.62 + hex(0xFFA23C) * body * 0.52 + hex(0xE8662F) * wide * 0.22);
            c += f.z * hex(0xFFD08A) * smoothstep(0.0, 0.75, faces) * exp(-d / 120) * 1.1;
        }

        // Where it has been the sea goes on shining for a while, with small sparks in it.
        float trail = water.y;
        // Small round ones, each coming and going in its own slow time.
        float2 bed = (p + water.zw * 16 * u) * float2(1, 1.5) / (8.5 * u * mix(0.7, 1.0, s));
        float2 one = floor(bed), in1 = fract(bed) - 0.5;
        float2 spot = float2(chance(one + 3.1), chance(one + 17.7)) * 0.5 - 0.25;
        float spark = exp(-dot(in1 - spot, in1 - spot) * 85) * smoothstep(0.1, 1.0, sin(k.time * 2.1 + chance(one + 8.3) * 60))
            * step(0.45, chance(one + 29.0));
        c *= 1 - min(1.0, trail) * float3(0.0, 0.16, 0.42);
        c += hex(0xF5823A) * trail * 0.36 + hex(0xFFB648) * trail * trail * 0.26
            + hex(0xFFF0C4) * spark * smoothstep(0.02, 0.4, trail) * 0.8;

        // The beam goes over the water.
        float2 from = float2(p.x - k.beam.x, down * 2.1 + 6);
        float gap = atan2(from.y, from.x) - k.turn;
        gap = abs(gap - 6.28318 * round(gap / 6.28318));
        float far = length(from) / (520 * u);
        c += hex(0xFFE3A0) * lamp * exp(-gap * gap * 55) * exp(-far * 1.2) * (0.16 + 0.55 * smoothstep(0.0, 0.4, -tilt.y));

        for (int i = 0; i < count; i++) {
            float4 at = lights[i].place, color = lights[i].color;
            float below = p.y - at.z;
            if (color.w < 0.004 || below < -1) continue;
            float long_ = max(6.0, (at.z - at.y) * 0.9);
            float along = below / long_;
            float strong = smoothstep(0.0, 0.5, along) * exp(-max(0.0, along - 0.9) * 1.15);
            float dx = p.x - at.x + tilt.x * (16 + min(below, 120.0 * u) * 0.75);
            float w = at.w * (0.07 + 0.055 * min(along, 3.0));
            float line = exp(-dx * dx / (w * w)) + 0.28 * exp(-dx * dx / (w * w * 9));
            line *= 0.72 + 0.6 * smoothstep(-0.2, 0.4, -tilt.y);
            c += color.rgb * color.w * strong * line * 0.62;
        }
    }
    // Every lamp has its own small air.
    for (int i = 0; i < count; i++) {
        float4 at = lights[i].place, color = lights[i].color;
        float d = length(p - at.xy) / at.w;
        c += color.rgb * color.w * (0.42 * exp(-d * d * 7) + 0.13 * exp(-d * 3));
    }
    // Bright things bend towards white and never break.
    float top = max(c.r, max(c.g, c.b));
    c = mix(c, c / max(top, 1.0) + max(0.0, top - 1) * 0.45, smoothstep(0.9, 1.1, top));
    c += (chance(in.at.xy + fract(k.time) * 60) - 0.5) / 200;
    return float4(saturate(c), 1);
}
"""
