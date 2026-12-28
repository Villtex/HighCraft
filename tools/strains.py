#!/usr/bin/env python3
"""Cannabis of the Fabric version: the strains, their plant models, textures, icons, texts, biomes and advancements.

What a strain does in the game (yield, growth, effects, parents) stands in drug/Strain.java; ids and parents here have to match it
(test StrainTests.generatedFilesMatch). convert_data.py puts files() over the converted ones.

Look at it without the game: python3 tools/strains.py preview <folder> [strain ..]
"""
import io
import json
import math
import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from plants3d import GOLDEN, NS, UP, Plant, curve, heading, model, picture, turned, unit, vec
from px import Canvas, hexc, mix, shade

SRC = Path(__file__).resolve().parent.parent / 'src/main/resources'


class Strain:
    """leaf, bud: three tones from dark to light. frost: share of crystals. blush: colour the tips of the leaves turn to."""
    def __init__(self, name, habit, leaf, bud, hair, frost, parents=(), biomes=(), stem='#5d8a34', vein=None, blush=None, where=''):
        self.name, self.habit, self.parents, self.biomes, self.where = name, habit, parents, biomes, where
        self.leaf, self.bud = ramp(leaf), ramp(bud)
        self.hair, self.frost, self.stem = hexc(hair), frost, hexc(stem)
        self.vein, self.blush = hexc(vein) if vein else None, hexc(blush) if blush else None


def ramp(cols):
    """Five tones out of three."""
    a, b, c = (hexc(x) for x in cols.split())
    return [a, mix(a, b, 0.55), b, mix(b, c, 0.55), c]


# Looks and family trees follow the real strains
STRAINS = {
    # ordinary hemp: everything without a strain
    'hemp': Strain('Hemp', 'hybrid', '#1f4a18 #43862d #82bf57', '#4f8a30 #9cc95c #d9ef9e', '#e08a34', 0.10),
    # found in the world
    'afghan_kush': Strain('Afghan Kush', 'indica', '#17381a #2f6428 #5f9546', '#3f5a26 #7d9a48 #c3cf8c', '#b0602a', 0.30, stem='#55752f',
                          biomes=['#minecraft:is_mountain', '#minecraft:is_hill'], where='Grows wild in mountains and windswept hills'),
    'haze': Strain('Haze', 'sativa', '#33601f #5f9c37 #a5d469', '#6d9336 #b4cf62 #e9f2a8', '#d98b2b', 0.16, stem='#7da348',
                   biomes=['#minecraft:is_jungle'], where='Grows wild in jungles'),
    'durban_poison': Strain('Durban Poison', 'sativa', '#1d5522 #3a9238 #7ccb58', '#3f8a35 #83bd4c #cbe58a', '#ef7c22', 0.14, stem='#6a9440',
                            biomes=['#minecraft:is_savanna'], where='Grows wild in savannas'),
    'northern_lights': Strain('Northern Lights', 'indica', '#173c2b #2c6a44 #64a277', '#46704e #8fb884 #dcecc9', '#c9703a', 0.34, stem='#5a7a52',
                              blush='#6b4a8c', biomes=['#minecraft:is_taiga', 'minecraft:snowy_plains'], where='Grows wild in taigas and snowy plains'),
    'blueberry': Strain('Blueberry', 'indica', '#1b3f36 #34695a #6fa088', '#3d4478 #6f78b8 #b4bbe6', '#e39a5a', 0.24, stem='#7a5478', vein='#8a6a92',
                        blush='#5a4a94', biomes=['minecraft:birch_forest', 'minecraft:old_growth_birch_forest', 'minecraft:flower_forest'],
                        where='Grows wild in birch and flower forests'),
    'skunk': Strain('Skunk', 'hybrid', '#28501a #558c2c #9cc853', '#6f8a28 #b9c94e #eef09a', '#f07f1e', 0.16, stem='#6f9238',
                    biomes=['minecraft:dark_forest', 'minecraft:swamp', 'minecraft:mangrove_swamp'], where='Grows wild in dark forests and swamps'),
    # only from crossing
    'blue_dream': Strain('Blue Dream', 'sativa', '#1f4d3a #3d8262 #83c49c', '#4a7f86 #8cc0bd #d8f0e4', '#eda04a', 0.28, ('blueberry', 'haze'), stem='#64906a',
                         blush='#5578a8'),
    'cookies': Strain('Cookies', 'hybrid', '#1c3a22 #35612f #6b9450', '#4a3f62 #7f9550 #c9d893', '#f58a1e', 0.30, ('afghan_kush', 'durban_poison'), stem='#6d6a48',
                      blush='#5b3a72'),
    'shiva_skunk': Strain('Shiva Skunk', 'indica', '#1c4524 #3b7a3a #83b768', '#5f8a4a #a9cc80 #eaf6d2', '#b9512a', 0.40, ('northern_lights', 'skunk')),
    'super_skunk': Strain('Super Skunk', 'indica', '#2c5418 #5f9428 #a9d04c', '#7f8f20 #cdd048 #fbf6a0', '#ff8a14', 0.18, ('afghan_kush', 'skunk'), stem='#7a9636'),
    'super_silver_haze': Strain('Super Silver Haze', 'sativa', '#35584a #6a9680 #b4d6c2', '#7d9c8c #bcd3c6 #f7fcf8', '#d8a05c', 0.52, ('shiva_skunk', 'haze'), stem='#86a888'),
    'blue_cookies': Strain('Blue Cookies', 'hybrid', '#22283f #3f3f6a #7a6ca4', '#3a2a66 #6d4fa8 #b79ae0', '#ffa030', 0.34, ('cookies', 'blueberry'), stem='#6a4470',
                           vein='#a65a94', blush='#7a3a78'),
}


