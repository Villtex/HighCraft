"""The Glock, its switch and the ammunition: model, texture, sounds, texts and data. Fabric version only (new content after 1.4.0).

  python3 tools/glock.py model              writes the .obj and the texture to fabric/src/main/resources
  python3 tools/glock.py preview <folder>   the same, plus pictures without starting the game
  python3 tools/glock.py sounds             writes the .ogg files (ffmpeg)

The JSON files (files()) are written by tools/port/convert_data.py together with everything else.
Measures are millimetres on the outside of the pistol: x = 0 back of the slide, y = 0 its lower edge, z = 0 the middle.
"""
import math
import subprocess
import sys
from concurrent.futures import ProcessPoolExecutor
from functools import partial
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

from mesh import Mesh, bake, ccw, circle, fillet, obj, render

RES = Path(__file__).resolve().parents[1] / 'fabric/src/main/resources/assets/highcraft'
SW, SH = 12.7, 25.0             # slide: half width, height
SHADOWS = [('slide', 'frame', 'trigger', 'magazine'), ('switch',), ('barrel',), ('casing',), ('ammo',)]


# ---------------------------------------------------------------- shape
def slide_ring(w=SW, d=0.0):
    """Cross-section (z, y) of the slide; d shrinks it (rounded ends), w is the half width of the flat sides (serrations)."""
    s = min(w, SW - d)
    right = [(SW - 1.6 - d, d), (s, 1.4 + d), (s, 18.6), (SW - 1.0 - max(d, 0), 21.4), (SW - 3.4 - d, 24.1 - d), (SW - 5.4 - d, SH - d)]
    return np.array(right + [(-z, y) for z, y in right[::-1]])


def slide(m):
    ends = lambda at, sign: [(at + sign * o, slide_ring(d=d)) for o, d in ((0, 1.6), (0.35, 0.75), (1.0, 0.2), (1.7, 0))]
    def serrations(x0, n):
        out = []
        for k in range(n):
            x = x0 + k * 3.7
            out += [(x, slide_ring()), (x + 0.5, slide_ring(SW - 0.95)), (x + 1.75, slide_ring(SW - 0.95)), (x + 2.25, slide_ring())]
        return out
    m.loft('slide', 'slide', 'x', ends(0, 1) + serrations(7, 9) + [(71, slide_ring())])
    # ejection port: open to the right and at the top
    port = [(-SW + 1.6, 0), (SW - 1.6, 0), (SW, 1.4), (SW, 9.6), (SW - 0.5, 10.2), (-7.9, 10.2), (-7.9, SH), (-SW + 5.4, SH), (-SW + 3.4, 24.1),
            (-SW + 1.0, 21.4), (-SW, 18.6), (-SW, 1.4)]
    m.loft('slide', 'slide', 'x', [(71, np.array(port, float)), (108, np.array(port, float))])
    m.loft('slide', 'slide', 'x', [(108, slide_ring())] + serrations(141, 6) + ends(186, -1)[::-1])
    m.plate('slide', 'steel', [(72, 11), (72, 13.6), (87, 13.6), (87, 11)], 11.2, 12.9, 0.4)                # extractor
    m.loft('slide', 'polymer', 'x', [(-0.5, slide_ring(d=2.4)), (0.4, slide_ring(d=2.0))])                  # back plate
    # sights
    front = fillet([(168, 24.6), (175.6, 24.6), (175.6, 26.2), (173.6, 29.9, 0.6), (168.4, 29.9, 0.4)])
    m.plate('slide', 'sight', front, -1.9, 1.9, 0.3, 1)
    notch = [(-9.6, 24.4), (9.6, 24.4), (9.2, 28.0), (7.6, 30.2), (1.9, 30.2), (1.9, 27.0), (-1.9, 27.0), (-1.9, 30.2), (-7.6, 30.2), (-9.2, 28.0)]
    m.loft('slide', 'sight', 'x', [(4.6, np.array(notch) * (0.97, 1)), (5.0, np.array(notch)), (10.5, np.array(notch)), (14, np.array(notch) * (1, 1) - (0, 0.6))])


