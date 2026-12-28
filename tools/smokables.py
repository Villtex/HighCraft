#!/usr/bin/env python3
"""Everything to smoke, only Fabric: round joints, cigarettes, cigars, pipes, the lighter and the glass bong, and the smoke.

What burns has models of its own: they are shown while the item is used and get shorter the longer that takes (item definitions with
using_item and use_duration). convert_data.py puts files() over the converted ones of 1.21.1.

Sticks lie along the z axis of the model, the mouth end at the south, so the game only has to push them to the mouth.
Look at it without the game: python3 tools/smokables.py preview <folder>
"""
import io
import math
import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from plants3d import Plant, frame, num, picture, unit, vec
from px import Canvas, hexc, mix, shade

NS = 'highcraft'
SIDES = 12


# =====================================================================
# Geometry
# =====================================================================
class Round(Plant):
    """Lathe parts with twelve sides: six boxes per piece, each brings two of them. The texture goes once around."""

    def drum(self, a, b, r, tex, v=(0, 16), start=None, end=None, glow=0, sides=SIDES):
        """From a to b; start and end are the textures of the two lids. v: the part of the texture, first the end at a."""
        a, b = np.array(a, float), np.array(b, float)
        axis, length, half = unit(b - a), np.linalg.norm(b - a), sides // 2
        ref = vec(0, 1, 0) if abs(axis[1]) < 0.9 else vec(0, 0, 1)
        side = unit(np.cross(axis, ref)); up = np.cross(side, axis)
        w = r * math.tan(math.pi / sides)
        for i in range(half):
            t = 2 * math.pi * i / sides
            R = frame(axis, up * math.cos(t) + side * math.sin(t))
            faces, hair = {}, 0.004 * i
            for name, k in (('east', i), ('west', i + half)):
                if tex: faces[name] = {'texture': '#' + tex, 'uv': [num(16 * k / sides), num(v[1]), num(16 * (k + 1) / sides), num(v[0])]}
            rv = 8 * w / r
            if start: faces['down'] = {'texture': '#' + start, 'uv': [0, num(8 - rv), 16, num(8 + rv)]}
            if end: faces['up'] = {'texture': '#' + end, 'uv': [0, num(8 - rv), 16, num(8 + rv)]}
            self.element(a + vec(-r, -hair if start else 0, -w), a + vec(r, length + (hair if end else 0), w), faces, R, a)
            if glow: self.els[-1]['light_emission'] = glow

    def loft(self, a, direction, profile, tex, v=(0, 16), start=None, end=None, glow=0, sides=SIDES):
        """profile: (distance from a, radius). Slanted plates, so that cones and bulbs are smooth; seen from outside only. start and end: lids."""
        a, axis = np.array(a, float), unit(np.array(direction, float))
        ref = vec(0, 1, 0) if abs(axis[1]) < 0.9 else vec(0, 0, 1)
        side = unit(np.cross(axis, ref)); up = np.cross(side, axis)
        full, tan = profile[-1][0] - profile[0][0], math.tan(math.pi / sides)
        for (t0, r0), (t1, r1) in zip(profile, profile[1:]):
            v0, v1 = (v[0] + (v[1] - v[0]) * (t - profile[0][0]) / full for t in (t0, t1))
            for i in range(sides):
                t = 2 * math.pi * i / sides
                out = up * math.cos(t) + side * math.sin(t)
                base, slope = a + axis * t0 + out * r0, axis * (t1 - t0) + out * (r1 - r0)
                w = (r0 + r1) / 2 * tan + 0.004
                self.sheet(tex, base, unit(slope), np.cross(np.cross(slope, out), slope), -w, w, np.linalg.norm(slope),
                           (16 * i / sides, v1, 16 * (i + 1) / sides, v0))
                del self.els[-1]['faces']['down']
                if glow: self.els[-1]['light_emission'] = glow
        for lid, (t, r), way in ((start, profile[0], -1), (end, profile[-1], 1)):
            if lid: self.drum(a + axis * (t - way * 0.02), a + axis * t, r, None, start=lid if way < 0 else None, end=lid if way > 0 else None, glow=glow, sides=sides)

    def box(self, a, b, faces, glow=0):
        """Plain box; faces: texture for all sides or a dict."""
        size = np.abs(np.array(b, float) - np.array(a, float))
        out = {}
        for name in ('north', 'south', 'east', 'west', 'up', 'down'):
            tex = faces if isinstance(faces, str) else faces.get(name)
            if not tex: continue
            u, h = {'n': (0, 1), 's': (0, 1), 'e': (2, 1), 'w': (2, 1), 'u': (0, 2), 'd': (0, 2)}[name[0]]
            out[name] = {'texture': '#' + tex, 'uv': [0, 0, num(min(16, size[u] * 2)), num(min(16, size[h] * 2))]}
        self.element(a, b, out)
        if glow: self.els[-1]['light_emission'] = glow


def steps(t0, r0, t1, r1, n, bend=1.0):
    """n pieces between two radii; bend > 1 begins slowly."""
    return [(t0 + (t1 - t0) * i / n, r0 + (r1 - r0) * (i / n) ** bend) for i in range(n + 1)]


# =====================================================================
# Textures (32x32; around = u, along = v, the mouth end at the top)
# =====================================================================
def noise(cols, seed, weights=None, size=32):
    cv, rnd = Canvas(size, size), random.Random(seed)
    for y in range(size):
        for x in range(size): cv.set(x, y, rnd.choices(cols, weights)[0])
    return cv