# =====================================================================
# Textures (32x32: twice as fine as the other plants, or the narrow leaflets turn into stairs)
# =====================================================================
N = 32
# leaflets: number, width of the middle one, spread of the outermost (degrees)
LEAFLETS = {'indica': (7, 7.4, 118), 'hybrid': (7, 5.8, 122), 'sativa': (9, 4.2, 132)}


def each():
    for y in range(N):
        for x in range(N):
            yield x, y


def leaflet(cv, base, ang, length, width, pal, vein, blush, seed, teeth=2.6):
    """One serrated leaflet with midrib and side veins; returns nothing, draws over what is there."""
    rnd = random.Random(seed)
    ax, ay = math.sin(ang), -math.cos(ang)
    for x, y in each():
        dx, dy = x + 0.5 - base[0], y + 0.5 - base[1]
        t, d = dx * ax + dy * ay, dx * -ay + dy * ax
        if not -0.3 <= t <= length: continue
        u = max(0.0, t / length)
        w = width / 2 * (math.sin(math.pi * min(1, u ** 0.72)) ** 0.9) + 0.28
        saw = (t + abs(d) * 0.9) % teeth / teeth           # teeth point to the tip
        if u > 0.15: w *= 1.08 - 0.34 * saw
        if abs(d) > w: continue
        c = 3 if d < 0 else 2
        if (t - abs(d) * 1.1) % teeth < 0.8 and abs(d) > 0.6: c -= 1          # side veins
        if abs(d) > w - 0.7: c = 1 if d > 0 else 2
        col = pal[c]
        if blush and rnd.random() < (u - 0.45) * 1.5: col = mix(col, blush, 0.6)
        if abs(d) < 0.5 and u < 0.9: col = vein or mix(pal[3], pal[4], 0.7)
        if u < 0.08: col = pal[1]
        cv.set(x, y, col)


def fan(st, young=False):
    """Fan leaf seen from above, stalk at the bottom, middle leaflet up."""
    n, width, spread = LEAFLETS[st.habit]
    pal = [mix(c, hexc('#c8ec90'), 0.24) for c in st.leaf] if young else st.leaf
    cv, base = Canvas(N, N), (15.5, 22.6)
    half = n // 2
    for i in range(half, -1, -1):                       # outermost first, the middle one lies on top
        k = i / half
        length = 22.4 * (1 - 0.56 * k ** 1.5)
        for s in ((-1, 1) if i else (1,)):
            leaflet(cv, base, math.radians(s * spread * k ** 0.92), length, width * (1 - 0.42 * k), pal, st.vein, None if young else st.blush, i * 7 + s)
    for y in range(22, N):
        cv.set(15, y, mix(st.stem, pal[3], 0.3)); cv.set(16, y, shade(st.stem, 0.78))
    return cv


def frosty(col, amount, rnd):
    """A few glittering crystals on the light side."""
    return mix(col, hexc('#ffffff'), 0.7) if rnd.random() < amount * 0.32 else col


def bud_skin(st, seed=5):
    """Core of a flower between the calyxes: dark, only seen through the gaps."""
    cv, rnd = Canvas(N, N, st.bud[0]), random.Random(seed)
    for row in range(-1, 11):
        for k in range(-1, 8):
            cx, cy = k * 4.6 + (row % 2) * 2.3 + rnd.uniform(-0.7, 0.7), row * 3.4 + rnd.uniform(-0.6, 0.6)
            tone = rnd.choice((0, 1, 1))
            for y in range(int(cy) - 4, int(cy) + 5):
                for x in range(int(cx) - 3, int(cx) + 4):
                    dx, dy = x + 0.5 - cx, y + 0.5 - cy
                    w = 2.3 * (1 - max(0, -dy) / 3.6) if dy < 0 else 2.3 * math.sqrt(max(0, 1 - (dy / 2.4) ** 2))
                    if -3.6 < dy < 2.4 and abs(dx) < w: cv.set(x, y, st.bud[max(0, (1 if dx < 0 and dy < 1 else 0) + tone - (dy > 1.3))])
    return cv


