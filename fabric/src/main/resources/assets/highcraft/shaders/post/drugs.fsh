#version 330
#extension GL_ARB_separate_shader_objects : require

// HighCraft - full-screen effect for drug states, grown out of the one of 1.21.1.
// Every trip has its own look: weights of twelve forms, palette, size .. are rolled by TripStyle, the colours of the other drugs by HighTint.
// All intensities are 0..1 and written by the client every frame (DrugPostEffect).

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

// only vec4 or groups of four floats, same order as in post_effect/drugs.json and DrugPostEffect
layout(std140) uniform DrugsConfig {
    float HcTime;
    float Stoned;
    float Trip;
    float Rush;
    float Sedated;
    float Withdrawal;
    float Overdose;
    float Acid;
    float Meth;
    float Ecstasy;
    float TripClock;
    float AcidClock;
    vec4 View;       // yaw and pitch in heights of the screen; z: drunk
    vec4 TripForms;  // melting, breathing, mandala, swirl
    vec4 MoreForms;  // ripples, lace | shards, echoes
    vec4 AcidForms;  // kaleidoscope, tunnel, honeycomb, liquid
    vec4 TripLook;   // size, how far the palette replaces the colours, strength of the lines, segments
    vec4 TripA;      // three colours of the palette; w: dark, direction, -
    vec4 TripB;
    vec4 TripC;
    vec4 AcidLook;
    vec4 AcidA;
    vec4 AcidB;
    vec4 AcidC;
    vec4 StonedTint; // colour, w: mood 0..1
    vec4 RushTint;
    vec4 SedatedTint;
    vec4 MethTint;
    vec4 EcstasyTint;
    vec4 GloomTint;  // mix of the colours of withdrawal, crash and comedown
};

#define Drunk View.z

layout(location = 0) out vec4 fragColor;

vec3 rgb2hsv(vec3 c) {
    vec4 K = vec4(0.0, -1.0 / 3.0, 2.0 / 3.0, -1.0);
    vec4 p = mix(vec4(c.bg, K.wz), vec4(c.gb, K.xy), step(c.b, c.g));
    vec4 q = mix(vec4(p.xyw, c.r), vec4(c.r, p.yzx), step(p.x, c.r));
    float d = q.x - min(q.w, q.y);
    float e = 1.0e-10;
    return vec3(abs(q.z + (q.w - q.y) / (6.0 * d + e)), d / (q.x + e), q.x);
}

vec3 hsv2rgb(vec3 c) {
    vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
    vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
    return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
}

vec3 blurSample(vec2 uv, float radius) {
    vec2 o = radius / InSize;
    vec3 s = texture(InSampler, uv).rgb * 0.2;
    s += texture(InSampler, uv + vec2( o.x, 0.0)).rgb * 0.1;
    s += texture(InSampler, uv + vec2(-o.x, 0.0)).rgb * 0.1;
    s += texture(InSampler, uv + vec2(0.0,  o.y)).rgb * 0.1;
    s += texture(InSampler, uv + vec2(0.0, -o.y)).rgb * 0.1;
    s += texture(InSampler, uv + vec2( o.x,  o.y)).rgb * 0.1;
    s += texture(InSampler, uv + vec2(-o.x,  o.y)).rgb * 0.1;
    s += texture(InSampler, uv + vec2( o.x, -o.y)).rgb * 0.1;
    s += texture(InSampler, uv + vec2(-o.x, -o.y)).rgb * 0.1;
    return s;
}

float hash(vec2 p) {
    p = fract(p * vec2(0.12334, 0.45621) + vec2(0.31, 0.73));
    p += dot(p, p.yx + 19.19);
    return fract((p.x + p.y) * p.x * 43.17);
}