def paper(base, dark, seam, green, seed):
    """Thin paper: faint ribs across, a spiral seam with its shadow, what is inside shines through."""
    cv, rnd = Canvas(32, 32), random.Random(seed)
    for y in range(32):
        for x in range(32):
            c = mix(base, dark, 0.10 + 0.10 * (y % 3 == 0) + rnd.random() * 0.12)
            cv.set(x, y, c)
    for _ in range(34):     # crumbs behind the paper
        x, y, c = rnd.randrange(32), rnd.randrange(4, 32), rnd.choice(green)
        for dx in range(rnd.choice((1, 2, 2))): cv.a[y, (x + dx) % 32] = mix(cv.get((x + dx) % 32, y), c, 0.38)
    for _ in range(9):      # creases along
        x, y = rnd.randrange(32), rnd.randrange(24)
        for i in range(rnd.randrange(3, 8)): cv.a[min(31, y + i), x] = shade(cv.get(x, min(31, y + i)), 0.93)
    for y in range(32):     # seam
        x = int(6 + y * 0.45) % 32
        cv.a[y, x] = seam; cv.a[y, (x + 1) % 32] = shade(base, 1.25)
    return cv


def lid(rings, seed=1, rough=0.0):
    """Round end: (radius up to, colours) from the inside out, texture radius 16."""
    cv, rnd = Canvas(32, 32), random.Random(seed)
    for y in range(32):
        for x in range(32):
            d = math.hypot(x - 15.5, y - 15.5) + rnd.uniform(-rough, rough)
            for r, cols in rings:
                if d <= r or r == rings[-1][0]:
                    cv.set(x, y, rnd.choice(cols)); break
    return cv


def swirl():
    """The rolled up filter tip from the end."""
    cv = Canvas(32, 32)
    for y in range(32):
        for x in range(32):
            d, a = math.hypot(x - 15.5, y - 15.5), math.atan2(y - 15.5, x - 15.5) / math.tau
            cv.set(x, y, hexc('#8d8168') if (d / 5 + a) % 1 < 0.34 else hexc('#e9dfc6') if d < 13.5 else hexc('#f4eee0'))
    return cv


def ember_side():
    """Glowing ring behind the ash: white-hot spots, cracks, the burnt paper before it. Along: paper -> ember -> ash."""
    cv, rnd = Canvas(32, 32), random.Random(8)
    for y in range(32):
        for x in range(32):
            n = math.sin(x * 1.3) * 1.6 + math.sin(x * 0.55 + 2) * 1.8 + rnd.uniform(-1, 1)
            v = y + n
            c = (hexc('#2a1c14') if v < 5 else hexc('#6a1d08') if v < 9 else rnd.choice((hexc('#ff7a18'), hexc('#ff9a2e'), hexc('#e8480c'))) if v < 21
                 else rnd.choice((hexc('#c8340a'), hexc('#ff6a14'), hexc('#7a3420'))) if v < 27 else hexc('#5a5450'))
            if 11 < v < 18 and rnd.random() < 0.22: c = hexc('#ffe08a')
            cv.set(x, y, c)
    return cv


def ash():
    cv, rnd = noise([hexc(c) for c in ('#8d8883', '#a29d98', '#b9b5b0', '#75706c')], 9, [4, 4, 2, 2]), random.Random(4)
    for _ in range(12):
        x, y = rnd.randrange(32), rnd.randrange(32)
        for i in range(rnd.randrange(3, 7)): cv.a[y, (x + i) % 32] = hexc(rnd.choice(('#4c4845', '#5d5855')))
    return cv


def cork():
    cv, rnd = noise([hexc(c) for c in ('#d9924a', '#e0a05a', '#cf8640')], 12), random.Random(6)
    for _ in range(46): cv.set(rnd.randrange(32), rnd.randrange(32), hexc(rnd.choice(('#b46a2c', '#f0bd7e'))))
    for x in range(32):
        for y, c in ((27, '#e9cf7a'), (28, '#c79a3a'), (30, '#e9cf7a')): cv.set(x, y, hexc(c))
    return cv


def cigar_leaf():
    """Wrapper leaf: wound in a steep spiral, veins, oily shine."""
    cv, rnd = Canvas(32, 32), random.Random(21)
    pal = [hexc(c) for c in ('#5e3a20', '#6e4527', '#7c5030', '#8a5c38')]
    for y in range(32):
        for x in range(32):
            t = (x * 0.5 + y) % 16
            c = pal[min(3, int(t / 16 * 3 + rnd.random() * 1.4))]
            if t < 1: c = hexc('#3e2412')
            elif (x * 2 - y) % 13 == 0 and rnd.random() < 0.7: c = shade(c, 0.84)
            cv.set(x, y, c)
    return cv


def cigar_band():
    cv = Canvas(32, 32, hexc('#a3172a'))
    for x in range(32):
        for y, c in ((0, '#7c5a14'), (1, '#f2cf62'), (2, '#d8a534'), (3, '#f2cf62'), (28, '#f2cf62'), (29, '#d8a534'), (30, '#f2cf62'), (31, '#7c5a14')): cv.set(x, y, hexc(c))
        if x % 4 == 0:
            for y in (6, 25): cv.set(x, y, hexc('#f2cf62'))
    for cx in (8, 24):
        for y in range(9, 23):
            for x in range(cx - 7, cx + 7):
                d = math.hypot(x + 0.5 - cx, y + 0.5 - 16)
                if d < 6.6: cv.set(x, y, hexc('#f2cf62') if d > 5.4 else hexc('#fff0b0') if d < 2 else hexc('#c98f22'))
    return cv


def wood(cols, seed):
    cv, rnd = Canvas(32, 32), random.Random(seed)
    for x in range(32):
        for y in range(32):
            w = math.sin(x * 0.7 + math.sin(y * 0.22) * 2.2) + math.sin(x * 0.23 + y * 0.06 + 1)
            cv.set(x, y, shade(cols[max(0, min(len(cols) - 1, int((w + 2) / 4 * len(cols))))], rnd.uniform(0.94, 1.04)))
    return cv


