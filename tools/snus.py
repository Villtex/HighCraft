#!/usr/bin/env python3
"""The snus can and the roll of ten cans (Fabric only): round model with 32 sides, rounded edges and thumb notch, label and icon, all drawn here. Called by fabric_items.py.

The look follows the "Garant Extreme" can: black, golden peak and slabs, white wordmark, red stamp.
Look at it without the game: python3 tools/snus.py preview <file.png>
"""
import io
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent))
from hd import Icon, Mat, ellipse, hx, inter, poly, rbox

NS = 'highcraft'
BLACK, SEAM, WHITE, RED = (36, 36, 40, 255), (10, 10, 12, 255), (250, 250, 250, 255), (255, 56, 60, 255)
GOLD = ((200, 134, 44), (255, 246, 118))
SS = 4                                          # drawn larger, then reduced

# model, in block pixels
N, R, BODY, NOTCH, RIM = 32, 6.5, 6.36, 5.95, 5.72    # sides; radius of lid, body, thumb notch and inner edge of the rim
SEAM_Y, TOP, SUNK, EDGE = 2.5, 4.2, 0.16, 0.3         # height of the seam and the lid, depth of the label, size of the rounded edge


# ---------------------------------------------------------------- lettering: polygons in a box of height 1
def _box(x0, y0, x1, y1): return [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]


def _arc(cx, cy, r, t, a0, a1, sy=1.0):
    a = [math.radians(a0 + (a1 - a0) * i / 24) for i in range(25)]
    return [(cx + r * math.cos(v), cy + r * sy * math.sin(v)) for v in a] + [(cx + (r - t) * math.cos(v), cy + (r - t) * sy * math.sin(v)) for v in a[::-1]]


def _glyphs(t):
    """letter -> (width, polygons); t = thickness of a stroke"""
    return {
        'G': (1.0, [_arc(0.5, 0.5, 0.5, t, 0, 318), _box(0.52, 0.5 - t * 0.3, 1.0, 0.5 + t * 0.6)]),
        'A': (1.06, [[(0, 1), (0.4, 0), (0.66, 0), (1.06, 1), (1.06 - t * 1.15, 1), (0.53, 0.26), (t * 1.15, 1)], _box(0.3, 0.6, 0.76, 0.6 + t * 0.8)]),
        'R': (0.9, [_box(0, 0, t, 1), _box(0, 0, 0.52, t * 0.9), _box(0, 0.64 - t * 0.9, 0.52, 0.64), _arc(0.52, 0.32, 0.32, t * 0.95, -90, 90),
                    [(0.3, 0.6), (0.3 + t * 1.2, 0.6), (0.9, 1), (0.9 - t * 1.3, 1)]]),
        'N': (0.92, [_box(0, 0, t, 1), _box(0.92 - t, 0, 0.92, 1), [(0, 0), (t * 1.1, 0), (0.92, 1), (0.92 - t * 1.1, 1)]]),
        'T': (0.95, [[(0, 0), (1.1, 0), (0.98, t), (0, t)], _box(0.36, 0, 0.36 + t, 1)]),
        't': (0.8, [_box(0, 0, 0.8, t), _box(0.4 - t / 2, 0, 0.4 + t / 2, 1)]),
        'E': (0.66, [_box(0, 0, t, 1), _box(0, 0, 0.66, t), _box(0, 0.5 - t / 2, 0.6, 0.5 + t / 2), _box(0, 1 - t, 0.66, 1)]),
        'X': (0.86, [[(0, 0), (t * 1.25, 0), (0.86, 1), (0.86 - t * 1.25, 1)], [(0.86 - t * 1.25, 0), (0.86, 0), (t * 1.25, 1), (0, 1)]]),
        'M': (1.0, [_box(0, 0, t, 1), _box(1 - t, 0, 1, 1), [(0, 0), (t * 1.1, 0), (0.5 + t / 2, 0.75), (0.5 - t / 2, 0.75)],
                    [(1 - t * 1.1, 0), (1, 0), (0.5 + t / 2, 0.75), (0.5 - t / 2, 0.75)]]),
    }