def barrel(m):
    c = (0, 15.6)
    m.turned('barrel', 'barrel', 'x', [(106, 6.9), (187.0, 6.9), (187.8, 6.4), (188.1, 5.6), (187.9, 4.7), (187.2, 4.5), (168, 4.4)], c, 28)
    hood = [(-7.4, 6), (8.6, 6), (8.6, 20.5), (6.4, 24.0), (4.8, 24.7), (-7.4, 24.7)]
    m.loft('barrel', 'barrel', 'x', [(71.6, np.array(hood)), (106.6, np.array(hood)), (107.6, np.array(hood) * (0.96, 1) - (0, 0.8))])
    m.turned('frame', 'polymer', 'x', [(150, 3.3), (185.4, 3.3), (186.4, 2.9), (186.4, 1.3), (185.4, 1.2)], (0, 4.7), 18)    # guide rod


def grip_ring(y, n=36):
    """Horizontal cut (z, x) through the grip: flat sides, round back strap, a little flatter in front."""
    ys = [-107, -101, -98, -92, -84, -75, -64, -53, -42, -33, -24, -17, -10]
    back = np.interp(-y, [-v for v in ys[::-1]], [-19.4, -18.8, -18.0, -16.6, -14.4, -10.6, -5.4, -1.0, 2.6, 4.8, 5.6, 4.6, 1.0][::-1])
    front = np.interp(-y, [-v for v in ys[::-1]], [36.6, 35.0, 35.0, 37.0, 40.2, 43.8, 48.2, 52.6, 57.2, 61.0, 64.0, 66.0, 67.0][::-1])
    w = np.interp(-y, [-v for v in ys[::-1]], [15.6, 15.3, 14.9, 14.9, 15.0, 15.1, 15.1, 15.0, 14.7, 14.0, 13.2, 12.7, 12.3][::-1])
    a = np.arange(n) * 2 * math.pi / n
    c, s = np.cos(a), np.sin(a)
    r = 13.5                                                            # length of the round part in front and behind
    x = np.where(s > 0, front - r * 0.85 + r * 0.85 * np.abs(s) ** 0.75, back + r - r * np.abs(s) ** 0.8)
    x = np.where(np.abs(s) < 1e-9, (front + back) / 2, x)
    return np.stack([w * np.sign(c) * np.abs(c) ** 0.42, x], 1)


def frame(m):
    ys = [-101.5, -100.6, -98, -94, -89, -84, -79, -74, -69, -64, -58, -52, -46, -40, -35, -30, -25, -21, -17, -13, -9]
    slope = lambda y: np.interp(y, [-101.5, -80], [1, 0]) * 0.09        # the lower edge drops towards the front
    rings = []
    for y in ys:
        p = grip_ring(y)
        if y == ys[0]:
            p = (p - p.mean(0)) * 0.985 + p.mean(0)
        rings.append((y, p))
    m.loft('frame', 'grip', 'y', rings)
    # upper part with dust cover, tang and the back of the trigger guard
    top = fillet([(-4.6, -0.5, 1), (174.4, -0.5, 0.8), (174.4, -11.5, 2), (171.5, -14.6, 3), (152.6, -14.6), (152.0, -11.9), (147.0, -11.9), (146.4, -14.6),
                  (129, -14.6, 3), (124, -16.6, 6), (81, -16.6, 9), (72, -27, 9), (71, -41, 5), (62, -43.4, 3), (56, -41), (34, -16), (9, -15.6), (3.4, -13.8, 5), (-7.6, -10.2, 1.6), (-7.2, -5.2, 2)])
    m.plate('frame', 'polymer', top, -SW + 0.1, SW - 0.1, 1.5, 2)
    m.plate('frame', 'steel', [(-1, -3), (172, -3), (172, 1.5), (-1, 1.5)], -10.6, 10.6, 0.3, 1)            # rails, close the gap to the slide
    for z in (1, -1):                                                   # rail for lights along the dust cover
        a, b = sorted((z * 11.5, z * 13.1))
        m.plate('frame', 'polymer', fillet([(131, -6.2, 0.8), (172.5, -6.2, 0.8), (172.5, -9.0, 0.8), (131, -9.0, 0.8)]), a, b, 0.4, 1)
    guard = fillet([(127.5, -12), (129.6, -18, 5), (126.6, -30, 14), (127.2, -40.5, 4), (124.8, -47.4, 5), (112, -48.2, 10), (76, -47.6, 14), (58, -40, 8), (56, -28),
                    (66, -28), (70.6, -38, 8), (78, -43.0, 9), (112, -43.6, 8), (121.2, -42.6, 5), (121.8, -30, 14), (123.0, -20, 6), (119, -14.5, 5), (112, -12)], 6)
    m.plate('frame', 'polymer', guard, -6.4, 6.4, 2.0, 3)
    # controls
    stop = fillet([(47, -2.4, 1.5), (66, -2.6), (79, -5.4, 1.2), (79, -8.2, 1.2), (64, -6.2), (47, -5.8, 1.5)])
    m.plate('frame', 'steel', stop, -SW - 1.5, -SW + 0.5, 0.5, 1)
    m.plate('frame', 'steel', fillet([(46.4, -1.6, 1), (53.4, -1.8, 1), (53.4, -6.4, 1), (46.4, -6.2, 1)]), -SW - 2.6, -SW, 0.5, 1)
    for z in (1, -1):
        a, b = sorted((z * (SW - 0.6), z * (SW + 1.0)))
        m.plate('frame', 'steel', fillet([(95, -3.6, 0.8), (103.5, -3.6, 0.8), (103.5, -7.2, 0.8), (95, -7.2, 0.8)]), a, b, 0.4, 1)     # slide lock
    m.plate('frame', 'polymer', fillet([(58.0, -26.5, 2.4), (67.4, -26.5, 2.4), (66.0, -35.5, 2.4), (56.6, -35.5, 2.4)]), -15.9, -11, 0.8, 2)   # magazine catch
    for z in (1, -1):
        for x, y, r in ((77.5, -11.2, 2.0), (62.5, -9.4, 1.8), (13.5, -11.0, 1.7)):
            a = z * (SW + 0.12)
            m.turned('frame', 'pin', 'z', sorted([(a, r - 0.4), (a - z * 0.12, r), (a - z * 2, r)]), (x, y), 16)


