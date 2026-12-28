#!/usr/bin/env python3
"""The bottles of alcohol.py (Fabric only): round 3D models with printed labels, and their icons.

The beer follows the bottle of "Bayreuther Hell" (brown, white label with blue script, golden crown and the view of the town), the vodka that of
"Wodka Gorbatschow" (clear, shoulder twisted like an onion dome, blue hexagon). Everything is drawn here, letters are the outlines in lettering.json.
Look at it without the game: python3 tools/bottles.py preview <file.png>
"""
import json
import math
import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent))
from hd import Icon, Mat, circle, ellipse, hx, inter, poly, rbox, smooth
from smokables import Round

NS = 'highcraft'
SS, SIDES = 4, 20                               # labels are drawn larger, then reduced; sides of a bottle
LETTERS = json.loads((Path(__file__).resolve().parent / 'lettering.json').read_text(encoding='utf-8'))


# =====================================================================
# Drawing
# =====================================================================
def rgb(c, a=255): return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (a,)


class Print:
    """A label: width goes once around the bottle, the front is in the middle. Coordinates in texture pixels."""
    def __init__(self, w, h):
        self.size, self.im = (w, h), Image.new('RGBA', (w * SS, h * SS))
        self.d = ImageDraw.Draw(self.im)

    def poly(self, pts, c): self.d.polygon([(x * SS, y * SS) for x, y in pts], rgb(c))
    def rect(self, x0, y0, x1, y1, c): self.d.rectangle((x0 * SS, y0 * SS, x1 * SS, y1 * SS), rgb(c))
    def oval(self, x, y, rx, ry, c): self.d.ellipse(((x - rx) * SS, (y - ry) * SS, (x + rx) * SS, (y + ry) * SS), rgb(c))
    def line(self, pts, c, w=1.0): self.d.line([(x * SS, y * SS) for x, y in pts], rgb(c), max(1, round(w * SS)), 'curve')

    def text(self, s, x, y, h, c, font='serif', width=None, bend=0.0, slope=0.0, gap=0.04, bold=0.0):
        """Centred at x, standing on y, capitals h high; width: squeezed or stretched to fit. bend: how much higher the middle is."""
        glyphs, at = [LETTERS[font][ch] for ch in s], 0.0
        total = sum(g[0] for g in glyphs) + gap * (len(s) - 1)
        kx = (width or total * h) / total
        mask = Image.new('L', self.im.size)
        d = ImageDraw.Draw(mask)
        for adv, outlines in glyphs:
            layer, box = Image.new('L', self.im.size), None
            for o in outlines:                                    # even-odd: holes are cut out of what is there
                pts = []
                for px, py in o:
                    u = (at + px) / total * 2 - 1
                    pts.append(((x + u * total * kx / 2) * SS, (y + py * h - bend * (1 - u * u) + slope * u) * SS))
                one = Image.new('L', self.im.size)
                ImageDraw.Draw(one).polygon(pts, 255)
                layer = Image.fromarray(np.array(layer) ^ np.array(one))
            mask.paste(255, (0, 0), layer)
            at += adv + gap
        if bold:
            from PIL import ImageFilter
            mask = mask.filter(ImageFilter.MaxFilter(2 * round(bold * SS / 2) + 1))
        self.im.paste(Image.new('RGBA', self.im.size, rgb(c)), (0, 0), mask)

    def done(self):
        """Colour and transparency reduced apart, or the edge would become dark."""
        a = np.array(self.im).astype(float)
        a[..., :3] *= a[..., 3:] / 255
        w, h = self.size
        a = a.reshape(h, SS, w, SS, 4).mean((1, 3))
        a[..., :3] /= np.maximum(a[..., 3:], 1) / 255
        a[..., 3] = np.where(a[..., 3] > 127, 255, 0)
        im = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA')
        narrow = round(w * 0.82)                                  # all of it can be read from the front
        out = Image.new('RGBA', self.size)
        out.paste(im.resize((narrow, h), Image.LANCZOS), ((w - narrow) // 2, 0))
        alpha = out.getchannel('A').point(lambda v: 255 if v > 127 else 0)
        out.putalpha(alpha)
        return out


def crown(p, x, y, s, c, dark):
    """Royal crown with pearls and a cross, s = half its width."""
    p.poly([(x - s, y), (x - s * 1.15, y - s * 0.9), (x - s * 0.55, y - s * 0.45), (x, y - s * 1.25), (x + s * 0.55, y - s * 0.45), (x + s * 1.15, y - s * 0.9), (x + s, y)], c)
    p.rect(x - s, y, x + s, y + s * 0.34, dark)
    for dx, dy in ((-1.15, -0.95), (-0.55, -0.62), (0, -1.35), (0.55, -0.62), (1.15, -0.95)): p.oval(x + dx * s, y + dy * s, s * 0.17, s * 0.17, c)
    p.rect(x - s * 0.06, y - s * 1.9, x + s * 0.06, y - s * 1.4, c); p.rect(x - s * 0.2, y - s * 1.75, x + s * 0.2, y - s * 1.63, c)
    for dx in (-0.5, 0, 0.5): p.oval(x + dx * s, y + s * 0.17, s * 0.11, s * 0.11, '#f8f4e8')


def town(p, x0, x1, y0, y1):
    """The engraving at the foot of the label: hills, houses, a tower, trees, all in sepia."""
    rnd, ink = random.Random(5), ['#b39a7c', '#a08463', '#8c6f4f', '#c4ae92']
    w, h = x1 - x0, y1 - y0
    hill = lambda u, k: y0 + h * (0.42 + 0.14 * math.sin(u * 5 + k) + 0.08 * math.sin(u * 13 + k * 2) + 0.16 * k)
    for k, c in ((0, '#ddd0bb'), (1, '#c9b597')):
        p.poly([(x0, y1)] + [(x0 + w * i / 30, hill(i / 30, k)) for i in range(31)] + [(x1, y1)], c)
    for _ in range(16):
        u = rnd.uniform(0.06, 0.92)
        x, y, s = x0 + w * u, hill(u, 1) + rnd.uniform(-1, h * 0.12), rnd.uniform(1.4, 2.6)
        p.rect(x - s, y - s * 1.1, x + s, y + 1, '#efe6d6'); p.poly([(x - s * 1.2, y - s * 1.1), (x, y - s * 2), (x + s * 1.2, y - s * 1.1)], '#8c6f4f')
    x, y = x0 + w * 0.45, hill(0.45, 1)
    p.rect(x - 1.8, y - h * 0.42, x + 1.8, y, '#e8dcc8'); p.poly([(x - 2.4, y - h * 0.42), (x, y - h * 0.62), (x + 2.4, y - h * 0.42)], '#7a5d40')
    for _ in range(46):                                           # trees along the lower edge
        u = rnd.random()
        x, y, s = x0 + w * u, y1 - h * rnd.uniform(0.02, 0.26 + 0.2 * abs(u - 0.5)), rnd.uniform(1.0, 2.4)
        p.oval(x, y, s, s * 0.8, rnd.choice(ink))
    p.rect(x0, y1, x1, y1 + 3, '#f7f4ec')


def bayreuther():
    """Body label, 256 px high; the front covers about half of the way around."""
    p, white, blue, gold = Print(512, 256), '#f7f4ec', '#4585b8', '#b08a45'
    x0, x1 = 118, 394
    p.rect(x0, 0, x1, 256, white)
    for y in (7, 249): p.rect(x0, y - 2.2, x1, y + 2.2, gold)
    for y in (13, 243): p.rect(x0, y - 0.7, x1, y + 0.7, gold)
    p.text('Bayreuther', 258, 74, 38, '#ffffff', 'script', width=218, bend=13, bold=3.0)
    p.text('Bayreuther', 256, 72, 38, blue, 'script', width=214, bend=13)
    p.rect(x0, 106, x1, 150, '#6aa6cf')
    for i in range(40):                                           # Bavarian lozenges, faint
        for k in range(4):
            x, y = x0 + 3.5 + i * 7 + (k % 2) * 3.5, 111.5 + k * 11
            if x + 3.2 < x1: p.poly([(x - 3.2, y), (x, y - 5.2), (x + 3.2, y), (x, y + 5.2)], '#5f9cc7')
    p.rect(x0, 104.5, x1, 106.5, blue); p.rect(x0, 149.5, x1, 151.5, blue)
    p.text('BAYREUTHER', 170, 132, 10.5, '#ffffff', width=86); p.text('BRAUHAUS', 338, 132, 10.5, '#ffffff', width=76)
    p.rect(224, 101, 288, 157, white)
    crown(p, 256, 99, 15, gold, '#8f6c30')
    for side in (-1, 1):                                          # two B back to back
        X = lambda v: 256 + side * v
        p.rect(min(X(2), X(9)), 107, max(X(2), X(9)), 156, gold)
        for cy, r in ((119, 12), (143, 13.5)): p.oval(X(13), cy, r, r, gold)
        for cy, r in ((119, 5.2), (143, 6.4)): p.oval(X(14.5), cy, r, r, white)
        for cy, r in ((119, 5.2), (143, 6.4)): p.rect(min(X(9), X(14.5)), cy - r, max(X(9), X(14.5)), cy + r, white)
    p.text('HELL', 256, 184, 21, blue, width=84, bold=1.0)
    p.text('GEBRAUT NACH DEM BAYERISCHEN REINHEITSGEBOT', 256, 196, 5.4, '#6f7f8c', width=230)
    town(p, x0 + 4, x1 - 4, 198, 238)
    return p.done()


def bayreuther_neck():
    p, white, blue, gold = Print(256, 64), '#f7f4ec', '#4585b8', '#b08a45'
    pts = [(48, 2), (208, 2), (208, 44), (128, 62), (48, 44)]
    p.poly(pts, gold); p.poly([(48, 5), (208, 5), (208, 41), (128, 58.5), (48, 41)], white)
    p.text('Bayreuther', 128, 29, 15, blue, 'script', width=92, bend=3)
    p.text('HELL', 128, 46, 8.5, blue, width=34)
    return p.done()


def eagle(p, x, y, s, c):
    for side in (-1, 1):
        X = lambda v: x + side * v * s
        for i in range(6):                                        # feathers of the wing
            a = math.radians(74 - i * 15)
            r = 1.0 - 0.05 * i
            tip = (X(0.18 + r * math.cos(a)), y - 0.05 * s - r * s * math.sin(a))
            p.poly([(X(0.08), y - 0.1 * s + 0.07 * i * s), (X(0.24), y + 0.02 * s + 0.08 * i * s), tip], c)
        for i in range(4):                                        # laurel
            a = math.radians(-58 + i * 26)
            p.oval(X(1.42 * math.cos(a) * 0.96), y - 1.05 * s * math.sin(a), s * 0.12, s * 0.17, c)
    p.oval(x, y + 0.1 * s, 0.22 * s, 0.42 * s, c)
    p.oval(x + 0.04 * s, y - 0.42 * s, 0.14 * s, 0.14 * s, c); p.poly([(x + 0.12 * s, y - 0.5 * s), (x + 0.36 * s, y - 0.38 * s), (x + 0.12 * s, y - 0.32 * s)], c)
    p.poly([(x - 0.14 * s, y + 0.4 * s), (x + 0.14 * s, y + 0.4 * s), (x + 0.26 * s, y + 0.82 * s), (x, y + 0.72 * s), (x - 0.26 * s, y + 0.82 * s)], c)


def gorbatschow():
    p, silver = Print(512, 256), '#d9e4f2'
    hexagon = lambda k: [(256, 6 + k), (398 - k, 54 + k * 0.6), (398 - k, 188 - k * 0.6), (256, 250 - k), (114 + k, 188 - k * 0.6), (114 + k, 54 + k * 0.6)]
    p.poly(hexagon(0), silver); p.poly(hexagon(4), '#142c84')
    for i in range(72):                                           # rays behind the eagle
        a = math.radians(i * 5)
        for r0, r1, w, c in ((20, 82, 1.1, '#1f45b4'), (30, 58, 1.3, '#2b57cc')):
            p.poly([(256 + r0 * math.cos(a), 60 + r0 * math.sin(a) * 0.8), (256 + r1 * math.cos(a - w / 60), 60 + r1 * 0.55 * math.sin(a - w / 60)), (256 + r1 * math.cos(a + w / 60), 60 + r1 * 0.55 * math.sin(a + w / 60))], c)
    eagle(p, 256, 58, 26, '#f4f7fc')
    p.text('REIN · MILD · KLAR', 256, 101, 8, '#f4f7fc', width=104, bend=-4)
    p.text('WODKA', 256, 138, 28, '#ffffff', width=136, bold=0.8)
    p.text('GORBATSCHOW', 256, 172, 28, '#ffffff', width=258, bold=0.8)
    p.rect(150, 179, 362, 180.6, silver)
    p.text('GEGRÜNDET 1921', 256, 195, 9.5, '#dfe8f6', width=112, gap=0.2); p.text('IN BERLIN', 256, 210, 9.5, '#dfe8f6', width=66, gap=0.2)
    return p.done()


def winery():
    p, cream, red, gold = Print(512, 256), '#f1e8d2', '#6e1830', '#b08a45'
    p.rect(126, 0, 386, 256, cream)
    for k, w in ((8, 2.4), (15, 0.9)):
        for a in ((126 + k, k, 386 - k, k + w), (126 + k, 256 - k - w, 386 - k, 256 - k), (126 + k, k, 126 + k + w, 256 - k), (386 - k - w, k, 386 - k, 256 - k)): p.rect(*a, gold)
    p.poly([(206, 100), (206, 60), (222, 60), (222, 44), (238, 44), (238, 60), (246, 60), (246, 34), (256, 22), (266, 34), (266, 60), (274, 60), (274, 44), (290, 44), (290, 60), (306, 60), (306, 100)], '#8a6a48')
    for x in (214, 230, 256, 282, 298): p.oval(x, 76, 2.6, 4.4, cream)
    p.poly([(250, 100), (250, 90), (256, 84), (262, 90), (262, 100)], cream)
    for i in range(9): p.oval(178 + i * 19.5, 106 + (i % 2) * 3, 11, 6, '#6f8a4a' if i % 2 else '#5d7a3c')
    p.text('Château Stein', 256, 150, 27, red, 'script', width=196)
    p.text('ROTWEIN', 256, 178, 14, '#3a2a20', width=92, gap=0.2)
    for i, (dx, dy) in enumerate(((-12, 0), (-4, 0), (4, 0), (12, 0), (-8, 7), (0, 7), (8, 7), (-4, 14), (4, 14), (0, 21))): p.oval(256 + dx, 195 + dy, 4.6, 4.6, '#6a3a8a' if i % 3 else '#8452a6')
    p.text('13% VOL', 180, 232, 7, '#5a4a3a'); p.text('0,75 L', 334, 232, 7, '#5a4a3a')
    return p.done()


def orchard():
    p, cream, green, red = Print(512, 256), '#f6efdc', '#4f7a34', '#c8362e'
    oval = [(256 + 128 * math.cos(math.radians(a)), 128 + 122 * math.sin(math.radians(a))) for a in range(0, 360, 4)]
    p.poly(oval, green); p.poly([(256 + (x - 256) * 0.94, 128 + (y - 128) * 0.95) for x, y in oval], cream)
    for x, r in ((238, 27), (274, 25)):                           # two apples
        for dx in (-0.36, 0.36): p.oval(x + dx * r, 66, r * 0.74, r * 0.92, red)
        p.oval(x - 0.42 * r, 56, r * 0.2, r * 0.28, '#f08a78'); p.line([(x, 48), (x + 3, 38), (x + 9, 32)], '#6b4526', 2.4)
        p.poly([(x + 6, 38), (x + 18, 28), (x + 28, 32), (x + 16, 41)], '#6f9d4a')
    p.text('Obstler', 256, 138, 38, green, 'script', width=148)
    p.text('APFELBRAND', 256, 166, 15, '#5a3a20', width=140, gap=0.12)
    p.rect(196, 174, 316, 175.6, green)
    p.text('ZWEI JAHRE GERUHT', 256, 192, 8.5, '#5a3a20', width=112); p.text('40% VOL', 256, 212, 9, red, width=52)
    return p.done()


def glass(color, alpha, twist=None):
    """Once around, neck at the top. twist: (from, to) in parts of the height, flutes winding up like an onion dome."""
    y, x = np.mgrid[0:128, 0:128].astype(float)
    light = 0.86 + 0.16 * np.cos((x / 128 - 0.38) * 2 * np.pi)
    a = np.full((128, 128), float(alpha))
    rnd = np.random.default_rng(3).random((128, 128)) * 0.03
    c = np.array(rgb(color)[:3])[None, None] * (light + rnd)[..., None]
    white = np.zeros((128, 128))
    for at, w, s in ((42, 3.2, 0.62), (48.5, 0.9, 0.34), (86, 1.6, 0.26)): white = np.maximum(white, s * np.clip(1.6 - np.abs(x - at) / w, 0, 1))
    if twist:
        h = 1 - y / 128
        m = (h > twist[0]) & (h < twist[1])
        wave = np.sin((x / 128 * 16 + h * 11) * 2 * np.pi)
        white = np.where(m, np.maximum(white * 0.5, np.clip(wave, 0, 1) ** 2 * 0.8), white)
        c = np.where((m & (wave < -0.3))[..., None], c * 0.72, c)
        a = np.where(m, a + 50 + 50 * np.abs(wave), a)
    c = c * (1 - white[..., None]) + 255 * white[..., None]
    a = np.clip(a + white * 160, 0, 255) if alpha < 255 else a
    return Image.fromarray(np.dstack([np.clip(c, 0, 255), a]).astype(np.uint8), 'RGBA')


def cap(color, ribs, shine=0.35):
    y, x = np.mgrid[0:64, 0:64].astype(float)
    k = 0.86 + 0.14 * np.cos((x / 64 - 0.38) * 2 * np.pi) + (0.16 * np.sign(np.sin(x / 64 * ribs * 2 * np.pi)) if ribs else 0) - 0.12 * (y % 16 < 1.5)
    c = np.array(rgb(color)[:3])[None, None] * k[..., None]
    s = shine * np.clip(1.5 - np.abs(x - 21) / 3, 0, 1)[..., None]
    return Image.fromarray(np.dstack([np.clip(c * (1 - s) + 255 * s, 0, 255), np.full((64, 64), 255)]).astype(np.uint8), 'RGBA')


# =====================================================================
# Bottles: outline as (height, radius) in block pixels, labels as (picture, from, to), cap as (outline, picture)
# =====================================================================
BOTTLES = {
    'beer': dict(outline=[(0, 1.62), (0.18, 1.78), (6.7, 1.78), (7.5, 1.7), (8.3, 1.4), (9.0, 1.05), (10.0, 0.82), (11.6, 0.68), (11.7, 0.78), (11.95, 0.78)], glass=lambda: glass('#5a2c10', 255),
                 labels=(('label', bayreuther, 0.85, 6.1), ('neck', bayreuther_neck, 8.15, 9.95)), cap=([(11.9, 0.86), (12.15, 0.86), (12.35, 0.66)], lambda: cap('#4585b8', 21))),
    'wine': dict(outline=[(0, 1.6), (0.18, 1.74), (7.6, 1.74), (8.3, 1.62), (8.9, 1.2), (9.3, 0.8), (9.8, 0.62), (10.4, 0.58)], glass=lambda: glass('#1d3a26', 255),
                 labels=(('label', winery, 1.6, 6.4),), cap=([(10.3, 0.64), (12.58, 0.6), (12.62, 0.7), (13.1, 0.7), (13.2, 0.6)], lambda: cap('#6e1830', 0))),
    'vodka': dict(outline=[(0, 1.55), (0.2, 1.72), (0.5, 1.75), (5.6, 1.75), (5.9, 1.62), (6.2, 1.6), (6.6, 1.82), (7.2, 1.95), (7.9, 1.86), (8.7, 1.45), (9.4, 1.0), (10.0, 0.74), (10.9, 0.68)],
                  glass=lambda: glass('#d2e6f0', 92, twist=(0.57, 0.9)), labels=(('label', gorbatschow, 0.7, 5.5),), clear=True,
                  cap=([(10.8, 0.86), (11.18, 0.86), (11.22, 0.8), (12.5, 0.8), (12.6, 0.7)], lambda: cap('#17297a', 24))),
    'schnapps': dict(outline=[(0, 1.6), (0.2, 1.85), (3.8, 1.92), (5.2, 1.86), (6.4, 1.5), (7.4, 1.02), (8.4, 0.74), (10.8, 0.6), (10.9, 0.74), (11.2, 0.74)], glass=lambda: glass('#edc878', 120), clear=True,
                     labels=(('label', orchard, 0.9, 5.1),), cap=([(11.1, 0.6), (11.9, 0.66), (12.0, 0.58)], lambda: cap('#b98a58', 0, 0.12))),
}


def textures(name):
    b = BOTTLES[name]
    return {f'bottle_{name}': b['glass'](), f'bottle_{name}_cap': b['cap'][1](), **{f'bottle_{name}_{part}': draw() for part, draw, _, _ in b['labels']}}


def radius(outline, h):
    for (h0, r0), (h1, r1) in zip(outline, outline[1:]):
        if h0 <= h <= h1: return r0 + (r1 - r0) * (h - h0) / (h1 - h0) if h1 > h0 else r1
    return outline[-1][1]


def fine(points):
    """Slopes in small steps: the flat plates gape where the radius changes a lot."""
    out = points[:1]
    for (h0, r0), (h1, r1) in zip(points, points[1:]):
        n = max(1, math.ceil(abs(r1 - r0) / 0.4))
        out += [(h0 + (h1 - h0) * i / n, r0 + (r1 - r0) * i / n) for i in range(1, n + 1)]
    return [p for i, p in enumerate(out) if i == 0 or p != out[i - 1]]


def model(name):
    b, p, ref = BOTTLES[name], Round(800), lambda k: f'{NS}:item/3d/bottle_{name}{k}'
    foot = (8, 1, 8)
    p.loft(foot, (0, 1, 0), fine(b['outline']), 'glass', v=(16, 0), start='glass', sides=SIDES)
    p.loft(foot, (0, 1, 0), fine(b['cap'][0]), 'cap', v=(16, 0), end='cap', sides=SIDES)
    for part, _, h0, h1 in b['labels']:                           # a hair in front of the glass, following its outline; the back is empty
        steps = [h0] + [h for h, _ in b['outline'] if h0 < h < h1] + [h1]
        first = len(p.els)
        p.loft(foot, (0, 1, 0), [(h, radius(b['outline'], h) + 0.03) for h in steps], part, v=(16, 0), sides=SIDES)
        p.els[first:] = [e for e in p.els[first:] if 16 * 0.17 < sum(next(iter(e['faces'].values()))['uv'][0::2]) / 2 < 16 * 0.83]
    if not b.get('clear'):                                        # closes the pinholes between the plates of the shoulders
        for e in p.els: e['from'][0], e['to'][0] = round(e['from'][0] - 0.02, 3), round(e['to'][0] + 0.02, 3)
    # the front of the label looks north; turned a little so that it is read in the hand
    third = {'rotation': [78, 0, 0], 'translation': [0, 1.0, 1.2], 'scale': [0.62] * 3}
    first = {'rotation': [0, 172, 6], 'translation': [0.4, 6.2, -1], 'scale': [0.68] * 3}
    left = {**first, 'rotation': [0, 172, -6]}
    clear = {'sprite': ref(''), 'force_translucent': True}
    return {'textures': {'particle': f'{NS}:item/{name}', 'glass': clear if b.get('clear') else ref(''), 'cap': ref('_cap'), **{part: ref('_' + part) for part, *_ in b['labels']}}, 'elements': p.els,
            'gui_light': 'front',
            'display': {'thirdperson_righthand': third, 'thirdperson_lefthand': third, 'firstperson_righthand': first, 'firstperson_lefthand': left,
                        'ground': {'translation': [0, 2.4, 0], 'scale': [0.55] * 3}, 'fixed': {'translation': [0, 0.6, 0], 'scale': [1.1] * 3}}}


# =====================================================================
# Icons (32x32)
# =====================================================================
def icon(name):
    b, ic = BOTTLES[name], Icon()
    k, bottom, wide = 27.0 / b['cap'][0][-1][0], 30.2, 3.35
    colour = {'beer': '#6e3614', 'wine': '#22462e', 'vodka': '#cfe4f0', 'schnapps': '#e6b95c'}[name]
    side = lambda pts: poly([(16 - r * wide, bottom - h * k) for h, r in pts] + [(16 + r * wide, bottom - h * k) for h, r in reversed(pts)])
    y = lambda h: bottom - h * k
    ic.shape(side(b['outline']), Mat(colour, light=0.6, dark=0.45 if b.get('clear') else 0.6), r=3.6, spec=0.4, gloss=16)
    ic.shape(side(b['cap'][0]), Mat({'beer': '#4585b8', 'wine': '#7a1c34', 'vodka': '#1d3390', 'schnapps': '#b98a58'}[name]), r=1.4, spec=0.35)
    _, _, h0, h1 = b['labels'][0]
    body = side(b['outline'])
    band = lambda a, c: lambda px, py: np.maximum(body(px, py) + 0.4, np.maximum(a - py, py - c))
    if name == 'beer':
        ic.shape(band(y(h1), y(h0)), Mat('#f7f4ec', dark=0.35), r=3, outline=False)
        m = (y(h1) + y(h0)) / 2
        ic.shape(band(m - 1.6, m + 1.4), Mat('#5f9cc7'), r=3, outline=False)
        for dx, dy in ((-3, -4), (-2, -5), (-1, -4), (0, -5), (1, -5), (2, -4), (3, -5), (4, -4)): ic.px(16 + dx, m + dy, hx('#3a78ac'))       # Bayreuther
        for dx in range(-1, 2):
            for dy in range(-2, 2): ic.px(16 + dx, m + dy, hx('#c09a4e') if dx else hx('#8f6c30'))
        for dx in (-3, -2, 0, 1, 3): ic.px(16 + dx, m + 3, hx('#3a78ac'))
        for dx in range(-4, 5): ic.px(16 + dx, m + 5 + (dx % 3 == 0) * 0, hx('#c4ae92') if dx % 2 else hx('#a08463'))
        ic.shape(band(y(9.9), y(8.3)), Mat('#f7f4ec', dark=0.35), r=2, outline=False)
        for dx in (-1, 0, 1): ic.px(16 + dx, y(9.0), hx('#3a78ac'))
    elif name == 'vodka':
        for i in range(6):                                        # flutes of the onion dome
            ic.line(9.6 + i * 2.4, y(6.3), 11.4 + i * 1.9, y(8.9), hx('#ffffff' if i % 2 else '#8fb4cc'))
        top, low = y(h1) - 0.4, y(h0) + 0.4
        ic.shape(poly([(16, top), (21.6, top + 2.2), (21.6, low - 2.4), (16, low), (10.4, low - 2.4), (10.4, top + 2.2)]), Mat('#2145b0', light=0.35), r=2.4, outline=False)
        m = (top + low) / 2
        for dx, dy in ((-2, -3), (-1, -2), (0, -2), (1, -2), (2, -3)): ic.px(16 + dx, m + dy, hx('#f4f7fc'))
        for dx in range(-2, 3): ic.px(16 + dx, m, hx('#ffffff') if dx % 2 == 0 else hx('#9fb6e6'))
        for dx in range(-4, 5): ic.px(16 + dx, m + 2, hx('#ffffff') if dx % 3 else hx('#9fb6e6'))
    elif name == 'wine':
        ic.shape(band(y(h1), y(h0)), Mat('#f1e8d2', dark=0.35), r=3, outline=False)
        m = (y(h1) + y(h0)) / 2
        for dx, dy in ((-2, -3), (0, -4), (0, -3), (2, -3), (-2, -2), (-1, -2), (0, -2), (1, -2), (2, -2)): ic.px(16 + dx, m + dy, hx('#8a6a48'))
        for dx in range(-4, 5): ic.px(16 + dx, m, hx('#6e1830') if dx % 4 else hx('#b88a90'))
        for dx, dy in ((-1, 2), (1, 2), (0, 3)): ic.shape(circle(16.5 + dx, m + dy, 0.9), Mat('#6a3a8a'), r=0.8, outline=False)
    else:
        ic.shape(ellipse(16, (y(h1) + y(h0)) / 2, 4.9, 5.4), Mat('#f6efdc', dark=0.35), r=3, outline=False)
        m = (y(h1) + y(h0)) / 2
        ic.shape(smooth(0.6, circle(15, m - 1.4, 1.9), circle(17, m - 1.4, 1.9)), Mat('#cf3a34'), r=1.8, outline=False, spec=0.4)
        ic.line(16, m - 3.4, 17.6, m - 4.4, hx('#5f8a34'))
        for dx in range(-3, 4): ic.px(16 + dx, m + 2.4, hx('#4f7a34') if dx % 3 else hx('#a9bf8c'))
    for v in range(int(y(b['outline'][-1][0] * 0.62)), int(y(h1) - 1)): ic.px(12.4, v, (255, 255, 255, 170))
    return ic


def preview(path):
    from plants3d import picture
    sheet = Image.new('RGB', (4 * 420, 420 + 270 + 280), (139, 139, 139))
    for i, name in enumerate(BOTTLES):
        m, tex = model(name), textures(name)
        print(name, len(m['elements']), 'elements', {k: t.size for k, t in tex.items()})
        sheet.paste(picture([(m, (0, 0, 0))], {k: np.array(t.resize((512, 512), Image.NEAREST)) for k, t in tex.items()}, (14, 8), 420, 1.7, (8, 7.4, 8)), (i * 420, 0))
        im = icon(name).image()
        sheet.paste(im.resize((256, 256), Image.NEAREST), (i * 420 + 8, 426), im.resize((256, 256), Image.NEAREST))
        label = tex[f'bottle_{name}_label'].crop((100, 0, 412, 256))
        sheet.paste(label, (i * 420 + 8, 690 + 8), label)
    sheet.save(path)


if __name__ == '__main__':
    if sys.argv[1:2] != ['preview'] or len(sys.argv) != 3: sys.exit(__doc__)
    preview(sys.argv[2])