def filling(cols, seed, hot=False):
    """What lies in a bowl, seen from above."""
    cv, rnd = noise([hexc(c) for c in cols], seed), random.Random(seed)
    for _ in range(40):
        x, y = rnd.randrange(31), rnd.randrange(31)
        cv.set(x, y, shade(hexc(cols[-1]), 1.15)); cv.set(x + 1, y + 1, shade(hexc(cols[0]), 0.7))
    if hot:
        for y in range(32):
            for x in range(32):
                d = math.hypot(x - 15.5, y - 15.5) + rnd.uniform(-2.5, 2.5)
                if d < 12: cv.set(x, y, hexc(rnd.choice(('#ff8a1e', '#ff6a10', '#ffb23c', '#c8380a', '#ffe08a') if d < 9 else ('#a02c08', '#4a1a0a', '#e85210'))))
    return cv


def glass(tint, alpha, shine):
    """Around: two bright reflections and two darker edges, that makes it look round and thick."""
    cv, rnd = Canvas(32, 32), random.Random(2)
    for x in range(32):
        d = min(abs((x - 5) % 32), abs((5 - x) % 32)); e = min(abs((x - 20) % 32), abs((20 - x) % 32))
        for y in range(32):
            c, a = tint, alpha
            if d <= 1: c, a = (255, 255, 255), shine
            elif d == 2 or e == 0: c, a = mix((*tint, 255), (255, 255, 255, 255), 0.7)[:3], (alpha + shine) // 2
            elif x in (12, 28): c, a = tuple(int(v * 0.72) for v in tint), alpha + 45
            cv.set(x, y, (*c, a))
    for _ in range(8):      # tiny bubbles in the glass
        x, y = rnd.randrange(32), rnd.randrange(32); cv.a[y, x] = (255, 255, 255, min(255, alpha + 60))
    return cv


def clear(c, a, seed, spread=14):
    cv, rnd = Canvas(32, 32), random.Random(seed)
    for y in range(32):
        for x in range(32):
            d = rnd.randint(-spread, spread)
            cv.set(x, y, (*(max(0, min(255, v + d)) for v in c), a))
    return cv


def haze(alpha, seed):
    """Smoke behind glass: soft clouds."""
    cv = Canvas(32, 32)
    for y in range(32):
        for x in range(32):
            u, v = x / 32 * math.tau, y / 32 * math.tau
            n = math.sin(u + 2 * math.sin(v + seed)) + math.sin(2 * u - v * 1 + seed * 2) * 0.7 + math.sin(3 * v + u + seed) * 0.5
            cv.set(x, y, (232, 234, 230, int(max(20, min(250, alpha + n * alpha * 0.22)))))
    return cv


def water():
    cv, rnd = clear((78, 146, 176), 165, 3, 5), random.Random(9)
    for _ in range(10): cv.a[rnd.randrange(32), rnd.randrange(32)] = (200, 232, 224, 190)
    return cv


def leaf_logo():
    """Golden hemp leaf, seven slim leaflets with a bright middle."""
    cv = Canvas(32, 32)
    for a, length, width in ((-118, 9, 2.6), (118, 9, 2.6), (-78, 14, 3.4), (78, 14, 3.4), (-38, 18, 4.0), (38, 18, 4.0), (0, 21, 4.4)):
        ax, ay = math.sin(math.radians(a)), -math.cos(math.radians(a))
        for y in range(32):
            for x in range(32):
                dx, dy = x + 0.5 - 16, y + 0.5 - 23
                t, d = (dx * ax + dy * ay) / length, abs(dx * -ay + dy * ax)
                w = width / 2 * math.sin(math.pi * max(0, min(1, t)) ** 0.8)
                if 0 < t < 1 and d <= max(0.5, w): cv.set(x, y, hexc('#fff0b0') if d < 0.6 else hexc('#e9c64e') if d < w - 0.7 else hexc('#b98d22'))
    for y in range(23, 31): cv.set(16, y, hexc('#d9b640'))
    return cv


def plastic():
    """Clear red plastic, light on the left edge."""
    cv = clear((204, 38, 42), 205, 18, 5)
    for y in range(32):
        cv.a[y, 0] = (232, 96, 92, 230); cv.a[y, 2] = (255, 176, 168, 235)
    return cv


def ring():
    """Smoke ring, seen from the front."""
    cv = Canvas(32, 32)
    Y, X = np.mgrid[0:32, 0:32] + 0.5
    d, t = np.hypot(X - 16, Y - 16), np.arctan2(Y - 16, X - 16)
    a = np.clip(1 - ((d - 11.2 - np.sin(t * 3) * 0.5) / (2.7 + 0.7 * np.sin(t * 5 + 1))) ** 2, 0, 1) ** 1.3 * (0.8 + 0.2 * np.sin(t * 7))
    cv.a[..., :3] = 236; cv.a[..., 3] = (np.clip(a, 0, 1) * 235).astype(np.uint8)
    return cv


def flame():
    cv = Canvas(16, 16)
    for y in range(16):
        for x in range(16):
            t = (15.5 - y) / 15       # 0 at the bottom
            w = 4.2 * math.sin(math.pi * min(1, t * 0.8 + 0.18)) * (1 - t * 0.45)
            d = abs(x - 7.5 - math.sin(t * 3) * 0.7)
            if d > w: continue
            q = d / max(0.1, w)
            c = (255, 252, 214, 250) if q < 0.42 and t > 0.22 else (255, 214, 92, 238) if q < 0.74 else (255, 146, 36, 215)
            if t < 0.22: c = (86, 130, 255, 190)
            cv.set(x, y, c)
    return cv