def trigger(m):
    blade = fillet([(80.5, -11), (90, -11), (90.6, -17, 6), (89.6, -25, 9), (94.6, -36.4, 1.6), (91.4, -37.8, 1.6), (86.0, -31, 8), (82.4, -20, 8)], 5)
    m.plate('trigger', 'polymer', blade, -3.9, 3.9, 1.2, 2)
    lever = fillet([(84, -14), (91.4, -14), (91.9, -18, 5), (90.7, -25, 8), (94.2, -33.4, 1), (90, -33), (84, -20)], 5)
    m.plate('trigger', 'steel', lever, -1.25, 1.25, 0.4, 1)


def magazine(m):
    base = fillet([(-20.6, -101.7, 1.5), (37.4, -101.7, 1.0), (44.0, -103.4, 2), (44.6, -107.0, 2.5), (41, -109.6, 2), (-19.4, -109.6, 3), (-22.0, -105.5, 2.5)])
    m.plate('magazine', 'polymer', base, -15.2, 15.2, 2.2, 3)
    body = [(-14, -103), (30, -103), (66, -12), (22, -12)]
    m.plate('magazine', 'mag', fillet([(x, y, 2) for x, y in body]), -10.8, 10.8, 1.5, 2)
    m.loft('magazine', 'brass', 'x', [(28, circle(4.6, 14, 0, -9.5)), (50, circle(4.6, 14, 0, -8.5))])


def switch(m):
    """Stands in for the back plate: a block with a selector pin through it. Outside only, a toy for the game."""
    box = lambda d: np.array(ccw(fillet([(-8.6 + d, 3 + d, 1.4), (8.6 - d, 3 + d, 1.4), (8.6 - d, 21.6 - d, 2.4), (-8.6 + d, 21.6 - d, 2.4)], 3)))
    m.loft('switch', 'gold', 'x', [(-12.6, box(1.3)), (-12.2, box(0.5)), (-11.4, box(0)), (-4.6, box(0)), (-4.2, box(0.7)), (-3.4, box(0.7)), (-3.0, box(0)), (0.2, box(0))])
    m.loft('switch', 'polymer', 'x', [(-1.6, slide_ring(d=1.2)), (-1.2, slide_ring(d=0.6)), (0.3, slide_ring(d=0.6))])
    knob = [(-13.6, 2.6), (-13.2, 3.3), (-10.4, 3.3), (-10.2, 2.4), (10.2, 2.4), (10.4, 3.3), (13.2, 3.3), (13.6, 2.6)]
    m.turned('switch', 'steel', 'z', knob, (-7.4, 12.6), 18)
    m.plate('switch', 'steel', fillet([(-9.4, 20.6), (-5.4, 20.6), (-6.2, 25.4, 1), (-9.0, 25.4, 1)]), -2.2, 2.2, 0.5, 1)