def calyxes(st):
    """Four cut-out clusters of swollen calyxes with their hairs (8x8 units each); they are the scales the flowers are built of."""
    cv = Canvas(N, N)
    for tile in range(4):
        rnd = random.Random(tile * 31 + 4)
        ox, oy = tile % 2 * 16, tile // 2 * 16
        part = Canvas(16, 16)
        for i in range(3 + tile % 2):                       # hairs first: they come out from behind
            s = 1 if (i + tile) % 2 else -1
            x, y, dx = 8 + s * rnd.uniform(0.5, 2.5), rnd.uniform(4, 8), s * rnd.uniform(0.35, 0.8)
            for k in range(rnd.randrange(5, 8)):
                part.set(x, y, st.hair if k > 2 else shade(st.hair, 0.72))
                x += dx; y -= 0.75; dx += s * 0.09 * (1 if i % 2 else -1.6)
        spots = [(8.0, 6.0, 3.0, 5.6), (3.9, 9.0, 3.2, 5.4), (12.0, 8.8, 3.2, 5.4), (8.0, 12.2, 3.9, 6.4)]
        for i, (cx, cy, w, h) in enumerate(spots):
            cx += rnd.uniform(-0.5, 0.5); cy += rnd.uniform(-0.6, 0.6)
            for y in range(16):
                for x in range(16):
                    dx, dy = x + 0.5 - cx, y + 0.5 - cy
                    r = w * (1 - (-dy / h) ** 1.4) if dy < 0 and -dy < h else w * math.sqrt(max(0, 1 - (dy / (h * 0.62)) ** 2)) if dy >= 0 else 0
                    if abs(dx) >= r: continue
                    c = 3 if dx < -r * 0.1 else 2
                    if dy < -h * 0.35 and c == 3: c = 4
                    if dy > h * 0.3: c -= 1
                    if abs(dx) > r - 0.95: c = 0 if dx > 0 else 1
                    col = mix(st.bud[c], hexc('#f6fff2'), st.frost * 0.55 if c > 1 else st.frost * 0.2)
                    if st.blush and dx > 0 and dy < 0: col = mix(col, st.blush, 0.3)
                    part.set(x, y, frosty(col, st.frost, rnd) if c > 1 else col)
        for y in range(16):
            for x in range(16):
                if part.filled(x, y): cv.set(ox + x, oy + y, part.get(x, y))
    return cv


def sugar(st):
    """Left half: a single narrow leaflet; right half: the same dusted with frost (0..8 and 8..16 units wide)."""
    cv, rnd = Canvas(N, N), random.Random(9)
    leaflet(cv, (8, 31), 0, 30.5, 7.2, [mix(c, st.bud[2], 0.25) for c in st.leaf], st.vein, st.blush, 3)
    for y in range(N):
        for x in range(16):
            if cv.filled(x, y):
                c = mix(cv.get(x, y), st.bud[3], 0.35 if y > 12 else 0.1)
                cv.set(16 + x, y, frosty(c, st.frost * 1.2 * (0.4 + y / N), rnd))
    return cv


def stalk(st):
    """Ribbed green stem, nodes as darker rings."""
    cv, rnd = Canvas(N, N), random.Random(1)
    cols = [shade(st.stem, f) for f in (0.74, 0.9, 1.0, 1.12)]
    for x in range(N):
        base = cols[(x * 7 + 3) % 4]
        for y in range(N):
            c = base if rnd.random() < 0.82 else rnd.choice(cols)
            if y % 16 in (14, 15): c = shade(c, 0.84)
            cv.set(x, y, c)
    return cv


TEXTURES = {'fan': fan, 'young': lambda st: fan(st, True), 'bud': bud_skin, 'calyx': calyxes, 'sugar': sugar, 'stem': stalk}


def dried(st):
    """The same flower after the drying rack: browner and duller."""
    out = Strain.__new__(Strain)
    out.__dict__.update(st.__dict__)
    brown = hexc('#8a7a3c')
    out.bud = [mix(shade(c, 0.86), brown, 0.3) for c in st.bud]
    out.leaf = [mix(shade(c, 0.9), brown, 0.45) for c in st.leaf]
    out.hair, out.stem = mix(st.hair, hexc('#8a3c18'), 0.5), hexc('#7a6236')
    out.blush = mix(st.blush, brown, 0.35) if st.blush else None
    return out