def _word(text, x0, y0, x1, y1, t, gap):
    """polygons of a word that fills the box"""
    glyphs, out, x = _glyphs(t), [], 0
    for c in text:
        width, polygons = glyphs[c]
        out += [[(px + x, py) for px, py in p] for p in polygons]
        x += width + gap
    scale = (x1 - x0) / max(px for p in out for px, _ in p)
    return [[(x0 + px * scale, y0 + py * (y1 - y0)) for px, py in p] for p in out]


class Label:
    """Picture w x h whose coordinates start at the middle; unit = pixels per 1"""
    def __init__(self, w, h, unit, fill):
        self.im, self.size, self.unit = Image.new('RGBA', (w * SS, h * SS), fill), (w, h), unit * SS

    def mask(self, polygons, angle=0.0, at=(0, 0)):
        m = Image.new('L', self.im.size)
        d, ca, sa = ImageDraw.Draw(m), math.cos(math.radians(angle)), math.sin(math.radians(angle))
        cx, cy = self.im.width / 2, self.im.height / 2
        for p in polygons:
            d.polygon([(cx + (at[0] + x * ca + y * sa) * self.unit, cy + (at[1] - x * sa + y * ca) * self.unit) for x, y in p], 255)
        return m

    def fill(self, mask, colour):
        self.im.paste(Image.new('RGBA', self.im.size, colour), (0, 0), mask)

    def gold(self, polygon, **kw):
        """light from the left to the right of each piece"""
        m = self.mask([polygon], **kw)
        x0, _, x1, _ = m.getbbox()
        t = np.clip((np.arange(self.im.width) - x0) / (x1 - x0), 0, 1)[None, :, None]
        row = np.array(GOLD[0]) * (1 - t) + np.array(GOLD[1]) * t
        a = np.concatenate([np.broadcast_to(row, (self.im.height, self.im.width, 3)), np.full((self.im.height, self.im.width, 1), 255)], 2)
        self.im.paste(Image.fromarray(a.astype(np.uint8), 'RGBA'), (0, 0), m)

    def done(self): return self.im.resize(self.size, Image.LANCZOS)


def _stamp(label, at, w, h, angle, t=0.2):
    """red rubber stamp: frame and EXTREME, a little worn"""
    b = h * 0.09
    frame = [_box(-w, -h, w, -h + b), _box(-w, h - b, w, h), _box(-w, -h, -w + b, h), _box(w - b, -h, w, h)]
    m = np.array(label.mask(frame + _word('EXtREME', -w * 0.84, -h * 0.56, w * 0.84, h * 0.56, t, 0.2), angle, at))
    rng, worn = np.random.default_rng(4), np.ones(m.shape, bool)
    ys, xs = np.nonzero(m)
    for i in rng.integers(0, len(ys), 26):
        r = int(rng.integers(1, 3)) * SS // 2
        worn[max(0, ys[i] - r):ys[i] + r, max(0, xs[i] - r):xs[i] + r] = False
    label.fill(Image.fromarray((m * worn).astype(np.uint8)), RED)


def _round(im, r, inner=0.0, notch=False):
    """cuts a disc or ring out of the picture; radii as part of half its width"""
    n = im.width
    y, x = np.mgrid[0:n, 0:n]
    x, y = (x + 0.5) / n * 2 - 1, (y + 0.5) / n * 2 - 1
    d, keep = np.hypot(x, y), None
    keep = (d <= r) & (d >= inner)
    if notch: keep &= ~((np.abs(np.degrees(np.arctan2(y, x))) < 1.5 * 360 / N) & (d > NOTCH / R))
    a = np.array(im)
    a[:, :, 3] = np.where(keep, 255, 0)
    return Image.fromarray(a, 'RGBA')


def _plastic(im, light):
    """matt black plastic: fine grain and the given light (array -1..1) on everything that is printed as well"""
    a = np.array(im).astype(float)
    grain = np.random.default_rng(11).normal(0, 1.6, a.shape[:2])
    a[:, :, :3] = a[:, :, :3] * (1 + 0.16 * light)[:, :, None] + (15 * np.maximum(light, 0) + grain)[:, :, None]
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA')


