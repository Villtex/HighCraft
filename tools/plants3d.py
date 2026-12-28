#!/usr/bin/env python3
"""Plant models of the Fabric version: curved, folded leaves, branches at any angle, round pods and caps.

26.x lets a model element turn freely around all three axes; 1.21.1 only knows one axis in steps of 22.5 degrees and keeps its
models from models3d.py. convert_data.py puts files() over the converted ones: same model names, so nothing in the Java code changes.

Look at it without the game: python3 tools/plants3d.py preview <folder> [cannabis|tobacco|poppy|coca|mushroom ..]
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
from px import Canvas, hexc, mix, shade

NS = 'highcraft'
GOLDEN = 137.5


# =====================================================================
# Geometry
# =====================================================================
def vec(*v): return np.array(v, float)


def unit(v): return v / np.linalg.norm(v)


def heading(yaw, pitch):
    """Direction: yaw 0 = north, 90 = east; pitch 90 = straight up."""
    y, p = math.radians(yaw), math.radians(pitch)
    return vec(math.sin(y) * math.cos(p), math.sin(p), -math.cos(y) * math.cos(p))


UP = vec(0, 1, 0)


def frame(y, z):
    """Rotation matrix whose local y and z axis point along y and (as far as possible) z."""
    y = unit(y)
    z = z - y * (z @ y)
    z = unit(z)
    return np.column_stack([np.cross(y, z), y, z])


def euler(R):
    """Angles for the model file: the game applies x, then y, then z."""
    if abs(R[2, 0]) > 0.99999:      # y at 90 degrees: x and z turn around the same axis
        up = -1 if R[2, 0] > 0 else 1
        return [math.degrees(math.atan2(up * R[0, 1], R[1, 1])), 90.0 * up, 0.0]
    b = math.asin(max(-1, min(1, -R[2, 0])))
    return [math.degrees(math.atan2(R[2, 1], R[2, 2])), math.degrees(b), math.degrees(math.atan2(R[1, 0], R[0, 0]))]


def num(v): return round(float(v), 3) + 0.0


class Plant:
    def __init__(self, seed=0):
        self.els = []
        self.rnd = random.Random(seed)

    def jitter(self, a): return self.rnd.uniform(-a, a)

    def element(self, frm, to, faces, R=None, origin=(0, 0, 0)):
        e = {'from': [num(v) for v in frm], 'to': [num(v) for v in to]}
        if R is not None:
            x, y, z = euler(R)
            e['rotation'] = {'origin': [num(v) for v in origin], 'x': num(x), 'y': num(y), 'z': num(z)}
        e['faces'] = faces
        self.els.append(e)

    def sheet(self, tex, base, direction, normal, w0, w1, length, uv):
        """Flat piece starting at base, tip (top edge of the uv) towards direction; reaches from w0 to w1 across."""
        R = frame(normal, -direction)
        u0, v0, u1, v1 = [num(v) for v in uv]
        self.element(base + vec(w0, 0, -length), base + vec(w1, 0, 0),
                     {'up': {'texture': '#' + tex, 'uv': [u0, v0, u1, v1]}, 'down': {'texture': '#' + tex, 'uv': [u0, v1, u1, v0]}}, R, base)

    def leaf(self, tex, base, yaw, pitch, length, width, droop=0.0, parts=1, fold=0.0, uv=(0, 0, 16, 16), roll=0.0):
        """Leaf blade: either bent down by droop degrees per part, or (one part only) folded along its midrib.
        Not both, the outer corners would gape."""
        u0, v0, u1, v1 = uv
        d, side = heading(yaw, pitch), heading(yaw + 90, 0)
        r = math.radians(roll)
        side = side * math.cos(r) + np.cross(side, d) * math.sin(r)
        n, at, step = np.cross(side, d), np.array(base, float), length / parts
        if fold:
            f, mid = math.radians(fold), (u0 + u1) / 2
            self.sheet(tex, at, d, n * math.cos(f) + side * math.sin(f), -width / 2, 0, length, (u0, v0, mid, v1))
            self.sheet(tex, at, d, n * math.cos(f) - side * math.sin(f), 0, width / 2, length, (mid, v0, u1, v1))
            return at + d * length
        for i in range(parts):
            t = math.radians(-droop * i)
            e = d * math.cos(t) + n * math.sin(t)
            a, b = v1 - (v1 - v0) * i / parts, v1 - (v1 - v0) * (i + 1) / parts
            self.sheet(tex, at, e, np.cross(side, e), -width / 2, width / 2, step, (u0, b, u1, a))
            at = at + e * step
        return at

    def limb(self, tex, a, b, r, cap=False, dense=2.0):
        """Straight piece of stem or twig between two points."""
        a, b = np.array(a, float), np.array(b, float)
        d = b - a
        length = np.linalg.norm(d)
        lean = abs(unit(d)[1]) < 0.9999
        R = frame(d, vec(0, 0, 1) if abs(unit(d)[2]) < 0.9 else vec(1, 0, 0)) if lean else None
        u, v = min(16, max(1, 2 * r * dense)), min(16, max(1, length * dense))
        o = self.rnd.randrange(0, 1 + int(16 - v))
        side = {'texture': '#' + tex, 'uv': [0, o, num(u), num(o + v)]}
        faces = {k: side for k in ('north', 'south', 'east', 'west')}
        if cap: faces['up'] = {'texture': '#' + tex, 'uv': [0, 0, num(u), num(u)]}
        self.element(a + vec(-r, 0, -r), a + vec(r, length, r), faces, R, a)

    def path(self, tex, points, r0, r1, **k):
        n = len(points) - 1
        for i in range(n):
            r = r0 + (r1 - r0) * i / max(1, n - 1)
            a, b = np.array(points[i], float), np.array(points[i + 1], float)
            self.limb(tex, a - unit(b - a) * r * 0.3 * (i > 0), b, r, cap=i == n - 1, **k)

    def block(self, centre, size, side, top=None, bottom=None, axis=UP, turn=0.0, dense=2.0, reach=None, sides=('north', 'south', 'east', 'west')):
        """Box around a centre, standing on axis and turned around it. side ending in "!": the whole height of the texture.
        reach: half the width of the lid in pixels of its texture, measured from the middle."""
        c, (w, h, l) = np.array(centre, float), size
        t = math.radians(turn)
        R = frame(np.array(axis, float), vec(math.sin(t), 0, math.cos(t)))
        faces = {}
        for k in sides:
            uw, vh = min(16, max(1, (w if k in ('north', 'south') else l) * dense)), min(16, max(1, h * dense))
            ou, ov = self.rnd.randrange(0, 1 + int(16 - uw)), self.rnd.randrange(0, 1 + int(16 - vh))
            if side.endswith('!'): ov, vh = 0, 16
            faces[k] = {'texture': '#' + side.rstrip('!'), 'uv': [num(ou), num(ov), num(ou + uw), num(ov + vh)]}
        ru = reach or min(8, w * dense / 2)
        rv = ru * l / w
        for k, tex in (('up', top), ('down', bottom)):
            if tex: faces[k] = {'texture': '#' + tex, 'uv': [num(8 - ru), num(8 - rv), num(8 + ru), num(8 + rv)]}
        self.element(c - vec(w, h, l) / 2, c + vec(w, h, l) / 2, faces, R, c)

    def round(self, base, r, h, side, top=None, bottom=None, axis=UP, turn=0.0, **k):
        """Eight-sided disc or drum: four boxes, each brings two of the sides; heights differ a hair so that the lids do not flicker."""
        axis = unit(np.array(axis, float))
        for i in range(4):
            hh = h - 0.03 * i
            self.block(np.array(base, float) + axis * (hh / 2 + 0.015 * i), (r * 2, hh, r * 0.83), side, top, bottom, axis, turn + 45 * i, sides=('east', 'west'), **k)

    def card(self, tex, base, direction, length, width, turns=(0, 90), uv=(0, 0, 16, 16)):
        """Crossed upright pictures along a direction (hairs of a bud, stamens)."""
        d = unit(np.array(direction, float))
        a = np.cross(d, vec(0, 0, 1) if abs(d[2]) < 0.9 else vec(1, 0, 0))
        a = unit(a); b = np.cross(d, a)
        for t in turns:
            t = math.radians(t)
            self.sheet(tex, np.array(base, float), d, a * math.cos(t) + b * math.sin(t), -width / 2, width / 2, length, uv)


# =====================================================================
# Textures (16x16)
# =====================================================================
def each(cv):
    for y in range(cv.h):
        for x in range(cv.w):
            yield x, y


HEMP = [hexc(c) for c in ('#1f4a18', '#2f6a22', '#43862d', '#5ea33c', '#82bf57')]
HEMP_YOUNG = [hexc(c) for c in ('#346b22', '#4a8c2e', '#62a83b', '#82c452', '#a6dc78')]


def fan(pal):
    """Fan leaf: seven toothed leaflets, light midribs, left halves in the light."""
    cv = Canvas()
    bx, by = 8.0, 11.6
    for a, length, width in ((-128, 5.2, 1.7), (128, 5.2, 1.7), (-84, 7.6, 2.3), (84, 7.6, 2.3), (-42, 10.2, 2.9), (42, 10.2, 2.9), (0, 11.6, 3.2)):
        ang = math.radians(a)
        ax, ay = math.sin(ang), -math.cos(ang)
        for x, y in each(cv):
            dx, dy = x + 0.5 - bx, y + 0.5 - by
            t, d = dx * ax + dy * ay, dx * -ay + dy * ax
            if not 0 <= t <= length: continue
            u = t / length
            w = width / 2 * math.sin(math.pi * u ** 0.75) ** 0.8 + 0.22
            if int(t + 0.5 + (d > 0)) % 2 and u > 0.25: w *= 0.78       # teeth
            if abs(d) > w: continue
            c = 3 if d < 0 else 2
            if abs(d) > w - 0.55: c -= 1
            if abs(d) < 0.42 and u < 0.85: c = 4
            if u < 0.16: c = 1
            cv.set(x, y, pal[c])
    for y in range(12, 16): cv.set(7 if y % 2 else 8, y, pal[1])
    cv.set(8, 12, pal[2]); cv.set(7, 13, pal[2])
    return cv


def fibres(cols, seed, bands=()):
    """Bark or stem: long vertical streaks, light on the left, nodes as darker rings."""
    cv, rnd = Canvas(), random.Random(seed)
    for x in range(16):
        base = cols[(x * 7 + 3) % len(cols)]
        for y in range(16):
            c = base if rnd.random() < 0.8 else rnd.choice(cols)
            if y % 8 in bands: c = shade(c, 0.82)
            cv.set(x, y, c)
    return cv


def bracts(cols, seed, hair, frost, hairs=9, frosts=10):
    """Surface of a flower bud: overlapping scales with dark gaps, hairs and a little frost."""
    cv, rnd = Canvas(fill=cols[0]), random.Random(seed)
    for row in range(-1, 6):
        for k in range(-1, 6):
            cx, cy = k * 4 + (row % 2) * 2 + rnd.uniform(-0.6, 0.6), row * 3.2 + rnd.uniform(-0.5, 0.5)
            tone = rnd.choice((0, 0, 1))
            for x, y in each(cv):
                dx, dy = x + 0.5 - cx, y + 0.5 - cy
                w = 1.9 * (1 - max(0, -dy) / 2.6) if dy < 0 else 1.9 * math.sqrt(max(0, 1 - (dy / 2) ** 2))
                if -2.6 < dy < 2 and abs(dx) < w:
                    c = 3 if dx < -0.2 and dy < 0.8 else 2
                    if dy > 1 or dx > w - 0.7: c = 1
                    cv.set(x, y, cols[max(0, min(len(cols) - 1, c + tone - (c == 1) * tone))])
    for _ in range(hairs):
        x, y, s = rnd.randrange(1, 15), rnd.randrange(2, 15), rnd.choice((-1, 1))
        cv.set(x, y, hair[1]); cv.set(x + s, y - 1, hair[0])
        if rnd.random() < 0.6: cv.set(x + s, y - 2, hair[0])
    for _ in range(frosts): cv.set(rnd.randrange(16), rnd.randrange(16), frost)
    return cv


def bud_hairs():
    """Cut-out picture that breaks the outline of a bud: thin sugar leaves and orange hairs."""
    cv, rnd = Canvas(), random.Random(12)
    for i in range(11):
        y0 = 15 - i * 1.25
        s = 1 if i % 2 else -1
        reach = (7.4 - i * 0.42) * rnd.uniform(0.82, 1)
        for k in range(int(reach) + 1):
            x = 7.5 + s * (k + 0.5)
            cv.set(x, y0 - k * 0.62, HEMP_YOUNG[1 + (k > reach * 0.45) + (k > reach * 0.8)])
            if k < reach * 0.6: cv.set(x, y0 - k * 0.62 + 1, HEMP[2])
    for i in range(12):
        y0, s = 14 - i * 1.05, -1 if i % 2 else 1
        r = rnd.uniform(3.2, 5.8) * (1 - i * 0.035)
        for k in range(int(r) - 1, int(r) + 1):
            cv.set(7.5 + s * (k + 0.5), y0 - k * 0.9 + 1, hexc('#e08a34') if k == int(r) else hexc('#b9611f'))
    return cv


TOBACCO = [hexc(c) for c in ('#35611f', '#4a7d29', '#619835', '#7db048', '#a9cf74', '#cfe3a0')]


def tobacco_leaf():
    """Big soft leaf: pale midrib, curved side veins, wavy edge."""
    cv = Canvas()
    for x, y in each(cv):
        u, d = (15.8 - y - 0.5) / 15.6, x + 0.5 - 8
        if not 0 <= u <= 1: continue
        w = 7.7 * math.sin(math.pi * min(1, u ** 0.8 * 0.97 + 0.02)) ** 0.75 + 0.35 * math.sin(y * 2.2 + (d > 0) * 2)
        if abs(d) > max(0.9, w): continue
        c = 3 if d < 0 else 2
        if (y + int(abs(d) * 0.75)) % 4 == 0 and abs(d) < w - 0.8: c = 4 if d < 0 else 3     # side veins towards the tip
        if (y + int(abs(d) * 0.75)) % 4 == 1: c -= 1
        if abs(d) > w - 1: c = 2 if d < 0 else 1
        if abs(d) < 1 and u < 0.9: c = 5 if d < 0 else 4
        cv.set(x, y, TOBACCO[c])
    return cv


def star(petals, light, dark, eye, r_in=4.2, r_out=7.8):
    """Flower seen from the front."""
    cv = Canvas()
    for x, y in each(cv):
        dx, dy = x + 0.5 - 8, y + 0.5 - 8
        r, a = math.hypot(dx, dy), math.atan2(dx, -dy)
        k = (a / (2 * math.pi) * petals) % 1
        tip = abs((k + 0.5) % 1 - 0.5) * 2      # 0 = middle of a petal
        edge = r_out - (r_out - r_in) * tip ** 1.3
        if r > edge: continue
        c = mix(light, dark, min(1, max(0, (r - 2) / 7)))
        if tip < 0.16 and r < edge - 1: c = mix(c, light, 0.6)
        if tip > 0.8 or r > edge - 0.9: c = shade(c, 0.9)
        if r < 2.1: c = eye if r > 1.1 else shade(eye, 0.6)
        cv.set(x, y, c)
    return cv


POPPY = [hexc(c) for c in ('#355a40', '#4a7655', '#628f69', '#80a982', '#a6c6a2', '#c5ddbe')]


def poppy_leaf():
    """Blue-green leaf with deep, uneven lobes."""
    cv = Canvas()
    for x, y in each(cv):
        u, d = (15.5 - y) / 15.5, x + 0.5 - 8
        w = 6.6 * math.sin(math.pi * min(1, u ** 0.9 * 0.96 + 0.03)) ** 0.8
        w *= 0.76 + 0.3 * math.cos((y + (d > 0) * 1.6) * math.pi / 2)
        if abs(d) > max(0.9, w): continue
        c = 3 if d < 0 else 2
        if abs(d) > w - 1: c -= 1
        if (y + int(abs(d))) % 4 == 0 and abs(d) < w - 1: c += 1
        if abs(d) < 1 and u < 0.88: c = 5 if d < 0 else 4
        cv.set(x, y, POPPY[c])
    return cv


RED = [hexc(c) for c in ('#1c1016', '#6d0f18', '#a4141c', '#cc2324', '#e53a30', '#f4604c')]


def poppy_petal():
    """Single petal, base at the bottom: dark blotch, fine creases, lighter wavy rim."""
    cv = Canvas()
    for x, y in each(cv):
        d, u = x + 0.5 - 8, (15.5 - y) / 15
        w = 2.4 + 5.6 * math.sin(math.pi / 2 * min(1, u * 1.45)) if u < 0.72 else 8 * math.sqrt(max(0, 1 - ((u - 0.72) / 0.33) ** 2)) + 0.3
        top = 0.5 + 0.7 * math.sin(x * 1.9)
        if abs(d) > w or y < top: continue
        c = 3
        if int(x + d * (1 - u) * 0.9) % 3 == 0: c = 2            # creases fan out from the base
        if u > 0.72: c += 1
        if y < top + 1.2 or abs(d) > w - 0.8: c = 5 if d < 2 else 4
        if u < 0.34 and abs(d) < 3.6 * (1.1 - u): c = 0
        elif u < 0.42 and abs(d) < 3.6: c = 1
        cv.set(x, y, RED[c])
    return cv


def poppy_pod():
    """Skin of the pod: grey bloom, faint ribs, lighter shoulder."""
    cv = Canvas()
    cols = [hexc(c) for c in ('#6f8f72', '#86a585', '#9dba98', '#b8cfaf')]
    for x, y in each(cv):
        c = 2 if x % 4 in (1, 2) else 1
        if x % 4 == 0: c = 0
        if y < 4 and c: c += 1
        if y > 12: c = max(0, c - 1)
        cv.set(x, y, cols[c])
    return cv


def poppy_crown():
    """Lid with its rays, scalloped edge."""
    cv = Canvas()
    for x, y in each(cv):
        dx, dy = x + 0.5 - 8, y + 0.5 - 8
        r, k = math.hypot(dx, dy), math.atan2(dy, dx) / (2 * math.pi) * 10 % 1
        ray = abs(k - 0.5) * 2 > 0.55
        if r > (7.9 if ray else 6.6): continue
        c = hexc('#6d5a34') if ray else hexc('#a9a86a')
        if r > 6: c = shade(c, 0.85)
        if r < 1.5: c = hexc('#54452a')
        cv.set(x, y, c)
    return cv


def stamens():
    cv, rnd = Canvas(), random.Random(3)
    for i in range(9):
        x1 = 0.5 + i * 1.85
        y1 = 2.5 + abs(i - 4) * 0.9 + rnd.uniform(-1, 1)
        cv.line(7.5 + (i - 4) * 0.4, 15, x1, y1, hexc('#3a2a36'))
        for dx, dy in ((0, 0), (1, 0), (0, 1)): cv.set(x1 + dx, y1 + dy - 1, hexc('#d8c070') if dy == 0 else hexc('#9c8440'))
    return cv


COCA = [hexc(c) for c in ('#23501f', '#33702a', '#478a34', '#62a544', '#8cc566')]


def blade(cv, x0, y0, w, h, pal):
    """One small elliptic leaf in a corner of a texture, tip at the top."""
    for y in range(h):
        for x in range(w):
            u, d = (y + 0.5) / h, x + 0.5 - w / 2
            r = w / 2 * math.sin(math.pi * u) ** 0.65
            if abs(d) > r + 0.1: continue
            c = 3 if d < 0 else 2
            if abs(d) > r - 0.7: c -= 1
            if abs(d) <= 0.5 and u > 0.12: c = 4
            cv.set(x0 + x, y0 + y, pal[c])


def coca_leaves():
    """Three single leaves (5x9 each) and their darker brothers below (5x7)."""
    cv = Canvas()
    young = [mix(c, hexc('#c9e07a'), 0.3) for c in COCA]
    dark = [shade(c, 0.86) for c in COCA]
    blade(cv, 0, 0, 5, 9, COCA); blade(cv, 5, 0, 5, 9, young); blade(cv, 10, 0, 5, 9, dark)
    blade(cv, 0, 9, 5, 7, COCA); blade(cv, 5, 9, 5, 7, young); blade(cv, 10, 9, 5, 7, dark)
    return cv


def coca_twig():
    """Twig with leaves on both sides, growing upwards."""
    cv = Canvas()
    for i, (y, s) in enumerate(((13, -1), (12, 1), (9, -1), (8, 1), (5, -1), (4, 1))):
        length, ang = 7.4 - i * 0.45, math.radians(s * (62 - i * 4))
        ax, ay = math.sin(ang), -math.cos(ang)
        for x, yy in each(cv):
            dx, dy = x + 0.5 - 8, yy + 0.5 - y
            t, d = dx * ax + dy * ay, dx * -ay + dy * ax
            if not 0.3 <= t <= length: continue
            r = 1.5 * math.sin(math.pi * t / length) ** 0.65
            if abs(d) > r: continue
            c = 3 if d < 0 else 2
            if abs(d) > r - 0.6: c -= 1
            if abs(d) < 0.4: c = 4
            cv.set(x, yy, COCA[c])
    blade(cv, 6, 0, 4, 7, COCA)
    for y in range(6, 16): cv.set(8, y, hexc('#7a5236') if y % 3 else hexc('#5d3c26'))
    return cv


CAP = [hexc(c) for c in ('#7c4a1e', '#9a6128', '#b97c36', '#d39a50', '#e8bd7c', '#f3dba9')]


def cap_top():
    """Cap from above: dark, moist middle, paler towards the rim, fine lines at the edge."""
    cv = Canvas()
    for x, y in each(cv):
        dx, dy = x + 0.5 - 8, y + 0.5 - 8
        r = math.hypot(dx, dy)
        c = 1 if r < 1.6 else 2 if r < 4 else 3 if r < 6.8 else 4
        if r > 5.4 and (x * 3 + y * 5) % 7 < 2: c -= 1
        if dx + dy < -2.5 and 1.6 < r < 5: c += 1
        cv.set(x, y, CAP[c])
    return cv


def cap_side():
    cv = Canvas()
    for x, y in each(cv):
        c = 2 if y < 4 else 3 if y < 9 else 4
        if x % 3 == 0 and y > 5: c -= 1
        cv.set(x, y, CAP[c] if y < 14 else CAP[1])
    return cv


def mushroom_stem():
    """Pale, silky stem that bruises blue near the ground."""
    cv, rnd = Canvas(), random.Random(8)
    cols = [hexc(c) for c in ('#cdbb98', '#e0d2b4', '#eee4cd', '#f7f0df')]
    for x, y in each(cv):
        c = cols[(x * 5 + 1) % 4] if rnd.random() < 0.85 else cols[0]
        if rnd.random() < 0.05 + 0.1 * (y > 12): c = mix(c, hexc('#7f97b4'), 0.45)
        cv.set(x, y, c)
    return cv


def gills():
    cv = Canvas()
    for x, y in each(cv):
        k = int(math.atan2(y - 7.5, x - 7.5) / (2 * math.pi) * 28) % 2
        cv.set(x, y, hexc('#4b382f') if k else hexc('#7a6251'))
    return cv


def berry():
    cv = Canvas(fill=hexc('#c22a26'))
    cv.rect(0, 0, 7, 7, hexc('#ea5a4a')); cv.rect(10, 8, 15, 15, hexc('#8f1a1c'))
    return cv


BUD = [hexc(c) for c in ('#4f8a30', '#78ae44', '#9cc95c', '#bcdf78', '#d9ef9e')]


def textures():
    return {
        'cannabis_fan': fan(HEMP), 'cannabis_fan_young': fan(HEMP_YOUNG),
        'cannabis_stem': fibres([hexc(c) for c in ('#4a7428', '#5d8a34', '#729e44', '#3e6522')], 1, bands=(7,)),
        'cannabis_cola': bracts(BUD, 5, (hexc('#e5943c'), hexc('#b9611f')), hexc('#f0f6d6'), 4, 4),
        'cannabis_hairs': bud_hairs(),
        'tobacco_leaf': tobacco_leaf(),
        'tobacco_stem': fibres([hexc(c) for c in ('#7da648', '#8fb858', '#6c953c', '#a3c66e')], 2),
        'tobacco_flower': star(5, hexc('#fbd7e6'), hexc('#dd6d9f'), hexc('#e6e3a4')),
        'tobacco_tube': fibres([hexc(c) for c in ('#dfe3b4', '#eac3cf', '#e6d3c0', '#cfd8a0')], 3),
        'poppy_leaf': poppy_leaf(), 'poppy_petal_single': poppy_petal(), 'poppy_pod': poppy_pod(), 'poppy_crown': poppy_crown(),
        'poppy_stem': fibres([hexc(c) for c in ('#6f9478', '#86a98c', '#5d8268', '#9abb9c')], 4),
        'poppy_stamens': stamens(),
        'coca_leaf': coca_leaves(), 'coca_twig': coca_twig(), 'coca_berry': berry(),
        'coca_wood': fibres([hexc(c) for c in ('#7a5236', '#8d6243', '#694429', '#9c7352')], 6, bands=(5,)),
        'magic_mushroom_cap': cap_top(), 'magic_mushroom_cap_side': cap_side(), 'magic_mushroom_stem': mushroom_stem(), 'magic_mushroom_gills': gills(),
    }


# =====================================================================
# Plants: every function returns {model name: (Plant, particle texture, textures)}
# =====================================================================
def curve(base, yaw, pitch, length, bend=0.0, parts=2):
    """Points of a bent twig; bend = degrees it straightens up per part."""
    at, out = np.array(base, float), [np.array(base, float)]
    for i in range(parts):
        at = at + heading(yaw, pitch + bend * i) * (length / parts)
        out.append(at)
    return out


def hemp_leaf(p, tex, stem_r, h, yaw, size, petiole, rise=38.0, hang=-30.0):
    """Leaf stalk and the folded fan leaf at its end."""
    a = vec(8, h, 8) + heading(yaw, 0) * stem_r * 0.6
    b = a + heading(yaw, rise) * petiole
    if petiole > 1: p.limb('stem', a, b, 0.17)
    p.leaf(tex, b - heading(yaw, hang) * size * 0.24, yaw + p.jitter(8), hang + p.jitter(9), size, size, fold=14, roll=p.jitter(8))


def hemp_bud(p, at, direction, size):
    """Small flower cluster at the end of a branch."""
    d = unit(np.array(direction, float))
    t = p.rnd.uniform(0, 90)
    p.block(at + d * size * 0.75, (size, size * 1.5, size), 'cola', 'cola', axis=d, turn=t)
    p.block(at + d * size * 1.65, (size * 0.62, size * 1.0, size * 0.62), 'cola', 'cola', axis=d, turn=t + 40)
    p.card('hairs', at - d * size * 0.1, d, size * 2.7, size * 2.5, turns=(t + 20, t + 110))


def cola(p, base, top, r):
    """Main flower: a stack of turned, uneven clusters, tapering to the top."""
    y, i = base, 0
    while y < top - 0.8:
        u = (y - base) / (top - base)
        rr = r * (0.8 + 0.35 * math.sin(math.pi * min(1, u * 1.1 + 0.2))) * (1 - 0.55 * u ** 2)
        h = rr * 1.5
        p.block(vec(8 + p.jitter(0.15), y + h / 2, 8 + p.jitter(0.15)), (rr * 1.75, h, rr * 1.75), 'cola', 'cola', axis=vec(p.jitter(0.1), 1, p.jitter(0.1)), turn=i * 34)
        if i % 2 == 0:
            p.card('hairs', vec(8, y - 0.3, 8), UP, h * 2.1, rr * 4.0, turns=(i * 34 + 22, i * 34 + 112))
        y += h * 0.82
        i += 1


def cannabis():
    tex = {'stem': 'cannabis_stem', 'fan': 'cannabis_fan', 'young': 'cannabis_fan_young', 'cola': 'cannabis_cola', 'hairs': 'cannabis_hairs'}
    out = {}

    def crown(p, leaf, h, size, pitch=52):
        for i in range(4): p.leaf(leaf, vec(8, h - 0.4, 8), 20 + i * 90 + p.jitter(10), pitch + p.jitter(8), size, size, fold=20)

    def tier(p, leaf, h, yaw, size, petiole, branch=0.0, bud=0.0, r=0.45, hang=-30.0):
        """Two opposite leaves and, on older plants, the two side shoots above them."""
        for k in (0, 180):
            hemp_leaf(p, leaf, r, h + p.jitter(0.3), yaw + k + p.jitter(9), size, petiole, hang=hang)
            if branch:
                y = yaw + k + 24 + p.jitter(8)
                pts = curve(vec(8, h + 0.5, 8), y, 34, branch, bend=16)
                p.path('stem', pts, 0.26, 0.2)
                tip, d = pts[-1], heading(y, 56)
                small = size * 0.72
                p.leaf(leaf, tip - heading(y, 12) * small * 0.2, y + p.jitter(12), 12 + p.jitter(8), small, small, fold=16, roll=p.jitter(10))
                p.leaf('young', tip - heading(y + 70, 30) * small * 0.15, y + 95 + p.jitter(15), 30, small * 0.75, small * 0.75, fold=16)
                if bud: hemp_bud(p, tip - d * 0.3, d, bud)

    # stage 0 to 3: one block tall
    for s, (h, tiers) in enumerate((
            (2.6, []),
            (5, [(2.8, 5.0, 0.8)]),
            (8.5, [(2.8, 6.4, 1.6), (6, 5.4, 1.0)]),
            (12.5, [(2.8, 8.0, 2.2), (6.2, 7.6, 1.9), (9.6, 6.0, 1.2)]))):
        p = Plant(100 + s)
        leaf = 'young' if s < 2 else 'fan'
        p.limb('stem', vec(8, -1, 8), vec(8, h, 8), 0.22 + s * 0.07, cap=True)
        if s == 0:
            for k in (0, 180): p.leaf('young', vec(8, 1.4, 8), 90 + k, 14, 2.6, 2.6, uv=(4, 0, 12, 9))      # seed leaves
            for k in (0, 180): p.leaf('young', vec(8, 2.4, 8), k, 34, 3.6, 3.6, fold=18)
        for i, (th, size, pet) in enumerate(tiers): tier(p, leaf, th, 25 + i * 90, size, pet, branch=1.8 if s == 3 and i < 2 else 0)
        if s: crown(p, 'young', h, 3.4 + s * 0.5)
        out[f'cannabis_stage{s}'] = p
    # lower half of the tall plant
    for s in range(4, 8):
        p = Plant(110)
        p.limb('stem', vec(8, -1, 8), vec(8, 16, 8), 0.56 if s > 5 else 0.48)
        for i, (th, size, pet, br) in enumerate(((2.6, 9.4, 2.8, 3.6), (6.4, 9.6, 2.6, 4.2), (10.2, 9.2, 2.4, 4.0), (13.8, 8.8, 2.2, 3.4))):
            tier(p, 'fan', th, 25 + i * 90 + i * 6, size, pet, branch=br, r=0.7)
        out[f'cannabis_stage{s}'] = p
    # upper half
    tops = {4: (5, [(1.6, 7.6, 1.8, 0, 0)]),
            5: (9.5, [(1.4, 8.4, 2.0, 2.4, 0), (5.2, 6.8, 1.4, 0, 0)]),
            6: (13, [(1.4, 8.6, 2.0, 3.2, 1.0), (4.8, 7.4, 1.6, 2.6, 0.9), (7.8, 5.6, 1.0, 0, 0)]),
            7: (15.6, [(1.2, 8.8, 2.0, 3.8, 1.5), (4.4, 7.6, 1.7, 3.2, 1.35), (7.4, 6.0, 1.2, 2.2, 1.15)])}
    for s, (h, tiers) in tops.items():
        p = Plant(120 + s)
        p.limb('stem', vec(8, 0, 8), vec(8, h - 0.2, 8), 0.4)
        for i, (th, size, pet, br, bud) in enumerate(tiers): tier(p, 'fan', th, 35 + i * 90, size, pet, br, bud)
        if s < 6: crown(p, 'young', h, 5)
        else:
            cola(p, h - (5 if s == 6 else 7), h, 1.15 if s == 6 else 1.65)
            for i in range(5): p.leaf('young', vec(8, h - 5.6 + i * 0.9, 8) + heading(i * GOLDEN, 0) * 0.8, i * GOLDEN, 38, 3.6, 3.0, fold=18)
        out[f'cannabis_top_stage{s}'] = p
    return {n: (p, 'cannabis_fan', tex) for n, p in out.items()}


def tobacco():
    tex = {'stem': 'tobacco_stem', 'leaf': 'tobacco_leaf', 'flower': 'tobacco_flower', 'tube': 'tobacco_tube'}
    out = {}
    for s in range(8):
        p = Plant(200)
        h = (1.4, 2.6, 4, 6, 8.5, 11, 12.6, 13.2)[s]
        n = (3, 4, 5, 6, 8, 9, 10, 10)[s]
        big = (4.0, 5.6, 7.4, 9, 10.2, 11, 11.4, 11.6)[s]
        p.limb('stem', vec(8, -1, 8), vec(8, h, 8), 0.26 + 0.032 * s, cap=True)
        for i in range(n):
            u = i / max(1, n - 1)
            size = big * (1 - 0.62 * u ** 1.3) * (0.82 if i == 0 and s > 3 else 1)
            y = 0.3 + (h - 0.7) * u ** 0.92
            pitch = 24 + 34 * u + p.jitter(5)
            p.leaf('leaf', vec(8, y, 8), i * GOLDEN + p.jitter(8), pitch, size, size * (0.62 - 0.12 * u), droop=22 - 6 * u, parts=3 if size > 5 else 2, roll=p.jitter(9))
        if s >= 6:
            blooms = ((0, 82, 1.6), (40, 48, 2.2), (165, 42, 2.0), (285, 50, 2.3)) if s == 6 else \
                     ((10, 84, 3.4), (30, 44, 3.2), (85, 24, 2.6), (140, 52, 3.0), (195, 26, 2.8), (240, 56, 3.1), (300, 34, 2.9))
            for yaw, pitch, length in blooms:
                d = heading(yaw, pitch)
                a = vec(8, h - 0.3, 8)
                b = a + d * length * 0.45
                p.limb('stem', a, b, 0.16)
                p.limb('tube', b, a + d * length, 0.3, cap=s == 6)
                if s == 7:
                    side = heading(yaw + 90, 0)
                    c, w = a + d * length, 2.7
                    f = np.cross(side, d)
                    p.sheet('flower', c - f * w / 2, f, d, -w / 2, w / 2, w, (0, 0, 16, 16))
        out[f'tobacco_stage{s}'] = p
    return {n: (p, 'tobacco_leaf', tex) for n, p in out.items()}


def poppy():
    tex = {'stem': 'poppy_stem', 'leaf': 'poppy_leaf', 'petal': 'poppy_petal_single', 'pod': 'poppy_pod', 'crown': 'poppy_crown', 'stamens': 'poppy_stamens'}
    out = {}
    # x, z, yaw it leans to, height
    stalks = [(8.2, 7.8, 20, 1.0), (6.6, 9.0, 235, 0.82), (9.6, 8.8, 120, 0.72), (7.4, 6.8, 320, 0.62)]
    for s in range(8):
        p = Plant(300)
        n, size = (3, 4, 6, 7, 7, 7, 7, 6)[s], (3.4, 4.8, 6.4, 7.6, 8.0, 8.0, 7.8, 7.4)[s]
        for i in range(n):          # rosette
            p.leaf('leaf', vec(8, -0.2 + i * 0.12, 8), i * GOLDEN, 46 - 3 * i + p.jitter(6), size * (1 - 0.04 * i), size * 0.5, droop=26, parts=2 if s else 1, roll=p.jitter(8))
        top = (0, 0, 4, 7.5, 10.5, 12, 12.6, 13)[s]
        for k, (x, z, yaw, f) in enumerate(stalks[:(0, 0, 1, 2, 3, 4, 4, 4)[s]]):
            h = top * f
            foot = vec(x, -1, z)
            pts = curve(foot, yaw, 80, h + 1, bend=5, parts=2)
            p.path('stem', pts, 0.23, 0.18)
            for j, u in enumerate((0.35, 0.62) if s >= 4 else (0.55,)):
                at = foot + (pts[1] - foot) * u * 2 if u < 0.5 else pts[1] + (pts[2] - pts[1]) * (u - 0.5) * 2
                p.leaf('leaf', at, yaw + 100 + j * 150 + k * 40, 42, (4.6 - j) * (0.8 if s < 4 else 1), 2.3, droop=30, parts=2)
            tip, up = pts[-1], unit(pts[2] - pts[1])
            stage = s if k < 3 or s != 5 else 4       # one bud is still closed when the others bloom
            if s < 4:
                if s == 3: p.block(tip + up * 0.5, (0.9, 1.3, 0.9), 'pod', 'pod', axis=up)
            elif stage == 4:                              # bud hanging from a hooked stalk
                a, b = tip + heading(yaw, 30) * 0.9, tip + heading(yaw, 30) * 0.9 + heading(yaw, -50) * 0.8
                p.limb('stem', tip, a, 0.2); p.limb('stem', a, b, 0.2)
                d = heading(yaw, -66)
                p.block(b + d * 0.9, (1.35, 2.1, 1.35), 'pod', 'pod', axis=d)
                p.block(b + d * 0.9, (1.3, 1.6, 1.3), 'pod', 'pod', axis=d, turn=45)
            elif stage == 5:
                for i in range(4):          # two outer and two inner petals form a cup
                    inner = i % 2
                    p.leaf('petal', tip + up * (0.12 * inner), yaw + 45 + i * 90, 20 + 16 * inner, 3.9 - 0.3 * inner, 4.5, droop=-34, parts=2)
                p.round(tip + up * 0.1, 0.55, 1.25, 'pod', 'crown', axis=up, reach=7)
                p.card('stamens', tip, up, 1.9, 2.8, turns=(20, 80, 140))
            else:
                r = (0.95 if s == 6 else 1.3) * (1 - 0.06 * k)
                p.round(tip - up * 0.1, r * 0.62, r * 0.5, 'pod', axis=up)
                p.round(tip + up * r * 0.3, r, r * 1.2, 'pod', 'pod', 'pod', axis=up)
                p.round(tip + up * r * 1.45, r * 0.8, r * 0.4, 'pod', 'pod', axis=up)
                p.round(tip + up * r * 1.8, r * 0.42, r * 0.34, 'pod', axis=up)
                e = tip + up * r * 2.12
                side = heading(yaw + 90, 0)
                f = np.cross(side, up)
                for i in range(2):          # lid: two pictures close together
                    w = r * (1.75 - 0.3 * i)
                    p.sheet('crown', e + up * 0.14 * i - f * w / 2, f, up, -w / 2, w / 2, w, (0, 0, 16, 16))
        out[f'poppy_stage{s}'] = p
    return {n: (p, 'poppy_leaf', tex) for n, p in out.items()}


def coca():
    tex = {'wood': 'coca_wood', 'leaf': 'coca_leaf', 'twig': 'coca_twig', 'berry': 'coca_berry'}
    single = [(0, 0, 5, 9), (5, 0, 10, 9), (10, 0, 15, 9)]
    out = {}
    for s in range(5):
        p = Plant(400)
        if s == 0:
            p.limb('wood', vec(8, -1, 8), vec(8, 3, 8), 0.22, cap=True)
            for i in range(6): p.leaf('leaf', vec(8, 1 + i * 0.4, 8), i * GOLDEN, 24 + i * 9, 3.8 - i * 0.2, 2.1, droop=20, parts=2, uv=single[i % 2])
            out['coca_stage0'] = p
            continue
        berries = []

        def sprig(at, yaw, pitch, size, leaves, cross):
            """Twig picture, on older bushes crossed by a second one, and bent single leaves around its foot."""
            d = heading(yaw, pitch)
            t = p.rnd.uniform(15, 75)
            p.card('twig', at - d * 0.5, d, size, size, turns=(t, t + 90) if cross else (t,))
            for i in range(leaves):
                p.leaf('leaf', at + d * (0.3 + i * 0.8), yaw + i * GOLDEN + 60, 22 + p.jitter(16), 3.9, 2.15, droop=28, parts=2, uv=p.rnd.choice(single), roll=p.jitter(20))

        # stems: yaw, pitch at the ground, share of the height
        stems = ((10, 84, 1), (80, 62, 0.8), (205, 60, 0.86), (318, 64, 0.78), (140, 54, 0.66), (262, 52, 0.62))[:(0, 2, 3, 5, 6)[s]]
        tall = (0, 6, 9.5, 12, 13.5)[s]
        for k, (yaw, pitch, f) in enumerate(stems):
            pts = curve(vec(8, -1, 8) + heading(yaw, 0) * 0.5, yaw, pitch, tall * f, bend=7, parts=3)
            p.path('wood', pts, 0.2 + 0.06 * s, 0.17 + 0.02 * s)
            size = (0, 4.6, 5.4, 6, 6.2)[s]
            sprig(pts[3], yaw + p.jitter(20), 72 + p.jitter(8), size, 2, True)
            for i, at in enumerate((pts[1], pts[2], (pts[1] + pts[2]) / 2, (pts[2] + pts[3]) / 2)[:(0, 1, 2, 3, 4)[s]]):
                turn = yaw + (75 if i % 2 else -75) + p.jitter(18)
                sprig(at, turn, 30 + 8 * (i == 3) + p.jitter(10), size * 0.94, 1, i == 1)
                if i < 2: berries += [at + heading(turn, 25) * (1.5 + 0.4 * i) + vec(0, -0.7, 0)]
            berries += [pts[3] + heading(yaw + 50, -35) * 0.9]
        if s == 4:
            for i, b in enumerate(berries):
                p.block(b, (0.8, 1.1, 0.8), 'berry!', 'berry', axis=vec(p.jitter(0.4), 1, p.jitter(0.4)), turn=i * 31)
        out[f'coca_stage{s}'] = p
    return {n: (p, 'coca_leaf', tex) for n, p in out.items()}


def mushroom():
    tex = {'stem': 'magic_mushroom_stem', 'cap': 'magic_mushroom_cap', 'side': 'magic_mushroom_cap_side', 'gills': 'magic_mushroom_gills'}
    # x, z, height, radius of the cap, yaw and strength of the lean, bell (young) or open
    groups = [[(8, 8, 2.4, 0.9, 30, 6, True), (6.4, 9.4, 1.6, 0.7, 230, 12, True), (9.6, 9, 1.2, 0.6, 110, 14, True)],
              [(8, 7.8, 4.6, 1.5, 30, 6, True), (6, 9.6, 3.2, 1.2, 235, 12, True), (10.2, 8.8, 3.6, 1.1, 100, 10, True), (8.4, 10.6, 1.8, 0.8, 170, 14, True)],
              [(8, 7.6, 7.2, 2.7, 20, 5, False), (5.2, 9.8, 5.0, 2.1, 235, 10, False), (11, 9, 5.6, 1.9, 100, 9, False),
               (8.4, 11.2, 3.2, 1.3, 170, 12, True), (5.6, 5.8, 3.4, 1.4, 310, 12, True), (10.6, 5.4, 2.2, 0.9, 50, 14, True)]]
    out = {}
    for s, group in enumerate(groups):
        p = Plant(500 + s)
        for i, (x, z, h, r, yaw, lean, bell) in enumerate(group):
            pts = curve(vec(x, -0.2, z), yaw, 90 - lean * 2, h + 0.2, bend=lean, parts=2)
            thick = 0.24 + r * 0.13
            p.path('stem', pts, thick * 1.15, thick)
            tip, up, t = pts[-1], unit(pts[2] - pts[1]), i * 25
            if bell:            # closed cap
                p.round(tip - up * r * 0.7, r * 0.95, r * 0.9, 'side!', 'cap', 'gills', axis=up, turn=t, reach=7)
                p.round(tip + up * r * 0.2, r * 0.68, r * 0.5, 'side', 'cap', axis=up, turn=t, reach=5)
                p.block(tip + up * r * 0.85, (r * 0.6, r * 0.36, r * 0.6), 'side', 'cap', axis=up, turn=t, reach=2)
            else:               # open cap with its small knob
                p.round(tip - up * r * 0.28, r, r * 0.34, 'side!', 'cap', 'gills', axis=up, turn=t, reach=8)
                p.round(tip + up * r * 0.06, r * 0.78, r * 0.26, 'side', 'cap', axis=up, turn=t, reach=6)
                p.round(tip + up * r * 0.32, r * 0.46, r * 0.2, 'side', 'cap', axis=up, turn=t, reach=3)
                p.block(tip + up * r * 0.6, (r * 0.3, r * 0.2, r * 0.3), 'side', 'cap', axis=up, turn=t, reach=1)
        out[f'magic_mushroom_stage{s}'] = p
    return {n: (p, 'magic_mushroom_cap', tex) for n, p in out.items()}


PLANTS = {'cannabis': cannabis, 'tobacco': tobacco, 'poppy': poppy, 'coca': coca, 'mushroom': mushroom}


# =====================================================================
# Files
# =====================================================================
def model(plant, particle, tex):
    used = {f['texture'][1:] for e in plant.els for f in e['faces'].values()}
    return {'ambientocclusion': False,
            'textures': {'particle': f'{NS}:block/{particle}', **{k: f'{NS}:block/{v}' for k, v in tex.items() if k in used}},
            'elements': plant.els}


def turned(name):
    """The same model in four directions, the game picks one by position."""
    return [{'model': f'{NS}:block/{name}', **({'y': y} if y else {})} for y in (0, 90, 180, 270)]


def files():
    """{path below resources: JSON object or bytes}"""
    out = {}
    for make in PLANTS.values():
        for name, parts in make().items():
            out[f'assets/{NS}/models/block/{name}.json'] = model(*parts)
    for name, cv in textures().items():
        png = io.BytesIO()
        cv.image().save(png, 'PNG')
        out[f'assets/{NS}/textures/block/{name}.png'] = png.getvalue()
    for block, name, ages in (('tobacco_crop', 'tobacco', 8), ('poppy_crop', 'poppy', 8), ('coca_bush', 'coca', 5), ('magic_mushroom', 'magic_mushroom', 3)):
        out[f'assets/{NS}/blockstates/{block}.json'] = {'variants': {f'age={s}': turned(f'{name}_stage{s}') for s in range(ages)}}
    hemp = {}
    for s in range(8):
        hemp[f'age={s},half=lower'] = turned(f'cannabis_stage{s}')
        hemp[f'age={s},half=upper'] = turned(f'cannabis_top_stage{s}') if s >= 4 else {'model': f'{NS}:block/empty'}
    out[f'assets/{NS}/blockstates/cannabis_crop.json'] = {'variants': hemp}
    return out


# =====================================================================
# Preview
# =====================================================================
CORNERS = {     # face -> corner with the smallest u and v, direction of u, direction of v (0 = from, 1 = to)
    'up': ((0, 1, 0), 0, 2), 'down': ((0, 0, 1), 0, 2), 'north': ((1, 1, 0), 0, 1), 'south': ((0, 1, 1), 0, 1),
    'west': ((0, 1, 0), 2, 1), 'east': ((1, 1, 1), 2, 1)}


def picture(models, tex, view, size, zoom=1.0, focus=(8, 7, 8)):
    """models: list of (model JSON, offset). Light by direction as the game does it for blocks."""
    yaw, pitch = (math.radians(a) for a in view)
    V = np.array([[1, 0, 0], [0, math.cos(pitch), math.sin(pitch)], [0, -math.sin(pitch), math.cos(pitch)]]) @ \
        np.array([[math.cos(yaw), 0, math.sin(yaw)], [0, 1, 0], [-math.sin(yaw), 0, math.cos(yaw)]])
    img = np.zeros((size, size, 3)); img[:] = np.linspace((150, 178, 205), (108, 126, 140), size)[:, None]
    depth, scale = np.full((size, size), np.inf), size / 24 * zoom
    for m, off in models:
        for e in m['elements']:
            a, b = np.array(e['from']), np.array(e['to'])
            r = e.get('rotation')
            R = np.eye(3)
            if r:
                x, y, z = (math.radians(r[k]) for k in 'xyz')
                R = np.array([[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]]) @ \
                    np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]]) @ \
                    np.array([[1, 0, 0], [0, math.cos(x), -math.sin(x)], [0, math.sin(x), math.cos(x)]])
            for face, f in e['faces'].items():
                corner, iu, iv = CORNERS[face]
                c0 = np.where(np.array(corner) == 1, b, a)
                cu, cv = c0.copy(), c0.copy()
                cu[iu] = (a if corner[iu] else b)[iu]; cv[iv] = (a if corner[iv] else b)[iv]
                w = np.array([c0, cu, cv])
                if r: w = (w - r['origin']) @ R.T + r['origin']
                n = np.cross(w[2] - w[0], w[1] - w[0]); n = n / (np.linalg.norm(n) or 1)
                q = (w + np.array(off) - np.array(focus, float)) @ V.T
                if (V @ n)[2] >= 0: continue
                k = int(np.argmax(np.abs(n)))
                light = 1.0 if 'light_emission' in e else (0.6, 1.0 if n[1] > 0 else 0.5, 0.8)[k]
                s = np.column_stack([size / 2 - q[:, 0] * scale, size / 2 - q[:, 1] * scale, q[:, 2]])
                e1, e2 = s[1] - s[0], s[2] - s[0]
                det = e1[0] * e2[1] - e1[1] * e2[0]
                if abs(det) < 1e-6: continue
                xs, ys = [s[0][0], s[1][0], s[2][0], s[1][0] + e2[0]], [s[0][1], s[1][1], s[2][1], s[1][1] + e2[1]]
                x0, x1, y0, y1 = max(0, int(min(xs))), min(size - 1, int(max(xs)) + 1), max(0, int(min(ys))), min(size - 1, int(max(ys)) + 1)
                if x0 > x1 or y0 > y1: continue
                X, Y = np.meshgrid(np.arange(x0, x1 + 1) + 0.5 - s[0][0], np.arange(y0, y1 + 1) + 0.5 - s[0][1])
                p, t = (X * e2[1] - Y * e2[0]) / det, (Y * e1[0] - X * e1[1]) / det
                ok = (p >= 0) & (p < 1) & (t >= 0) & (t < 1)
                u0, v0, u1, v1 = f['uv']
                sprite = m['textures'][f['texture'][1:]]
                px = tex[(sprite['sprite'] if isinstance(sprite, dict) else sprite).split('/')[-1]]
                k = px.shape[0] / 16
                col = px[np.clip(((v0 + (v1 - v0) * t) * k).astype(int), 0, px.shape[0] - 1), np.clip(((u0 + (u1 - u0) * p) * k).astype(int), 0, px.shape[1] - 1)].astype(float)
                z = s[0][2] + p * e1[2] + t * e2[2]
                reg = (slice(y0, y1 + 1), slice(x0, x1 + 1))
                vis = ok & (col[..., 3] > 25) & (z < depth[reg])
                img[reg] = np.where(vis[..., None], col[..., :3] * light, img[reg]); depth[reg] = np.where(vis, z, depth[reg])
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8))


def preview(folder, names):
    folder = Path(folder); folder.mkdir(parents=True, exist_ok=True)
    tex = {k: v.a for k, v in textures().items()}
    sheet = Image.new('RGBA', (8 * 136, 136 * ((len(tex) + 7) // 8)), (90, 90, 100, 255))
    for i, a in enumerate(tex.values()):
        im = Image.fromarray(a, 'RGBA').resize((128, 128), Image.NEAREST)
        sheet.alpha_composite(im, (i % 8 * 136 + 4, i // 8 * 136 + 4))
    sheet.save(folder / 'textures.png')
    for name in names or PLANTS:
        models = {n: model(*m) for n, m in PLANTS[name]().items()}
        for n, m in models.items(): print(n, len(m['elements']), 'elements', sum(len(e['faces']) for e in m['elements']), 'faces')
        shots = []
        for n, m in models.items():
            if '_top_' in n: continue
            top = models.get(n.replace('_stage', '_top_stage'))
            group = [(m, (0, 0, 0))] + ([(top, (0, 16, 0))] if top else [])
            shots.append((group, bool(top)))
        cell = 380
        sheet = Image.new('RGB', (cell * min(4, len(shots)), cell * ((len(shots) + 3) // 4)))
        for i, (group, tall) in enumerate(shots):
            sheet.paste(picture(group, tex, (28, 24), cell, 0.68 if tall else 1.0, (8, 15 if tall else 7, 8)), (i % 4 * cell, i // 4 * cell))
        sheet.save(folder / f'{name}.png')
        group, tall = shots[-1]
        big = Image.new('RGB', (1400, 700))
        for k, v in enumerate(((-30, 15), (40, 50))): big.paste(picture(group, tex, v, 700, 0.7 if tall else 1.1, (8, 15 if tall else 7, 8)), (k * 700, 0))
        big.save(folder / f'{name}_big.png')


if __name__ == '__main__':
    if sys.argv[1:2] != ['preview'] or len(sys.argv) < 3: sys.exit(__doc__)
    preview(sys.argv[2], sys.argv[3:])