def cartridge(m, part, x, z, y=0, bullet=True):
    case = [(0, 4.3), (0.4, 4.95), (1.3, 4.95), (1.6, 4.2), (2.5, 4.2), (3.1, 4.9), (19, 4.75)]
    if bullet:
        m.turned(part, 'brass', 'y', [(y + a, r) for a, r in case + [(19.15, 4.5)]], (z, x), 20)
        nose = [(19.0, 4.5), (22.5, 4.4), (25, 3.9), (27, 3.1), (28.6, 2.0), (29.5, 0.9)]
        m.turned(part, 'copper', 'y', [(y + a, r) for a, r in nose], (z, x), 20)
    else:
        m.turned(part, 'brass', 'x', [(x + a, r) for a, r in case + [(19.1, 4.3), (17, 4.2)]], (z, y), 14)


def build():
    m = Mesh()
    for f in (slide, barrel, frame, trigger, magazine, switch):
        f(m)
    cartridge(m, 'casing', 80, 0, 16, bullet=False)
    for x, z in ((0, -5.6), (9.8, 0), (-0.4, 5.4)):
        cartridge(m, 'ammo', x, z)
    return m


# ---------------------------------------------------------------- paint
def _text(lines, w, h, scale=10):
    """[(text, x, y, height in mm, bold)] -> alpha picture, x to the right, y down."""
    im = Image.new('L', (int(w * scale), int(h * scale)))
    d = ImageDraw.Draw(im)
    for text, x, y, size, bold in lines:
        d.text((x * scale, y * scale), text, 255, ImageFont.load_default(size * scale * 1.35), stroke_width=int(bold * scale), stroke_fill=255)
    return np.asarray(im, float) / 255


def _stamp(im, u, v, scale=10):
    i, j = (v * scale).astype(int), (u * scale).astype(int)
    ok = (i >= 0) & (i < im.shape[0]) & (j >= 0) & (j < im.shape[1])
    out = np.zeros(len(u))
    out[ok] = im[i[ok], j[ok]]
    return out


LEFT = _text([('GLOCK 17', 0, 0.2, 5.2, 0.12), ('AUSTRIA', 35, 0.4, 2.6, 0.02), ('9x19', 35, 3.8, 2.6, 0.02)], 60, 9)
RIGHT = _text([('HC-420', 0, 0, 2.7, 0.03)], 20, 5)
LX = 2.5                        # middle of the logo on the grip, along the slanted grip
LOGO = _text([('GLOCK', 1.9, 1.3, 2.9, 0.12)], 16, 7)


def _noise(p, seed=1):
    q = np.floor(p * 3.1).astype(np.int64)
    h = (q[:, 0] * 73856093) ^ (q[:, 1] * 19349663) ^ (q[:, 2] * 83492791) ^ seed
    return ((h * 2654435761) % 1000003) / 1000003 - 0.5


def _brushed(p, axis=1):
    return np.sin(p[:, axis] * 9.1) * 0.5 + np.sin(p[:, axis] * 23.7 + 1) * 0.5


COLOR = {'slide': (88, 89, 94), 'steel': (98, 100, 107), 'pin': (118, 120, 126), 'polymer': (62, 63, 67), 'grip': (64, 65, 69), 'sight': (46, 47, 51),
         'barrel': (168, 170, 176), 'mag': (92, 94, 100), 'gold': (226, 174, 70), 'brass': (214, 168, 80), 'copper': (196, 114, 72)}
WEAR = {'slide': 62, 'steel': 60, 'pin': 40, 'polymer': 26, 'grip': 24, 'sight': 22, 'barrel': 60, 'mag': 40, 'gold': 60, 'brass': 60, 'copper': 50}