def _polar(n):
    y, x = np.mgrid[0:n, 0:n]
    x, y = (x + 0.5) / n * 2 - 1, (y + 0.5) / n * 2 - 1
    return np.hypot(x, y), (-x * 0.6 - y * 0.8)             # distance from the middle, how far to the light (top left)


def label_top():
    """the sunken label; half the picture is the radius of the lid"""
    la = Label(512, 512, 256, BLACK)
    la.gold([(-0.215, -0.31), (-0.065, -0.565), (0.105, -0.565), (0.245, -0.31), (0.085, -0.31), (0.045, -0.39), (-0.005, -0.39), (-0.055, -0.31)])
    la.gold([(-0.525, 0.15), (-0.235, 0.15), (-0.30, 0.27), (-0.595, 0.27)])
    la.gold([(0.25, 0.15), (0.55, 0.15), (0.61, 0.27), (0.31, 0.27)])
    la.fill(la.mask(_word('GARANT', -0.77, -0.24, 0.77, 0.08, 0.25, -0.03)), WHITE)
    _stamp(la, (0.075, 0.355), 0.57, 0.12, 19)
    d, to = _polar(512)
    light = 0.9 * np.exp(-((to - 0.42) / 0.3) ** 2) - 0.25 * np.clip(-to, 0, 1)      # broad sheen across the lid
    light -= 1.6 * np.clip((d - (RIM / R - 0.05)) / 0.05, 0, 1) ** 2 * (0.5 + 0.5 * np.sign(to))   # shadow of the rim
    return _round(_plastic(la.done(), light), (RIM + 0.05) / R)


def lid_ring():
    d, to = _polar(512)
    inner, outer = RIM / R, (R - EDGE) / R
    t = np.clip((d - inner) / (outer - inner), 0, 1)
    light = to / np.maximum(d, 0.01) * (1.5 * t - 0.45) + 0.35                       # slightly domed
    return _round(_plastic(Image.new('RGBA', (512, 512), BLACK), light), outer + 0.004, inner, notch=True)


def label_side():
    """once around the can: body below, lid above the seam. The middle of the picture looks to the south"""
    la = Label(1024, 128, 128, BLACK)                # 8 wide, 1 high
    seam = 0.5 - SEAM_Y / TOP
    mid = (0.5 + seam) / 2                          # middle of the body
    for x in (-2.85, 0.8):
        la.fill(la.mask(_word('GARANT', x, mid - 0.17, x + 1.75, mid + 0.17, 0.25, -0.03)), WHITE)
        _stamp(la, (x + 2.4, mid), 0.58, 0.15, 0)
        for k in (0, 1): la.gold([(x - 0.42 + k * 0.17, mid - 0.17), (x - 0.31 + k * 0.17, mid - 0.17), (x - 0.41 + k * 0.17, mid + 0.17), (x - 0.52 + k * 0.17, mid + 0.17)])
    la.fill(la.mask([_box(-4, mid - 0.2, -3.45, mid + 0.2)]), (236, 236, 236, 255))      # bar code
    rng, x = np.random.default_rng(7), -3.94
    while x < -3.55:
        w = 0.012 * rng.integers(1, 4)
        la.fill(la.mask([_box(x, mid - 0.15, x + w, mid + 0.15)]), SEAM)
        x += w + 0.012 * rng.integers(1, 4)
    im = la.done()
    y = (np.arange(128) + 0.5) / 128 - 0.5
    light = np.where(y < seam, 0.5 - 1.1 * (y + 0.5) / (seam + 0.5), 0.35 - 0.8 * (y - seam) / (0.5 - seam))    # lid and body each darker to the bottom
    light = np.where(np.abs(y - seam - 0.03) < 0.022, -4.5, light)                   # shadow below the lid
    return _plastic(im, np.repeat(light[:, None], 1024, 1))