def smoke(frame_no):
    """Soft cloud of the particle, 32x32: a few overlapping puffs that drift apart from frame to frame."""
    rnd = random.Random(5)
    a = np.zeros((32, 32))
    Y, X = np.mgrid[0:32, 0:32] + 0.5
    spread = 3.0 + frame_no * 1.35
    for i in range(9):
        ang, dist = i * 2.4, spread * math.sqrt(i / 9) * 1.35
        r = rnd.uniform(4.6, 7.2) * (1 + frame_no * 0.06)
        cx, cy = 16 + math.cos(ang) * dist, 16 + math.sin(ang) * dist
        a += np.clip(1 - ((X - cx) ** 2 + (Y - cy) ** 2) / r ** 2, 0, 1) ** 1.6 * rnd.uniform(0.5, 0.9)
    wisp = 0.82 + 0.18 * np.sin(X * 0.55 + np.sin(Y * 0.4 + frame_no) * 2) * np.sin(Y * 0.5 - frame_no * 0.7)
    edge = np.clip((15.6 - np.hypot(X - 16, Y - 16)) / 5, 0, 1)
    a = np.clip(a * wisp, 0, 1) * edge * (1 - frame_no * 0.07)
    light = np.clip(236 + (16 - Y) * 1.1 - a * 8, 0, 255)
    cv = Canvas(32, 32)
    cv.a[..., :3] = light[..., None].astype(np.uint8); cv.a[..., 3] = (a * 255).astype(np.uint8)
    return cv


def textures():
    """name -> (canvas, translucent); all in textures/item/3d, the bong in textures/block"""
    weed, tobacco = [hexc(c) for c in ('#4e8a2e', '#6ba23e', '#8a6a2c')], [hexc(c) for c in ('#8a5a28', '#a8743a', '#5e8a34')]
    return {
        'smoke_paper': paper(hexc('#f7f1e3'), hexc('#d8cdb4'), hexc('#c9bd9f'), weed, 3),
        'smoke_paper_brown': paper(hexc('#e2c79c'), hexc('#bb9666'), hexc('#a07c4e'), tobacco, 4),
        'smoke_paper_white': paper(hexc('#fdfcf8'), hexc('#e4e2dc'), hexc('#dedbd2'), [hexc('#e8dfcf')], 5),
        'smoke_tip': noise([hexc(c) for c in ('#ece2cb', '#e2d6ba', '#f3ebd8')], 2),
        'smoke_swirl': swirl(), 'smoke_ember': ember_side(), 'smoke_ash': ash(), 'smoke_cork': cork(),
        'smoke_ash_end': lid([(6, [hexc('#ff9a3a'), hexc('#d8480e'), hexc('#8d8883')]), (12, [hexc('#8d8883'), hexc('#6e6965'), hexc('#c4501a')]), (16, [hexc('#a29d98'), hexc('#837e7a')])], 3, 1.5),
        'smoke_rosin': noise([hexc(c) for c in ('#d98e16', '#f0a21a', '#ffc650')], 26),
        'smoke_fibre': noise([hexc(c) for c in ('#f3efe6', '#e6e0d2', '#dcd4c2')], 14),
        'smoke_tobacco_end': lid([(13, [hexc('#8a5a28'), hexc('#6e431c'), hexc('#a8743a'), hexc('#4e2f14')]), (16, [hexc('#f1ede4')])], 5, 0.6),
        'smoke_cigar': cigar_leaf(), 'smoke_band': cigar_band(),
        'smoke_cigar_end': lid([(13, [hexc('#5e3a20'), hexc('#7c5030'), hexc('#4a2c16'), hexc('#94683c')]), (16, [hexc('#4a2c16')])], 6, 1.0),
        'smoke_briar': wood([hexc(c) for c in ('#5a2c18', '#743a20', '#8e4a28', '#a65c34')], 7),
        'smoke_vulcanite': noise([hexc(c) for c in ('#1e1d20', '#26252a', '#2f2e34')], 8),
        'smoke_silver': noise([hexc(c) for c in ('#c6ccd2', '#dfe4e8', '#aab1b8')], 9),
        'smoke_bowl_rim': lid([(9.5, [hexc('#1c120c'), hexc('#2a1a10')]), (11, [hexc('#3a2012')]), (16, [hexc('#8e4a28'), hexc('#a65c34')])], 2),
        'smoke_bowl_fill': filling(('#4a6a26', '#5f8a34', '#6f4e24', '#87a848'), 11),
        'smoke_bowl_hot': filling(('#3a2a1c', '#54402c', '#6e6965'), 11, True),
        'smoke_glass': glass((206, 232, 240), 92, 205),
        'smoke_meth': filling(('#9fd8ea', '#c8eef8', '#e8fbff', '#ffffff'), 13),
        'smoke_glass_lid': clear((206, 232, 240), 92, 19, 6),
        'smoke_soot': clear((96, 66, 40), 120, 15),
        'smoke_haze': haze(150, 1),
        'lighter_body': plastic(), 'lighter_gas': clear((236, 120, 110), 160, 16, 6),
        'lighter_flame': flame(),
    }


def bong_textures():
    return {
        'bong_glass': glass((186, 230, 220), 74, 190), 'bong_accent': glass((38, 178, 158), 168, 225), 'bong_water': water(), 'bong_accent_lid': clear((38, 178, 158), 168, 6, 8),
        'bong_haze_1': haze(95, 1), 'bong_haze_2': haze(150, 2), 'bong_haze_3': haze(205, 3), 'bong_logo': leaf_logo(),
        'bong_metal': noise([hexc(c) for c in ('#2b2b30', '#36363c', '#212125')], 4), 'bong_soot': clear((86, 62, 38), 90, 7),
        'bong_load_cannabis': filling(('#42702a', '#5a8e36', '#76a848', '#8a6a2c'), 21), 'bong_load_tobacco': filling(('#5e3a1a', '#7c4f26', '#966433', '#b07e46'), 22),
        'bong_load_opium': filling(('#2c1a10', '#3e2616', '#54341e', '#6a4428'), 23), 'bong_load_rosin': filling(('#b8720e', '#d98e16', '#f0a21a', '#ffc650'), 25), 'bong_load_hot': filling(('#3a2a1c', '#54402c', '#6e6965'), 24, True),
    }