def paint(mat, p, n, edge, shade):
    x, y, z = p.T
    c = np.repeat(np.array([COLOR[mat]], float), len(p), 0)
    # sky above, dark ground below: gives metal and polymer their shape without real reflections
    sky = 0.90 + 0.16 * n[:, 1] + 0.10 * np.maximum(0, n[:, 1]) * (1 - np.maximum(0, n[:, 1])) * 4
    metal = mat not in ('polymer', 'grip', 'sight')
    side = np.abs(n[:, 2]) > 0.88
    if metal:
        c *= (1 + 0.018 * _brushed(p, 0 if mat == 'gold' else 1))[:, None]
    else:
        c *= (1 + 0.07 * _noise(p))[:, None]
    if mat == 'slide':
        c *= np.where(side, 0.94 + 0.012 * (y - 4), 1)[:, None]         # soft sheen over the flat sides
        ink = np.where(n[:, 2] < -0.9, _stamp(LEFT, 128 - x, 15.4 - y), 0) + np.where(n[:, 2] > 0.9, _stamp(RIGHT, x - 114, 8.6 - y), 0)
        c = c * (1 - ink[:, None]) + np.array([188, 190, 194]) * ink[:, None]
    if mat == 'grip':
        # rows of small raised squares, leaving room for the thumb, the logo and the edges
        round_ = np.abs(n[:, 0]) > 0.75                                 # front and back: count across, not along
        gx, gy = np.where(round_, z, x + 0.40 * (y + 42)), y
        cell = np.stack([(gx / 1.9) % 1, (gy / 1.9) % 1], 1) - 0.5
        d = np.abs(cell).max(1)
        area = (y < -31) & (y > -97) & ~((np.abs(gx - LX) < 9.8) & (np.abs(y + 86) < 4.6) & side) & ~((y > -41) & side & (gx > 34))
        bump = np.where(d < 0.31, 1.0 + 0.55 * (cell[:, 1] > 0.12) + 0.25 * (cell[:, 0] > 0.12), 0.52)
        c *= np.where(area, bump, 1.05)[:, None]
        u = np.where(z < 0, LX + 7.9 - gx, gx - LX + 7.9)
        ring = np.hypot((gx - LX) / 8.6, (y + 86) / 3.5)
        logo = np.where(side, np.maximum(_stamp(LOGO, u, -(y + 86) + 3.4), (np.abs(ring - 1) < 0.045) * 1.0), 0)
        c += 46 * logo[:, None]
    if mat == 'sight':
        dot = (n[:, 0] < -0.8) & (np.hypot(z, y - 28.0) < 1.35) & (x > 100)
        u_shape = (n[:, 0] < -0.8) & (x < 20) & (np.abs(z) < 3.3) & (y > 25.7) & ~((np.abs(z) < 2.3) & (y > 26.6))
        c[dot | u_shape] = (232, 234, 228)
    if mat == 'polymer':
        plate = (np.abs(x - 112) < 9) & (np.abs(y + 13.4) < 1.2) & (n[:, 1] < -0.8)
        c[plate] = (120, 122, 126)
    if mat == 'barrel':
        r = np.hypot(z, y - 15.6)
        c[(x > 160) & (r < 4.62)] = (14, 14, 16)
        c *= (0.98 + 0.02 * np.sin(x * 2.2))[:, None]
    if mat == 'mag':
        holes = side & (np.abs((np.abs(y + 12) / 7.5) % 1 - 0.5) < 0.16) & (np.abs(x - 0.396 * (y + 103) + 6) < 1.4) & (y > -95)
        c[holes] = (150, 118, 60)
    if mat == 'brass':
        c *= (0.92 + 0.10 * np.sin(y * 0.8 + 1))[:, None]
    wear = np.clip((edge - 0.22) * 1.5, 0, 1)
    c = c * (sky * shade * (1 + np.clip(edge, -1, 0) * 0.35))[:, None] + (wear * WEAR[mat] * (0.55 + 0.45 * shade) * (0.8 + 0.5 * _noise(p, 7)))[:, None]
    return c


