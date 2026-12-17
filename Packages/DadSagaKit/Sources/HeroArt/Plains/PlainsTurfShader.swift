extension ToyShader {
    /// The Plains' grass. One for the whole app, compiled once (ADR-0146 §5).
    package static let plainsTurf = ToyShader(source: PlainsTurfShader.source, passes: [
        Pass("blade", vertex: "bladeVertex", fragment: "bladeFragment", samples: 4, isBlended: true),
        Pass("oval", vertex: "ovalVertex", fragment: "ovalFragment", samples: 4, isBlended: true)
    ])
}

/// The blades, the dew and the light on them.
enum PlainsTurfShader {
    static let source = """
    #include <metal_stdlib>
    using namespace metal;

    struct Blade { float2 root, bend; float height, width, dew, dice, tone, drop, tall, depth; };
    struct Oval { float2 centre, halfSize; float turn, water; float2 spare; float4 color; };
    struct Light {
        float2 size, sun, hand, patch;
        float top, high, handShown, handScale, patchShown, patchReach, time, pixel;
    };
    struct BladeOut {
        float4 position [[position]];
        float2 place;
        float2 bead;       // across the bead, -1 to 1
        float along, across, lift;
        float dew, tone, depth, dice;
        float kind [[flat]]; // 0 a blade, 1 a bead, 2 a glint
    };

    static float4 onScreen(float2 place, constant Light &light) {
        return float4(place.x / light.size.x * 2 - 1, 1 - place.y / light.size.y * 2, 0, 1);
    }

    vertex BladeOut bladeVertex(uint id [[vertex_id]], uint which [[instance_id]],
                                const device Blade *blades [[buffer(0)]], constant Light &light [[buffer(1)]]) {
        Blade blade = blades[which];
        BladeOut out;
        out.dew = blade.dew; out.tone = blade.tone; out.depth = blade.depth; out.dice = blade.dice;
        out.bead = 0;
        float square = dot(blade.bend, blade.bend);
        float sine = 1 - square / 6 * (1 - square / 20), cosine = 1 - square / 2 * (1 - square / 12);
        float acrossTip = blade.bend.x * sine * blade.height;
        float high = blade.height * (cosine - blade.bend.y * sine * 0.45);
        float2 root = blade.root, tip = root + float2(acrossTip, -high);
        float2 bow = root + float2(acrossTip * 0.22, -high * 0.62 - blade.height * 0.06);
        const float2 corners[6] = { float2(0, -1), float2(0, 1), float2(1, -1), float2(1, -1), float2(0, 1), float2(1, 1) };
        float2 corner = corners[id % 6];
        float scale = 0.6 + 0.62 * max(0.0, blade.depth);
        float2 place;
        if (id < 48) {
            float part = (float(id / 6) + corner.x) / 8, rest = 1 - part;
            float2 middle = rest * rest * root + 2 * rest * part * bow + part * part * tip;
            float2 along = rest * (bow - root) + part * (tip - bow) + float2(0, -0.001);
            float2 side = normalize(float2(-along.y, along.x));
            // Narrower again at the root, so that none ends in a square.
            float half_ = blade.width * 0.5 * (1 - part * part) * (0.35 + 0.65 * smoothstep(0.0, 0.26, part));
            if (blade.tall > 0.5) {
                // A thin stalk with a seed head.
                half_ = blade.width * 0.30 * (1 - part) + blade.width * 0.85 * sin(3.14159 * saturate((part - 0.62) / 0.38));
            }
            place = middle + side * corner.y * half_;
            out.kind = 0;
            out.along = part;
            out.across = corner.y;
            out.lift = (root.y - place.y) / (27 * scale);
        } else {
            // The bead of dew on its tip; one in thirty is a glint that comes and goes slowly.
            float grown = saturate((blade.dew - 0.3) * 1.5);
            float turn = fract(blade.dice * 37.7);
            bool glints = turn < 0.10;
            float shine = glints ? saturate(sin(light.time * 0.9 + blade.dice * 60) * 1.3 - 0.3) : 0;
            float radius = blade.drop * grown * (1.15 + blade.dice * 0.95) * scale;
            out.kind = glints && shine > 0 ? 2 : 1;
            if (out.kind > 1.5) radius *= 1 + 4.2 * shine;
            place = tip + float2(0, radius * 0.15) + float2(corner.x * 2 - 1, corner.y) * radius;
            out.bead = float2(corner.x * 2 - 1, corner.y);
            out.along = 1; out.across = 0; out.lift = 1;
        }
        out.place = place;
        out.position = onScreen(place, light);
        return out;
    }

    /// The soft shade under his palm. His own finger is there: a drawn hand would only hide the grass and the child.
    static float handShade(float2 place, constant Light &light) {
        if (light.handShown < 0.01) return 0;
        float2 at = (place - light.hand - float2(3, 6) * light.handScale) / (light.handScale * float2(50, 38));
        return light.handShown * (1 - smoothstep(0.15, 1.0, length(at)));
    }

    fragment float4 bladeFragment(BladeOut in [[stage_in]], constant Light &light [[buffer(1)]]) {
        float shade = handShade(in.place, light);
        if (in.kind > 0.5) {
            float far = length(in.bead);
            float alpha;
            float3 color;
            if (in.kind > 1.5) {
                // Four soft rays.
                float2 ray = abs(in.bead);
                float star = saturate(1 - (ray.x * 9 * ray.y + max(ray.x, ray.y)));
                alpha = saturate(star * star * 2.2 + (1 - smoothstep(0.10, 0.26, far)));
                color = float3(1, 0.99, 0.90);
            } else {
                alpha = (1 - smoothstep(0.82, 1.0, far)) * 0.95;
                float light_ = 1 - smoothstep(0.1, 0.75, length(in.bead - float2(-0.28, -0.32)));
                color = mix(float3(0.72, 0.88, 0.86), float3(1, 1, 0.98), saturate(light_ + in.bead.y * 0.35 + 0.15));
                color = mix(color, float3(0.86, 0.93, 0.86), saturate(0.5 - in.depth * 0.9));
            }
            color *= 1 - 0.45 * shade;
            return float4(color * alpha, alpha);
        }
        float wet = smoothstep(0.1, 0.95, in.dew);
        float3 rootBare = mix(float3(0.13, 0.41, 0.17), float3(0.10, 0.37, 0.18), in.tone);
        float3 tipBare = mix(float3(0.66, 0.88, 0.29), float3(0.46, 0.78, 0.28), in.tone);
        float3 rootWet = mix(float3(0.24, 0.53, 0.32), float3(0.20, 0.48, 0.32), in.tone);
        float3 tipWet = mix(float3(0.88, 0.98, 0.74), float3(0.73, 0.93, 0.70), in.tone);
        float rise = saturate(in.lift * 0.72 + in.along * 0.28);
        rise = rise * (0.55 + 0.45 * rise);
        float3 color = mix(mix(rootBare, rootWet, wet), mix(tipBare, tipWet, wet), rise);
        // One half of every blade has the light, and no two are quite the same green.
        color *= 1 + in.across * 0.07 + (in.dice - 0.5) * 0.16;
        // Low sun from behind: it shines through the tips near it.
        float low = 1 - light.high;
        float near = 1 - saturate(distance(in.place, float2(light.sun.x, light.top)) / (light.size.y * 0.8));
        color = mix(color, float3(1.0, 0.86, 0.47), near * near * rise * (0.26 + 0.34 * low));
        color = mix(color, float3(0.10, 0.28, 0.34), (1 - near) * 0.10 * low * (1 - rise * 0.5));
        // The haze of the far grass.
        color = mix(color, mix(float3(0.80, 0.93, 0.70), float3(1.0, 0.95, 0.66), near * 0.6), saturate(0.44 - in.depth * 1.05));
        if (light.patchShown > 0.01) {
            float2 at = (in.place - light.patch) / light.patchReach;
            at.y *= 1.6;
            float glow = light.patchShown * saturate(1 - length(at));
            color = mix(color, float3(1.0, 0.95, 0.62), min(1.0, glow * 1.6) * (0.38 + 0.52 * rise));
        }
        color = mix(color, float3(0.03, 0.20, 0.15), shade * 0.46);
        return float4(color, 1);
    }

    struct OvalOut {
        float4 position [[position]];
        float2 at;
        float2 halfSize [[flat]];
        float4 color [[flat]];
        float water [[flat]];
        float2 up [[flat]];
    };

    vertex OvalOut ovalVertex(uint id [[vertex_id]], uint which [[instance_id]],
                              const device Oval *ovals [[buffer(0)]], constant Light &light [[buffer(1)]]) {
        Oval oval = ovals[which];
        const float2 corners[6] = { float2(-1, -1), float2(1, -1), float2(-1, 1), float2(-1, 1), float2(1, -1), float2(1, 1) };
        float cosine = cos(oval.turn), sine = sin(oval.turn);
        float2 halfSize = oval.halfSize + light.pixel;
        float2 at = corners[id] * halfSize;
        OvalOut out;
        out.position = onScreen(oval.centre + float2(at.x * cosine - at.y * sine, at.x * sine + at.y * cosine), light);
        out.at = at;
        out.halfSize = oval.halfSize;
        out.color = oval.color;
        out.water = oval.water;
        out.up = float2(-sine, -cosine);
        return out;
    }

    fragment float4 ovalFragment(OvalOut in [[stage_in]], constant Light &light [[buffer(1)]]) {
        float far = length(in.at / in.halfSize);
        float edge = light.pixel * 1.2 / min(in.halfSize.x, in.halfSize.y);
        float alpha = (1 - smoothstep(1 - edge, 1 + edge * 0.4, far)) * in.color.a;
        float3 color = in.color.rgb;
        if (in.water > 0.5) {
            // Darker at the edge, the light on top.
            float2 spot = in.at / in.halfSize.y - in.up * 0.38;
            color = mix(color, float3(0.52, 0.76, 0.86), smoothstep(0.45, 1.0, far) * 0.8);
            color = mix(color, float3(1), 1 - smoothstep(0.18, 0.5, length(spot)));
            alpha *= 0.94;
        }
        return float4(color * alpha, alpha);
    }
    """
}