GLASS = {'smoke_glass', 'smoke_glass_lid', 'bong_accent_lid', 'smoke_soot', 'smoke_haze', 'lighter_body', 'lighter_gas', 'lighter_flame', 'bong_glass', 'bong_accent', 'bong_water', 'bong_haze_1', 'bong_haze_2',
         'bong_haze_3', 'bong_soot'}


# =====================================================================
# Things to smoke
# =====================================================================
NORTH, MOUTH = (0, 0, -1), 15.0
BURN = 5            # models from freshly lit to nearly gone


def at(t): return (8, 8, MOUTH - t)


def burning(p, end, r, long_ash):
    """Ember and ash in front of what is left."""
    p.loft(at(end), NORTH, [(0, r * 1.03), (0.7, r * 0.98), (1.0, r * 0.9)], 'smoke_ember', glow=15)
    p.loft(at(end + 1.0), NORTH, [(0, r * 0.92), (long_ash * 0.6, r * 0.86), (long_ash, r * 0.6)], 'smoke_ash', (4, 4 + long_ash * 4), end='smoke_ash_end')


def left(length, tip, stage):
    """Length of the paper: a third of it burns away."""
    return length - (length - tip) * 0.12 * stage


def rolled(stage, sheet):
    """Cone with a rolled card tip; fresh (stage None) it ends in a twist."""
    p, tip = Round(1), 3.0
    r = lambda t: 0.62 + (1.18 - 0.62) * min(1, max(0, t / 11.5))
    p.loft(at(0), NORTH, [(0, 0.55), (0.35, 0.6)], 'smoke_tip', start='smoke_swirl')
    end = 11.5 if stage is None else left(11.0, tip, stage)
    p.loft(at(0.35), NORTH, [(t, r(t)) for t in np.linspace(0, end - 0.35, 9)], sheet, (0, 16 * end / 11.5))
    if stage is None:
        p.loft(at(end), NORTH, [(0, 1.16), (0.35, 1.0), (0.7, 0.66), (1.05, 0.34), (1.5, 0.3), (1.9, 0.46), (2.3, 0.52)], sheet, (12, 16), end=sheet)
    else:
        burning(p, end, r(end), 0.5 + 0.35 * (stage % 3))
    return p


def rosin_joint(stage):
    """The joint with three golden rings of rosin; they burn away with the paper."""
    p = rolled(stage, 'smoke_paper')
    end = 11.5 if stage is None else left(11.0, 3.0, stage)
    for t in (4.4, 6.7, 9.0):
        r = 0.62 + 0.56 * t / 11.5 + 0.1
        if t + 1.2 < end: p.loft(at(t), NORTH, [(0, r - 0.1), (0.2, r), (0.8, r + 0.04), (1.0, r - 0.06)], 'smoke_rosin')
    return p


def cigarette(stage):
    p, tip, r = Round(2), 3.6, 0.72
    p.drum(at(0), at(tip), r * 1.03, 'smoke_cork', start='smoke_fibre')
    end = 12.0 if stage is None else left(11.6, tip, stage)
    p.drum(at(tip), at(end), r, 'smoke_paper_white', (0, 16 * end / 12), end='smoke_tobacco_end' if stage is None else None)
    if stage is not None: burning(p, end, r, 0.6 + 0.45 * (stage % 3))
    return p


def cigar(stage):
    p, r = Round(3), 1.35
    p.loft(at(0), NORTH, [(0, 0.7), (0.3, 1.0), (0.8, 1.22), (1.4, r)], 'smoke_cigar', (0, 2), start='smoke_cigar_end')
    end = 13.0 if stage is None else left(12.4, 5.0, stage)
    p.loft(at(1.4), NORTH, [(0, r), (5, r * 1.04), (end - 1.4, r)], 'smoke_cigar', (2, 16 * end / 13), end='smoke_cigar_end' if stage is None else None)
    p.drum(at(2.6), at(4.6), r * 1.07, 'smoke_band')
    if stage is not None: burning(p, end, r, 1.0 + 0.4 * stage)
    return p


def pipe(lit):
    """Bent billiard: black mouthpiece, silver ring, briar with a round bowl."""
    p = Round(4)
    points = [(8, 9.4, 15.2), (8, 9.3, 12.8), (8, 8.9, 10.6), (8, 8.1, 8.6)]
    for i, (a, b) in enumerate(zip(points, points[1:])):
        p.drum(a, np.array(b) + unit(np.array(b) - np.array(a)) * 0.15, 0.5 + 0.09 * i, 'smoke_vulcanite', start='smoke_vulcanite' if i == 0 else None, sides=8)
    p.drum((8, 9.42, 15.25), (8, 9.4, 14.85), 0.68, 'smoke_vulcanite', start='smoke_vulcanite', end='smoke_vulcanite', sides=8)
    p.drum((8, 8.2, 8.75), (8, 8.0, 8.3), 0.86, 'smoke_silver', start='smoke_silver', end='smoke_silver')
    p.drum((8, 8.08, 8.4), (8, 6.9, 5.9), 0.82, 'smoke_briar', end='smoke_briar')
    bowl = [(0, 0.8), (0.35, 1.45), (0.9, 1.95), (1.8, 2.2), (3.0, 2.2), (4.2, 2.02), (5.2, 1.82), (5.5, 1.7)]
    p.loft((8, 5.2, 4.6), (0, 1, -0.12), bowl, 'smoke_briar', start='smoke_briar', end='smoke_bowl_rim')
    top = np.array((8, 5.2, 4.6)) + unit(vec(0, 1, -0.12)) * 5.45
    p.drum(top, top + vec(0, 0.12 if lit else 0.1, 0), 1.05, 'smoke_bowl_rim', end='smoke_bowl_hot' if lit else 'smoke_bowl_fill', glow=15 if lit else 0)
    return p