# ---------------------------------------------------------------- output
def model(preview=None):
    m = build()
    tex, uvs = bake(m, paint, 2048, SHADOWS)
    for path in ('gun', 'textures/gun'):
        (RES / path).mkdir(parents=True, exist_ok=True)
    (RES / 'gun/glock.obj').write_text(obj(m, uvs, 'generated by tools/glock.py'))
    tex.save(RES / 'textures/gun/glock.png', optimize=True)
    tex.resize((512, 512), Image.BOX).save(RES / 'textures/gun/glock_small.png', optimize=True)
    flash()
    if preview:
        out = Path(preview)
        out.mkdir(parents=True, exist_ok=True)
        gun = ['slide', 'barrel', 'frame', 'trigger', 'magazine']
        back = {'slide': (-34, 0, 0), 'switch': (-34, 0, 0)}
        views = {'left': ((0, 0), gun), 'right': ((180, 0), gun), 'back_right': ((145, 22), gun + ['switch']), 'front_left': ((40, 15), gun + ['switch']),
                 'open': ((-40, 25), gun + ['switch'], back), 'ammo': ((30, 20), ['ammo']), 'switch': ((-40, 25), ['switch'])}
        with ProcessPoolExecutor(3) as pool:
            for name, picture in zip(views, pool.map(partial(_view, m, uvs, tex), views.values())):
                picture.save(out / f'{name}.png')


def _view(m, uvs, tex, v): return render(m, uvs, tex, v[0], v[1], move=v[2] if len(v) > 2 else None)


def flash():
    """Muzzle flash: a hot core and a few uneven tongues."""
    y, x = np.mgrid[-1:1:128j, -1:1:128j]
    r, a = np.hypot(x, y), np.arctan2(y, x)
    tongues = 0.5 + 0.26 * np.cos(5 * a + 0.6) + 0.16 * np.cos(3 * a + 2) + 0.08 * np.cos(11 * a)
    f = np.clip(1 - r / np.maximum(tongues, 0.12), 0, 1) ** 1.3 + np.exp(-(r / 0.16) ** 2)
    f *= np.clip((1 - r) * 6, 0, 1)
    rgba = np.stack([np.ones_like(f), 0.42 + 0.75 * f, 0.10 + 0.95 * f ** 1.8, f * 1.9], -1)
    Image.fromarray((np.clip(rgba, 0, 1) * 255).astype(np.uint8)).save(RES / 'textures/gun/flash.png', optimize=True)


# ---------------------------------------------------------------- sounds
def shot(rng):
    from gen_sounds import band, curve, noise, place, secs, tone
    t = secs(0.95)
    n = len(t)
    x = 3.2 * noise(rng, n) * np.exp(-t / 0.0045)                                                       # crack
    x += 2.0 * band(noise(rng, n), 300, 5200) * np.exp(-t / 0.028)
    x += 1.7 * tone(t, 62 + 150 * np.exp(-t / 0.012), (1, 2), 0.05)                                     # thump
    x += 0.42 * band(noise(rng, n), 110, 1500) * curve(t, (0, 0), (0.012, 1), (0.12, 0.42), (0.4, 0.12), (0.95, 0))     # echo
    c = secs(0.03)
    place(x, tone(c, 2900, (1, 1.7, 2.6), 0.005) + band(noise(rng, len(c)), 2500, 9000) * np.exp(-c / 0.004), 0.05, 0.35)   # slide
    x = np.tanh(1.5 * x / np.abs(x).max() * 2.2)
    k = int(0.05 * 44100)
    x[-k:] *= np.linspace(1, 0, k)
    return x * 0.92


def _click(x, at, hz, gain, rng, length=0.02):
    from gen_sounds import band, noise, place, secs, tone
    c = secs(0.09)
    place(x, tone(c, hz, (1, 1.63, 2.71, 3.9), length) * 0.6 + band(noise(rng, len(c)), 1200, 8000) * np.exp(-c / (length * 0.45)), at, gain)


def empty(rng):
    x = np.zeros(int(0.16 * 44100))
    _click(x, 0.004, 2300, 1, rng, 0.006)
    return x / np.abs(x).max() * 0.5


def reload(rng):
    """In time with the animation: magazine out, new one in, slide forward."""
    from gen_sounds import band, curve, noise, secs
    t = secs(1.6)
    x = 0.10 * band(noise(rng, len(t)), 1500, 6000) * curve(t, (0, 0), (0.18, 0), (0.24, 1), (0.42, 0), (0.78, 0), (0.92, 0.9), (0.98, 0), (1.6, 0))
    _click(x, 0.15, 1500, 0.6, rng, 0.010)
    _click(x, 0.98, 760, 1.0, rng, 0.018)
    _click(x, 1.27, 1150, 0.9, rng, 0.014)
    _click(x, 1.33, 620, 1.1, rng, 0.022)
    return x / np.abs(x).max() * 0.7