vec2 hash2(vec2 p) {
    return vec2(hash(p), hash(p + 71.7));
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

float fbm(vec2 p) {
    return noise(p) * 0.55 + noise(p * 2.03 + 11.3) * 0.3 + noise(p * 4.1 + 27.1) * 0.15;
}

/** Cells that slowly move. xy: from here to the middle of the cell, z: distance to its edge, w: random value of the cell. */
vec4 cells(vec2 p, float t) {
    vec2 base = floor(p), f = fract(p);
    float first = 9.0, second = 9.0, id = 0.0;
    vec2 toMiddle = vec2(0.0);
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            vec2 cell = vec2(float(x), float(y));
            vec2 h = hash2(base + cell);
            vec2 d = cell + 0.5 + 0.38 * sin(t + 6.2831853 * h) - f;
            float dist = length(d);
            if (dist < first) {
                second = first;
                first = dist;
                toMiddle = d;
                id = h.x;
            } else if (dist < second) {
                second = dist;
            }
        }
    }
    return vec4(toMiddle, second - first, id);
}

/** Once around the three colours of a trip. */
vec3 palette(float x, vec3 a, vec3 b, vec3 c) {
    float f = fract(x) * 3.0;
    float s = smoothstep(0.0, 1.0, fract(f));
    return f < 1.0 ? mix(a, b, s) : f < 2.0 ? mix(b, c, s) : mix(c, a, s);
}

vec2 turn(vec2 p, float a) {
    float s = sin(a), c = cos(a);
    return vec2(c * p.x - s * p.y, s * p.x + c * p.y);
}

/** Changes the grey balance towards a colour, without getting darker. */
vec3 tinted(vec3 col, vec3 tint, float strength) {
    return col * (1.0 + (tint - dot(tint, vec3(0.3333))) * strength);
}

