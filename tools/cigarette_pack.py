#!/usr/bin/env python3
"""The Marlboro Red pack (Fabric only): flip-top box with collar, foil and twenty cigarettes that can be counted, print and icon, all drawn here. Called by fabric_items.py.

Closed in the world, open in the hand. The open pack is one model for the box and one per row and number of cigarettes (item definition: composite).
Look at it without the game: python3 tools/cigarette_pack.py preview <file.png>
"""
import io
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

sys.path.insert(0, str(Path(__file__).resolve().parent))
from hd import Icon, Mat, hx, poly, rbox

NS = 'highcraft'
RED, WHITE, BLACK, GOLD, GOLD_DARK = (222, 20, 34), (246, 245, 241), (24, 22, 24), (214, 172, 84), (132, 92, 34)
SS = 4                                                    # drawn larger, then reduced

# box in block pixels, front = south: 55 x 88 x 22 mm
W, H, D = 8.75, 14.0, 3.5
X0, X1, Y0, Y1, Z0, Z1 = 8 - W / 2, 8 + W / 2, 1.0, 15.0, 8 - D / 2, 8 + D / 2
CUT, HINGE = 11.5, 12.6                                   # where the lid begins: in front, at the back
T, OPEN = 0.12, 112                                       # thickness of the board, how far the lid is open (degrees)
PX = 512 / H                                              # pixels of the print per block pixel
ROWS, R, TOP = (7, 6, 7), 0.55, 14.35                     # cigarettes: back, middle, front; radius; height of the filters


# ---------------------------------------------------------------- lettering: polygons, baseline at 0, height of the small letters 1; False = cut out
def _oval(cx, cy, rx, ry): return [(cx + rx * math.cos(a), cy + ry * math.sin(a)) for a in np.linspace(0, 2 * math.pi, 48)]


def _bar(x0, y0, x1, y1): return [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]


def _stem(x, top, w=0.27, foot=0.13, flag=0.13):
    """thick stem with feet, the flag at the top only to the left"""
    return [(True, _bar(x, 0, x + w, top)), (True, [(x - foot, 0), (x + w + foot, 0), (x + w + foot, 0.06), (x + w, 0.14), (x, 0.14), (x - foot, 0.06)]),
            (True, [(x - flag, top - 0.06), (x, top - 0.16), (x + 0.05, top), (x - flag, top)])]


def _ring(cx, rx=0.36, inner=0.105): return [(True, _oval(cx, 0.5, rx, 0.53)), (False, _oval(cx, 0.5, inner, 0.45))]


GLYPHS = {                                                # letter -> (width, parts); narrow, thick stems, thin serifs
    'M': (1.42, [(True, _bar(0.13, 0, 0.21, 1.42)), (True, [(0.08, 1.42), (0.40, 1.42), (0.80, 0.30), (0.66, 0)]), (True, [(0.66, 0), (0.76, 0.18), (1.10, 1.42), (1.00, 1.42)]),
                 (True, _bar(0.98, 0, 1.28, 1.42)), (True, _bar(0, 0, 0.35, 0.08)), (True, _bar(0.84, 0, 1.42, 0.08)), (True, _bar(0, 1.34, 0.36, 1.42)), (True, _bar(1.0, 1.34, 1.42, 1.42))]),
    'a': (0.80, [(True, _oval(0.36, 0.72, 0.30, 0.31)), (False, _oval(0.33, 0.70, 0.12, 0.23)), (False, _bar(0, 0.35, 0.40, 0.62)), (True, _oval(0.17, 0.74, 0.11, 0.10)),
                 (True, _oval(0.30, 0.29, 0.27, 0.31)), (False, _oval(0.36, 0.29, 0.10, 0.22)), (True, _bar(0.42, 0.10, 0.68, 0.76)), (True, [(0.42, 0.14), (0.52, 0), (0.80, 0), (0.80, 0.06), (0.68, 0.12)])]),
    'r': (0.66, _stem(0.12, 1.0) + [(True, [(0.36, 0.62), (0.44, 0.92), (0.58, 1.03), (0.60, 0.92), (0.48, 0.84), (0.39, 0.5)]), (True, _oval(0.56, 0.88, 0.12, 0.14))]),
    'l': (0.53, _stem(0.13, 2.05)),
    'b': (0.90, [(True, _bar(0.12, 0.02, 0.39, 2.05)), (True, [(0, 1.99), (0.12, 1.89), (0.17, 2.05), (0, 2.05)]), (True, _oval(0.50, 0.5, 0.38, 0.53)), (False, _oval(0.47, 0.5, 0.115, 0.44)),
                 (True, _bar(0.12, 0.02, 0.36, 1.2))]),
    'o': (0.76, _ring(0.38)),
}