def attach(rng):
    x = np.zeros(int(0.35 * 44100))
    _click(x, 0.01, 1300, 0.7, rng, 0.012)
    _click(x, 0.14, 850, 1.0, rng, 0.016)
    return x / np.abs(x).max() * 0.55


SOUNDS = {'shot': (shot, 'Glock fires'), 'empty': (empty, 'Glock clicks'), 'reload': (reload, 'Glock is reloaded'), 'attach': (attach, 'Switch clicks into place')}


def sounds():
    (RES / 'sounds/glock').mkdir(parents=True, exist_ok=True)
    for name, (make, _) in SOUNDS.items():
        x = make(np.random.default_rng(sum(map(ord, name))))
        subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 's16le', '-ar', '44100', '-ac', '1', '-i', '-', '-map_metadata', '-1', '-fflags', '+bitexact',
                        '-flags:a', '+bitexact', '-c:a', 'libvorbis', '-q:a', '4', RES / f'sounds/glock/{name}.ogg'],
                       input=(np.clip(x, -1, 1) * 32767).astype('<i2').tobytes(), check=True)


# ---------------------------------------------------------------- texts and data
LANG = {
    'item.highcraft.glock': 'Glock 17',
    'item.highcraft.glock_switch': 'Glock Switch',
    'item.highcraft.pistol_ammo': '9mm Rounds',
    'tooltip.highcraft.glock.ammo': 'Magazine: %s/%s',
    'tooltip.highcraft.glock.semi': 'Semi-automatic, right-click to shoot',
    'tooltip.highcraft.glock.auto': 'Fully automatic, hold right-click',
    'tooltip.highcraft.glock.remove': 'Right-click it in the inventory to take the switch off',
    'tooltip.highcraft.glock_switch': 'Makes a Glock fully automatic. Right-click a Glock with it in the inventory, or craft them together.',
    'tooltip.highcraft.pistol_ammo': 'Ammunition for the Glock',
    'key.highcraft.reload': 'Reload Glock',
    'key.highcraft.inspect': 'Inspect Glock or sword (with Ctrl)',
    'message.highcraft.no_ammo': 'No 9mm rounds left',
    'death.attack.highcraft.gunshot': '%1$s was shot',
    'death.attack.highcraft.gunshot.player': '%1$s was shot by %2$s',
    'death.attack.highcraft.gunshot.item': '%1$s was shot by %2$s using %3$s',
    'phone.highcraft.robbery': 'sorry bro. nothing personal, i need it more than u',
    **{f'subtitles.highcraft.glock.{k}': text for k, (_, text) in SOUNDS.items()},
}


def _special(parts, small=True, animated=False, **more):
    texture = 'highcraft:textures/gun/glock' + ('_small' if small else '') + '.png'
    return {'type': 'minecraft:special', 'base': more.pop('base'), 'model': {'type': 'highcraft:gun', 'parts': parts, 'texture': texture, 'animated': animated, 'first_person': not small}}


def _pose(rotation, translation, scale): return {'rotation': rotation, 'translation': translation, 'scale': [scale] * 3}


def _recipe(category, pattern, key, result, count=1):
    return {'type': 'minecraft:crafting_shaped', 'category': category, 'pattern': pattern, 'key': key, 'result': {'id': result, 'count': count}}