def edge():
    """rounded edges: light at the top, dark below"""
    return _plastic(Image.new('RGBA', (32, 32), (52, 52, 57, 255)), np.repeat(np.linspace(1.4, -0.4, 32)[:, None], 32, 1))


# ---------------------------------------------------------------- model
def model():
    els = []
    def panel(i, low, high, tex, inside=False):
        """side i of the ring between two (radius, height); leaning ones are tilted around x before they are turned"""
        (r0, y0), (r1, y1) = low, high
        lean, half = math.atan2(r0 - r1, y1 - y0), math.hypot(r0 - r1, y1 - y0) / 2
        cy, cz = (y0 + y1) / 2 - 8, -(r0 + r1) / 2
        ca, sa = math.cos(lean), math.sin(lean)
        cy, cz = cy * ca + cz * sa, cz * ca - cy * sa           # where the upright panel has to stand
        w = max(r0, r1) * math.tan(math.pi / N)
        u = ((i + N / 2) % N) * 16 / N                          # i = 0 looks north, which is the edge of the picture
        uv = [u, 16 * (1 - y1 / TOP), u + 16 / N, 16 * (1 - y0 / TOP)] if tex == 'side' else [0, 0, 16, 16]
        a = i * 360 / N
        turn = {'x': math.degrees(lean), 'y': a if a <= 180 else a - 360, 'z': 0} if lean else {'axis': 'y', 'angle': a if a <= 180 else a - 360}
        els.append({'from': [8 - w, 8 + cy - half, 8 + cz], 'to': [8 + w, 8 + cy + half, 8 + cz], 'rotation': {'origin': [8, 8, 8], **turn},
                    'faces': {'south' if inside else 'north': {'uv': uv, 'texture': '#' + tex}}})
    east = N * 3 // 4
    for i in range(N):
        r = NOTCH if abs(i - east) <= 1 else R
        panel(i, (BODY - EDGE, 0), (BODY, EDGE), 'edge')
        panel(i, (BODY, EDGE), (BODY, SEAM_Y), 'side')
        panel(i, (r, SEAM_Y), (r, TOP - EDGE), 'side')
        panel(i, (r, TOP - EDGE), (r - (EDGE if r == R else 0.05), TOP), 'edge')
        panel(i, (RIM, TOP - SUNK), (RIM, TOP), 'edge', inside=True)
    for side, face in ((-1.5, 'south'), (1.5, 'north')):         # the two ends of the notch
        a = -side * 360 / N
        els.append({'from': [8 + NOTCH - 0.1, SEAM_Y, 8], 'to': [8 + R - 0.02, TOP - EDGE * 0.6, 8], 'rotation': {'origin': [8, 8, 8], 'axis': 'y', 'angle': a},
                    'faces': {f: {'uv': [0, 0, 16, 16], 'texture': '#edge'} for f in ('north', 'south')}})
    def disc(y, r, face, tex): els.append({'from': [8 - r, y, 8 - r], 'to': [8 + r, y, 8 + r], 'faces': {face: {'uv': [0, 0, 16, 16], 'texture': '#' + tex}}})
    disc(TOP, R, 'up', 'ring')
    disc(TOP - SUNK, R, 'up', 'top')
    disc(SEAM_Y, BODY, 'up', 'disc')                # below the notch
    disc(SEAM_Y, R, 'down', 'disc')
    disc(0, BODY - EDGE, 'down', 'disc')
    for e in els:
        for k in ('from', 'to'): e[k] = [round(v, 4) for v in e[k]]
    hand = {'rotation': [68, 0, 0], 'translation': [0, 3.4, 1.2], 'scale': [0.44, 0.44, 0.44]}
    eye = {'rotation': [50, 0, 0], 'translation': [0, 6.2, 0], 'scale': [0.58, 0.58, 0.58]}
    return {'textures': {k: f'{NS}:item/3d/snus_{k}' for k in ('side', 'top', 'ring', 'edge', 'disc')} | {'particle': f'{NS}:item/snus_can'},
            'elements': els, 'display': {
                'thirdperson_righthand': hand, 'thirdperson_lefthand': hand, 'firstperson_righthand': eye, 'firstperson_lefthand': eye,
                'ground': {'translation': [0, 3, 0], 'scale': [0.5, 0.5, 0.5]}, 'head': {'translation': [0, 14, 0], 'scale': [0.8, 0.8, 0.8]},
                'fixed': {'rotation': [-90, 180, 0], 'translation': [0, 0, -8.7], 'scale': [1.15, 1.15, 1.15]}}}