def glass_pipe(lit):
    """Straight tube with a round bulb and a hole in its top; crystals and soot at the bottom of the bulb, smoke while it is heated."""
    p, r = Round(5), 2.1
    c = vec(8, 8, 3.6)
    p.loft((8, 8, 15), NORTH, [(0, 0.62), (0.3, 0.5)], 'smoke_glass', start='smoke_glass_lid')
    p.loft((8, 8, 14.7), NORTH, [(0, 0.46), (9.2, 0.46)], 'smoke_glass')
    ball = lambda r: [(r - r * math.cos(a), max(0.35, r * math.sin(a))) for a in np.linspace(0.18, math.pi - 0.18, 10)]
    p.loft(c + vec(0, -1.45, 0), UP3, [(0, 1.0), (0.3, 1.25), (0.55, 1.1)], 'smoke_meth', start='smoke_meth', end='smoke_meth')
    if lit: p.loft(c + vec(0, -0.8, 0), UP3, [(0, 1.55), (0.7, 1.8), (1.5, 1.6), (2.3, 0.9)], 'smoke_haze', start='smoke_haze', end='smoke_haze')
    p.loft(c + vec(0, -r * 1.02, 0), UP3, [(0, 0.8), (0.3, 1.25)], 'smoke_soot', start='smoke_soot')
    p.loft(c + vec(0, -r, 0), UP3, ball(r), 'smoke_glass', start='smoke_glass_lid')
    p.drum(c + vec(0, r - 0.1, 0), c + vec(0, r + 0.5, 0), 0.5, 'smoke_glass')
    return p


UP3 = (0, 1, 0)


def lighter():
    p = Round(6)
    for x0, x1, z0, z1 in ((6.2, 9.8, 7.1, 8.9), (6.5, 9.5, 6.8, 9.2)):      # rounded body
        p.box((x0, 1.5, z0), (x1, 9.6, z1), 'lighter_body')
    p.box((6.7, 1.9, 7.3), (9.3, 6.6, 8.7), 'lighter_gas')
    p.box((6.1, 1.2, 6.7), (9.9, 1.7, 9.3), 'smoke_vulcanite')
    p.box((6.3, 9.6, 6.9), (9.7, 10.3, 9.1), 'smoke_silver')
    for z0, z1 in ((6.95, 7.15), (8.85, 9.05)): p.box((6.4, 10.3, z0), (9.0, 12.7, z1), 'smoke_silver')     # wind shield
    p.box((6.35, 10.3, 7.15), (6.55, 12.7, 8.85), 'smoke_silver')
    p.drum((8.55, 12.1, 7.2), (8.55, 12.1, 8.8), 0.85, 'smoke_vulcanite', start='smoke_silver', end='smoke_silver')
    p.box((9.0, 10.3, 7.2), (10.3, 10.9, 8.8), 'lighter_button')
    p.drum((7.3, 10.3, 8), (7.3, 11.6, 8), 0.3, 'smoke_silver', end='smoke_vulcanite', sides=8)
    return p


def lighter_flame():
    """Drawn on its own (SmokingHands), because items are shaded by the direction of their faces: all of these face south or north."""
    p = Round(6)
    p.card('lighter_flame', (7.3, 11.4, 8), (0, 1, 0), 5.2, 4.4, (90, 52, 128))
    for e in p.els: e['light_emission'] = 15
    return p


# =====================================================================
# Bong (block)
# =====================================================================
BEAKER = [(0.35, 4.25), (0.9, 4.3), (1.7, 4.05), (2.6, 3.65), (3.5, 3.2), (4.4, 2.75), (5.3, 2.3), (6.1, 1.9), (6.8, 1.62)]
STEM = (vec(9.0, 1.5, 8), vec(13.4, 5.9, 8))


def radius(y):
    for (y0, r0), (y1, r1) in zip(BEAKER, BEAKER[1:]):
        if y0 <= y <= y1: return r0 + (r1 - r0) * (y - y0) / (y1 - y0)
    return 1.55


def inside(y0, y1, n, gap=0.22): return [(y - y0, radius(y) - gap) for y in np.linspace(y0, y1, n + 1)]


def bong():
    p, d = Round(7), unit(STEM[1] - STEM[0])
    # inside first: the stem that dips into the water
    p.drum(STEM[0], STEM[1], 0.42, 'bong_glass', sides=8)
    p.drum((8, 0, 8), (8, 0.4, 8), 4.45, 'bong_accent', start='bong_accent_lid', end='bong_accent_lid')
    p.loft((8, 0, 8), UP3, BEAKER, 'bong_glass')
    p.drum((8, 6.7, 8), (8, 7.2, 8), 1.78, 'bong_accent')
    p.drum((8, 7.2, 8), (8, 13.6, 8), 1.55, 'bong_glass')
    p.drum((8, 13.6, 8), (8, 14.1, 8), 1.78, 'bong_accent')
    p.loft((8, 14.1, 8), UP3, [(0, 1.55), (0.6, 1.6), (0.95, 1.85), (1.3, 1.85)], 'bong_glass')
    grommet = STEM[0] + d * 3.55
    p.drum(grommet - d * 0.35, grommet + d * 0.45, 0.72, 'bong_metal', start='bong_metal', end='bong_metal')
    # bowl on top of the stem
    bowl = STEM[1] - d * 0.4
    p.loft(bowl, d + vec(0, 0.7, 0), [(0, 0.5), (0.35, 0.62), (0.8, 0.95), (1.3, 1.2), (1.9, 1.28)], 'bong_accent', start='bong_accent_lid')
    # golden leaf, leaning against the beaker
    n = unit(vec(0, 0.45, -0.9))
    p.sheet('bong_logo', vec(8, 1.4, 8 - radius(1.4) - 0.12), unit(np.cross(vec(1, 0, 0), n)) * (-1 if np.cross(vec(1, 0, 0), n)[1] < 0 else 1), n, -1.9, 1.9, 3.8, (0, 0, 16, 16))
    return p