class Print:
    """One side of the box, coordinates in pixels of the finished picture"""
    def __init__(self, w, h, colour):
        self.size, self.im = (w, h), Image.new('RGB', (w * SS, h * SS), colour)
        self.d = ImageDraw.Draw(self.im)

    def poly(self, pts, colour): self.d.polygon([(x * SS, y * SS) for x, y in pts], colour)

    def wordmark(self, cx, base, width, colour, turn=False):
        """Marlboro on the line base, or upwards along it"""
        gap, x, parts = 0.05, 0, []
        for c in 'Marlboro':
            w, glyph = GLYPHS[c]
            parts.append([(on, [(px + x, py) for px, py in p]) for on, p in glyph])
            x += w + gap
        k = width / (x - gap)
        mask = Image.new('L', self.im.size, 0)
        for glyph in parts:                               # one by one: what is cut out of a letter must not touch the next
            one = Image.new('L', self.im.size, 0)
            d = ImageDraw.Draw(one)
            for on, p in glyph:
                q = [((px - (x - gap) / 2) * k, -py * k) for px, py in p]
                d.polygon([((cx + (b if turn else a)) * SS, (base + (-a if turn else b)) * SS) for a, b in q], 255 if on else 0)
            mask.paste(255, (0, 0), one)
        self.im.paste(colour, (0, 0), mask)

    def text(self, s, cx, cy, size, colour, spread=0.0):
        font = ImageFont.load_default(size * SS)
        widths = [font.getlength(c) + spread * SS for c in s]
        x = cx * SS - (sum(widths) - spread * SS) / 2
        for c, w in zip(s, widths):
            self.d.text((x, cy * SS), c, colour, font, 'lm', stroke_width=max(1, size * SS // 40), stroke_fill=colour)
            x += w

    def crest(self, cx, cy, s):
        """golden coat of arms: shield with P M, crown, two rearing horses, ribbon; s = half its width"""
        at = lambda pts, m=1: [(cx + m * x * s, cy + y * s) for x, y in pts]
        oval = lambda x, y, rx, ry: [(x + rx * math.cos(a), y + ry * math.sin(a)) for a in np.linspace(0, 2 * math.pi, 24)]
        horse = [(0.36, 0.52), (0.44, 0.20), (0.40, -0.05), (0.30, -0.12), (0.33, -0.24), (0.46, -0.20), (0.52, -0.34), (0.44, -0.46), (0.36, -0.42), (0.33, -0.52), (0.46, -0.66), (0.52, -0.78), (0.58, -0.66),
                 (0.72, -0.48), (0.78, -0.18), (0.80, 0.08), (0.96, -0.06), (0.98, 0.16), (0.86, 0.34), (0.80, 0.30), (0.76, 0.40), (0.84, 0.58), (0.70, 0.58), (0.62, 0.36), (0.54, 0.40), (0.50, 0.58)]
        for m in (1, -1):
            self.poly([(x + 0.5, y + 0.7) for x, y in at(horse, m)], GOLD_DARK)
            self.poly(at(horse, m), GOLD)
        shield = [(-0.31, -0.40), (0.31, -0.40), (0.31, 0.12), (0.22, 0.36), (0, 0.52), (-0.22, 0.36), (-0.31, 0.12)]
        self.poly(at([(x * 1.14, y * 1.1) for x, y in shield]), GOLD_DARK)
        self.poly(at(shield), GOLD)
        self.poly(at([(x * 0.8, y * 0.8) for x, y in shield]), RED)
        self.text('PM', cx, cy, max(6, int(s * 0.36)), (255, 236, 176))
        self.poly(at([(-0.30, -0.50), (-0.36, -0.80), (-0.18, -0.64), (0, -0.92), (0.18, -0.64), (0.36, -0.80), (0.30, -0.50)]), GOLD)
        for x, y in ((-0.36, -0.82), (0, -0.95), (0.36, -0.82)): self.poly(at(oval(x, y, 0.07, 0.07)), (255, 236, 176))
        self.poly(at([(-0.92, 0.62), (-0.5, 0.56), (0, 0.66), (0.5, 0.56), (0.92, 0.62), (0.82, 0.74), (0.92, 0.86), (0.5, 0.80), (0, 0.90), (-0.5, 0.80), (-0.92, 0.86), (-0.82, 0.74)]), GOLD)
        for i in range(-6, 7):
            if i % 5: self.poly(at(_bar(i * 0.1 - 0.025, 0.69 - 0.004 * abs(i), i * 0.1 + 0.025, 0.77 - 0.004 * abs(i))), GOLD_DARK)

    def done(self, light):
        """printed board: gloss (light: array -1..1), fine grain"""
        a = np.array(self.im.resize(self.size, Image.LANCZOS)).astype(float)
        grain = np.random.default_rng(5).normal(0, 1.3, a.shape[:2])
        a = a * (1 + 0.14 * np.minimum(light, 0))[:, :, None] + (np.maximum(light, 0) * 26 + grain)[:, :, None]
        return Image.fromarray(np.dstack([np.clip(a, 0, 255), np.full(a.shape[:2], 255)]).astype(np.uint8), 'RGBA')


FW, SW, PH = round(W * PX), round(D * PX), 512            # 320, 128
ROOF_TOP, ROOF_LOW, BASE = 0.385 * PH, 0.565 * PH, 0.655 * PH


def _gloss(w, h, edge=5):
    """soft light from the top left; the folded edges catch it, right and below they are dark"""
    y, x = np.mgrid[0:h, 0:w] + 0.5
    light = 0.45 * np.exp(-(((x / w - 0.27 + 0.16 * (y / h - 0.5)) / 0.16) ** 2)) - 0.35 * np.clip(y / h - 0.6, 0, 1) - 0.2 * (x / w)
    light += 0.9 * np.clip(1 - x / edge, 0, 1) - 1.6 * np.clip(1 - (w - x) / edge, 0, 1) - 1.4 * np.clip(1 - (h - y) / edge, 0, 1)
    return light


def _seam(light, heights):
    """the gap below the lid: dark line, light edge under it. heights: y of the cut per column, in pixels"""
    y = np.arange(light.shape[0])[:, None] + 0.5 - np.asarray(heights)[None, :]
    return light + np.where(np.abs(y) < 1.3, -5.0, 0) + np.where((y >= 1.3) & (y < 3.2), 1.0, 0) - 0.8 * np.exp(-((y + 4) / 3) ** 2) * (y < 0)


def _down(y): return (Y1 - y) * PX                        # height in the block -> pixel of the print


def broad(back):
    p = Print(FW, PH, WHITE)
    c = FW / 2
    p.poly([(0, 0), (FW, 0), (FW, ROOF_LOW), (c, ROOF_TOP), (0, ROOF_LOW)], RED)
    p.crest(c, ROOF_TOP - 29, 27)
    p.wordmark(c, BASE, 258, BLACK)
    if back:                                              # the warning, as on real packs
        x0, y0, x1, y1 = 16, 0.71 * PH, FW - 16, 0.965 * PH
        p.poly(_bar(x0, y0, x1, y1), BLACK); p.poly(_bar(x0 + 6, y0 + 6, x1 - 6, y1 - 6), (255, 255, 255))
        p.text('SMOKING', c, (y0 + y1) / 2 - 22, 42, BLACK, 1); p.text('KILLS', c, (y0 + y1) / 2 + 22, 42, BLACK, 1)
    else:
        p.text('FILTER CIGARETTES', c, BASE + 24, 15, BLACK, 1.6)
        p.text('20 CLASS A CIGARETTES', c, 0.94 * PH, 13, BLACK, 1)
    light = _gloss(FW, PH)
    if back:                                              # crease of the hinge
        y = np.arange(PH)[:, None] + 0.5 - _down(HINGE)
        light = light - 1.6 * np.exp(-(y / 1.3) ** 2) + 0.6 * np.exp(-((y - 3) / 1.5) ** 2)
    return p, light


def slope(front_left, n):
    """height of the cut at each of n columns of a narrow side"""
    t = (np.arange(n) + 0.5) / n
    return CUT + (HINGE - CUT) * (t if front_left else 1 - t)


def narrow(front_left):
    p = Print(SW, PH, WHITE)
    p.poly(_bar(0, 0, SW, ROOF_LOW), RED)
    c = SW / 2
    if front_left: p.wordmark(c + 17, 0.405 * PH, 140, WHITE, turn=True)
    for i, (s, size) in enumerate((('TOBACCO BLEND', 11), ('GROWN, DRIED AND', 9), ('ROLLED BY HAND', 9), ('IN HIGHCRAFT', 9)) if front_left else (('SMOKING IS', 13), ('HIGHLY ADDICTIVE,', 11), ("DON'T START", 13))):
        p.text(s, c, 0.68 * PH + i * 18, size, BLACK, 0.4)
    p.text('20', c, 0.90 * PH, 30, RED)
    return p, _gloss(SW, PH, 4)


def lid_top():
    p = Print(FW, SW, RED)
    p.wordmark(FW / 2, SW / 2 + 22, 170, WHITE)
    return p.done(_gloss(FW, SW, 4) + 0.2)


def bottom():
    p, rng, x = Print(FW, SW, WHITE), np.random.default_rng(12), 92.0
    while x < 226:
        w = float(rng.integers(1, 4)) * 1.3
        p.poly(_bar(x, 24, x + w, 92), BLACK)
        x += w + float(rng.integers(1, 4)) * 1.3
    p.text('4 200133 742069', FW / 2, 104, 13, BLACK, 1)
    return p.done(_gloss(FW, SW, 4))


def _masked(im, heights, lid):
    """only the part above or below the cut"""
    a, y = np.array(im), np.arange(im.height)[:, None] + 0.5
    keep = y < heights[None, :] if lid else y >= heights[None, :]
    a[:, :, 3] = np.where(keep, 255, 0)
    return Image.fromarray(a, 'RGBA')


def board(w, h, dark=0.0):
    """white inside of the box, darker towards the bottom"""
    rng = np.random.default_rng(3)
    a = np.array([238, 235, 226])[None, None, :] * (1 - dark * np.linspace(0, 1, h)[:, None, None]) + rng.normal(0, 2.2, (h, w, 1))
    return Image.fromarray(np.dstack([np.clip(a, 0, 255), np.full((h, w), 255)]).astype(np.uint8), 'RGBA')


def collar():
    """inner frame in front with its round cut-out, the edge in the light"""
    w, h = 256, 128
    y, x = np.mgrid[0:h, 0:w] + 0.5
    u = np.abs(x / w - 0.5) * 2                           # 0 middle, 1 edge
    line = np.where(u < 0.76, 1 - np.clip((u - 0.52) / 0.24, 0, 1) ** 2 * 0.5, 0.5 * np.clip((0.86 - u) / 0.10, 0, 1) ** 2) * 0.56 * h
    a = np.array(board(w, h, 0.12)).astype(float)
    a[:, :, :3] -= (26 * np.exp(-(y - line) / 3.0) * (y >= line))[:, :, None]
    a[:, :, 3] = np.where(y >= line, 255, 0)
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA')


def foil():
    """silver paper: embossed lines, creases, torn at the top"""
    w, h, rng = 256, 128, np.random.default_rng(8)
    y, x = np.mgrid[0:h, 0:w] + 0.5
    tone = 176 + 26 * np.sin(x * 0.045 + 1.2 * np.sin(y * 0.05)) + 14 * np.sin((x + y) * 1.57) + 10 * np.sin((x - y) * 1.57)
    for _ in range(9):                                    # creases
        ang, at = rng.uniform(-0.7, 0.7), rng.uniform(0, w)
        d = (x - at) * math.cos(ang) + (y - h / 2) * math.sin(ang)
        tone += 46 * np.exp(-(d / 1.4) ** 2) - 34 * np.exp(-((d - 3) / 2.2) ** 2)
    tear = np.interp(np.arange(w), np.arange(0, w + 8, 8), 6 + np.cumsum(rng.normal(0, 2.2, w // 8 + 1)) % 11)
    a = np.dstack([tone * 0.98, tone, tone * 1.03, np.where(y > tear[None, :], 255, 0)])
    a[:, :, :3] += (60 * np.exp(-(y - tear[None, :]) / 1.6) * (y > tear[None, :]))[:, :, None]          # white torn edge
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA')


FILTER = 4.2                                              # length of the cork paper in block pixels (27 mm)
LENGTH = TOP - Y0 - T


def stick():
    """once around the cigarette: cork paper with flecks and two fine golden lines, white paper below"""
    w, h, rng = 64, 256, np.random.default_rng(6)
    end = int(h * FILTER / LENGTH)
    a = np.zeros((h, w, 3)); a[:] = (243, 241, 235)
    a += rng.normal(0, 2, (h, w, 1))
    a[end::6] -= 5                                        # rings of the paper
    cork = np.array([214, 150, 82]) + rng.normal(0, 5, (end, w, 1))
    a[:end] = cork
    for _ in range(170):
        y, x, n = int(rng.integers(0, end)), int(rng.integers(0, w)), int(rng.integers(1, 4))
        a[y:min(end, y + 2), x:x + n] = (176, 108, 48) if rng.random() < 0.6 else (238, 190, 128)
    a[end - 4:end - 2] = a[end - 8:end - 6] = (206, 172, 92)
    a[:2] *= 0.9
    return Image.fromarray(np.dstack([np.clip(a, 0, 255), np.full((h, w), 255)]).astype(np.uint8), 'RGBA')


def filter_end():
    """round: white fibres, the cork paper around them"""
    n, rng = 64, np.random.default_rng(9)
    y, x = (np.mgrid[0:n, 0:n] + 0.5) / n * 2 - 1
    d = np.hypot(x, y)
    fibre = np.array(Image.fromarray((rng.random((n, n)) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(1))).astype(float) - 127
    a = np.array([240, 236, 224]) + fibre[:, :, None] * 0.5 - (22 * np.clip(d - 0.55, 0, 1))[:, :, None]
    a = np.where((d > 0.86)[:, :, None], np.array([206, 142, 76]), a)
    return Image.fromarray(np.dstack([np.clip(a, 0, 255), np.where(d <= 1, 255, 0)]).astype(np.uint8), 'RGBA')


def textures():
    """name -> picture. *_l: the front of the box is at the left of the picture"""
    front, light = broad(False)
    back, back_light = broad(True)
    out = {'front': front.done(_seam(light, np.full(FW, _down(CUT)))), 'back': back.done(back_light), 'lid': lid_top(), 'bottom': bottom(),
           'board': board(64, 64), 'collar': collar(), 'foil': foil(), 'stick': stick(), 'filter': filter_end()}
    for name, left in (('l', True), ('r', False)):
        side, light = narrow(left)
        cut = _down(slope(left, SW))
        out[f'side_{name}'] = side.done(_seam(light, cut))
        plain = side.done(light)
        small = _down(slope(left, 64)) / 2
        for part in ('body', 'top'):
            out[f'{part}_{name}'] = _masked(plain, cut, part == 'top')
            out[f'{part}_in_{name}'] = _masked(board(64, 256, 0.25 if part == 'body' else 0), small, part == 'top')
    return out


# ---------------------------------------------------------------- models
FULL = [0, 0, 16, 16]
UV_Y = lambda low, high: [0, 16 * (Y1 - high) / H, 16, 16 * (Y1 - low) / H]


def closed():
    faces = {'south': 'front', 'north': 'back', 'east': 'side_l', 'west': 'side_r', 'up': 'lid', 'down': 'bottom'}
    return [{'from': [X0, Y0, Z0], 'to': [X1, Y1, Z1], 'faces': {f: {'uv': FULL, 'texture': '#' + t} for f, t in faces.items()}}]


class Parts(list):
    def put(self, a, b, faces, tilt=0.0, lid=False):
        """box from a to b; tilt = around its own middle, lid = moves with the lid. faces: side -> (texture, uv)"""
        if lid:                                           # turn the middle around the hinge, then the box around its middle
            c, half, t = [(p + q) / 2 for p, q in zip(a, b)], [(q - p) / 2 for p, q in zip(a, b)], math.radians(-OPEN)
            y, z = c[1] - HINGE, c[2] - Z0
            c[1:] = HINGE + y * math.cos(t) - z * math.sin(t), Z0 + y * math.sin(t) + z * math.cos(t)
            a, b, tilt = [p - q for p, q in zip(c, half)], [p + q for p, q in zip(c, half)], tilt - OPEN
        e = {'from': list(a), 'to': list(b), 'faces': {f: {'uv': uv, 'texture': '#' + t} for f, (t, uv) in faces.items()}}
        if tilt: e['rotation'] = {'origin': [(p + q) / 2 for p, q in zip(a, b)], 'x': tilt, 'y': 0, 'z': 0}
        self.append(e)

    def sides(self, part, lid):
        """the two narrow sides, print outside and board inside; the print goes over the whole height, transparent beyond the cut. And the cut edge"""
        angle, length, s = math.degrees(math.atan2(HINGE - CUT, D)), math.hypot(HINGE - CUT, D), 1 if part == 'top' else -1
        for x, out, inner, o, i in ((X1, 'east', 'west', 'l', 'r'), (X0, 'west', 'east', 'r', 'l')):
            self.put([x, Y0, Z0], [x, Y1, Z1], {out: (f'{part}_{o}', FULL)}, lid=lid)
            x2 = x - T if x > 8 else x + T
            self.put([x2, Y0, Z0], [x2, Y1, Z1], {inner: (f'{part}_in_{i}', FULL)}, lid=lid)
            y = (CUT + HINGE) / 2 + s * 0.02
            self.put([min(x, x2), y - 0.02, 8 - length / 2], [max(x, x2), y + 0.02, 8 + length / 2], {'down' if s > 0 else 'up': ('board', [0, 0, 1, 16])}, angle, lid)


def box():
    """the open box without cigarettes"""
    p, edge, C = Parts(), ('board', [0, 0, 16, 1]), T + 0.02
    white = ('board', FULL)
    p.put([X0, Y0, Z1 - T], [X1, CUT, Z1], {'south': ('front', UV_Y(Y0, CUT - 0.07)), 'north': white, 'up': edge})             # -0.07: below the painted seam
    p.put([X0, Y0, Z0], [X1, HINGE, Z0 + T], {'north': ('back', UV_Y(Y0, HINGE)), 'south': white})
    p.sides('body', False)
    p.put([X0, Y0, Z0], [X1, Y0 + T, Z1], {'down': ('bottom', FULL), 'up': white})
    # lid
    p.put([X0, CUT, Z1 - T], [X1, Y1, Z1], {'south': ('front', UV_Y(CUT + 0.07, Y1)), 'north': white, 'down': edge}, lid=True)
    p.put([X0, HINGE, Z0], [X1, Y1, Z0 + T], {'north': ('back', UV_Y(HINGE, Y1)), 'south': white}, lid=True)
    p.put([X0, Y1 - T, Z0], [X1, Y1, Z1], {'up': ('lid', FULL), 'down': white}, lid=True)
    p.sides('top', True)
    # collar and foil
    low, high = 8.5, 14.5
    p.put([X0 + C, low, Z1 - C], [X1 - C, high, Z1 - C], {'south': ('collar', FULL), 'north': ('collar', [16, 0, 0, 16])})
    for x, out, inner in ((X1 - C, 'east', 'west'), (X0 + C, 'west', 'east')):
        p.put([x, low, Z0 + C], [x, high, Z1 - C], {out: white, inner: white})
    C += 0.05
    p.put([X0 + C, low, Z1 - C], [X1 - C, CUT + 0.35, Z1 - C], {'south': ('foil', FULL), 'north': ('foil', [16, 0, 0, 16])})
    p.put([X0 + C, low, Z0 + C], [X1 - C, high - 0.1, Z0 + C], {'south': ('foil', FULL), 'north': ('foil', [16, 0, 0, 16])})
    for x, face in ((X1 - C, 'west'), (X0 + C, 'east')): p.put([x, low, Z0 + C], [x, high - 0.4, Z1 - C], {face: ('foil', [0, 0, 6, 16])})
    return p


def cigarettes(row, count):
    """the first ones of a row, the middle ones go first"""
    n, els, rng = ROWS[row], [], np.random.default_rng(row)
    z, up = 8 + (row - 1) * 0.98, rng.uniform(-0.09, 0.09, n)
    order = sorted(range(n), key=lambda i: (-abs(i - (n - 1) / 2), i))
    for i in order[:count]:
        x, top, w = 8 + (i - (n - 1) / 2) * 1.14, TOP + up[i], R * math.tan(math.pi / 12)
        for k in range(6):                                # one box carries two opposite sides of twelve
            strip = lambda j: [(j + i) % 12 * 16 / 12, 0, ((j + i) % 12 + 1) * 16 / 12, 16]
            els.append({'from': [x - w, Y0 + T, z - R], 'to': [x + w, top, z + R], 'rotation': {'origin': [x, 8, z], 'x': 0, 'y': k * 30, 'z': 0},
                        'faces': {'north': {'uv': strip(k), 'texture': '#stick'}, 'south': {'uv': strip(k + 6), 'texture': '#stick'}}})
        els.append({'from': [x - R, top, z - R], 'to': [x + R, top, z + R], 'faces': {'up': {'uv': FULL, 'texture': '#filter'}}})
    return els


def _display():
    hand = {'rotation': [72, 180, 0], 'translation': [0, 2.1, 1.8], 'scale': [0.4] * 3}       # upright, the front away from the player
    eye = {'rotation': [20, 16, 0], 'translation': [-0.6, 4.4, 0], 'scale': [0.44] * 3}
    return {'thirdperson_righthand': hand, 'thirdperson_lefthand': hand, 'firstperson_righthand': eye, 'firstperson_lefthand': eye,
            'ground': {'translation': [0, 3, 0], 'scale': [0.5] * 3}, 'head': {'translation': [0, 14, 0], 'scale': [0.8] * 3},
            'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, -0.75], 'scale': [1.0] * 3}}


def model(els):
    for e in els:
        for k in ('from', 'to'): e[k] = [round(v, 4) for v in e[k]]
        if 'rotation' in e: e['rotation'] = {k: [round(q, 4) for q in v] if k == 'origin' else round(v, 3) for k, v in e['rotation'].items()}
        for f in e['faces'].values(): f['uv'] = [round(v, 4) for v in f['uv']]
    used = sorted({f['texture'][1:] for e in els for f in e['faces'].values()})
    return {'gui_light': 'front', 'textures': {k: f'{NS}:item/3d/pack_{k}' for k in used} | {'particle': f'{NS}:item/cigarette_pack'}, 'elements': els, 'display': _display()}


def models():
    out = {'cigarette_pack': model(closed()), 'cigarette_pack_open': model(box())}
    for row, n in enumerate(ROWS):
        for c in range(1, n + 1): out[f'cigarette_pack_{row}_{c}'] = model(cigarettes(row, c))
    return out


def definition():
    """Icon in the inventory, open in the hand with as many cigarettes as there are (property of client.CigaretteCount), closed elsewhere."""
    ref = lambda name: {'type': 'minecraft:model', 'model': f'{NS}:item/{name}'}
    layers, before = [ref('3d/cigarette_pack_open')], 0
    for row, n in enumerate(ROWS):                        # the back row is the last one
        layers.append({'type': 'minecraft:range_dispatch', 'property': f'{NS}:cigarettes', 'fallback': {'type': 'minecraft:empty'},
                       'entries': [{'threshold': before + c, 'model': ref(f'3d/cigarette_pack_{row}_{c}')} for c in range(1, n + 1)]})
        before += n
    hands = [f'{person}_{side}hand' for person in ('firstperson', 'thirdperson') for side in ('right', 'left')]
    return {'model': {'type': 'minecraft:select', 'property': 'minecraft:display_context', 'fallback': ref('3d/cigarette_pack'),
                      'cases': [{'when': ['gui'], 'model': ref('cigarette_pack')}, {'when': hands, 'model': {'type': 'minecraft:composite', 'models': layers}}]}}


# ---------------------------------------------------------------- icon
def icon():
    ic = Icon()
    red, white, cork = Mat('#dc1a2c', dark=0.6, light=0.4), Mat('#f2f1ee', dark=0.35, light=0.6, shift=0, outline='#3a3438'), Mat('#dc9a54', shift=0.05)
    ic.shape(poly([(6.6, 2.6), (25.4, 2.6), (25.4, 11), (6.6, 11)]), red, r=1.6)                      # open lid
    ic.shape(poly([(8.6, 4.6), (23.4, 4.6), (23.4, 11), (8.6, 11)]), white, r=1, outline=False, tone=-0.3)
    for i in range(5):                                                                                # filters
        x = 9 + i * 3
        for y in range(6 + i % 2, 13):
            for dx, tone in ((0, 4), (1, 2)): ic.px(x + dx, y, white[5 if dx == 0 else 3] if y < 7 + i % 2 else cork[tone])
    ic.shape(rbox(16, 21.4, 9.6, 9.4, 0.5), white, r=1.4, spec=0.15)
    for y in range(12, 21):                                                                           # roof
        for x in range(7, 25):
            if y < 15 + abs(x - 15.5) * 0.6: ic.px(x, y, red[5 if y == 12 else 2 if x > 22 else 4])
    gold, black = hx('#f4cc6a'), hx('#1c1a1c')
    for x, y in ((15, 13), (16, 13), (14, 14), (15, 14), (16, 14), (17, 14)): ic.px(x, y, gold)
    word = ('.........#.#....', '.........#.#....', '#...#....#.#....', '##.##.##.#.##.##', '#.#.#.##.#.##.##', '#...#.##.#.##.##')
    for y, row in enumerate(word):
        for x, c in enumerate(row):
            if c == '#': ic.px(8 + x, 19 + y, black)
    for x in range(11, 21): ic.px(x, 28, hx('#8f8c8c'))
    return ic


def _png(im):
    out = io.BytesIO()
    im.save(out, 'PNG')
    return out.getvalue()


def files():
    """{path below resources: JSON object or bytes}"""
    out = {f'assets/{NS}/textures/item/3d/pack_{k}.png': _png(im) for k, im in textures().items()}
    out.update({f'assets/{NS}/models/item/3d/{k}.json': m for k, m in models().items()})
    out[f'assets/{NS}/items/cigarette_pack.json'] = definition()
    return out


def preview(path):
    from plants3d import picture
    tex, m = textures(), models()
    arrays = {'pack_' + k: np.array(im.resize((512, 512), Image.NEAREST)) for k, im in tex.items()}      # picture() only knows square ones
    def view(count, *how):
        group, before = [m['cigarette_pack_open']], 0
        for row, n in enumerate(ROWS):
            c = min(n, count - before)
            if c > 0: group.append(m[f'cigarette_pack_{row}_{c}'])
            before += n
        return picture([(g, (0, 0, 0)) for g in group], arrays, *how)
    sheet = Image.new('RGBA', (2000, 1960), (139, 139, 139, 255))
    x = 8
    for k in ('front', 'back', 'side_l', 'side_r'): sheet.paste(tex[k], (x, 8)); x += tex[k].width + 8
    for i, k in enumerate(('lid', 'bottom', 'collar', 'foil')): sheet.paste(tex[k], (x, 8 + i * 132), tex[k])
    sheet.alpha_composite(icon().image().convert('RGBA').resize((512, 512), Image.NEAREST), (1400, 8))
    south = 180
    for i, (n, v) in enumerate(((20, (south + 28, 22)), (13, (south + 10, 40)), (0, (south - 30, 40)))): sheet.paste(view(n, v, 660, 1.35, (8, 9.5, 7.5)), (8 + i * 664, 536))
    for i, v in enumerate(((south + 28, 20), (28, 20), (south - 90, 10))): sheet.paste(picture([(m['cigarette_pack'], (0, 0, 0))], arrays, v, 660, 1.35, (8, 8, 8)) if i < 2 else view(20, v, 660, 1.2, (8, 9, 6)), (8 + i * 664, 1200))
    sheet.save(path)
    for k, v in m.items(): print(k, len(v['elements']), 'elements', end='; ')


if __name__ == '__main__':
    if sys.argv[1:2] != ['preview'] or len(sys.argv) != 3: sys.exit(__doc__)
    preview(sys.argv[2])