# the roll: ten cans on top of each other in shrink wrap
CANS, ROLL_N, ROLL_R = 10, 24, 2.62


def film(folded):
    """clear foil: hardly visible, with bright streaks; folded = the crinkled end, round"""
    n, rng = 128, np.random.default_rng(21)
    y, x = np.mgrid[0:n, 0:n] / n
    if folded:
        d, a = np.hypot(x - 0.5, y - 0.5) * 2, np.arctan2(y - 0.5, x - 0.5)
        streak = np.clip(np.sin(a * 11 + 3 * np.sin(d * 5)) * np.sin(a * 5 + 1), 0, 1) ** 3 * d
        alpha = np.where(d <= 1, 10 + 110 * streak, 0)
    else:
        streak = sum(k * np.exp(-((x - at - 0.02 * np.sin(y * 9 + at * 20)) / w) ** 2) for at, w, k in ((0.1, 0.012, 0.7), (0.17, 0.035, 0.5), (0.45, 0.01, 0.5), (0.62, 0.03, 0.6), (0.68, 0.008, 0.8), (0.9, 0.015, 0.5)))
        crease = np.clip(np.sin(y * 60 + 8 * x + rng.random() * 6), 0.93, 1) - 0.93
        alpha = 8 + 95 * np.clip(streak, 0, 1) + 300 * crease
    a = np.full((n, n, 4), 255.0)
    a[:, :, :3], a[:, :, 3] = (226, 236, 250), np.clip(alpha, 0, 150)
    return Image.fromarray(a.astype(np.uint8), 'RGBA')