def bowl_fill(tex, glow=0):
    p, d = Round(8), unit(STEM[1] - STEM[0])
    axis = unit(d + vec(0, 0.7, 0))
    base = STEM[1] - d * 0.4 + axis * 1.0
    p.loft(base, axis, [(0, 0.85), (0.5, 1.05), (0.95, 0.95), (1.2, 0.6)], tex, end=tex, glow=glow)
    return p


def bong_water():
    p = Round(9)
    p.loft((8, 0.45, 8), UP3, inside(0.45, 2.9, 4), 'bong_water', end='bong_water')
    return p


def bong_haze(stage):
    """The chamber fills first, then the neck."""
    p, top = Round(10), (5.6, 10.0, 14.4)[stage - 1]
    tex = f'bong_haze_{stage}'
    p.loft((8, 3.0, 8), UP3, inside(3.0, min(6.8, top), 5, 0.3), tex, (0, 8), start=None, end=tex if top < 6.8 else None)
    if top > 6.8: p.drum((8, 6.8, 8), (8, top, 8), 1.25, tex, (8, 16), end=tex)
    return p


# =====================================================================
# Output
# =====================================================================
def display(first, third, first_left=None, ground=(0.5, 3), fixed=((90, 45, 0), 1.5)):
    """first and third: (rotation, translation, scale) for the right hand; the game mirrors them for the left one."""
    d = {}
    for name, (r, t, s) in (('firstperson', first), ('thirdperson', third)):
        d[f'{name}_righthand'] = {'rotation': list(r), 'translation': list(t), 'scale': [s] * 3}
    d['ground'] = {'rotation': [0, 0, 0], 'translation': [0, ground[1], 0], 'scale': [ground[0]] * 3}
    d['fixed'] = {'rotation': list(fixed[0]), 'translation': [0, 0, 0], 'scale': [fixed[1]] * 3}
    d['head'] = {'rotation': [0, 0, 0], 'translation': [0, 0, -9], 'scale': [0.8] * 3}
    return d


# held between the fingers, and in the mouth. Third person: worked out from the arm of the player model (hanging down, and the pose TOOT_HORN), so that
# the mouth end touches the face and the tip points forward; the bowl of a pipe is up.
STICK_HAND = display(((42, 24, 0), (-0.6, 3.6, -1.5), 0.45), ((114.2, 12.8, -5.7), (-0.4, 1.2, 1.12), 0.45))
STICK_MOUTH = display(((8, 0, 0), (0, 0, 0), 0.5), ((-2.7, -26.9, -3.5), (-2.24, 1.8, 1.56), 0.45))
PIPE_HAND = display(((12, 40, 0), (-0.5, 3.4, -1), 0.5), ((101.3, 0, 0), (0, -1.33, 1.02), 0.55), fixed=((0, 90, 0), 1.3))
PIPE_MOUTH = display(((10, 0, 0), (0, 0, 0), 0.5), ((-2.7, -26.9, -3.5), (-1.91, 0.99, 0.84), 0.55))
LIGHTER_HAND = display(((0, 35, 0), (0, 3, -1), 0.45), ((90, 90, 0), (0, 0.2, 2), 0.5), fixed=((0, 0, 0), 1.2))


def model(p, folder='item/3d', disp=None, particle=None, parent=None):
    used = {f['texture'][1:] for e in p.els for f in e['faces'].values()}
    ref = lambda k: f'{NS}:{folder}/{k}'
    out = {'textures': {'particle': particle or ref(sorted(used)[0]), **{k: {'sprite': ref(k), 'force_translucent': True} if k in GLASS else ref(k) for k in sorted(used)}},
           'elements': p.els}
    for e in p.els:     # what glows has no dark side
        if 'light_emission' in e: e['shade_direction_override'] = 'up'
    if parent: out['parent'] = parent
    if disp: out |= {'gui_light': 'front', 'display': disp}
    return out


STICKS = {'joint': lambda s: rolled(s, 'smoke_paper'), 'rosin_joint': rosin_joint, 'spliff': lambda s: rolled(s, 'smoke_paper_brown'), 'cigarette': cigarette, 'cigar': cigar}


def items():
    """model name -> (Round, display)"""
    out = {}
    for name, make in STICKS.items():
        out[name] = (make(None), STICK_HAND)
        for s in range(BURN): out[f'{name}_lit_{s}'] = (make(s), STICK_MOUTH)
    for name, make in (('smoking_pipe', pipe), ('glass_pipe', glass_pipe)):
        out[name] = (make(False), PIPE_HAND)
        out[f'{name}_lit'] = (make(True), PIPE_MOUTH)
    out['lighter'] = (lighter(), LIGHTER_HAND)
    out['lighter_lit'] = (lighter_flame(), LIGHTER_HAND)
    return out


def definition(name):
    """Icon in the inventory; in the world the model, burning while it is used."""
    ref = lambda n: {'type': 'minecraft:model', 'model': f'{NS}:item/3d/{n}'}
    if name in STICKS:      # lit after the lighter was at it (12 ticks), then shorter and shorter until the end (48 ticks)
        entries = [{'threshold': 12 + 7 * s, 'model': ref(f'{name}_lit_{s}')} for s in range(BURN)]
        # before that it already is in the mouth
        lit = {'type': 'minecraft:range_dispatch', 'property': 'minecraft:use_duration', 'entries': entries, 'fallback': ref(f'{name}_mouth')}
    else: lit = {'type': 'minecraft:range_dispatch', 'property': 'minecraft:use_duration', 'entries': [{'threshold': 12, 'model': ref(f'{name}_lit')}], 'fallback': ref(f'{name}_mouth')}
    if name == 'lighter': world = {'type': 'minecraft:condition', 'property': 'minecraft:custom_model_data', 'on_true': ref('lighter_lit'), 'on_false': ref('lighter')}
    else: world = {'type': 'minecraft:condition', 'property': 'minecraft:using_item', 'on_true': lit, 'on_false': ref(name)}
    icon = {'type': 'minecraft:model', 'model': f'{NS}:item/{name}'}
    return {'model': {'type': 'minecraft:select', 'property': 'minecraft:display_context', 'cases': [{'when': ['gui'], 'model': icon}], 'fallback': world}}