void main() {
    vec2 oneTexel = 1.0 / InSize;
    float t = HcTime;
    vec2 uv = texCoord;

    // ---------- Distortion ----------
    float aspect = InSize.x / max(1.0, InSize.y);
    vec2 q = (uv - 0.5) * vec2(aspect, 1.0); // place on the screen, heights from the middle
    vec2 world = q + View.xy;                // the same, but it stays where it is when the head turns
    float r = length(q);
    float angle = atan(q.y, q.x);
    float outside = 0.3 + 0.7 * smoothstep(0.05, 0.55, r); // calmer where one aims
    vec2 p = q;

    // Mushrooms: soft, organic. Each form bends the picture and draws a pattern that lies on it.
    float tripLine = 0.0, tripHue = 0.0;
    float tt = TripClock;
    if (Trip > 0.01) {
        float size = TripLook.x, n = TripLook.w, way = TripB.w;
        vec2 g = world * size;
        p += Trip * 0.005 * vec2(sin(q.y * 17.0 + tt * 1.7), cos(q.x * 13.0 + tt * 1.3));
        if (TripForms.x > 0.0) { // melting: the world runs down
            float m = TripForms.x;
            float drop = noise(vec2(g.x * 7.0, tt * 0.12));
            p.y += m * Trip * outside * 0.42 * drop * drop * (0.65 + 0.35 * sin(tt * 0.35 + g.x * 2.0)) * (1.1 - uv.y);
            float streak = noise(vec2(g.x * 16.0, g.y * 1.5 + tt * 0.5));
            tripLine += m * smoothstep(0.55, 0.9, streak);
            tripHue += m * (streak + g.y * 0.4);
        }
        if (TripForms.y > 0.0) { // breathing: everything swells and shrinks, contour lines like on wood
            float m = TripForms.y;
            vec2 o = vec2(fbm(g * 2.5 + tt * 0.08), fbm(g * 2.5 + 7.3 - tt * 0.06)) - 0.5;
            p += m * Trip * outside * 0.16 * o * (0.6 + 0.4 * sin(tt * 0.9));
            float h = fbm(g * 2.2 + o * 1.5);
            tripLine += m * (1.0 - smoothstep(0.04, 0.2, abs(fract(h * 8.0 - tt * 0.15) - 0.5)));
            tripHue += m * h * 2.0;
        }
        if (TripForms.z > 0.0) { // mandala: petals open around the middle
            float m = TripForms.z;
            float a = angle + way * tt * 0.08;
            float petals = cos(a * n);
            p *= 1.0 + m * Trip * 0.07 * petals * sin(r * 14.0 * size - tt * 1.2) * outside;
            float rose = sin(r * 20.0 * size - tt + petals * 1.8 + 0.6 * cos(a * n * 2.0 - tt * 0.3));
            tripLine += m * pow(0.5 + 0.5 * rose, 5.0) * smoothstep(0.1, 0.35, r);
            tripHue += m * (r * 1.2 + petals * 0.12);
        }
        if (TripForms.w > 0.0) { // swirl: twists in and out again
            float m = TripForms.w;
            p = turn(p, way * m * Trip * exp(-r * r * 4.0) * smoothstep(0.0, 0.2, r) * sin(tt * 0.3));
            float spiral = sin(angle * floor(n * 0.5 + 0.5) + way * log(r + 0.03) * 7.0 * size - tt * 0.8);
            tripLine += m * pow(0.5 + 0.5 * spiral, 6.0) * smoothstep(0.08, 0.35, r);
            tripHue += m * (log(r + 0.03) * 0.5 + spiral * 0.1);
        }
        if (MoreForms.x > 0.0) { // ripples: as if rain fell into the picture
            float m = MoreForms.x, rings = 0.0;
            for (int i = 0; i < 3; i++) {
                float k = float(i);
                vec2 d = q - vec2(0.55 * aspect * sin(tt * 0.07 + k * 2.1), 0.45 * cos(tt * 0.09 + k * 1.7));
                float dist = length(d);
                float wave = sin(dist * 40.0 * size - tt * 2.6) * exp(-dist * 2.6);
                p += m * Trip * 0.022 * wave * d / (dist + 0.02);
                rings += wave;
                tripHue += m * dist * 0.4;
            }
            tripLine += m * smoothstep(0.2, 0.8, rings);
        }
        if (MoreForms.y > 0.0) { // lace: a glowing net grows over everything, its cells pulse
            float m = MoreForms.y;
            vec4 cell = cells(g * 5.0, tt * 0.2);
            p += m * Trip * outside * 0.045 / size * cell.xy * smoothstep(0.0, 0.4, cell.z) * sin(tt * 0.8 + cell.w * 6.28);
            tripLine += m * (1.0 - smoothstep(0.02, 0.1, cell.z)) * (0.65 + 0.35 * sin(tt * 1.1 + cell.w * 12.0));
            tripHue += m * (cell.w * 0.5 + fbm(g) );
        }
    }

    // LSD: hard, geometric
    float acidLine = 0.0, acidHue = 0.0, acidShift = 0.0;
    float at = AcidClock;
    if (Acid > 0.01) {
        float size = AcidLook.x, n = AcidLook.w, way = AcidB.w;
        vec2 g = world * size;
        p += Acid * 0.004 * vec2(sin(q.y * 25.0 + at * 2.3), sin(q.x * 21.0 - at * 1.9));
        p *= 1.0 - 0.035 * Acid * sin(at * 1.3);
        if (AcidForms.x > 0.0) { // kaleidoscope towards the edges of the screen
            float m = AcidForms.x;
            float seg = 6.2831853 / n;
            float a = abs(mod(angle + way * at * 0.15, seg) - seg * 0.5);
            vec2 mirrored = vec2(cos(a), sin(a)) * r * (1.0 + 0.08 * sin(at * 0.8 + r * 10.0));
            p = mix(p, mirrored, m * min(Acid, 1.0) * smoothstep(0.15, 0.6, r) * 0.55);
            float star = sin(r * 26.0 * size - at * 1.2 + a * 9.0);
            acidLine += m * pow(0.5 + 0.5 * star, 8.0) * smoothstep(0.15, 0.4, r);
            acidHue += m * (r + a);
        }
        if (AcidForms.y > 0.0) { // tunnel: the picture repeats itself into the distance
            float m = AcidForms.y;
            float depth = log2(max(r, 0.02) / 0.2) * 1.3 * size - way * at * 0.18;
            float fold = abs(fract(depth * 0.5) * 2.0 - 1.0);
            vec2 far = q / max(r, 0.001) * 0.2 * exp2(fold * 1.3);
            p = mix(p, far, m * min(Acid, 1.0) * 0.6 * smoothstep(0.2, 0.45, r));
            float rings = 1.0 - smoothstep(0.03, 0.14, abs(fract(depth) - 0.5));
            float spokes = pow(0.5 + 0.5 * cos(angle * n + depth * 1.5), 14.0);
            acidLine += m * max(rings, spokes) * smoothstep(0.12, 0.35, r);
            acidHue += m * depth * 0.35;
        }
        if (AcidForms.z > 0.0) { // honeycomb: every cell is a lens, like the eye of an insect
            float m = AcidForms.z;
            float grid = 7.0 * size;
            vec2 h = world * grid, s1 = vec2(1.0, 1.7320508);
            vec4 middle = floor(vec4(h, h - vec2(0.5, 1.0)) / s1.xyxy) + 0.5;
            vec4 to = vec4(h - middle.xy * s1, h - (middle.zw + 0.5) * s1);
            bool even = dot(to.xy, to.xy) < dot(to.zw, to.zw);
            vec2 hex = even ? to.xy : to.zw;
            float id = hash(even ? middle.xy : middle.zw + 0.5);
            vec2 ah = abs(hex);
            float rim = max(dot(ah, s1 * 0.5), ah.x);
            p -= m * Acid * 0.55 * outside * hex / grid * (0.7 + 0.5 * sin(at * 0.7 + id * 6.28));
            acidLine += m * (smoothstep(0.41, 0.49, rim) + 0.35 * smoothstep(0.75, 1.0, sin(at * 0.9 + id * 40.0)));
            acidHue += m * id * 0.6;
        }
        if (AcidForms.w > 0.0) { // liquid: oil on water
            float m = AcidForms.w;
            vec2 o = vec2(fbm(g * 1.8 + at * 0.1), fbm(g * 1.8 + 5.2 - at * 0.08));
            float h = fbm(g * 1.8 + o * 2.4 + at * 0.05);
            p += m * Acid * outside * 0.3 * (vec2(h, o.y) - 0.47);
            acidLine += m * (0.3 + 0.7 * (1.0 - smoothstep(0.03, 0.2, abs(fract(h * 6.0 + at * 0.1) - 0.5))));
            acidHue += m * h * 3.0;
        }
        if (MoreForms.z > 0.0) { // shards: a broken mirror, each piece shows another place and other colours
            float m = MoreForms.z;
            vec4 cell = cells(g * 2.6, at * 0.05);
            float id = cell.w * 6.2831853;
            p += m * Acid * outside * 0.1 * vec2(sin(id * 3.0 + at * 0.4), cos(id * 5.0 + at * 0.33));
            acidShift += m * (cell.w - 0.5) * 0.7;
            acidLine += m * (1.0 - smoothstep(0.01, 0.05, cell.z));
            acidHue += m * cell.w;
        }
        acidHue += MoreForms.w * r;
    }
    uv = p / vec2(aspect, 1.0) + 0.5;

    // Stoned: slow "breathing"
    uv += Stoned * 0.0035 * vec2(sin(t * 0.9 + uv.y * 6.0), cos(t * 0.7 + uv.x * 5.0));
    // Withdrawal: shaking
    uv += Withdrawal * 0.0018 * vec2(sin(t * 37.0), cos(t * 41.0));
    // Meth: tunnel focus + nervous micro-jitter
    if (Meth > 0.01) {
        float twitch = pow(max(0.0, sin(t * 2.3) * sin(t * 3.7)), 6.0);
        uv += Meth * 0.007 * twitch * vec2(sin(t * 91.0), cos(t * 77.0));
        uv = 0.5 + (uv - 0.5) * (1.0 - 0.05 * Meth - 0.01 * Meth * sin(t * 9.0));
    }
    // Ecstasy: soft swaying, gently "breathing" to the beat
    float danceBeat = pow(max(0.0, sin(t * 6.7)), 6.0);
    uv += Ecstasy * 0.003 * vec2(sin(t * 1.1 + uv.y * 4.0), cos(t * 0.9 + uv.x * 4.0));
    uv = 0.5 + (uv - 0.5) * (1.0 - 0.012 * Ecstasy * danceBeat);
    // Drunk: the room turns slowly
    uv += Drunk * 0.006 * vec2(sin(t * 0.8 + uv.y * 3.0), cos(t * 0.65 + uv.x * 3.0));
    // Overdose: pulsing zoom
    vec2 c = uv - 0.5;
    float pulse = sin(t * 4.0) * 0.5 + 0.5;
    uv = 0.5 + c * (1.0 - Overdose * 0.025 * pulse);
    uv = 1.0 - abs(1.0 - abs(uv)); // mirrored beyond the edges
    uv = clamp(uv, oneTexel, 1.0 - oneTexel);

    // ---------- Chromatic aberration ----------
    float ca = Rush * 0.007 * (0.6 + 0.4 * sin(t * 7.5)) + Trip * 0.004 + Overdose * 0.006 + Acid * 0.007
             + Meth * 0.005 * (0.5 + 0.5 * sin(t * 13.0)) + Ecstasy * 0.004 * danceBeat;
    vec3 col;
    col.r = texture(InSampler, clamp(uv + c * ca, 0.0, 1.0)).r;
    col.g = texture(InSampler, uv).g;
    col.b = texture(InSampler, clamp(uv - c * ca, 0.0, 1.0)).b;

    // LSD, echoes: smaller and smaller copies of the picture in the colours of the trip
    if (Acid * MoreForms.w > 0.01) {
        vec3 echoes = vec3(0.0);
        for (int i = 1; i <= 4; i++) {
            float k = float(i);
            vec2 e = 0.5 + turn(c, AcidB.w * 0.05 * k * sin(at * 0.4)) * (1.0 - k * 0.07 * (1.0 + 0.4 * sin(at * 0.6)));
            echoes = max(echoes, texture(InSampler, clamp(e, 0.0, 1.0)).rgb * palette(k * 0.27 + at * 0.05, AcidA.rgb, AcidB.rgb, AcidC.rgb) * 1.3);
        }
        col = mix(col, max(col * 0.75, echoes), min(1.0, Acid * MoreForms.w) * 0.75);
    }
    // Cocaine rush: the edges rush past
    if (Rush > 0.01) {
        vec3 rushing = vec3(0.0);
        for (int i = 1; i <= 4; i++) rushing += texture(InSampler, 0.5 + (uv - 0.5) * (1.0 - 0.022 * float(i))).rgb * 0.25;
        col = mix(col, rushing, min(1.0, Rush) * (0.3 + 0.6 * RushTint.a) * smoothstep(0.2, 0.6, length(c)));
    }

    // ---------- Blur / double vision ----------
    float blur = Sedated * 1.0 + Stoned * 0.35 + Overdose * 0.6 + Drunk * 0.35;
    if (blur > 0.01) {
        col = mix(col, blurSample(uv, 1.5 + 2.0 * blur), clamp(blur, 0.0, 1.0) * 0.7);
    }
    if (Overdose > 0.01) {
        vec3 ghost = texture(InSampler, clamp(uv + vec2(0.012 * sin(t * 1.5), 0.004 * cos(t * 1.1)) * Overdose, 0.0, 1.0)).rgb;
        col = mix(col, ghost, 0.35 * Overdose);
    }

    // Drunk: seeing double, the two pictures drift apart and together again
    if (Drunk > 0.01) {
        vec2 apart = vec2(0.010 + 0.012 * sin(t * 0.9), 0.004 * cos(t * 0.7)) * Drunk;
        vec3 twin = texture(InSampler, clamp(uv + apart, 0.0, 1.0)).rgb;
        col = mix(col, twin, 0.45 * clamp(Drunk * 1.4, 0.0, 1.0));
        col *= mix(vec3(1.0), vec3(1.06, 1.0, 0.88), Drunk);
    }

    // ---------- Colour grading ----------
    float lum = dot(col, vec3(0.299, 0.587, 0.114));
    // Stoned: richer colours with a cast, and haze that drifts by
    if (Stoned > 0.01) {
        col = mix(vec3(lum), col, 1.0 + 0.35 * Stoned);
        col = tinted(col, StonedTint.rgb, 0.3 * Stoned);
        float haze = fbm(world * 1.7 + vec2(t * 0.05, -t * 0.035)) * fbm(world * 3.1 - vec2(t * 0.04, t * 0.06));
        haze = smoothstep(0.12, 0.5, haze) * (0.35 + 0.65 * smoothstep(0.15, 0.7, r));
        col = mix(col, 0.55 * StonedTint.rgb + 0.4, Stoned * haze * (0.2 + 0.35 * StonedTint.a));
    }

    // Mushrooms: wandering hues, then the palette of this trip, then the pattern of its form
    if (Trip > 0.01) {
        vec3 hsv = rgb2hsv(clamp(col, 0.0, 1.0));
        hsv.x = fract(hsv.x + 0.2 * Trip * sin(tt * 0.35 + q.x * 2.0 + q.y * 3.0));
        hsv.y = min(1.0, hsv.y * (1.0 + 0.6 * Trip) + 0.08 * Trip);
        vec3 tripped = hsv2rgb(hsv);
        vec3 colours = palette(lum * 1.1 + tt * 0.045 + world.x * 0.2 + tripHue * 0.4, TripA.rgb, TripB.rgb, TripC.rgb);
        tripped = mix(tripped, colours * (0.12 + 1.15 * lum), TripLook.y * 0.8);
        tripped += tripLine * TripLook.z * (0.12 + 0.6 * lum) * palette(tripHue + tt * 0.06, TripA.rgb, TripB.rgb, TripC.rgb);
        tripped *= 1.0 - TripA.w * (0.25 + 0.4 * smoothstep(0.2, 0.8, r));
        col = mix(col, tripped, clamp(Trip, 0.0, 1.0));
    }

    // LSD: neon colours and glowing edges
    if (Acid > 0.01) {
        vec2 ex = vec2(oneTexel.x * 1.5, 0.0), ey = vec2(0.0, oneTexel.y * 1.5);
        vec3 gx = texture(InSampler, clamp(uv + ex, 0.0, 1.0)).rgb - texture(InSampler, clamp(uv - ex, 0.0, 1.0)).rgb;
        vec3 gy = texture(InSampler, clamp(uv + ey, 0.0, 1.0)).rgb - texture(InSampler, clamp(uv - ey, 0.0, 1.0)).rgb;
        float edge = clamp((length(gx) + length(gy)) * 1.5, 0.0, 1.0);
        vec3 hsv = rgb2hsv(clamp(col, 0.0, 1.0));
        hsv.x = fract(hsv.x + acidShift + 0.3 * sin(at * 0.25 + r * 3.0));
        hsv.y = min(1.0, hsv.y * 1.8 + 0.25);
        hsv.z = min(1.0, hsv.z * 1.1 + 0.05);
        vec3 acidCol = hsv2rgb(hsv);
        vec3 colours = palette(lum * 1.8 + at * 0.09 + acidHue * 0.5 + acidShift, AcidA.rgb, AcidB.rgb, AcidC.rgb);
        acidCol = mix(acidCol, colours * (0.1 + 1.3 * lum), AcidLook.y * 0.85);
        vec3 light = palette(acidHue + at * 0.12, AcidA.rgb, AcidB.rgb, AcidC.rgb);
        acidCol *= 1.0 - AcidA.w * (0.25 + 0.4 * smoothstep(0.2, 0.8, r));
        acidCol += edge * palette(at * 0.2 + uv.y + uv.x * 0.5, AcidA.rgb, AcidB.rgb, AcidC.rgb) * (1.1 - 0.5 * AcidLook.z);
        acidCol += acidLine * AcidLook.z * (0.2 + 0.7 * lum) * light;
        col = mix(col, acidCol, clamp(Acid, 0.0, 1.0));
    }

    // Cocaine rush: contrast, brightness, sharpness
    if (Rush > 0.01) {
        vec3 sharp = col * 2.0 - blurSample(uv, 1.0);
        col = mix(col, sharp, 0.6 * Rush);
        col = mix(col, (col - 0.5) * 1.35 + 0.56, Rush * 0.7);
        lum = dot(col, vec3(0.299, 0.587, 0.114));
        col = mix(vec3(lum), col, 1.0 + 0.25 * Rush);
        col = tinted(col, RushTint.rgb, 0.45 * Rush);
    }

    // Meth: pale, over-sharpened, harsh contrast with glowing white edges
    if (Meth > 0.01) {
        vec3 blurM = blurSample(uv, 1.2);
        vec3 sharp = col + (col - blurM) * 2.2;
        col = mix(col, sharp, 0.9 * Meth);
        col = mix(col, (col - 0.5) * 1.4 + 0.47, Meth * 0.7);
        float l2 = dot(col, vec3(0.299, 0.587, 0.114));
        col = mix(col, vec3(l2) * (0.35 + 0.75 * MethTint.rgb), 0.5 * Meth);
        vec3 edgeM = abs(col - blurM);
        col += Meth * 1.1 * vec3(dot(edgeM, vec3(0.33))) * MethTint.rgb;
        // something moves in the corner of the eye
        float shadow = smoothstep(0.5, 0.75, fbm(q * 3.0 + vec2(t * 0.5, -t * 0.35)));
        col *= 1.0 - Meth * shadow * smoothstep(0.35, 0.75, r) * (0.25 + 0.5 * MethTint.a);
    }

    // Ecstasy: warm bloom, saturated colours, brightness pulsing to the beat
    if (Ecstasy > 0.01) {
        vec3 bloom = blurSample(uv, 3.0);
        // glow only where there is headroom left, so bright scenes take the colour instead of turning white
        col += Ecstasy * 0.55 * max(bloom - 0.35, 0.0) * EcstasyTint.rgb * 1.25 * (1.0 - clamp(col, 0.0, 1.0));
        float l3 = dot(col, vec3(0.299, 0.587, 0.114));
        col = mix(vec3(l3), col, 1.0 + 0.8 * Ecstasy);
        col = mix(col, tinted(col, EcstasyTint.rgb, 0.4) * 0.93 + EcstasyTint.rgb * 0.05, 0.8 * Ecstasy);
        col *= 1.0 + Ecstasy * 0.09 * danceBeat;
        float sparkle = pow(max(0.0, sin(uv.x * 40.0 + t * 2.0) * sin(uv.y * 30.0 - t * 1.5)), 24.0);
        // sparkles, or lights out of focus that float upwards; most nights have a bit of both
        vec2 b = world * 3.0 - vec2(0.0, t * 0.12);
        vec2 lamp = hash2(floor(b));
        float size = 0.12 + 0.22 * lamp.x;
        float spot = length(fract(b) - (0.35 + 0.3 * lamp));
        float bokeh = (1.0 - smoothstep(size * 0.8, size, spot)) * (0.6 + 0.4 * smoothstep(size * 0.5, size * 0.8, spot))
                * smoothstep(0.45, 0.9, lamp.y) * (0.6 + 0.4 * sin(t * 0.8 + lamp.x * 20.0));
        vec3 party = mix(EcstasyTint.rgb, EcstasyTint.gbr, lamp.x);
        col += Ecstasy * (sparkle * 0.5 * (1.0 - EcstasyTint.a) * EcstasyTint.rgb + bokeh * 0.55 * (0.25 + 0.75 * EcstasyTint.a) * party) * (1.0 - 0.6 * lum);
    }

    // Sedated / withdrawal: desaturated
    lum = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(col, vec3(lum), clamp(Sedated * 0.55 + Withdrawal * 0.6, 0.0, 1.0));
    col = tinted(col, GloomTint.rgb, 0.7 * Withdrawal) * (1.0 - 0.08 * Withdrawal);
    if (Sedated > 0.01) {
        // a warm blanket, and the eyes keep falling shut
        col = tinted(col, SedatedTint.rgb, 0.7 * Sedated) + SedatedTint.rgb * 0.06 * Sedated;
        float nod = pow(max(0.0, sin(t * 0.33 + SedatedTint.a * 6.28) * sin(t * 0.13 + 1.0)), 2.0) * min(1.0, Sedated);
        float lid = 0.62 - 0.42 * nod + 0.03 * q.x * q.x;
        col *= 1.0 - 0.85 * smoothstep(lid - 0.12, lid + 0.08, abs(q.y)) * nod;
    }

    // ---------- Vignette ----------
    float dist = length(c);
    float vig = smoothstep(0.35, 0.85, dist);
    col *= 1.0 - vig * (Sedated * 0.6 + Withdrawal * 0.45 + Stoned * 0.25);
    col = mix(col, vec3(0.55, 0.0, 0.0), vig * Overdose * (0.4 + 0.4 * pulse));
    float beat = pow(max(0.0, sin(t * 8.0)), 8.0);
    col += RushTint.rgb * vig * Rush * 0.12 * beat;
    col = mix(col, EcstasyTint.rgb, vig * Ecstasy * 0.25 * (0.5 + 0.5 * danceBeat));
    col *= 1.0 - vig * Meth * (0.45 + 0.15 * sin(t * 11.0));

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