def roll_model():
    k, els = ROLL_R / R, []
    high = TOP * k
    y0 = 8 - high * CANS / 2
    def ring(r, low, top, tex, uv):
        """one element carries two opposite sides"""
        w = r * math.tan(math.pi / ROLL_N)
        for i in range(ROLL_N // 2):
            a = i * 360 / ROLL_N
            els.append({'from': [8 - w, low, 8 - r], 'to': [8 + w, top, 8 + r], 'rotation': {'origin': [8, 8, 8], 'axis': 'y', 'angle': a},
                        'faces': {f: {'uv': uv(i + d), 'texture': '#' + tex} for f, d in (('north', 0), ('south', ROLL_N // 2))}})
    def disc(y, r, face, tex): els.append({'from': [8 - r, y, 8 - r], 'to': [8 + r, y, 8 + r], 'faces': {face: {'uv': [0, 0, 16, 16], 'texture': '#' + tex}}})
    seam = 16 * (1 - SEAM_Y / TOP)
    for c in range(CANS):
        y = y0 + c * high
        shift = (c * 5) % 3 - 1                      # nobody lines the cans up perfectly
        def strip(v0, v1):
            def uv(i):
                u = ((i + shift + ROLL_N / 2) % ROLL_N) * 16 / ROLL_N
                return [u, v0, u + 16 / ROLL_N, v1]
            return uv
        bevel = 0.09
        ring(BODY * k - bevel, y, y + bevel, 'edge', lambda i: [0, 12, 16, 16])
        ring(BODY * k, y + bevel, y + SEAM_Y * k, 'side', strip(seam, 16 * (1 - bevel / high)))
        ring(ROLL_R, y + SEAM_Y * k, y + high - bevel, 'side', strip(16 * bevel / high, seam))
        ring(ROLL_R - bevel, y + high - bevel, y + high, 'edge', lambda i: [0, 0, 16, 4])
        disc(y + high - bevel, ROLL_R, 'up', 'disc')
        disc(y + SEAM_Y * k, ROLL_R, 'down', 'disc')
        if c: disc(y + bevel, BODY * k, 'down', 'disc')
    top = y0 + CANS * high
    disc(top, ROLL_R, 'up', 'ring'); disc(top - SUNK * k, ROLL_R, 'up', 'top'); disc(y0, BODY * k, 'down', 'disc')
    ring(ROLL_R + 0.1, y0 - 0.06, top + 0.06, 'film', lambda i: [(i % 6) * 16 / 6, 0, (i % 6 + 1) * 16 / 6, 16])
    disc(top + 0.08, ROLL_R + 0.1, 'up', 'film_end'); disc(y0 - 0.08, ROLL_R + 0.1, 'down', 'film_end')
    for e in els:
        for key in ('from', 'to'): e[key] = [round(v, 4) for v in e[key]]
    hand = {'rotation': [75, 0, 0], 'translation': [0, 3, 0.5], 'scale': [0.62, 0.62, 0.62]}
    eye = {'rotation': [34, 0, 8], 'translation': [-1.6, 4.4, -1.5], 'scale': [0.56, 0.56, 0.56]}
    clear = lambda name: {'sprite': f'{NS}:item/3d/snus_{name}', 'force_translucent': True}
    return {'textures': {t: f'{NS}:item/3d/snus_{t}' for t in ('side', 'top', 'ring', 'edge', 'disc')} | {'film': clear('film'), 'film_end': clear('film_end'), 'particle': f'{NS}:item/snus_roll'},
            'elements': els, 'display': {
                'thirdperson_righthand': hand, 'thirdperson_lefthand': hand, 'firstperson_righthand': eye, 'firstperson_lefthand': eye,
                'ground': {'translation': [0, 4, 0], 'scale': [0.7, 0.7, 0.7]}, 'head': {'translation': [0, 14, 0], 'scale': [0.8, 0.8, 0.8]},
                'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, -3], 'scale': [0.9, 0.9, 0.9]}}}


# ---------------------------------------------------------------- icon
FONT = {'G': ('111', '100', '101', '101', '111'), 'A': ('010', '101', '111', '101', '101'), 'R': ('110', '101', '110', '101', '101'),
        'N': ('1001', '1101', '1111', '1011', '1001'), 'T': ('111', '010', '010', '010', '010')}


def icon():
    ic = Icon()
    can = Mat('#2c2c31', dark=0.6, light=0.35)
    ic.shape(lambda x, y: np.minimum(ellipse(16, 19.5, 14.2, 11.2)(x, y), inter(ellipse(16, 19.5, 14.2, 11.2), rbox(16, 19.5, 14.2, 4))(x, y)), can, r=2, tone=-0.12)
    ic.shape(ellipse(16, 14.5, 14.6, 12.4), can, r=2.2, spec=0.3)
    ic.shape(ellipse(16, 14.5, 12.8, 10.7), Mat('#232327', dark=0.4, light=0.3), r=1, outline=False, flat=True)
    gold = [hx(c) for c in ('#c8862c', '#e2a83e', '#f6d458', '#fff07a')]
    for y, xs in ((5, (15, 16)), (6, (14, 15, 16, 17)), (7, (13, 14, 17, 18)), (8, (12, 13, 18, 19))):
        for x in xs: ic.px(x, y, gold[min(3, (x - 12) // 2)])
    x0 = 4
    for c in 'GARANT':
        for y, row in enumerate(FONT[c]):
            for x, bit in enumerate(row):
                if bit == '1': ic.px(x0 + x, 10 + y, hx('#ffffff'))
        x0 += len(FONT[c][0]) + 1
    for x in range(5): ic.px(7 + x, 17, gold[min(3, x)]); ic.px(6 + x, 18, gold[min(3, x)])
    red = hx('#ee262c')
    for x in range(12, 26):                                  # stamp, rising to the right
        y = 23 - (x - 12) // 4
        for dy in range(5):
            if dy in (0, 4) or x in (12, 25) or dy == 2 and x % 3: ic.px(x, y - dy, red)
    return ic


def roll_icon():
    ic = Icon()
    can = Mat('#2c2c31', dark=0.6, light=0.35)
    white, red, gold, seam = hx('#ffffff'), hx('#ee262c'), hx('#f2c03c'), hx('#050507')
    ic.shape(rbox(16, 18, 8.4, 12.6, 2.4), can, r=5, spec=0.25)
    for y in range(9, 30, 3):                                # one can every three pixels
        for x in range(8, 24):
            ic.px(x, y + (1 if 10 < x < 21 else 0), seam)
        for x in (12, 13, 15, 16): ic.px(x, y + 2, white)
        ic.px(10, y + 2, gold); ic.px(18, y + 2, red); ic.px(19, y + 2, red)
    ic.shape(ellipse(16, 5.6, 8.4, 3.6), can, r=1.4, spec=0.3)
    ic.shape(ellipse(16, 5.5, 6.8, 2.5), Mat('#232327', dark=0.4, light=0.3), r=1, outline=False, flat=True)
    for x in range(12, 20): ic.px(x, 5, white)
    ic.px(15, 3, gold); ic.px(16, 3, gold)
    for x in range(15, 20): ic.px(x, 6, red)
    ic.line(9.5, 9, 9.5, 27, (226, 236, 250, 150)); ic.line(22.5, 12, 22.5, 24, (226, 236, 250, 90))    # foil
    return ic


def wrap_icon():
    ic = Icon()
    clear, tube = Mat('#cfe0f2', dark=0.4, light=0.9), Mat('#c89a62')
    ic.shape(poly([(12, 15), (28, 9), (30, 24), (25, 23), (21, 28), (15, 27)]), clear, r=1.5, alpha=130, out_alpha=230, amb=0.5)      # loose end
    ic.shape(rbox(12, 14, 5.0, 11.0, 1.6, 20), clear, r=4.5, spec=0.5, amb=0.35)
    ic.shape(ellipse(15.6, 4.2, 4.8, 2.3, 20), clear, r=1.2, tone=0.1)
    ic.shape(ellipse(15.6, 4.2, 2.6, 1.2, 20), tube, r=0.8, outline=False, tone=-0.1)
    ic.line(11, 7, 6.5, 20, (255, 255, 255, 230)); ic.line(23, 13, 25, 21, (255, 255, 255, 210)); ic.line(19, 15, 20, 24, (255, 255, 255, 150))
    return ic


def _png(im):
    out = io.BytesIO()
    im.save(out, 'PNG')
    return out.getvalue()


def files():
    """{path below resources: JSON object or bytes}"""
    tex = {'film': film(False), 'film_end': film(True), 'top': label_top(), 'ring': lid_ring(), 'side': label_side(), 'edge': edge(), 'disc': _round(_plastic(Image.new('RGBA', (256, 256), BLACK), np.zeros((256, 256))), 1.0)}
    out = {f'assets/{NS}/textures/item/3d/snus_{k}.png': _png(im) for k, im in tex.items()}
    out[f'assets/{NS}/textures/item/snus_can.png'] = _png(icon().image())
    out[f'assets/{NS}/models/item/3d/snus_can.json'] = model()
    out[f'assets/{NS}/models/item/3d/snus_roll.json'] = roll_model()
    return out


if __name__ == '__main__':
    if sys.argv[1:2] != ['preview'] or len(sys.argv) != 3: sys.exit(__doc__)
    sheet = Image.new('RGBA', (1060, 680), (139, 139, 139, 255))
    sheet.alpha_composite(lid_ring().resize((512, 512)), (4, 4)); sheet.alpha_composite(label_top().resize((512, 512)), (4, 4))
    sheet.alpha_composite(icon().image().convert('RGBA').resize((512, 512), Image.NEAREST), (536, 4))
    sheet.alpha_composite(label_side().resize((1048, 131)), (4, 530))
    sheet.save(sys.argv[2])