def png(cv):
    b = io.BytesIO(); cv.image().save(b, 'PNG'); return b.getvalue()


def files():
    """{path below resources: JSON object or bytes}"""
    out, A = {}, f'assets/{NS}'
    for name, cv in all_item_textures().items(): out[f'{A}/textures/item/3d/{name}.png'] = png(cv)
    for name, cv in bong_textures().items(): out[f'{A}/textures/block/{name}.png'] = png(cv)
    for i in range(4): out[f'{A}/textures/particle/smoke_puff_{i}.png'] = png(smoke(i))
    out[f'{A}/textures/particle/smoke_ring.png'] = png(ring())
    out[f'{A}/particles/smoke_ring.json'] = {'textures': [f'{NS}:smoke_ring']}
    for name, (p, disp) in items().items():
        icon = name.split('_lit')[0]
        out[f'{A}/models/item/3d/{name}.json'] = model(p, disp=disp, particle=f'{NS}:item/{icon}')
        if name == icon:
            out[f'{A}/items/{name}.json'] = definition(name)
            if name != 'lighter': out[f'{A}/models/item/3d/{name}_mouth.json'] = {'parent': f'{NS}:item/3d/{name}', 'display': STICK_MOUTH if name in STICKS else PIPE_MOUTH}
    blocks = {'bong': bong(), 'bong_water': bong_water(), 'bong_load_hot': bowl_fill('bong_load_hot', 15),
              **{f'bong_load_{k}': bowl_fill(f'bong_load_{k}') for k in LOADS}, **{f'bong_haze_{s}': bong_haze(s) for s in (1, 2, 3)}}
    for name, p in blocks.items(): out[f'{A}/models/block/{name}.json'] = model(p, 'block', particle=f'{NS}:block/bong_glass', parent='minecraft:block/block' if name == 'bong' else None)
    out[f'{A}/models/item/bong.json'] = {'parent': f'{NS}:block/bong', 'display': {
        'gui': {'rotation': [20, 200, 0], 'translation': [0, 0, 0], 'scale': [0.82] * 3},
        'firstperson_righthand': {'rotation': [0, 200, 0], 'translation': [-1, 3.2, -2], 'scale': [0.48] * 3},
        'thirdperson_righthand': {'rotation': [90, -21.8, 0], 'translation': [0, 2, 0.4], 'scale': [0.6] * 3}}}
    parts = []
    for facing, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        turn = {'y': y} if y else {}
        parts.append({'when': {'facing': facing}, 'apply': {'model': f'{NS}:block/bong', **turn}})
        for load in LOADS: parts.append({'when': {'facing': facing, 'load': load, 'smoke': '0'}, 'apply': {'model': f'{NS}:block/bong_load_{load}', **turn}})
        parts.append({'when': {'facing': facing, 'load': '|'.join(LOADS), 'smoke': '1|2|3'}, 'apply': {'model': f'{NS}:block/bong_load_hot', **turn}})
    parts.append({'when': {'water': 'true'}, 'apply': {'model': f'{NS}:block/bong_water'}})
    for s in (1, 2, 3): parts.append({'when': {'smoke': str(s)}, 'apply': {'model': f'{NS}:block/bong_haze_{s}'}})
    out[f'{A}/blockstates/bong.json'] = {'multipart': parts}
    return out


LOADS = ('cannabis', 'tobacco', 'opium', 'rosin')


def all_item_textures():
    return textures() | {'lighter_button': noise([hexc(c) for c in ('#8e1c20', '#a22428', '#7a161a')], 17)}


def preview(folder):
    folder = Path(folder); folder.mkdir(parents=True, exist_ok=True)
    cvs = all_item_textures() | bong_textures() | {f'puff{i}': smoke(i) for i in range(4)} | {'ring': ring()}
    tex = {k: v.a for k, v in cvs.items()}
    sheet = Image.new('RGBA', (10 * 104, 104 * ((len(tex) + 9) // 10)), (90, 90, 100, 255))
    for i, a in enumerate(tex.values()): sheet.alpha_composite(Image.fromarray(a, 'RGBA').resize((96, 96), Image.NEAREST), (i % 10 * 104 + 4, i // 10 * 104 + 4))
    sheet.save(folder / 'textures.png')
    models = {n: model(p) for n, (p, _) in items().items()}
    for n, m in models.items(): print(n, len(m['elements']), 'elements')
    show = ['joint', 'joint_lit_1', 'spliff', 'spliff_lit_4', 'cigarette', 'cigarette_lit_2', 'cigar', 'cigar_lit_2', 'smoking_pipe', 'smoking_pipe_lit', 'lighter', "lighter_lit"]
    sheet = Image.new('RGB', (4 * 400, 3 * 400))
    for i, n in enumerate(show): sheet.paste(picture([(models[n], (0, 0, 0))], tex, (62, 28), 400, 1.5, (8, 8, 8.5)), (i % 4 * 400, i // 4 * 400))
    sheet.save(folder / 'items.png')


if __name__ == '__main__':
    if sys.argv[1:2] != ['preview'] or len(sys.argv) < 3: sys.exit(__doc__)
    preview(sys.argv[2])