def files():
    """{path below resources: JSON object}"""
    gun = ['slide', 'barrel', 'frame', 'trigger', 'magazine']
    glock, glock_switch, ammo = (f'highcraft:{n}' for n in ('glock', 'glock_switch', 'pistol_ammo'))
    base = {n: f'highcraft:item/{n}' for n in ('glock', 'glock_switch', 'pistol_ammo')}
    items, models = 'assets/highcraft/items/', 'assets/highcraft/models/item/'
    particle = {'particle': 'minecraft:item/iron_ingot'}
    small = {'ground': _pose([0, 0, 0], [0, 3, 0], 0.4), 'fixed': _pose([0, 215, 0], [0, 0, 0], 0.9), 'thirdperson_righthand': _pose([0, 0, 0], [0, 3, 1], 0.35),
             'firstperson_righthand': _pose([0, 60, 0], [1, 3, 0], 0.4)}
    return {
        items + 'glock.json': {'model': {'type': 'minecraft:select', 'property': 'minecraft:display_context', 'cases': [
            {'when': ['gui', 'fixed'], 'model': _special(gun, base=base['glock'])},
            {'when': ['firstperson_righthand', 'firstperson_lefthand'], 'model': _special(gun, small=False, animated=True, base=base['glock'])}],
            'fallback': _special(gun, animated=True, base=base['glock'])}},
        items + 'glock_switch.json': {'model': _special(['switch'], base=base['glock_switch'])},
        items + 'pistol_ammo.json': {'model': _special(['ammo'], base=base['pistol_ammo'])},
        models + 'glock.json': {'gui_light': 'side', 'textures': particle, 'display': {
            'gui': _pose([0, 90, 0], [0, 0, 0], 1.12), 'fixed': _pose([0, 90, 0], [0, 0, 0], 1.0), 'ground': _pose([0, 0, 90], [0, 1, 0], 0.55),
            'thirdperson_righthand': _pose([0, 0, 0], [0, 0, 0], 0.6),
            'head': _pose([0, 180, 0], [0, 1.5, 0], 0.6),                                                   # in the arms of villagers
            'firstperson_righthand': _pose([0, 5, 0], [-1.6, 3.4, -1.5], 0.62)}},
        models + 'glock_switch.json': {'gui_light': 'side', 'textures': particle, 'display': {'gui': _pose([20, 35, 0], [0, 0, 0], 1.1), **small}},
        models + 'pistol_ammo.json': {'gui_light': 'side', 'textures': particle, 'display': {'gui': _pose([18, 30, 0], [0, 0, 0], 1), **small}},
        'data/highcraft/recipe/glock.json': _recipe('equipment', ['III', 'BTP', '  B'],
            {'I': 'minecraft:iron_ingot', 'B': 'minecraft:black_concrete', 'T': 'minecraft:tripwire_hook', 'P': 'minecraft:piston'}, glock),
        'data/highcraft/recipe/glock_switch.json': _recipe('equipment', [' G ', 'GRG', ' L '],
            {'G': 'minecraft:gold_ingot', 'R': 'minecraft:repeater', 'L': 'minecraft:lever'}, glock_switch),
        'data/highcraft/recipe/pistol_ammo.json': _recipe('equipment', ['C', 'G', 'N'],
            {'C': 'minecraft:copper_ingot', 'G': 'minecraft:gunpowder', 'N': 'minecraft:gold_nugget'}, ammo, 12),
        # keeps the rounds in the magazine
        'data/highcraft/recipe/glock_with_switch.json': {'type': 'minecraft:crafting_transmute', 'category': 'equipment', 'input': glock, 'material': glock_switch,
            'result': {'id': glock, 'components': {glock_switch: {}}}},
        'data/highcraft/damage_type/gunshot.json': {'message_id': 'highcraft.gunshot', 'exhaustion': 0.1, 'scaling': 'never', 'effects': 'hurt'},
        **{f'data/minecraft/tags/damage_type/{tag}.json': {'values': ['highcraft:gunshot']} for tag in ('bypasses_cooldown', 'is_projectile', 'no_knockback')},
    }


def merge(out):
    """Adds everything to the converted files; tags, texts and the list of sounds exist there already."""
    for path, j in files().items():
        if '/tags/' in path and path in out:
            j = {**out[path], 'values': out[path]['values'] + j['values']}
        assert path not in out or '/tags/' in path, path
        out[path] = j
    out['assets/highcraft/lang/en_us.json'] = dict(sorted({**out['assets/highcraft/lang/en_us.json'], **LANG}.items()))
    out['assets/highcraft/sounds.json'].update({f'glock.{k}': {'subtitle': f'subtitles.highcraft.glock.{k}', 'sounds': [f'highcraft:glock/{k}']} for k in SOUNDS})


if __name__ == '__main__':
    if sys.argv[1:] == ['model']:
        model()
    elif len(sys.argv) == 3 and sys.argv[1] == 'preview':
        model(sys.argv[2])
    elif sys.argv[1:] == ['sounds']:
        sounds()
    else:
        sys.exit(__doc__)
