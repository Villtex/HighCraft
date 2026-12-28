#!/usr/bin/env python3
"""The black BIC lighter (Fabric only): oval body with print, chrome hood, knurled wheel with guard band, red lever, and the icon, all drawn here. Called by smokables.py.

The flame (smokables.lighter_flame) stands on the nozzle at x 7.3, y 11.4: SmokingHands puts it at the tip of the cigarette, so nozzle and hood must stay there.
Look at it without the game: python3 tools/bic_lighter.py preview <file.png>
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, str(Path(__file__).resolve().parent))
from hd import Icon, Mat, circle, ellipse, hx, rbox, smooth
from plants3d import frame, num, vec

SS, WHITE = 4, (244, 244, 246)
CX, CZ, RX, RZ, N = 8.05, 8.0, 1.8, 1.12, 32              # oval of the body: middle, radii, number of sides
BOTTOM, TOP, HOOD = 1.1, 9.6, 12.7                        # lower edge, upper edge of the plastic, top of the hood
RED, STEEL = 'lighter_button', 'lighter_chrome'


# ---------------------------------------------------------------- the oval: sides of equal length, so that the print is not stretched
def _oval(rx, rz, n=N):
    """n corners, from the back (north) over the west and the front (south, half way) to the east"""
    fine = np.linspace(0, 2 * math.pi, 2001)
    x, z = CX - rx * np.sin(fine), CZ - rz * np.cos(fine)
    way = np.concatenate([[0], np.cumsum(np.hypot(np.diff(x), np.diff(z)))])
    at = np.interp(np.arange(n + 1) / n * way[-1], way, fine)
    return np.stack([CX - rx * np.sin(at), CZ - rz * np.cos(at)], 1), way[-1]


ROUND = _oval(RX, RZ)[1]                                  # once around in block pixels
PX = 512 / ROUND                                          # pixels of the print per block pixel, the picture is 512 x 512


def wall(p, low, high, tex, v, keep=None, inside=None, grow=0.0):
    """ring between two heights; low, high = (height, how much smaller the oval is). keep: which sides; inside: texture of the back"""
    (y0, s0), (y1, s1) = low, high
    a, b = _oval(RX + grow - s0, RZ + grow - s0)[0], _oval(RX + grow - s1, RZ + grow - s1)[0]
    for i in range(N):
        if keep and not keep(i): continue
        p0, p1 = vec(a[i][0], y0, a[i][1]), vec(a[i + 1][0], y0, a[i + 1][1])
        q0, q1 = vec(b[i][0], y1, b[i][1]), vec(b[i + 1][0], y1, b[i + 1][1])
        middle, right = (p0 + p1 + q0 + q1) / 4, (p1 - p0) / np.linalg.norm(p1 - p0)
        up = (q0 + q1 - p0 - p1) / 2
        length = np.linalg.norm(up)
        up /= length
        w = max(np.linalg.norm(p1 - p0), np.linalg.norm(q1 - q0)) / 2 + 0.004
        out = np.cross(right, up)                         # x = right, y = up, z = outwards: the south side of the plate
        u0, u1 = 16 * i / N, 16 * (i + 1) / N
        faces = {'south': {'texture': '#' + tex, 'uv': [num(u0), num(v[1]), num(u1), num(v[0])]}}
        if inside: faces['north'] = {'texture': '#' + inside, 'uv': [num(u1), num(v[1]), num(u0), num(v[0])]}
        p.element(middle - vec(w, length / 2, 0), middle + vec(w, length / 2, 0), faces, np.stack([right, up, out], 1), middle)


def lid(p, y, tex, face, small=0.0):
    p.element(vec(CX - RX + small, y, CZ - RZ + small), vec(CX + RX - small, y, CZ + RZ - small), {face: {'texture': '#' + tex, 'uv': [0, 0, 16, 16]}})


def tilted(p, a, b, faces, degrees):
    """box turned around the z axis through its middle"""
    a, b, t = np.array(a, float), np.array(b, float), math.radians(degrees)
    p.element(a, b, {f: {'texture': '#' + tex, 'uv': [0, 0, 16, 16]} for f, tex in faces.items()},
              np.array([[math.cos(t), -math.sin(t), 0], [math.sin(t), math.cos(t), 0], [0, 0, 1]]), (a + b) / 2)


ALL = ('north', 'south', 'east', 'west', 'up', 'down')


def build(p):
    """p: an empty smokables.Round"""
    h = TOP - BOTTOM
    v = lambda y: 16 * (TOP - y) * PX / 512               # height -> place in the print
    wall(p, (BOTTOM, 0.16), (BOTTOM + 0.18, 0), 'lighter_body', (v(BOTTOM), v(BOTTOM + 0.18)))
    wall(p, (BOTTOM + 0.18, 0), (TOP - 0.16, 0), 'lighter_body', (v(BOTTOM + 0.18), v(TOP - 0.16)))
    wall(p, (TOP - 0.16, 0), (TOP, 0.14), 'lighter_body', (v(TOP - 0.16), v(TOP)))
    lid(p, BOTTOM, 'lighter_base', 'down', 0.16)
    lid(p, TOP, 'lighter_top', 'up', 0.14)
    # chrome hood around the flame: the profile and the holes are in the picture
    wall(p, (TOP, 0), (HOOD, 0), 'lighter_hood', (16, 0), keep=lambda i: 1 <= i <= 14, inside='lighter_hood_in', grow=-0.10)
    # nozzle, flint tube, wheel: two knurled discs and the smooth guard band between them
    p.drum((7.3, TOP, 8), (7.3, 10.6, 8), 0.42, 'smoke_vulcanite', end='smoke_vulcanite', sides=12)
    p.drum((7.3, 10.6, 8), (7.3, 11.35, 8), 0.24, 'lighter_brass', end='lighter_brass', sides=12)
    p.box((8.35, TOP, 7.6), (8.95, 10.9, 8.4), STEEL)
    for z in (7.12, 8.88): p.box((8.42, TOP, z - 0.05), (9.08, 11.62, z + 0.05), STEEL)      # holders of the axle
    axle = lambda z0, z1, r, tex, end: p.drum((8.75, 11.45, z0), (8.75, 11.45, z1), r, tex, start=end, end=end, sides=16)
    axle(7.24, 7.66, 0.82, 'lighter_wheel', 'lighter_wheel_end')
    axle(8.34, 8.76, 0.82, 'lighter_wheel', 'lighter_wheel_end')
    axle(7.66, 8.34, 0.845, STEEL, 'lighter_wheel_end')
    axle(7.0, 9.0, 0.2, STEEL, 'lighter_brass')
    # red lever: thumb rest with grooves, sloping outwards, and its foot
    tilted(p, (8.98, 10.28, 7.16), (10.02, 10.56, 8.84), {f: 'lighter_grooves' if f == 'up' else RED for f in ALL}, -9)
    tilted(p, (9.72, 9.98, 7.16), (9.98, 10.44, 8.84), {f: RED for f in ALL}, -9)
    p.box((8.98, TOP, 7.4), (9.62, 10.4, 8.6), RED)
    return p


# ---------------------------------------------------------------- pictures
class Picture:
    """like px.Canvas for finished pictures"""
    def __init__(self, a): self.a = np.clip(a, 0, 255).astype(np.uint8)
    def image(self): return Image.fromarray(self.a, 'RGBA')


def _rgba(rgb, alpha=None):
    h, w = rgb.shape[:2]
    return Picture(np.dstack([rgb, np.full((h, w), 255.0) if alpha is None else alpha]))


def _grid(n): return np.mgrid[0:n, 0:n][::-1] + 0.5


def _logo(d, cx, cy, k):
    """BiC in its slanted frame with the little man and his pen; k = half the height of the frame in pixels"""
    at = lambda pts: [((cx + (x - 0.22 * y) * k) * SS, (cy + y * k) * SS) for x, y in pts]
    arc = lambda x, y, rx, ry, a0, a1: [(x + rx * math.cos(math.radians(a)), y + ry * math.sin(math.radians(a))) for a in np.linspace(a0, a1, 24)]
    def frame_(w, h, r): return arc(w - r, -h + r, r, r, -90, 0) + arc(w - r, h - r, r, r, 0, 90) + arc(-w + r, h - r, r, r, 90, 180) + arc(-w + r, -h + r, r, r, 180, 270)
    dark = (38, 38, 42)
    d.polygon(at(frame_(2.05, 1.0, 0.42)), WHITE); d.polygon(at(frame_(1.95, 0.90, 0.34)), dark)
    poly = lambda pts, colour=WHITE: d.polygon(at(pts), colour)
    # B
    poly([(-1.68, -0.62), (-1.20, -0.62)] + arc(-1.20, -0.31, 0.32, 0.31, -90, 90) + [(-1.68, 0)])
    poly([(-1.68, -0.06), (-1.16, -0.06)] + arc(-1.16, 0.28, 0.36, 0.34, -90, 90) + [(-1.68, 0.62)])
    poly([(-1.42, -0.40), (-1.24, -0.40)] + arc(-1.24, -0.29, 0.10, 0.11, -90, 90) + [(-1.42, -0.18)], dark)
    poly([(-1.42, 0.12), (-1.20, 0.12)] + arc(-1.20, 0.26, 0.12, 0.14, -90, 90) + [(-1.42, 0.40)], dark)
    # i with its dot, C
    poly([(-0.66, -0.22), (-0.38, -0.22), (-0.38, 0.62), (-0.66, 0.62)]); poly([(-0.66, -0.62), (-0.38, -0.62), (-0.38, -0.36), (-0.66, -0.36)])
    poly(arc(0.32, 0, 0.52, 0.64, 45, 315) + arc(0.32, 0, 0.26, 0.38, 315, 45))
    # the man: round head, body, legs, the pen behind his back
    poly([(0.98, 0.34), (1.62, -0.72), (1.72, -0.62), (1.08, 0.42)])
    poly(arc(1.32, -0.40, 0.23, 0.23, 0, 360), dark); poly(arc(1.32, -0.40, 0.19, 0.19, 0, 360))
    poly([(1.14, -0.14), (1.50, -0.14), (1.60, 0.26), (1.04, 0.26)])
    for x in (1.10, 1.36): poly([(x, 0.26), (x + 0.17, 0.26), (x + 0.17, 0.62), (x, 0.62)])


def body():
    """once around, black glossy plastic: the light of a room in it, logo in front (middle), small print at the back"""
    n = 512
    im = Image.new('RGB', (n * SS, n * SS), (38, 38, 42))
    d = ImageDraw.Draw(im)
    _logo(d, n / 2, 0.30 * n, 33)
    font = ImageFont.load_default(11 * SS)
    for cx in (0, n):                                     # the back is where the picture begins and ends
        for i, line in enumerate(('WARNING', 'KEEP AWAY FROM', 'CHILDREN', 'EXTINGUISH', 'AFTER USE')):
            d.text((cx * SS, (0.40 * n + i * 16) * SS), line, (188, 188, 192), font, 'mm')
    a = np.array(im.resize((n, n), Image.LANCZOS)).astype(float)
    x, y = _grid(n)
    u, t = x / n, y * ROUND / 512 / (TOP - BOTTOM)        # around, 0 = top .. 1 = bottom
    shine = 0
    for at, w, k in ((0.385, 0.012, 74), (0.415, 0.035, 26), (0.655, 0.02, 22), (0.18, 0.03, 20), (0.86, 0.018, 44), (0.89, 0.04, 14)):
        ends = np.clip((t - 0.05) / 0.05, 0, 1) * np.clip((0.95 - t) / 0.07, 0, 1)
        shine = shine + k * np.exp(-(((u - at) / w) ** 2)) * ends
    side = 0.80 + 0.20 * np.cos((u - 0.5) * 4 * math.pi)  # the narrow sides are darker
    a = a * side[:, :, None] + shine[:, :, None] + np.random.default_rng(2).normal(0, 0.8, (n, n, 1))
    a += (34 * np.exp(-((t - 0.018) / 0.008) ** 2) + 22 * np.exp(-((t - 0.965) / 0.008) ** 2) - 18 * np.exp(-((t - 0.94) / 0.006) ** 2))[:, :, None]      # rounded rims, seam of the base
    return _rgba(np.maximum(a, 12))


def _disc(inner):
    x, y = _grid(128)
    r = np.hypot(x / 64 - 1, y / 64 - 1)
    return _rgba(inner(x, y, r), np.where(r <= 1, 255.0, 0))


def top():
    """black plastic, the well around the nozzle"""
    return _disc(lambda x, y, r: np.repeat((34 + 26 * np.exp(-((r - 0.93) / 0.04) ** 2) - 14 * (r < 0.8))[:, :, None], 3, 2))


def base():
    """bottom: ring, filling valve"""
    def f(x, y, r):
        v = np.hypot(x - 64, (y - 64) * RZ / RX)          # round in spite of the oval
        a = np.repeat((36 + 24 * np.exp(-((r - 0.9) / 0.04) ** 2) - 12 * (r < 0.82))[:, :, None], 3, 2)
        a[v < 14] = (150, 152, 158); a[v < 9] = (84, 84, 90); a[v < 4] = (28, 28, 32)
        return a
    return _disc(f)


def _chrome(t):
    """reflections across a polished sheet; t = 0..1"""
    stops = np.array([0, 0.08, 0.2, 0.3, 0.42, 0.5, 0.62, 0.72, 0.86, 1])
    return np.interp(t, stops, np.array([120, 236, 196, 118, 168, 252, 206, 128, 214, 140]))


def hood(inside=False):
    """The picture goes once around as well, the hood covers its first half (back, west, front). High at the flame, lower and curved towards the wheel, an oval hole on each side."""
    n = 256
    x, y = _grid(n)
    u, t = x / n, y / n                                   # t: 0 = top
    from_flame = np.abs(u - 0.25) / 0.25                  # 0 = narrow side at the flame, 1 = level with the middle
    tone = _chrome((u * 4) % 1) * (0.92 - 0.14 * t)
    if inside: tone = 96 - 40 * t + 26 * np.exp(-((from_flame - 0.3) / 0.12) ** 2)
    line = 0.02 + 0.40 * np.clip((from_flame - 0.45) / 0.55, 0, 1) ** 2
    tone = tone + 46 * np.exp(-((t - line) / 0.018) ** 2) + 30 * np.exp(-((t - 0.95) / 0.02) ** 2) - 42 * np.exp(-((t - 0.90) / 0.018) ** 2)
    alpha = np.where(t > line, 255.0, 0)
    for at in (0.09, 0.41):                               # holes
        q = np.hypot((u - at) / 0.036, (t - 0.58) / 0.13)
        tone = np.where(q < 1.35, tone * 0.72, tone)
        alpha = np.where(q < 1, 0, alpha)
    a = np.dstack([tone * 0.985, tone, tone * 1.03])
    if not inside: a[..., 0] += 10 * np.clip(0.3 - t, 0, 1); a[..., 2] += 26 * np.exp(-(((t - 0.1) / 0.07) ** 2)) * np.exp(-((from_flame / 0.5) ** 2))      # blue of the heat
    return _rgba(a, alpha)


def chrome():
    x, y = _grid(64)
    tone = _chrome(((x / 64) * 0.9 + y / 64 * 0.25) % 1)
    return _rgba(np.dstack([tone * 0.985, tone, tone * 1.03]))


def wheel():
    """knurled steel: teeth across, crossed by fine grooves"""
    x, y = _grid(128)
    tooth = (x % 5) / 5
    tone = np.where(tooth < 0.4, 176, np.where(tooth < 0.7, 104, 52)) - 34 * ((y + x * 0.8) % 11 < 2)
    return _rgba(np.repeat(tone[:, :, None].astype(float), 3, 2) * np.array([0.98, 1, 1.03]))


def wheel_end():
    def f(x, y, r):
        tone = 128 + 40 * np.sin(np.arctan2(y - 64, x - 64) * 2 + 0.8) + 10 * np.sin(r * 60)
        tone = np.where(r > 0.88, 74, np.where(r < 0.3, 58, tone))
        return np.dstack([tone * 0.98, tone, tone * 1.03])
    return _disc(f)


def brass():
    x, y = _grid(32)
    tone = _chrome(x / 32)[:, :, None] / 255
    return _rgba(np.array([232, 184, 92]) * (0.45 + 0.6 * tone))


def lever(grooves):
    """red plastic; the thumb rest has grooves across"""
    x, y = _grid(64)
    tone = 1 + 0.16 * np.exp(-((y - 8) / 7) ** 2) - 0.18 * (y / 64)
    if grooves: tone = 1.05 + np.where((x > 16) & (x < 58), np.where((x - 16) % 8 < 3, -0.34, np.where((x - 16) % 8 < 4.5, 0.20, 0)), 0)
    return _rgba(np.array([216, 28, 36]) * tone[:, :, None] + 34 * np.maximum(tone - 1, 0)[:, :, None])


def textures():
    return {'lighter_body': body(), 'lighter_top': top(), 'lighter_base': base(), 'lighter_hood': hood(), 'lighter_hood_in': hood(True), 'lighter_chrome': chrome(),
            'lighter_wheel': wheel(), 'lighter_wheel_end': wheel_end(), 'lighter_brass': brass(), 'lighter_button': lever(False), 'lighter_grooves': lever(True)}


# ---------------------------------------------------------------- icon
def icon():
    ic = Icon()
    black, steel, red = Mat('#28282d', dark=0.6, light=0.38, outline='#0c0c10'), Mat('#c4cad2', dark=0.6, light=0.7), Mat('#d8242c')
    ic.shape(rbox(16, 21.2, 5.6, 9.6, 2.0), black, r=3, spec=0.5, gloss=12)
    ic.shape(rbox(19.9, 10.4, 2.4, 1.5, 0.6), red, r=1.1)
    ic.shape(circle(18.3, 8.0, 2.5), Mat('#7d828c'), r=1.4)
    for x, y in ((17, 6), (19, 6), (18, 7), (20, 7), (17, 8), (19, 8), (18, 9), (20, 9)): ic.px(x, y, hx('#3a3d44'))
    ic.shape(rbox(13.2, 8.6, 2.8, 3.2, 0.5), steel, r=1.2, spec=0.4)
    for x, y in ((13, 8), (13, 9)): ic.px(x, y, hx('#3a3d44'))                            # hole in the hood
    ic.shape(smooth(1.5, ellipse(13.2, 2.4, 1.9, 3.0), circle(13.2, 3.8, 1.9)), Mat('#ff8c1a', light=0.9), r=1.6, tone=0.15, outline=False)
    ic.shape(ellipse(13.2, 3.4, 0.9, 1.5), Mat('#fff2a0', light=0.9), r=1, tone=0.2, outline=False)
    white = hx('#f4f4f6')
    for y, row in enumerate(('##..#..##', '#.#...#..', '##..#.#..', '#.#.#.#..', '##..#..##')):      # BiC
        for x, c in enumerate(row):
            if c == '#': ic.px(12 + x, 19 + y, white)
    return ic


def preview(path):
    import smokables
    from plants3d import picture
    tex = {k: v.a for k, v in smokables.all_item_textures().items()}
    m = smokables.model(smokables.lighter())
    sheet = Image.new('RGBA', (2110, 1410), (139, 139, 139, 255))
    sheet.paste(Image.fromarray(tex['lighter_body']), (4, 4))
    for i, k in enumerate(k for k in textures() if k != 'lighter_body'):
        im = Image.fromarray(tex[k], 'RGBA').resize((250, 250), Image.NEAREST)
        sheet.alpha_composite(im, (524 + i % 4 * 258, 4 + i // 4 * 258))
    sheet.alpha_composite(icon().image().convert('RGBA').resize((512, 512), Image.NEAREST), (1580, 4))
    for i, (v, zoom, focus) in enumerate((((205, 14), 1.6, (8, 7, 8)), ((160, 38), 3.6, (8, 10.8, 8)), ((20, 20), 1.6, (8, 7, 8)))):
        sheet.paste(picture([(m, (0, 0, 0))], tex, v, 620, zoom, focus), (4 + i * 700, 780))
    sheet.save(path)
    print(len(m['elements']), 'elements', sum(len(e['faces']) for e in m['elements']), 'faces')


if __name__ == '__main__':
    if sys.argv[1:2] != ['preview'] or len(sys.argv) != 3: sys.exit(__doc__)
    preview(sys.argv[2])