# =====================================================================
# Models: one set per habit, the strains only bring their textures
# =====================================================================
def flower(p, base, direction, length, r, scales, leaves=0, slim=1.0):
    """Flower: a dark core clad in calyx clusters like the scales of a cone, with sugar leaves sticking out."""
    d, base = unit(np.array(direction, float)), np.array(base, float)
    a = unit(np.cross(d, vec(0, 0, 1) if abs(d[2]) < 0.9 else vec(1, 0, 0)))
    b = np.cross(d, a)
    t0 = p.rnd.uniform(0, 360)

    def girth(u): return r * (0.62 + 0.62 * math.sin(math.pi * min(1, u * 0.9 + 0.12)) ** 0.9) * (1 - 0.42 * u * u) * 0.86
    n = max(2, round(length / (r * 1.7)))
    for i in range(n):
        u = (i + 0.5) / n
        w = girth(u) * (0.98 if i < n - 1 else 0.7)
        p.block(base + d * length * u * 0.94, (w, length / n * 1.02, w), 'bud', 'bud' if i == n - 1 else None, 'bud' if i == 0 else None, axis=d, turn=t0 + i * 37, dense=1.4)
    for i in range(scales):
        u = i / max(1, scales - 1)
        t = math.radians(t0 + i * GOLDEN)
        out = a * math.cos(t) + b * math.sin(t)
        lean = 0.62 - 0.5 * u                                       # low ones spread, the tip closes
        way = unit(d + out * lean)
        size = r * (1.42 - 0.42 * u) * p.rnd.uniform(0.92, 1.1)
        at = base + d * length * (0.02 + 0.86 * u) + out * girth(u) * 0.60
        k = p.rnd.randrange(4)
        p.sheet('calyx', at - way * size * 0.42, way, unit(out - way * (out @ way)), -size * 0.62 * slim, size * 0.62 * slim, size * 1.24,
                (k % 2 * 8, k // 2 * 8, k % 2 * 8 + 8, k // 2 * 8 + 8))
    for i in range(leaves):
        u = i / leaves
        t = math.radians(t0 + 60 + i * GOLDEN)
        out = a * math.cos(t) + b * math.sin(t)
        way = unit(d * (0.75 + 0.5 * u) + out)
        size = r * (2.5 - 1.1 * u)
        at = base + d * length * (0.02 + 0.8 * u) + out * girth(u) * 0.45
        p.sheet('sugar', at, way, unit(out - way * (out @ way)) * -1 + d * 0.001, -size * 0.2, size * 0.2, size, (8, 0, 16, 16))


def fan_leaf(p, tex, stem_r, h, yaw, size, petiole, rise, hang, weight=0):
    """Leaf stalk and fan leaf. weight > 0: a big old leaf that bends under its own weight instead of being folded."""
    a = vec(8, h, 8) + heading(yaw, 0) * stem_r * 0.6
    b = a + heading(yaw, rise) * petiole
    if petiole > 1: p.limb('stem', a, b, 0.15, dense=3)
    y, pitch, roll = yaw + p.jitter(9), hang + p.jitter(8), p.jitter(9)
    back = b - heading(yaw, pitch) * size * 0.27
    if weight: p.leaf(tex, back, y, pitch + weight * 0.7, size, size, droop=weight, parts=2, roll=roll)
    else: p.leaf(tex, back, y, pitch, size, size, fold=15, roll=roll)


# lower: (height, leaf, petiole, branch); top: the same per stage of the upper half, with the length and radius of the flowers on the branches
HABITS = {
    'indica': dict(rise=26, hang=-20, lift=30, bend=15, stem=0.56, slim=1.12,
                   young=[(2.6, []), (4.6, [(2.6, 5.6, 0.9)]), (7.6, [(2.4, 7.4, 1.8), (5.2, 6.2, 1.1)]), (11, [(2.4, 9.2, 2.6), (5.4, 8.6, 2.1), (8.4, 6.8, 1.3)])],
                   lower=[(2.0, 10.2, 3.2, 4.6), (5.2, 10.6, 3.0, 5.4), (8.4, 10.2, 2.7, 5.2), (11.6, 9.8, 2.4, 4.6), (14.6, 9.0, 2.0, 0)], lower_bud=(3.0, 1.25),
                   tops={4: (3.4, [(0.8, 8.4, 1.8, 0, 0, 0)]), 5: (6.6, [(1.0, 9.0, 2.2, 3.0, 0, 0), (4.0, 7.2, 1.4, 0, 0, 0)]),
                         6: (9.6, [(1.0, 9.2, 2.2, 3.8, 2.4, 1.0), (4.0, 7.8, 1.6, 2.6, 2.0, 0.9)]),
                         7: (12.4, [(0.8, 9.4, 2.2, 4.4, 3.8, 1.45), (3.8, 8.0, 1.7, 3.4, 3.4, 1.35)])}, cola={6: (6.0, 1.5, 24), 7: (8.6, 2.25, 44)}),
    'hybrid': dict(rise=36, hang=-26, lift=38, bend=15, stem=0.5, slim=1.0,
                   young=[(2.6, []), (5.0, [(2.8, 5.4, 0.9)]), (8.5, [(2.8, 7.0, 1.7), (6.0, 5.8, 1.0)]), (12.5, [(2.8, 8.6, 2.3), (6.2, 8.2, 2.0), (9.6, 6.4, 1.2)])],
                   lower=[(2.6, 9.8, 2.9, 4.0), (6.4, 10.0, 2.7, 4.8), (10.2, 9.6, 2.5, 4.4), (13.8, 9.0, 2.2, 3.6)], lower_bud=(2.8, 1.05),
                   tops={4: (5.0, [(1.6, 7.8, 1.8, 0, 0, 0)]), 5: (9.5, [(1.4, 8.6, 2.0, 2.6, 0, 0), (5.2, 7.0, 1.4, 0, 0, 0)]),
                         6: (13, [(1.4, 8.8, 2.0, 3.6, 2.4, 0.85), (5.0, 7.4, 1.6, 2.6, 2.0, 0.8)]),
                         7: (15.4, [(1.2, 9.0, 2.0, 4.2, 3.9, 1.2), (4.8, 7.6, 1.7, 3.4, 3.4, 1.1)])}, cola={6: (6.8, 1.25, 22), 7: (9.6, 1.85, 42)}),
    'sativa': dict(rise=48, hang=-34, lift=50, bend=11, stem=0.42, slim=0.86,
                   young=[(2.8, []), (5.8, [(3.2, 5.2, 0.9)]), (10, [(3.2, 6.8, 1.6), (7.2, 5.6, 1.0)]), (14.5, [(3.2, 8.4, 2.2), (7.4, 8.0, 1.9), (11.4, 6.2, 1.2)])],
                   lower=[(3.0, 9.6, 2.8, 4.6), (8.0, 10.0, 2.7, 5.4), (12.8, 9.4, 2.5, 5.0)], lower_bud=(3.4, 0.8),
                   tops={4: (7.0, [(2.0, 7.6, 1.8, 0, 0, 0)]), 5: (12, [(1.8, 8.4, 2.0, 3.2, 0, 0), (6.6, 6.8, 1.4, 0, 0, 0)]),
                         6: (15, [(1.8, 8.6, 2.0, 4.4, 3.0, 0.7), (6.2, 7.2, 1.5, 3.2, 2.6, 0.65)]),
                         7: (16, [(1.6, 8.8, 2.0, 5.0, 5.2, 0.92), (5.8, 7.2, 1.5, 3.6, 4.6, 0.85)])}, cola={6: (8.6, 0.95, 20), 7: (12.0, 1.28, 40)}),
}


def tier(p, hb, leaf, h, yaw, size, petiole, branch=0.0, bud=0.0, thick=0.0, r=0.45, weight=0):
    """Two opposite leaves and, on older plants, the side shoots above them with their own flowers."""
    for k in (0, 180):
        fan_leaf(p, leaf, r, h + p.jitter(0.3), yaw + k + p.jitter(9), size, petiole, hb['rise'], hb['hang'], weight)
        if not branch: continue
        y = yaw + k + 26 + p.jitter(9)
        pts = curve(vec(8, h + 0.5, 8), y, hb['lift'], branch, bend=hb['bend'])
        p.path('stem', pts, 0.27, 0.2, dense=3)
        tip, small = pts[-1], size * 0.66
        p.leaf(leaf, tip - heading(y, 10) * small * 0.24, y + p.jitter(14), 6 + p.jitter(9), small, small, fold=16, roll=p.jitter(10))
        p.leaf('young', tip - heading(y + 100, 30) * small * 0.2, y + 100 + p.jitter(15), 26, small * 0.78, small * 0.78, fold=16)
        mid = pts[1]
        for side in (-75, 75): p.leaf(leaf, mid - heading(y + side, 8) * small * 0.2, y + side + p.jitter(12), 4 + p.jitter(12), small * 0.85, small * 0.85, fold=16)
        if bud: flower(p, tip - vec(0, 0.4, 0), heading(y, 74), bud, thick, round(9 + bud * 1.8), leaves=2, slim=hb['slim'])


def crown(p, h, size, pitch=54):
    for i in range(4): p.leaf('young', vec(8, h - 0.5, 8), 20 + i * 90 + p.jitter(10), pitch + p.jitter(8), size, size, fold=22)


def habit(name):
    """{model name without strain: Plant}"""
    hb, out, seed = HABITS[name], {}, 300 + 40 * list(HABITS).index(name)
    for s, (h, tiers) in enumerate(hb['young']):                         # stage 0 to 3: one block tall
        p = Plant(seed + s)
        leaf = 'young' if s < 2 else 'fan'
        p.limb('stem', vec(8, -1, 8), vec(8, h, 8), 0.2 + s * 0.07, cap=True, dense=3)
        if s == 0:
            for k in (0, 180): p.leaf('sugar', vec(8, 1.5, 8), 90 + k, 12, 2.7, 1.3, uv=(0, 0, 8, 16))      # seed leaves
            for k in (0, 180): p.leaf('young', vec(8, 2.4, 8) - heading(k, 34), k, 34, 4.2, 4.2, fold=18)
        for i, (th, size, pet) in enumerate(tiers): tier(p, hb, leaf, th, 25 + i * 90, size, pet, branch=2.0 if s == 3 and i < 2 else 0)
        if s: crown(p, h, 4.2 + s * 0.5)
        out[f'stage{s}'] = p
    for s, ripe in ((4, False), (6, True)):                              # lower half; the two later stages carry flowers on their upper shoots
        p = Plant(seed + 10)
        p.limb('stem', vec(8, -1, 8), vec(8, 16, 8), hb['stem'] + 0.05 * ripe, dense=3)
        for i, (th, size, pet, br) in enumerate(hb['lower']):
            bud, thick = hb['lower_bud'] if ripe and br and i >= len(hb['lower']) - 3 else (0, 0)
            tier(p, hb, 'fan', th, 25 + i * 96, size, pet, br, bud, thick, r=0.7, weight=24 if i % 2 == 0 else 0)
        out[f'stage{s}'] = p
    for s, (h, tiers) in hb['tops'].items():                             # upper half
        p = Plant(seed + 20 + s)
        length, r, scales = hb['cola'].get(s, (0, 0, 0))
        p.limb('stem', vec(8, 0, 8), vec(8, h - (0.2 if s < 6 else length * 0.6), 8), hb['stem'] - 0.12, dense=3)
        for i, (th, size, pet, br, bud, thick) in enumerate(tiers): tier(p, hb, 'fan', th, 35 + i * 90, size, pet, br, bud, thick)
        if s < 6: crown(p, h, 5.4)
        else:
            flower(p, vec(8, h - length, 8), UP, length, r, scales, leaves=8, slim=hb['slim'])
            for i in range(4): p.leaf('fan', vec(8, h - length + 0.3 + i * 0.5, 8), i * GOLDEN, 24 + i * 5, 6.2 - i * 0.5, 6.2 - i * 0.5, fold=18)
        out[f'top_stage{s}'] = p
    return out


# stages that look the same share a model
LOWER = {0: 0, 1: 1, 2: 2, 3: 3, 4: 4, 5: 4, 6: 6, 7: 6}


def stem_name(strain): return 'cannabis' if strain == 'hemp' else f'cannabis_{strain}'


def texture(strain, part): return f'{NS}:block/{stem_name(strain)}_{part}'


def bud_item():
    """A single flower to hold in the hand."""
    p = Plant(77)
    p.limb('stem', vec(8, 0, 8), vec(8, 3.4, 8), 0.5, cap=True, dense=2)
    flower(p, vec(8, 2.4, 8), UP, 10.6, 3.3, 34, leaves=7)
    return p


# =====================================================================
# Icons: those of 1.21.1 with the colours of the strain
# =====================================================================
def recolour(name, st):
    """Green tones become the tones of the flower, orange ones the hairs; outline and stalk stay."""
    im = np.array(Image.open(SRC / f'assets/{NS}/textures/item/{name}.png').convert('RGBA'))
    for y in range(im.shape[0]):
        for x in range(im.shape[1]):
            r, g, b, a = (int(v) for v in im[y, x])
            if not a or min(r, g, b) > 200: continue
            light = (0.3 * r + 0.59 * g + 0.11 * b) / 255
            if r > g * 1.35 and r > 130: im[y, x, :3] = st.hair[:3]
            elif light > 0.12 and g >= r * 0.92:
                k = min(3.999, max(0.0, (light - 0.16) / 0.52 * 4))
                im[y, x, :3] = mix(st.bud[int(k)], st.bud[min(4, int(k) + 1)], k % 1)[:3]
            elif light <= 0.12: im[y, x, :3] = shade(st.bud[0], 0.34)[:3]
    return Image.fromarray(im)


def seed_icon(st):
    """The seeds with a splash of the strain's colour, so that the bags can be told apart."""
    im = np.array(Image.open(SRC / f'assets/{NS}/textures/item/cannabis_seeds.png').convert('RGBA'))
    for y in range(im.shape[0]):
        for x in range(im.shape[1]):
            r, g, b, a = (int(v) for v in im[y, x])
            light = (0.3 * r + 0.59 * g + 0.11 * b) / 255
            if a and light > 0.2: im[y, x, :3] = mix((r, g, b, 255), shade(st.bud[3], 0.45 + light), 0.75)[:3]
    return Image.fromarray(im)


# =====================================================================
# Files
# =====================================================================
def png(im):
    data = io.BytesIO()
    im.save(data, 'PNG')
    return data.getvalue()


BY_STRAIN = {'cannabis_seeds': False, 'cannabis_bud': True, 'dried_cannabis_bud': True, 'ground_cannabis': False}   # item -> has a 3D model
GOODS = ['cannabis_seeds', 'cannabis_bud', 'dried_cannabis_bud', 'ground_cannabis', 'cannabis_resin', 'hashish', 'joint', 'spliff', 'space_cookie']
LANDRACES = [k for k, st in STRAINS.items() if st.biomes]
HYBRIDS = [k for k, st in STRAINS.items() if st.parents]


def item_definition(strains, name, solid):
    """Picks the model by strain, and in the inventory the flat icon."""
    def one(icon, held):
        flat = {'type': 'minecraft:model', 'model': f'{NS}:item/{icon}'}
        if not solid: return flat
        return {'type': 'minecraft:select', 'property': 'minecraft:display_context', 'cases': [{'when': ['gui'], 'model': flat}],
                'fallback': {'type': 'minecraft:model', 'model': f'{NS}:item/3d/{held}'}}
    return {'model': {'type': 'minecraft:select', 'property': 'minecraft:component', 'component': f'{NS}:strain',
                      'cases': [{'when': s, 'model': one(f'strain/{name}_{s}', f'strain/{name}_{s}')} for s in strains], 'fallback': one(name, name)}}


def advancement(key, icon, parent, criteria, frame='task', any_of=False):
    title = f'advancements.{NS}.{key}'
    out = {'display': {'icon': icon, 'title': {'translate': title + '.title'}, 'description': {'translate': title + '.description'}, 'frame': frame,
                       'show_toast': True, 'announce_to_chat': True, 'hidden': False}, 'parent': f'{NS}:{parent}',
           'criteria': {s: {'trigger': 'minecraft:inventory_changed',
                            'conditions': {'items': [{'items': f'#{NS}:strain_goods', 'components': {f'{NS}:strain': s}}]}} for s in criteria}}
    if any_of: out['requirements'] = [list(criteria)]
    return out


def lang():
    out = {f'strain.{NS}.kind.indica': 'Indica', f'strain.{NS}.kind.sativa': 'Sativa', f'strain.{NS}.kind.hybrid': 'Hybrid',
           f'tooltip.{NS}.strain': 'Strain: %s', f'tooltip.{NS}.strain.cross': 'Cross of %s and %s'}
    adv = f'advancements.{NS}.'
    for k, st in STRAINS.items():
        if k == 'hemp': continue
        out[f'strain.{NS}.{k}'] = st.name
        if st.where: out[f'strain.{NS}.{k}.origin'] = st.where
        if st.parents:
            a, b = (STRAINS[x].name for x in st.parents)
            out[f'{adv}strain/{k}.title'] = st.name
            out[f'{adv}strain/{k}.description'] = f'Let {a} and {b} ripen side by side and find a seed of their cross in the harvest'
    out.update({adv + 'strain/first.title': 'Connoisseur', adv + 'strain/first.description': 'Find a real strain: wild cannabis and grass hide other seeds in every climate',
                adv + 'strain/landraces.title': 'World Tour', adv + 'strain/landraces.description': 'Collect the six strains that grow wild',
                adv + 'strain/all.title': 'Master Breeder', adv + 'strain/all.description': 'Own every strain there is'})
    return out


def textures(strain, st):
    return {f'{stem_name(strain)}_{part}': make(st).image() for part, make in TEXTURES.items()}


def files(converted):
    """{path below resources: JSON object or bytes}; converted: what convert_data.py has so far"""
    out, block, item = {}, f'assets/{NS}/models/block', f'assets/{NS}/models/item'
    for name in HABITS:
        for part, plant in habit(name).items():
            out[f'{block}/cannabis/{name}_{part}.json'] = {'ambientocclusion': False, 'elements': plant.els}
    look = {}
    held = converted[f'{item}/3d/cannabis_bud.json']['display']
    out[f'{item}/3d/strain/bud.json'] = {'elements': bud_item().els, 'display': held}
    for strain, st in STRAINS.items():
        own = stem_name(strain)
        for name, im in textures(strain, st).items(): out[f'assets/{NS}/textures/block/{name}.png'] = png(im)
        tex = {'particle': texture(strain, 'fan'), **{part: texture(strain, part) for part in TEXTURES}}
        for part in [f'stage{s}' for s in sorted(set(LOWER.values()))] + [f'top_stage{s}' for s in range(4, 8)]:
            out[f'{block}/{own}_{part}.json'] = {'parent': f'{NS}:block/cannabis/{st.habit}_{part}', 'textures': tex}
        for s in range(8):
            look[f'age={s},half=lower,strain={strain}'] = turned(f'{own}_stage{LOWER[s]}')
            look[f'age={s},half=upper,strain={strain}'] = turned(f'{own}_top_stage{s}') if s >= 4 else {'model': f'{NS}:block/empty'}
        for name, solid in BY_STRAIN.items():
            other = dried(st) if name.startswith('dried') else st
            icon = name if strain == 'hemp' else f'strain/{name}_{strain}'
            if strain != 'hemp':
                im = seed_icon(st) if name == 'cannabis_seeds' else recolour(name, other)
                out[f'assets/{NS}/textures/item/{icon}.png'] = png(im)
                out[f'{item}/{icon}.json'] = {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{icon}'}}
            if solid:
                parts = ('bud', 'calyx', 'sugar', 'stem')
                for part in parts: out[f'assets/{NS}/textures/item/3d/strain/{name}_{strain}_{part}.png'] = png(TEXTURES[part](other).image())
                out[f'{item}/3d/{icon}.json'] = {'parent': f'{NS}:item/3d/strain/bud', 'textures': {
                    'particle': f'{NS}:item/{icon}', **{part: f'{NS}:item/3d/strain/{name}_{strain}_{part}' for part in parts}}}
    out[f'assets/{NS}/blockstates/cannabis_crop.json'] = {'variants': look}
    strains = [s for s in STRAINS if s != 'hemp']
    for name, solid in BY_STRAIN.items(): out[f'assets/{NS}/items/{name}.json'] = item_definition(strains, name, solid)

    out[f'data/{NS}/tags/item/strain_goods.json'] = {'replace': False, 'values': [f'{NS}:{g}' for g in GOODS]}
    for s in LANDRACES: out[f'data/{NS}/tags/worldgen/biome/wild_strain/{s}.json'] = {'replace': False, 'values': STRAINS[s].biomes}
    spawns = converted[f'data/{NS}/tags/worldgen/biome/spawns_wild_cannabis.json']
    out[f'data/{NS}/tags/worldgen/biome/spawns_wild_cannabis.json'] = {**spawns, 'values': spawns['values'] + [f'#{NS}:wild_strain/{s}' for s in LANDRACES]}

    def icon(s, name='cannabis_bud'): return {'id': f'{NS}:{name}', 'components': {f'{NS}:strain': s}}
    folder = f'data/{NS}/advancement/strain'
    out[f'{folder}/first.json'] = advancement('strain/first', icon('haze', 'cannabis_seeds'), 'first_harvest', strains, any_of=True)
    out[f'{folder}/landraces.json'] = advancement('strain/landraces', icon('northern_lights'), 'strain/first', LANDRACES, 'goal')
    for s in HYBRIDS:
        bred = [x for x in STRAINS[s].parents if x in HYBRIDS]
        out[f'{folder}/{s}.json'] = advancement(f'strain/{s}', icon(s), f'strain/{bred[0]}' if bred else 'strain/first', [s], 'goal' if bred else 'task')
    out[f'{folder}/all.json'] = advancement('strain/all', icon('blue_cookies', 'dried_cannabis_bud'), 'strain/landraces', strains, 'challenge')
    return out


# =====================================================================
# Preview
# =====================================================================
def preview(folder, names):
    folder = Path(folder); folder.mkdir(parents=True, exist_ok=True)
    names = names or list(STRAINS)
    shapes = {h: habit(h) for h in {STRAINS[n].habit for n in names}}
    for h, parts in shapes.items():
        print(h, ' '.join(f'{n}:{sum(len(e["faces"]) for e in p.els)}' for n, p in parts.items()), 'faces; bud', sum(len(e['faces']) for e in bud_item().els))
    sheet = Image.new('RGBA', (6 * 200 + 4 * 200, 200 * len(names)), (90, 90, 100, 255))
    ripe = Image.new('RGB', (360 * min(5, len(names)), 560 * ((len(names) + 4) // 5)))
    for row, n in enumerate(names):
        st, own = STRAINS[n], stem_name(n)
        tex = {k: np.array(v) for k, v in textures(n, st).items()}
        icons = [recolour('cannabis_bud', st), recolour('dried_cannabis_bud', dried(st)), recolour('ground_cannabis', st), seed_icon(st)]
        for i, im in enumerate([Image.fromarray(a) for a in tex.values()] + icons):
            sheet.alpha_composite(im.resize((192, 192), Image.NEAREST), (i * 200 + 4, row * 200 + 4))

        def ready(part): return model(shapes[st.habit][part], 'x', {k: f'{own}_{k}' for k in TEXTURES})
        pair = [(ready('stage6'), (0, 0, 0)), (ready('top_stage7'), (0, 16, 0))]
        ripe.paste(picture(pair, tex, (28, 14), 560, 0.68, (8, 15, 8)).crop((100, 0, 460, 560)), (row % 5 * 360, row // 5 * 560))
        if len(names) <= 3:
            stages = Image.new('RGB', (380 * 4, 380 * 2))
            for s in range(8):
                group = [(ready(f'stage{LOWER[s]}'), (0, 0, 0))] + ([(ready(f'top_stage{s}'), (0, 16, 0))] if s >= 4 else [])
                stages.paste(picture(group, tex, (28, 24), 380, 0.68 if s >= 4 else 1.0, (8, 15 if s >= 4 else 7, 8)), (s % 4 * 380, s // 4 * 380))
            stages.save(folder / f'{n}_stages.png')
            big = Image.new('RGB', (2000, 1000))
            for k, v in enumerate(((-30, 12), (40, 45))): big.paste(picture(pair, tex, v, 1000, 0.7, (8, 15, 8)), (k * 1000, 0))
            big.save(folder / f'{n}_big.png')
    sheet.save(folder / 'strain_textures.png')
    ripe.save(folder / 'strains.png')


if __name__ == '__main__':
    if sys.argv[1:2] != ['preview'] or len(sys.argv) < 3: sys.exit(__doc__)
    preview(sys.argv[2], sys.argv[3:])
