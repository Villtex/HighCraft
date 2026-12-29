"""The GeckoLib machine models (see geo.py): grinder, extractor, chemistry lab, press, grow tent, chemical reactor,
crystallizer, pill press, exhaust fan, fume hood and grow lamp; rosin press and the four of the brewery (Fabric only).

  python3 tools/geo_machines.py preview <out folder> [name ...]     looks at models without starting the game
"""
import math, os, sys
from multiprocessing import Pool
from geo import *

HERB, HERB_LO = '5f9a3c', '3f6d28'
CORNERS = lambda a, b: ((a, a), (b, a), (a, b), (b, b))


def feet(m, a=1.5, b=14.5, d=1.5, h=1.0):
    for x, z in CORNERS(a, b - d):
        m.box('base', (x, 0, z), (x + d, h, z + d), solid(RUBBER))


def tray(m, bone, x0, y0, z0, x1, y1, z1, t, mat, skip=()):
    """Open box: four walls (no floor)."""
    for f, e in (((x0, y0, z0), (x1, y1, z0 + t)), ((x0, y0, z1 - t), (x1, y1, z1)), ((x0, y0, z0 + t), (x0 + t, y1, z1 - t)), ((x1 - t, y0, z0 + t), (x1, y1, z1 - t))):
        m.box(bone, f, e, mat, skip=skip)


def herbs(p):
    n = p.rng.random((p.h, p.w))
    p.rgb[:] = col(HERB)
    p.rgb *= (0.72 + 0.5 * np.floor(n * 4) / 3)[..., None]
    p.rgb[p.rng.random((p.h, p.w)) < 0.08] = col('c98a3a')


def powder(c):
    def paint(p):
        p.rgb[:] = col(c) * (0.9 + 0.14 * np.floor(p.rng.random((p.h, p.w)) * 3) / 2)[..., None]
    return paint


def needle(m, bone, x, y, z, length, c='c22b22'):
    m.bone(bone, (x, y, z), moving=True)
    m.box(bone, (x - 0.15, y - 0.3, z - 0.1), (x + 0.15, y + length, z), solid(c, 0))


def gauge(m, x, y, z, d=3.5):
    """Round gauge facing north with its own needle bone (0 degrees = straight up, positive = towards the red end)."""
    r = d * PX / 2
    def face(p):
        cx, cy = (p.X - x) * PX, (p.Y - y) * PX
        dist = np.hypot(cx, cy)
        ang = np.degrees(np.arctan2(-cx, cy))
        p.rgb[:] = col('f4f2ea')
        p.rgb[(dist > r - 1.2) & (ang > 45) & (ang < 135)] = col('d8443a')
        p.rgb[(dist > r - 1.2) & (np.abs(ang) > 150)] = col('8a9098')
        p.rgb[dist < 0.8] = col('2a2e34')
        p.shade[:] = 0.3
    m.round('base', 'z', (x, y), d + 1, z + 0.25, z + 1.25, tube('z', (x, y), CHROME), step=0.5)
    m.round('base', 'z', (x, y), d, z, z + 0.25, solid('9aa2ab'), detail={'north': face}, step=0.5)
    needle(m, 'needle', x, y, z - 0.02, d / 2 - 0.45)


# =====================================================================
def grinder():
    m = Model('grinder')
    feet(m, 1.5, 14.5)
    chute = at(8, 3, 21, 10, lambda p, x0, y0, x1, y1: p.frame(x0, y0, x1, y1, '14171b', '6d757f').rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, '101216'))
    m.box('base', (0.5, 1, 1.5), (15.5, 6.5, 15.5), plate(GUN), detail={
        'north': both(chute, leds((3, 4, '43e88d'), (3, 6, 'e8a33d')), at(-7, 3, -3, 8, screen, seed=3)),
        'east west': at(6, 3, -7, 8, vents), 'south': both(seam(('v', 14)), at(4, 3, 10, 8, vents))})
    # drawer with ground herbs
    drawer = plate(STEEL, rivets=False)
    m.box('base', (4.5, 1.5, 0), (11.5, 3.75, 0.5), drawer)
    for x in (4.5, 11): m.box('base', (x, 1.5, 0.5), (x + 0.5, 3.75, 1.5), drawer)
    m.box('base', (5, 1.5, 0.5), (11, 3.25, 1.5), herbs)
    m.box('base', (6.5, 2, -0.25), (9.5, 2.75, 0), plate(CHROME, rivets=False))
    # bed stone, gap, running stone
    c = (8, 8.5)
    m.box('base', (1.5, 6.5, 2.5), (14.5, 7, 14.5), plate(STEEL))
    m.round('base', 'y', c, 11, 7, 9, stone('857f75', c))
    m.round('base', 'y', c, 3, 9, 9.5, solid('30343a'))
    m.bone('stone', (8, 0, 8.5), moving=True)
    m.round('stone', 'y', c, 11, 9.5, 11.75, stone('9d978b', c), detail={'north south east west': lambda p: p.rect(0, 2, -1, 2, '565b62')})
    m.box('stone', (4.5, 11.75, 8), (11.5, 12.25, 9), plate('5b6169', rivets=False))
    m.box('stone', (7.5, 11.75, 5), (8.5, 12.25, 8), plate('5b6169', rivets=False)).box('stone', (7.5, 11.75, 9), (8.5, 12.25, 12), plate('5b6169', rivets=False))
    # motor with a pinion that drives the running stone
    m.round('base', 'y', (13.5, 13.5), 4, 7, 9.5, tube('y', (13.5, 13.5), '3f6485', bands=((7.5, 8, '2c4660'),)))
    m.bone('gear', (13.5, 0, 13.5), moving=True)
    for k in range(4): m.box('gear', (11.75, 9.75 + k * 0.02, 13), (15.25, 11.25 + k * 0.02, 14), plate(BRASS, rivets=False), rot=(0, 45 * k, 0), pivot=(13.5, 0, 13.5))
    m.round('gear', 'y', (13.5, 13.5), 1.5, 11.25, 12, tube('y', (13.5, 13.5), CHROME), step=0.5)
    # hopper on two brackets
    for x0, x1, x2 in ((1, 2, 4), (14, 15, 12)):
        m.box('base', (x0, 7, 8), (x1, 14.5, 9), plate(GUN, rivets=False))
        m.box('base', (min(x1, x2) if x0 < 8 else x2, 14, 8), (max(x1, x2) if x0 < 8 else x0, 14.5, 9), plate(GUN, rivets=False))
    m.bone('hopper', (8, 14, 8.5), moving=True)
    steel = plate('a9b0b8', rivets=False)
    m.box('hopper', (6.5, 12.5, 7), (9.5, 13.25, 10), steel).box('hopper', (5.25, 13.25, 5.75), (10.75, 14, 11.25), steel)
    tray(m, 'hopper', 4, 14, 4.5, 12, 16, 12.5, 0.5, steel)
    m.box('hopper', (4.5, 14, 5), (11.5, 15.25, 12), herbs)
    m.anim('run', 4.0, {'stone': {'rotation': {0: (0, 0, 0), 4: (0, 360, 0)}}, 'gear': {'rotation': {0: (0, 0, 0), 4: (0, -1080, 0)}},
                        'hopper': {'rotation': lambda t: (0.8 * math.sin(t * math.pi * 8), 0, 0.8 * math.cos(t * math.pi * 6))}}, n=64)
    return m


def extractor():
    m = Model('extractor')
    feet(m, 1.5, 14.5)
    m.box('base', (1, 1, 1), (15, 5, 15), plate(GUN), detail={
        'north': both(at(8, 2, 15, 6, screen, seed=5), leds((4, 3, '43e88d'), (4, 5, 'e8a33d'), (6, 3, 'e05a5a'))),
        'east west': at(8, 2, -9, 6, vents), 'south': at(8, 2, -9, 6, vents)})
    c = (8, 8)
    ring = lambda p: p.light(0, 1, -1, 1, 'ff8a2a', '3a2018')
    m.round('base', 'y', c, 12, 5, 6, tube('y', c, '3a3f46'), detail={'north south east west': ring})          # heating mantle
    m.round('base', 'y', c, 8, 6, 11, liquid('4aa33a', top='9be070'))
    m.round('base', 'y', c, 9.5, 6, 13, glass('cdeee0', 40), solid=False, step=0.5)
    m.round('base', 'y', c, 2, 11, 13, tube('y', c, CHROME))
    m.bone('bubbles', (8, 6, 8), moving=True)
    for x, z, o in ((6.5, 3.6, 0), (9.2, 3.6, 1), (3.6, 7, 0.5), (11.8, 8.8, 0.2), (7.5, 3.6, 0.7), (3.6, 9.5, 1.3), (11.8, 6.4, 1.2)):
        for y in (6.3, 8.3): m.box('bubbles', (x, y + o, z), (x + 0.5, y + o + 0.5, z + 0.5), solid('d8ffc4', 0))
    m.round('base', 'y', c, 11, 13, 14, tube('y', c, CHROME, bands=((13.4, 13.6, '7d858f'),)))
    m.round('base', 'y', c, 7, 14, 14.75, tube('y', c, STEEL))
    for x, z in ((3.5, 8), (12.5, 8), (8, 3.5), (8, 12.5)): m.box('base', (x - 0.5, 14, z - 0.5), (x + 0.5, 14.5, z + 0.5), solid('5a6169'))
    # vapour line -> copper condenser coil -> collecting flask
    cop = lambda ax, ce: tube(ax, ce, COPPER)
    m.box('base', (7.5, 14.75, 7.5), (8.5, 16, 8.5), cop('y', c)).box('base', (2.5, 15, 7.5), (7.5, 16, 8.5), cop('x', (15.5, 8)))
    m.box('base', (2.5, 15, 8.5), (3.5, 16, 13.5), cop('z', (3, 15.5))).box('base', (2.5, 12.5, 12.5), (3.5, 15, 13.5), cop('y', (3, 13)))
    for k in range(6): m.round('base', 'y', (3, 13), 3 if k % 2 == 0 else 2, 6.5 + k, 7.5 + k, cop('y', (3, 13)))
    m.box('base', (2.5, 5, 12.5), (3.5, 6.5, 13.5), cop('y', (3, 13)))
    f = (13, 3)
    m.round('base', 'y', f, 2, 5, 6.25, liquid('c8962e', top='f0c45e')).round('base', 'y', f, 3, 5, 7, glass('e6f2f4', 50), solid=False)
    m.box('base', (12.5, 7, 2.5), (13.5, 8.25, 3.5), glass('e6f2f4', 60), solid=False).box('base', (12.4, 8.25, 2.4), (13.6, 8.75, 3.6), solid('9c7a4e'))
    gauge(m, 4.75, 2.9, 0.1, 3)
    m.anim('run', 2.0, {'bubbles': {'position': {0: (0, 0, 0), 2: (0, 2, 0)}},
                        'needle': {'rotation': lambda t: (0, 0, -40 + 10 * math.sin(t * math.pi) + 4 * math.sin(t * math.pi * 5))}})
    return m


def erlenmeyer(m, bone, x, z, y, c, s=1.0, fill=1.0):
    g = glass('e2f1f5', 44)
    m.round(bone, 'y', (x, z), 3 * s, y + 0.15, y + 0.15 + fill * s, liquid(c), step=0.5)
    m.round(bone, 'y', (x, z), 4 * s, y, y + 1.25 * s, g, solid=False, step=0.5)
    m.round(bone, 'y', (x, z), 3 * s, y + 1.25 * s, y + 2 * s, g, solid=False, step=0.5)
    m.round(bone, 'y', (x, z), 1.5 * s, y + 2 * s, y + 3.5 * s, g, solid=False, step=0.5)


def lab_station():
    m = Model('lab_station')
    m.box('base', (0.5, 0, 1.5), (15.5, 1, 15.5), solid('2b2f35'))
    front = both(seam(('v', 16)), seam(('h', 5), ('h', 11)), lambda p: p.rect(17, 5, -2, 5, ENAMEL).rect(17, 11, -2, 11, ENAMEL).rect(17, 6, -2, 6, ENAMEL).rect(17, 12, -2, 12, ENAMEL))
    m.box('base', (0, 1, 1), (16, 9, 16), plate(ENAMEL, lo='7f878f', rivets=False), detail={'north': front, 'east west': seam(('v', 15))})
    for y in (2.4, 5.2, 7.9): m.box('base', (10.5, y, 0.5), (13.5, y + 0.5, 1), plate(CHROME, rivets=False))
    m.box('base', (6.5, 4, 0.5), (7, 7, 1), plate(CHROME, rivets=False))
    top = plate('343940', hi='6d757f', rivets=False)
    m.box('base', (0, 9, 0), (16, 10, 16), top)
    m.box('base', (0, 10, 15), (16, 13, 16), plate(ENAMEL, lo='7f878f', rivets=False), detail={'north': both(
        at(3, 1, 13, 4, screen, seed=8), lambda p: [p.rect(x, 1, x + 3, 4, '2b2f35').px(x + 1, 2, '9aa2ab').px(x + 2, 2, '9aa2ab') for x in (17, 23)])})
    g = glass('e2f1f5', 44)
    # tripod, burner and the boiling flask
    fx, fz = 11.5, 8.5
    m.round('base', 'y', (fx, fz), 3, 10, 10.35, solid('30343a')).round('base', 'y', (fx, fz), 1, 10.35, 11.25, tube('y', (fx, fz), BRASS), step=0.5)
    m.box('base', (fx + 0.5, 10.6, fz - 0.2), (fx + 2.5, 10.9, fz + 0.2), solid('b0562e'))                                  # gas hose
    for a in (90, 210, 330):
        dx, dz = 1.9 * math.cos(math.radians(a)), 1.9 * math.sin(math.radians(a))
        m.box('base', (fx + dx - 0.2, 10, fz + dz - 0.2), (fx + dx + 0.2, 12.75, fz + dz + 0.2), solid('6d757f'))
    tray(m, 'base', fx - 2.25, 12.75, fz - 2.25, fx + 2.25, 13, fz + 2.25, 0.5, solid('8d959f'))
    m.bone('lit_flame', (fx, 11.25, fz), moving=True)
    m.box('lit_flame', (fx - 1, 11.25, fz - 0.02), (fx + 1, 13.25, fz + 0.02), flame, solid=False, skip=('up', 'down', 'east', 'west'))
    m.box('lit_flame', (fx - 0.02, 11.25, fz - 1), (fx + 0.02, 13.25, fz + 1), flame, solid=False, skip=('up', 'down', 'north', 'south'))
    m.round('base', 'y', (fx, fz), 2.5, 13.1, 14.25, liquid('a24fd0', top='dca2f5'), step=0.5)
    m.round('base', 'y', (fx, fz), 3, 13, 13.4, g, solid=False, step=0.5).round('base', 'y', (fx, fz), 4, 13.4, 15, g, solid=False, step=0.5)
    m.round('base', 'y', (fx, fz), 1.5, 15, 16.5, g, solid=False, step=0.5).box('base', (fx - 0.6, 16.3, fz - 0.6), (fx + 0.6, 16.9, fz + 0.6), solid('9c7a4e'))
    m.bone('bubbles', (fx, 13.4, fz), moving=True)
    for x, z in ((-1.55, 0.2), (0.3, -1.55), (-0.6, -1.55), (1.3, 0.4)): m.box('bubbles', (fx + x, 13.3, fz + z), (fx + x + 0.3, 13.6, fz + z + 0.3), solid('f4dcff', 0))
    # condenser: cooling jacket on a retort stand, sloping down to the receiver
    ang, mid = 25, (7.6, 14.35, 8.5)
    m.box('base', (4.4, 14.15, 8.3), (10.9, 14.55, 8.7), tube('x', (14.35, 8.5), COPPER), rot=(0, 0, ang), pivot=mid)
    m.box('base', (5.2, 13.75, 7.9), (10, 14.95, 9.1), glass('bfe6ff', 70), rot=(0, 0, ang), pivot=mid, solid=False)
    for x in (5, 9.7): m.box('base', (x, 13.6, 7.75), (x + 0.4, 15.1, 9.25), solid('3a6ea5'), rot=(0, 0, ang), pivot=mid)
    m.box('base', (6.5, 10, 10.5), (9.5, 10.4, 13.5), plate('30343a', rivets=False)).box('base', (7.75, 10.4, 11.75), (8.25, 16.5, 12.25), tube('y', (8, 12), CHROME))
    m.box('base', (7.6, 14, 8.5), (8.4, 14.8, 12.5), solid('5a6169'))
    erlenmeyer(m, 'base', 4.4, 8.5, 10, '35a7e0', 0.8)
    m.bone('lit_drop', (4.4, 12.8, 8.5), moving=True)
    m.box('lit_drop', (4.25, 12.5, 8.35), (4.55, 12.9, 8.65), solid('9fdcff', 0))
    # test tubes
    w = plate('c9ced4', rivets=False)
    m.box('base', (1.5, 10, 2), (7.5, 10.4, 4), w).box('base', (1.5, 11.6, 2), (7.5, 12, 4), w)
    for x in (1.5, 7): m.box('base', (x, 10.4, 2), (x + 0.5, 11.6, 4), w)
    for x, c, h in ((2.4, 'd2467a', 1.4), (3.7, '46b05a', 1.0), (5.0, 'e0a53a', 1.7), (6.3, '3f7fd6', 1.2)):
        m.box('base', (x - 0.3, 10.45, 2.7), (x + 0.3, 10.45 + h, 3.3), liquid(c)).box('base', (x - 0.45, 10.4, 2.55), (x + 0.45, 13, 3.45), g, solid=False)
    # lab journal and pen
    def page(p):
        p.rgb[:] = col('f1eee2')
        for y in range(1, p.h, 2): p.rect(1, y, p.w // 2 - 2, y, 'a9b4c4').rect(p.w // 2 + 1, y, -2 - (y * 3) % 4, y, 'a9b4c4')
        p.rgb[:, p.w // 2] *= 0.8
    m.box('base', (9.5, 10, 1.25), (14, 10.3, 4.5), solid('7b3f35'), detail={'up': page}, rot=(0, -8, 0))
    m.box('base', (13.9, 10, 1.6), (14.2, 10.3, 4.2), solid('2d5fa8'), rot=(0, 14, 0))
    m.anim('run', 1.6, {
        'lit_flame': {'scale': lambda t: (1 + 0.1 * math.sin(t * math.pi * 5), 1 + 0.16 * math.sin(t * math.pi * 7.5), 1 + 0.1 * math.cos(t * math.pi * 5))},
        'bubbles': {'position': {0: (0, 0, 0), 1.6: (0, 0.8, 0)}},
        'lit_drop': {'position': {0: (0, 0, 0), 0.9: (0, 0, 0), 1.3: (0, -1.6, 0), 1.6: (0, -1.6, 0)},
                     'scale': {0: (0, 0, 0), 0.9: (1, 1, 1), 1.29: (1, 1, 1), 1.3: (0, 0, 0), 1.6: (0, 0, 0)}}}, n=16)
    return m


def press():
    m = Model('press')
    paint = '3f6485'
    m.box('base', (0.5, 0, 0.5), (15.5, 4, 15.5), plate(GUN), detail={
        'north': both(at(1, 0, -2, 1, stripes), at(17, 3, 26, 6, screen, seed=2), leds((3, 4, '43e88d')), lambda p: p.rect(6, 3, 8, 5, '2a2e34').rect(6, 3, 7, 4, 'c9493c').rect(10, 3, 12, 5, '2a2e34').rect(10, 3, 11, 4, '46a35e')),
        'east west south': both(at(1, 0, -2, 1, stripes), at(8, 3, -9, 6, vents))})
    m.box('base', (2, 4, 2), (14, 5, 14), plate(STEEL))
    for x, z in CORNERS(3, 13):
        m.round('base', 'y', (x, z), 2, 4, 13, tube('y', (x, z), CHROME))
        m.round('base', 'y', (x, z), 3, 4, 5.5, tube('y', (x, z), '5a6169')).round('base', 'y', (x, z), 3, 12.25, 13, tube('y', (x, z), '5a6169'))
    m.box('base', (1, 13, 1), (15, 16, 15), plate(paint), detail={'up': seam(('v', 9), ('v', 18))})
    m.round('base', 'y', (8, 8), 6, 11, 13, tube('y', (8, 8), '5a6169', bands=((11, 11.5, 'b9693c'),)))
    # hose from the pump to the cylinder
    hose = solid('26292d')
    m.box('base', (15, 13.5, 10), (15.75, 14.5, 11), solid(BRASS)).box('base', (15.1, 3, 10.1), (15.9, 13.5, 10.9), hose).box('base', (15, 2, 10), (15.75, 3, 11), solid(BRASS))
    # ram with heated plate
    m.bone('ram', (8, 9, 8), moving=True)
    m.round('ram', 'y', (8, 8), 3, 10.5, 15.5, tube('y', (8, 8), 'd3d8dd'))
    edge = lambda p: stripes(p, 0, 0, p.w - 1, 1)
    m.box('ram', (4, 9, 4), (12, 10.5, 12), plate(YELLOW, rivets=False), detail={'north south east west': both(edge, lambda p: p.light(1, -1, -2, -1, 'ff7a2a', '4a2a1c'))})
    m.box('ram', (5.5, 10.5, 5.5), (10.5, 11, 10.5), plate('5a6169', rivets=False))
    # hashish brick
    def brick(p):
        p.rgb[:] = col('6b4526') * (0.9 + 0.16 * np.floor(p.rng.random((p.h, p.w)) * 3) / 2)[..., None]
        if p.n[1] > 0: p.frame(2, 2, -3, -3, '4d3019').rect(5, 5, -6, -6, '7d5330')
    m.bone('brick', (8, 5, 8), moving=True)
    m.box('brick', (5, 5, 5), (11, 6.75, 11), brick)
    gauge(m, 8, 14.5, -0.1, 3)
    stroke = lambda t: 0 if t < 0.4 else (t - 0.4) / 1.0 if t < 1.4 else 1 if t < 2.4 else max(0, 1 - (t - 2.4) / 0.6)
    ease = lambda v: v * v * (3 - 2 * v)
    m.anim('run', 3.2, {'ram': {'position': lambda t: (0, -2.6 * ease(stroke(t)), 0)},
                        'brick': {'scale': lambda t: (1 + 0.05 * max(0, ease(stroke(t)) - 0.8) * 5, 1 - 0.2 * max(0, ease(stroke(t)) - 0.86) / 0.14, 1 + 0.05 * max(0, ease(stroke(t)) - 0.8) * 5)},
                        'needle': {'rotation': lambda t: (0, 0, -110 + 185 * ease(max(0, stroke(t) - 0.75) * 4))}}, n=32)
    return m


def grow_tent():
    """Two blocks tall (y 0..32); the plant itself is drawn by GrowTentRenderer on the soil at y = 1.5."""
    m = Model('grow_tent')
    cloth, foil = fabric('2a2c33'), mylar()
    pole = lambda ax, ce: tube(ax, ce, 'a3abb3')
    m.box('base', (0.5, 0, 0.5), (15.5, 1, 15.5), plate('2b2e33', rivets=False))
    tray(m, 'base', 2, 1, 2.5, 14, 2.25, 14, 0.5, plate('3b4148', rivets=False))
    def earth(p):
        n = p.rng.random((p.h, p.w))
        p.rgb[:] = col('4a3323') * (0.75 + 0.5 * np.floor(n * 4) / 3)[..., None]
        p.rgb[p.rng.random((p.h, p.w)) < 0.05] = col('d9d5cb')
    m.box('base', (2.5, 1, 3), (13.5, 1.5, 13.5), earth)
    # frame: corner poles with plastic connectors, cross bars half way up
    joint = plate('30343a', rivets=False)
    for x, z in CORNERS(0.5, 15.5):
        m.box('base', (x - 0.5, 0, z - 0.5), (x + 0.5, 32, z + 0.5), pole('y', (x, z)))
        for y in (0, 15.25, 30.5): m.box('base', (x - 0.7, y, z - 0.7), (x + 0.7, y + 1.5, z + 0.7), joint)
    zipper = lambda *xs: lambda p: [p.rect(x, 2, x, -3, '7d868f').rect(x, 2 + (x % 3), x + 1, 4 + (x % 3), 'dba331') for x in xs]
    m.box('base', (1, 1, 15.25), (15, 31.5, 15.75), {'north': foil, '*': cloth}, detail={'south': zipper(5, 22)})
    for x0, x1, inside in ((0.25, 0.75, 'east'), (15.25, 15.75, 'west')):
        m.box('base', (x0, 1, 1), (x1, 31.5, 15), {inside: foil, '*': cloth}, detail={'west' if inside == 'east' else 'east': lambda p: p.rect(0, 31, -1, 31, '1a1b1f').rect(0, 32, -1, 32, '3a3d45')})
    m.box('base', (1, 31.25, 0.25), (15, 31.75, 15.25), {'down': foil, '*': cloth})
    # rolled-up door with straps, the door edges hang down on both sides
    def roll(p):
        fabric('343740', 0.05)(p)
        p.rgb *= (1.2 - 0.35 * np.floor((31.3 - p.Y) / 2.8 * 5) / 4)[..., None]
        if abs(p.n[0]) > 0.5: p.rgb *= (1 - 0.25 * (np.floor(np.hypot(p.Y - 29.9, p.Z - 1.1) * 2) % 2))[..., None]
    m.round('base', 'x', (29.9, 1.1), 2.8, 1, 15, roll, step=0.7)
    for x in (4, 11.25): m.box('base', (x, 28.3, -0.45), (x + 0.75, 31.4, 2.65), solid(YELLOW))
    for x0, x1 in ((1, 2), (14, 15)): m.box('base', (x0, 1, 0.3), (x1, 28.5, 0.8), cloth, detail={'north': lambda p: p.rect(p.w // 2, 0, p.w // 2, -1, '7d868f')})
    # mesh vent low on one side, exhaust duct flange high on the other
    mesh = lambda p: p.rgb.__setitem__(slice(None), np.where(((p.i % 2 == 0) | (p.j % 2 == 0))[..., None], col('5a6169'), col('15171a')))
    m.box('base', (0, 3, 5), (0.25, 7.5, 11), mesh)
    d = (29.3, 9)
    m.round('base', 'x', d, 4, 15.75, 16, tube('x', d, 'a3abb3', cap='7d858f'), detail={'east': lambda p: p.rgb.__imul__(np.where(np.hypot(p.Y - d[0], p.Z - d[1]) < 1.4, 0.3, 1)[..., None])}, step=0.5)
    # carbon filter under the roof, connected to the duct
    pore = lambda p: p.rgb.__imul__(np.where((p.i + p.j * 2) % 4 == 0, 0.72, 1)[..., None]) if p.n[0] == 0 else None
    m.round('base', 'x', d, 3, 3, 11.5, tube('x', d, 'b9bfc6'), detail={'north south up down': pore}, step=0.75)
    for x0, x1 in ((2.5, 3), (11.5, 12)): m.round('base', 'x', d, 3.5, x0, x1, tube('x', d, '3a3f46'), step=0.5)
    m.round('base', 'x', d, 2.5, 12, 15.25, tube('x', d, 'd6dade', bands=[(12.5 + k * 0.75, 12.9 + k * 0.75, '8d959f') for k in range(4)]))
    for x in (4.5, 9.5): m.box('base', (x, 30.6, d[1] - 0.2), (x + 0.5, 31.25, d[1] + 0.2), solid('dba331'))
    # LED panel on ratchet hangers
    def diodes(p):
        p.rgb[:] = col('1b1d22')
        cs = ('ff5fd0', '9a6bff', 'ff5fd0', 'fff0d8')
        for y in range(2, p.h - 2, 3):
            for x in range(2, p.w - 2, 3): p.light(x, y, x + 1, y + 1, cs[(x // 3 + y // 3 * 3) % 4], '2f2836')
    m.box('base', (2.5, 26.4, 3), (13.5, 27.15, 13.5), {'down': diodes, '*': plate('d5dade', rivets=False)}, detail={'north': leds((3, 0, '43e88d'))})
    for k in range(6): m.box('base', (3.5 + k * 1.7, 27.15, 4.5), (3.9 + k * 1.7, 27.6, 12), solid('8d959f'))
    for x in (2.9, 12.7):
        for z in (3.6, 12.5): m.box('base', (x, 27.15, z), (x + 0.4, 31.25, z + 0.4), solid('6d757f'))
    # clip fan at the back pole, blowing over the plant
    fan = (13, 18.5, 13.4)
    m.box('base', (12.7, 18.2, 13.9), (13.3, 18.8, 15.25), solid('30343a'))
    m.round('base', 'z', fan[:2], 1.5, 13.4, 14.1, tube('z', fan[:2], '3a3f46'), step=0.5)
    m.bone('fan', fan, moving=True)
    for k in range(3): m.box('fan', (11.1, 18.05, 13), (14.9, 18.95, 13.2), solid('c9d0d6'), rot=(12, 0, 60 * k), pivot=fan)
    m.round('fan', 'z', fan[:2], 1, 12.7, 13.4, solid('2f5fa0'), step=0.5)
    # climate controller at the door edge with its cable
    m.box('base', (13.75, 14, -0.1), (15.75, 17.5, 0.5), plate('e4e7ea', rivets=False), detail={'north': at(0, 1, 3, 4, lambda p, *r: p.rect(*r, '0d1613').light(1, 2, 2, 2, '7bd4ff', '24424f').light(1, 3, 1, 3, '43e88d', '1a4a30'))})
    m.box('base', (14.6, 1, -0.05), (14.9, 14, 0.3), solid('1b1d20'))
    # drip irrigation and a nutrient canister
    m.box('base', (2.5, 2.25, 7.8), (13.5, 2.55, 8.1), solid('16181b'))
    for x in (4.5, 11): m.box('base', (x, 1.4, 7.8), (x + 0.3, 2.85, 8.1), solid('3f7fd6'))
    m.anim('run', 0.6, {'fan': {'rotation': {0: (0, 0, 0), 0.6: (0, 0, 360)}}})
    return m


def chemical_reactor():
    m = Model('chemical_reactor')
    c, v = (8, 8), '9aa3ad'
    m.box('base', (0.5, 0, 0.5), (15.5, 1.5, 15.5), plate(GUN, rivets=False), detail={'north south east west': at(1, 0, -2, 0, stripes)})
    m.box('base', (3, 1.5, 3), (13, 4, 13), plate('363b42', rivets=False), detail={'north': at(3, 0, -4, -1, grille), 'east west south': at(4, 1, -5, 4, vents, step=2)})
    for x, z in CORNERS(2.5, 13.5): m.box('base', (x - 0.75, 1.5, z - 0.75), (x + 0.75, 5, z + 0.75), plate('5a6169', rivets=False))
    bolts = lambda p: [p.rect(x, 0, x, -1, '5a6169') for x in range(1, p.w, 4)]
    m.round('base', 'y', c, 12, 4, 11, tube('y', c, v, bands=((4, 4.5, '6d757f'), (6, 6.25, '7d868f'), (9.5, 9.75, '7d868f'))))
    m.round('base', 'y', c, 13, 11, 12, tube('y', c, '707983'), detail={'north south east west': bolts})
    m.round('base', 'y', c, 11, 12, 12.75, tube('y', c, v)).round('base', 'y', c, 8, 12.75, 13.5, tube('y', c, v))
    # agitator drive: motor on a yoke, turning coupling below it
    for x in (5.75, 9.5): m.box('base', (x, 13.5, 7.25), (x + 0.75, 15, 8.75), plate('3f6485', rivets=False))
    m.round('base', 'y', c, 5, 15, 16.5, tube('y', c, '3f6485', bands=((15.5, 15.7, '2c4660'), (16, 16.2, '2c4660'))))
    m.bone('shaft', (8, 0, 8), moving=True)
    m.round('shaft', 'y', c, 1, 13.5, 15, tube('y', c, CHROME), step=0.5)
    for a in (0, 90): m.box('shaft', (6.75, 13.9, 7.6), (9.25, 14.6, 8.4), plate(YELLOW, rivets=False), rot=(0, a, 0), pivot=(8, 0, 8))
    # sight glass with the boiling batch
    s = (8, 7.5)
    m.round('base', 'z', s, 6, 1.25, 2.5, tube('z', s, CHROME), detail={'north': lambda p: p.rgb.__setitem__((np.hypot(p.X - 8, p.Y - 7.5) > 2.55) & (np.floor(np.degrees(np.arctan2(p.Y - 7.5, p.X - 8)) / 30) % 2 == 0), col('5a6169'))})
    m.round('base', 'z', s, 4.5, 1, 1.25, liquid('3fc4d8', glow=True), step=0.5)
    m.bone('bubbles', (8, 7, 1), moving=True)
    for x, y in ((6.6, 6), (7.9, 5.6), (9, 6.4), (7.2, 7.2), (8.5, 7.6)): m.box('bubbles', (x, y, 0.8), (x + 0.4, y + 0.4, 1), solid('dffbff', 0), detail={'north': lambda p: p.light(0, 0, -1, -1, 'dffbff', '9fd4dc')})
    m.round('base', 'z', s, 4.5, 0.6, 0.85, glass('d8f2f8', 34), solid=False, step=0.5, skip=('south',))
    # gauge and relief valve on the lid
    m.box('base', (11.9, 11.5, 2.75), (12.9, 12.5, 3.5), solid(BRASS))
    gauge(m, 12.4, 13.75, 1.75, 3)
    m.round('base', 'y', (4, 5), 2, 12, 13.5, tube('y', (4, 5), BRASS)).box('base', (3.5, 13.5, 4.5), (4.5, 14.75, 5.5), tube('y', (4, 5), RED))
    # product line with flanges and a hand wheel
    cop = lambda ax, ce: tube(ax, ce, COPPER)
    m.box('base', (1, 3, 7.4), (2.2, 14, 8.6), cop('y', (1.6, 8))).box('base', (1, 12.8, 7.4), (4.5, 14, 8.6), cop('x', (13.4, 8)))
    for y in (3, 10.5): m.box('base', (0.6, y, 7), (2.6, y + 0.75, 9), plate('d08850', rivets=False))
    m.box('base', (0.5, 6.6, 7.6), (1, 7.4, 8.4), solid('5a6169'))
    m.bone('wheel', (0.4, 7, 8), moving=True)
    for a in range(0, 360, 45): m.box('wheel', (0.05, 8.75, 7.1), (0.55, 9.25, 8.9), solid(RED, 0.02), rot=(a, 0, 0), pivot=(0.3, 7, 8))
    for a in (0, 60, 120): m.box('wheel', (0.15, 5, 7.8), (0.45, 9, 8.2), solid('8f2d25', 0.02), rot=(a, 0, 0), pivot=(0.3, 7, 8))
    m.round('wheel', 'x', (7, 8), 1, 0, 0.6, solid('d6d9dc'), step=0.5)
    m.box('base', (14, 3, 7.4), (15, 11, 8.6), cop('y', (14.5, 8))).box('base', (13.6, 9.5, 7), (15.4, 10.25, 9), plate('d08850', rivets=False)).box('base', (13.6, 4, 7), (15.4, 4.75, 9), plate('d08850', rivets=False))
    # control box
    m.box('base', (12.25, 5, 0.75), (15.25, 9, 2.25), plate('e0a92e', rivets=False), detail={'north': both(at(0, 0, 5, 3, screen, seed=4), leds((1, 5, '43e88d'), (3, 5, 'e8a33d')), lambda p: p.rect(4, 5, 5, 6, 'c22b22'))})
    m.box('base', (13.4, 1.5, 1.2), (13.9, 5, 1.7), solid('1b1d20'))
    m.anim('run', 2.4, {'shaft': {'rotation': {0: (0, 0, 0), 2.4: (0, 1080, 0)}}, 'bubbles': {'position': lambda t: (0.12 * math.sin(t * 5 * math.pi / 1.2), 1.6 * ((t / 1.2) % 1), 0)},
                        'wheel': {'rotation': lambda t: (18 * math.sin(t / 2.4 * 2 * math.pi), 0, 0)},
                        'needle': {'rotation': lambda t: (0, 0, -55 - 12 * math.sin(t / 2.4 * 2 * math.pi) - 5 * math.sin(t / 2.4 * 14 * math.pi))}}, n=48)
    return m


def crystallizer():
    m = Model('crystallizer')
    feet(m, 1.5, 14.5)
    body = plate(ENAMEL, lo='7f878f', rivets=False)
    band = lambda p: p.rect(0, 3, -1, 5, '2f7fc4').rect(0, 6, -1, 6, '1f5a90')
    def frosty(p):
        n = p.rng.random(p.w)
        for x in range(p.w): p.rect(x, 0, x, int(n[x] * 3), 'f4fbff')
    front = both(band, frosty, at(2, 8, 16, 16, digits, '-20'))
    m.box('base', (0.5, 1, 1), (15.5, 5, 15.5), body, detail={'east west': at(4, 2, -5, 6, vents), 'south': at(4, 2, -5, 6, vents)})
    inner = lambda p: (p.rgb.__setitem__(slice(None), np.where((p.j % 3 == 0)[..., None], col('8fb9cc'), col('d3eaf3'))), _frost_specks(p))[0]
    m.box('base', (0.5, 5, 1), (15.5, 10, 2.5), {'south': inner, '*': body})
    m.box('base', (0.5, 5, 14), (15.5, 10, 15.5), {'north': inner, '*': body}, detail={'south': frosty})
    m.box('base', (0.5, 5, 2.5), (2, 10, 14), {'east': inner, '*': body}, detail={'west': both(band, frosty)})
    m.box('base', (14, 5, 2.5), (15.5, 10, 14), {'west': inner, '*': body}, detail={'east': both(band, frosty)})
    # one-piece front panel so stripe and display run through
    m.box('base', (0.5, 1, 0.5), (15.5, 10, 1), body, detail={'north': front})
    # condenser fan behind a round grille
    f = (4.5, 4, 0.4)
    m.round('base', 'z', f[:2], 5, 0.25, 0.5, solid('23272c'), detail={'north': lambda p: p.rgb.__setitem__(np.hypot(p.X - f[0], p.Y - f[1]) > 2.05, col('9aa2ab'))}, step=0.5)
    m.bone('fan', (f[0], f[1], 0.2), moving=True)
    for k in range(3): m.box('fan', (f[0] - 1.9, f[1] - 0.45, 0.1), (f[0] + 1.9, f[1] + 0.45, 0.2), solid('7d868f'), rot=(0, 0, 60 * k), pivot=(f[0], f[1], 0.2))
    m.box('fan', (f[0] - 0.4, f[1] - 0.4, 0), (f[0] + 0.4, f[1] + 0.4, 0.1), solid('d6dade'))
    # brine, seed plates and light strips inside
    m.box('base', (2, 5, 2.5), (14, 5.5, 14), liquid('8fd0ea', top='b9e6f5'), detail={'up': _frost_specks})
    lamp = lambda p: p.light(0, 0, -1, -1, 'bfeaff', '7f9aa6')
    m.box('base', (2, 9.25, 3), (2.25, 9.6, 13.5), solid('d6eef8'), detail={'east down': lamp}).box('base', (13.75, 9.25, 3), (14, 9.6, 13.5), solid('d6eef8'), detail={'west down': lamp})
    m.bone('lit_crystals', (8, 5.5, 8), moving=True)
    rng = np.random.default_rng(12)
    for k, (x, z, h, w, c) in enumerate(((5, 5, 3.4, 1.3, 'd6f2ff'), (6.6, 6.4, 2.2, 1, 'c2e8fb'), (4.2, 7.4, 1.8, 0.9, 'e6f8ff'), (10.6, 5.2, 2.6, 1.2, 'c9ecfd'), (11.8, 7, 3.6, 1.2, 'dff5ff'),
                                          (9.8, 7.6, 1.6, 0.9, 'c2e8fb'), (5.4, 11, 3, 1.2, 'd2f0ff'), (7.4, 10.2, 3.8, 1.4, 'e2f6ff'), (8.8, 11.8, 2, 1, 'c2e8fb'), (11.6, 11, 2.8, 1.2, 'd6f2ff'), (3.6, 9.8, 1.4, 0.8, 'dff5ff'))):
        m.box('lit_crystals', (x - w / 2, 5.4, z - w / 2), (x + w / 2, 5.4 + h, z + w / 2), crystal(c, 0.55), rot=(float(rng.uniform(-22, 22)), float(rng.uniform(0, 80)), float(rng.uniform(-22, 22))), pivot=(x, 5.4, z))
    # sliding glass lid in a steel frame
    fr = plate(STEEL, rivets=False)
    tray(m, 'base', 0.5, 10, 0.5, 15.5, 10.75, 15.5, 1, fr)
    m.box('base', (7.6, 10, 1.5), (8.4, 10.75, 14.5), fr)
    for a, b in ((1.5, 7.6), (8.4, 14.5)): m.box('base', (a, 10.25, 1.5), (b, 10.5, 14.5), glass('cfeaf5', 40), solid=False)
    m.box('base', (6, 10.75, 6.5), (7, 11.25, 9.5), plate(CHROME, rivets=False)).box('base', (9, 10.75, 6.5), (10, 11.25, 9.5), plate(CHROME, rivets=False))
    # refrigerant line at the back
    m.box('base', (3, 2, 15.5), (3.8, 8, 16), tube('y', (3.4, 15.5), COPPER)).box('base', (3.8, 7.2, 15.5), (12, 8, 16), tube('x', (7.6, 15.5), COPPER))
    grow = lambda t: 0.3 + 0.7 * min(1, t / 6.5) if t < 7.6 else 1 - 0.7 * (t - 7.6) / 0.4
    m.anim('run', 8.0, {'fan': {'rotation': {0: (0, 0, 0), 8: (0, 0, 3600)}}, 'lit_crystals': {'scale': lambda t: (0.75 + 0.25 * grow(t), grow(t), 0.75 + 0.25 * grow(t))}}, n=40)
    return m


def _frost_specks(p):
    p.rgb[p.rng.random((p.h, p.w)) < 0.16] = col('ffffff')


def pill_press():
    m = Model('pill_press')
    paint, c = '3b7d76', (8, 8)
    m.box('base', (1.5, 0, 1.5), (14.5, 0.75, 14.5), solid('24272b'))
    m.box('base', (1, 0.75, 1), (15, 5.5, 15), plate(paint), detail={
        'north': both(at(18, 2, 25, 6, screen, seed=9), lambda p: p.rect(2, 2, 6, 6, 'dba331').rect(3, 3, 5, 5, 'c22b22').rect(3, 3, 4, 3, 'e8685e')),
        'east west': both(at(6, 3, -7, 7, vents)), 'south': seam(('v', 14))})
    m.box('base', (0.75, 5.5, 0.75), (15.25, 6, 15.25), plate('c9ced4', rivets=False))
    # guard: posts, panes, roof
    for x, z in CORNERS(2, 14): m.box('base', (x - 0.5, 6, z - 0.5), (x + 0.5, 12.5, z + 0.5), tube('y', (x, z), CHROME))
    g = glass('d5eef2', 26, 110)
    m.box('base', (2.5, 6, 13.9), (13.5, 12.5, 14.1), g, solid=False).box('base', (1.9, 6, 2.5), (2.1, 12.5, 13.5), g, solid=False).box('base', (13.9, 6, 2.5), (14.1, 12.5, 13.5), g, solid=False)
    m.box('base', (2.5, 8.5, 1.9), (13.5, 12.5, 2.1), g, solid=False)
    m.box('base', (1.25, 12.5, 1.25), (14.75, 14, 14.75), plate(paint, rivets=False), detail={'north': leds((3, 1, '43e88d'), (5, 1, 'e8a33d'))})
    # feed hopper with powder
    steel = plate('b6bdc4', rivets=False)
    m.box('base', (6.5, 14, 6.5), (9.5, 14.5, 9.5), steel)
    tray(m, 'base', 5.5, 14.5, 5.5, 10.5, 16.5, 10.5, 0.5, steel)
    m.box('base', (6, 14.5, 6), (10, 16, 10), powder('f0e9f2'))
    # turret: die table with pills, punches, upper cam ring
    m.round('base', 'y', c, 10, 6, 6.75, tube('y', c, '5a6169'))
    m.bone('turret', (8, 0, 8), moving=True)
    m.round('turret', 'y', c, 10, 6.75, 7.75, tube('y', c, CHROME, bands=((7.1, 7.3, '8d959f'),)))
    m.round('turret', 'y', c, 3, 7.75, 12.5, tube('y', c, 'aab1b9'))
    m.round('turret', 'y', c, 10, 11.25, 12.25, tube('y', c, STEEL))
    pill = ('ff7ab8', '6fc3ff', 'ffd84a', 'b48cff')
    for k in range(8):
        a = math.radians(45 * k)
        x, z = 8 + 3.9 * math.cos(a), 8 + 3.9 * math.sin(a)
        low = 9.0 if k % 2 else 8.4
        m.box('turret', (x - 0.6, low, z - 0.6), (x + 0.6, low + 1, z + 0.6), plate('d3d8dd', rivets=False), rot=(0, -45 * k, 0))
        m.box('turret', (x - 0.35, low + 1, z - 0.35), (x + 0.35, 11.25, z + 0.35), tube('y', (x, z), CHROME), rot=(0, -45 * k, 0))
        m.box('turret', (x - 0.5, 7.75, z - 0.5), (x + 0.5, 8.05, z + 0.5), solid(pill[k % 4], 0.02), rot=(0, -45 * k, 0))
    # chute and tray with finished pills
    m.box('base', (6.5, 5.9, 1.2), (9.5, 6.3, 3.6), plate('b6bdc4', rivets=False), rot=(-14, 0, 0))
    tray(m, 'base', 4.5, 1.5, -0.5, 11.5, 2.25, 1.25, 0.5, steel)
    m.box('base', (4.5, 1, -0.5), (11.5, 1.5, 1.25), steel)
    rng = np.random.default_rng(5)
    for k in range(13):
        x, y, z = 5.2 + (k % 6) * 0.95 + float(rng.uniform(-0.1, 0.1)), 1.55 + 0.55 * (k // 6), 0.3 + float(rng.uniform(0, 0.35))
        m.box('base', (x, y, z), (x + 0.8, y + 0.5, z + 0.6), solid(pill[int(rng.integers(4))], 0.02), rot=(0, float(rng.uniform(-35, 35)), float(rng.uniform(-14, 14))))
    m.bone('lit_pill', (8, 6.6, 3), moving=True)
    m.box('lit_pill', (7.6, 6.4, 2.6), (8.4, 6.8, 3.4), solid('ff7ab8', 0.02))
    m.anim('run', 4.0, {'turret': {'rotation': lambda t: (0, 45 * (math.floor(t * 2 + 1e-6) + min(1, ((t * 2 + 1e-6) % 1) / 0.6)), 0)},
                        'lit_pill': {'position': lambda t: ((lambda u: (0, 0, 0) if u < 0.2 else (0, -0.6 * (u - 0.2) / 0.4, -2.2 * (u - 0.2) / 0.4) if u < 0.6 else (0, -0.6 - 3 * ((u - 0.6) / 0.3) ** 2, -2.4) if u < 0.9 else (0, -3.6, -2.4))(t % 1)),
                                     'scale': lambda t: (1, 1, 1) if 0.05 < t % 1 < 0.88 else (0, 0, 0)}}, n=80)
    return m


def rosin_press():
    """Fabric only: hand press with two heated plates. The gold runs out between them onto the paper."""
    m = Model('rosin_press')
    paint, gold = '4b8a4a', 'f0a81e'
    m.box('base', (0.5, 0, 0.5), (15.5, 4, 15.5), {'up': plate(STEEL, rivets=False), '*': plate('2f343b')}, detail={
        'north': both(at(8, 0, 21, 7, digits, '420', 'ffb03a'), leds((3, 3, '43e88d'), (25, 3, 'ff5a3a')), lambda p: p.rect(5, 2, 6, 4, 'c9493c')),
        'east west': both(at(7, 2, -8, 5, vents)), 'south': seam(('v', 15))})
    # frame: two columns, cross beam with a brass sleeve for the spindle
    for x in (2.25, 13.75):
        m.round('base', 'y', (x, 9), 2, 4, 12, tube('y', (x, 9), CHROME))
        m.round('base', 'y', (x, 9), 3, 4, 5, tube('y', (x, 9), '5a6169'))
    m.box('base', (0.75, 12, 6.5), (15.25, 14.5, 11.5), plate(paint), detail={'north south': lambda p: p.rect(11, 2, 17, 2, 'dba331')})
    m.round('base', 'y', (8, 9), 4, 11.25, 12, tube('y', (8, 9), BRASS))
    heat = lambda p: p.light(1, 1, -2, 1, 'ff7a2a', '6a2f18')
    alu = plate('c3c9cf', rivets=False)
    # lower plate, cable, paper with a curled front edge
    m.box('base', (4, 4, 5), (12, 5.5, 13), alu, detail={'north south east west': heat})
    m.box('base', (12, 4.4, 11), (15.2, 4.9, 11.5), solid('26292d')).box('base', (14.7, 4, 11), (15.2, 4.4, 11.5), solid('26292d'))
    sheet = solid('eadfc2', 0.03)
    m.box('base', (4.5, 5.5, 2), (11.5, 5.62, 12.5), sheet)
    m.box('base', (4.5, 5.5, 1), (11.5, 5.62, 2), sheet, rot=(28, 0, 0), pivot=(8, 5.56, 2))
    # upper plate on the spindle, handle on top
    m.bone('ram', (8, 9, 9), moving=True)
    m.box('ram', (4, 8.75, 5), (12, 10.25, 13), alu, detail={'north south east west': heat})
    m.box('ram', (5.5, 10.25, 6.5), (10.5, 10.75, 11.5), plate('5a6169', rivets=False))
    m.round('ram', 'y', (8, 9), 2, 10.75, 14.25, tube('y', (8, 9), 'd3d8dd', bands=tuple((y, y + 0.25, '8d959f') for y in (11, 11.5, 12, 12.5, 13, 13.5))))
    m.bone('handle', (8, 15, 9), moving=True)
    m.round('handle', 'y', (8, 9), 2, 14.5, 15.75, tube('y', (8, 9), '5a6169'))
    m.box('handle', (2.5, 14.9, 8.6), (13.5, 15.5, 9.4), tube('x', (15.2, 9), CHROME))
    for x in (1.5, 13): m.box('handle', (x, 14.6, 8.4), (x + 1.5, 15.8, 9.6), solid('c22b22', 0.03))
    # only while it works: the bag with the buds, what runs out of it, a drop on its way
    m.bone('lit_bag', (8, 5.62, 9), moving=True)
    m.box('lit_bag', (5.75, 5.62, 6.75), (10.25, 7.4, 11.25), herbs)
    def amber(p):
        p.rgb[:] = col(gold) * (0.88 + 0.2 * np.floor(p.rng.random((p.h, p.w)) * 3) / 2)[..., None]
        if p.n[1] > 0: p.rect(1, 1, 2, 1, 'ffe9a0')
    m.bone('lit_ooze', (8, 5.62, 6.5), moving=True)
    m.box('lit_ooze', (5.5, 5.62, 4), (10.5, 5.95, 6.5), amber)
    m.box('lit_ooze', (6.5, 5.62, 2.75), (9.75, 5.85, 4), amber)
    m.box('lit_ooze', (7.25, 5.62, 2.1), (8.5, 5.78, 2.75), amber)
    ease = lambda v: v * v * (3 - 2 * v)
    down = lambda t: ease(0 if t < 0.4 else (t - 0.4) / 1.2 if t < 1.6 else 1 if t < 3.2 else 1 - (t - 3.2) / 0.8)
    out = lambda t: 0 if t < 1.3 else ease(min(1, (t - 1.3) / 1.7)) if t < 3.8 else 1 - ease((t - 3.8) / 0.2)
    m.anim('run', 4.0, {'ram': {'position': lambda t: (0, -2.15 * down(t), 0)},
                        'handle': {'rotation': lambda t: (0, 540 * down(t), 0)},
                        'lit_bag': {'scale': lambda t: (1 + 0.12 * max(0, down(t) - 0.4), 1 - 0.55 * max(0, down(t) - 0.62) / 0.38, 1 + 0.12 * max(0, down(t) - 0.4)) if t < 3.8 else (1, 1, 1)},
                        'lit_ooze': {'scale': lambda t: (0.55 + 0.45 * out(t), 0.4 + 0.6 * out(t), out(t))}}, n=40)
    return m


def breeding_station():
    """Fabric only: a greenhouse of 3x3 blocks, two high; the model is that of the block in the middle. Parent plants in a bed on either side, pollen flies to the
    seedling below the bell jar on the bench between them. The front is open."""
    m = Model('breeding_station')
    A, B = -16, 32                                                       # outer edges
    green, clay, soil, white = '3f6b45', 'b5613c', powder('4a3322'), 'dfe5e0'
    frame = plate(white, rivets=False)
    # floor, low wall of bricks and boards, open in the middle of the front
    m.box('base', (A, 0, A), (B, 1, B), stone('9a958a'))
    for x0, x1, z0, z1 in ((A, B, B - 2, B), (A, A + 2, A, B - 2), (B - 2, B, A, B - 2), (A + 2, 0, A, A + 2), (16, B - 2, A, A + 2)):
        m.box('base', (x0, 1, z0), (x1, 7, z1), plate(green, rivets=False)).box('base', (x0, 7, z0), (x1, 8, z1), frame)
    # posts and eaves
    posts = [(x, z) for x in (A, B - 1.5) for z in (A, 7.25, B - 1.5)] + [(x, z) for x in (-1.5, 16) for z in (A, B - 1.5)]
    for x, z in posts: m.box('base', (x, 8 if (x, z) not in ((-1.5, A), (16, A)) else 1, z), (x + 1.5, 21, z + 1.5), frame)
    for z in (A, B - 1.5): m.box('base', (A, 21, z), (B, 22.5, z + 1.5), frame)
    for x in (A, B - 1.5): m.box('base', (x, 21, A + 1.5), (x + 1.5, 22.5, B - 1.5), frame)
    pane = glass('d9efe6', 34, 90)
    for x in (A + 0.5, B - 1):
        for z0, z1 in ((A + 1.5, 7.25), (8.75, B - 1.5)): m.box('base', (x, 8, z0), (x + 0.5, 21, z1), pane, solid=False)
    for x0, x1 in ((A + 1.5, -1.5), (0, 16), (17.5, B - 1.5)): m.box('base', (x0, 8, B - 1), (x1, 21, B - 0.5), pane, solid=False)
    for x0, x1 in ((A + 1.5, -1.5), (17.5, B - 1.5)): m.box('base', (x0, 8, A + 0.5), (x1, 21, A + 1), pane, solid=False)
    # gable roof: ridge from front to back
    rise, run = 7.5, 24.0
    slope, length = math.degrees(math.atan2(rise, run)), math.hypot(rise, run)
    m.box('base', (7.25, 29.4, A), (8.75, 30.9, B), frame)
    for sign in (-1, 1):
        x0, x1 = (8 - length, 8) if sign < 0 else (8, 8 + length)
        for z in (A, 7.25, B - 1.5): m.box('base', (x0, 29.4, z), (x1, 30.4, z + 1.5), frame, rot=(0, 0, -sign * slope), pivot=(8, 30, z))
        for z0, z1 in ((A + 1.5, 7.25), (8.75, B - 1.5)): m.box('base', (x0, 29.7, z0), (x1, 30.1, z1), pane, solid=False, rot=(0, 0, -sign * slope), pivot=(8, 30, z0))
    for z in (A + 0.25, B - 1.25): m.box('base', (7.25, 22.5, z), (8.75, 29.4, z + 1), frame)

    def plant(x, z, leaf, bud, turn, tall, i):
        """In a clay pot; it sways a little."""
        c, b = (x, z), f'plant{i}'
        m.round('base', 'y', c, 6, 5, 8.5, tube('y', c, clay)).round('base', 'y', c, 7, 8.5, 9.5, tube('y', c, 'c9744c', cap='4a3322')).round('base', 'y', c, 5, 9.5, 9.6, soil)
        m.bone(b, (x, 9.5, z), moving=True)
        m.box(b, (x - 0.35, 9.5, z - 0.35), (x + 0.35, 9.5 + tall, z + 0.35), solid('5d8a3a'))
        for k in range(11):
            y, r = 10.3 + k * (tall - 3) / 11, 4.2 - 0.27 * k
            m.box(b, (x - 0.55, y, z - r), (x + 0.55, y + 0.25, z), solid(leaf, 0.12), rot=(20, turn + 137.5 * k, 0), pivot=(x, y, z))
        y = 9.5 + tall - 2.6
        for d, h0, h1 in ((2.2, 0, 1.6), (1.7, 1.6, 2.9), (1.0, 2.9, 3.8)): m.box(b, (x - d / 2, y + h0, z - d / 2), (x + d / 2, y + h1, z + d / 2), solid(bud, 0.18), rot=(0, 45, 0))
        for k, a in enumerate((20, 110, 200, 290)): m.box(b, (x - 0.6, y - 1.5 - 0.6 * (k % 2), z + 1.1), (x + 0.6, y + 0.2 - 0.6 * (k % 2), z + 2.3), solid(bud, 0.18), rot=(0, a + turn, 0), pivot=(x, y, z))
    # a raised bed on either side with three plants of each parent
    for x0, x1 in ((A + 2, -3), (19, B - 2)): m.box('base', (x0, 1, A + 3), (x1, 5, B - 3), {'up': wood('8a6138', 'z'), '*': wood('9a6d43', 'z')})
    kinds = ((-9, '4f8f3a', 'b9d66a'), (25, '3f7a55', '9a7fd0'))
    for i, z in enumerate((-7.5, 8, 23.5)):
        for k, (x, leaf, bud) in enumerate(kinds): plant(x, z, leaf, bud, 40 * i + 17 * k, 9.5 + (i + k) % 2, 2 * i + k)

    # bench with the bell jar, display and lamps
    m.box('base', (1, 1, 3), (15, 7, 15), plate(green, rivets=False), detail={'north': both(at(7, 2, -8, 8, screen, '8ef0a0', seed=4), leds((3, 3, '43e88d'), (24, 3, 'ff4fc4')))})
    m.box('base', (0.5, 7, 2.5), (15.5, 8, 15.5), wood('a0744a'))
    c = (8, 9)
    m.round('base', 'y', c, 9, 8, 8.75, tube('y', c, '6b4a2b')).round('base', 'y', c, 6, 8.75, 9.25, soil)
    m.box('base', (7.75, 9.2, 8.75), (8.25, 10.4, 9.25), solid('86c25a'))
    m.bone('lit_sprout', (8, 9.2, 9), moving=True)
    m.box('lit_sprout', (7.7, 9.2, 8.7), (8.3, 13.6, 9.3), solid('86c25a'))
    for k in range(8):
        y = 10.4 + 0.45 * k
        m.box('lit_sprout', (7.5, y, 6 + 0.15 * k), (8.5, y + 0.25, 9), solid('9ade62', 0.1), rot=(22, 60 * k + 15 * (k % 2), 0), pivot=(8, y, 9))
    jar = glass('dff3ee', 40)
    m.round('base', 'y', c, 8, 8.75, 15, jar, solid=False).round('base', 'y', c, 6, 15, 16, jar, solid=False).round('base', 'y', c, 2, 16, 17.25, tube('y', c, BRASS))
    m.box('base', (2, 8, 11), (4.5, 11, 13.5), solid(clay)).box('base', (12, 8, 11.5), (14, 9.5, 13.5), plate('c9ced4', rivets=False))
    def diodes(p):
        p.rgb[:] = col('1a1c21')
        for y in range(1, p.h - 2, 3):
            for x in range(1, p.w - 2, 3): p.light(x, y, x + 1, y + 1, ('ff4fc4', '8f63ff', 'fff2dc', 'ff4fc4')[(x // 3 + y // 3 * 2) % 4], '33293a')
    for x in (-9, 8, 25):
        m.box('base', (x - 2.5, 22, -9), (x + 2.5, 23.25, 25), {'down': diodes, '*': plate('c9ced4', rivets=False)})
        top = 30 - abs(x - 8) * rise / run
        for z in (-6, 21.5): m.box('base', (x - 0.2, 23.25, z), (x + 0.2, top, z + 0.4), solid('30343a'))

    # pollen from both beds to the jar
    ease = lambda v: v * v * (3 - 2 * v)
    moves = {'lit_sprout': {'scale': lambda t: (0.4 + 0.6 * ease(min(1, t / 5)) if t < 5.7 else 0.4 + 0.6 * (6 - t) / 0.3,) * 3}}
    for i in range(6): moves[f'plant{i}'] = {'rotation': (lambda i: lambda t: (1.2 * math.sin(math.pi * 2 * t / 6 + i), 0, 1.6 * math.sin(math.pi * 2 * t / 6 + 1.7 * i)))(i)}
    for i in range(10):
        x, z, start = (-9, 25)[i % 2], (-7.5, 8, 23.5)[i % 3], 0.4 * i
        name, way = f'lit_pollen{i}', lambda t, s: min(1, max(0, (t - s) / 1.8))
        m.bone(name, (x, 19, z), moving=True)
        m.box(name, (x - 0.35, 18.65, z - 0.35), (x + 0.35, 19.35, z + 0.35), solid('ffe45a', 0), detail={'*': lambda p: p.light(0, 0, -1, -1, 'ffe45a')}, solid=False)
        moves[name] = {'position': (lambda s, dx, dz: lambda t: (dx * way(t, s), 1.5 * math.sin(math.pi * way(t, s)) - 2 * way(t, s), dz * way(t, s)))(start, 8 - x, 9 - z),
                       'scale': (lambda s: lambda t: (1, 1, 1) if 0.02 < way(t, s) < 0.98 else (0, 0, 0))(start)}
    m.anim('run', 6.0, moves, n=48)
    return m


def staves(axis, centre, base='8f5f34', bands=()):
    """Wooden vessel: staves around the axis, iron hoops; the heads show boards."""
    k = 'xyz'.index(axis)
    o = [i for i in range(3) if i != k]

    def paint(p):
        a, b = p.P[..., o[0]] - centre[0], p.P[..., o[1]] - centre[1]
        if abs(p.n[k]) > 0.5:                                    # boards of the head, rim around them
            board = np.floor(a / 1.5).astype(int)
            p.rgb[:] = col(base) * np.array([0.98, 0.86, 1.04, 0.92])[board % 4][..., None]
            p.rgb[np.abs(a / 1.5 - np.round(a / 1.5)) < 0.12] *= 0.7
        else:
            stave = np.floor(np.degrees(np.arctan2(b, a)) / 18).astype(int)
            p.rgb[:] = col(base) * np.array([1.0, 0.88, 1.06, 0.93, 1.02, 0.84])[stave % 6][..., None]
            p.rgb *= (1 + 0.16 * np.round(2 * {'y': -(a + b), 'z': b, 'x': a}[axis] / (np.hypot(a, b) + 1e-6)) / 2)[..., None]
        p.rgb *= (0.95 + 0.1 * p.rng.random((p.h, p.w)))[..., None]
        if abs(p.n[k]) < 0.5:
            for f, e in bands:
                m = (p.P[..., k] >= f) & (p.P[..., k] < e)
                p.rgb[m] = col('4b5159') * (1.1 if p.n[1] > 0 else 0.95)
    return paint


def porthole(m, x, y, z, d, c, top=None):
    """Round window facing north in a brass ring, a liquid behind it."""
    m.round('base', 'z', (x, y), d + 1, z + 0.3, z + 1.3, tube('z', (x, y), BRASS), step=0.5)
    m.round('base', 'z', (x, y), d, z + 0.1, z + 0.3, liquid(c), step=0.5)
    m.round('base', 'z', (x, y), d, z - 0.15, z + 0.1, glass('e6f2f4', 40), solid=False, step=0.5)


def brew_kettle():
    """Fabric only: copper kettle for mashing and boiling, a paddle on top stirs the mash."""
    m, c = Model('brew_kettle'), (8, 8)
    feet(m, 1.5, 14.5)
    m.box('base', (1, 1, 1), (15, 4, 15), plate(GUN), detail={'north': both(at(8, 1, 19, 5, grille), leds((3, 3, '43e88d'), (24, 3, 'e8a33d'))), 'east west south': at(7, 2, -8, 5, vents)})
    cop = lambda **k: tube('y', c, 'c0703f', **k)
    brass = tube('y', c, BRASS)
    for y0, y1, mat in ((4, 4.5, cop()), (4.5, 5, brass), (5, 10, cop()), (10, 10.5, brass), (10.5, 11, cop())): m.round('base', 'y', c, 13, y0, y1, mat)
    m.round('base', 'y', c, 14, 11, 11.75, tube('y', c, BRASS))
    for d, y0, y1 in ((12, 11.75, 12.5), (10, 12.5, 13.25), (7, 13.25, 13.75)): m.round('base', 'y', c, d, y0, y1, cop())
    # steam pipe at the back, manhole with a wheel
    m.round('base', 'y', (11.5, 11.5), 2, 12, 15.5, tube('y', (11.5, 11.5), 'c0703f')).round('base', 'y', (11.5, 11.5), 2, 15.5, 16, tube('y', (11.5, 11.5), BRASS))
    porthole(m, 8, 8, 1.2, 4, 'c98a2e')
    m.bone('bubbles', (8, 7, 1), moving=True)
    for x, y in ((6.9, 6.7), (8.6, 7.2), (7.6, 7.9), (9.3, 6.4)): m.box('bubbles', (x, y, 1.0), (x + 0.4, y + 0.4, 1.2), solid('ffe6a8', 0))
    # drive of the paddle: motor and shaft
    m.bone('drive', (8, 13.75, 8), moving=True)
    m.round('drive', 'y', c, 2, 13.75, 15, tube('y', c, CHROME))
    m.box('drive', (4.75, 14.2, 7.6), (11.25, 14.8, 8.4), plate(BRASS, rivets=False))
    m.box('drive', (4.6, 14, 7.4), (5.4, 15.4, 8.2), solid('7a2a20')).box('drive', (10.6, 14, 7.8), (11.4, 15.4, 8.6), solid('7a2a20'))
    # tap in front, thermometer at the side
    m.box('base', (12, 5, 0.8), (13, 6, 3.6), tube('z', (12.5, 5.5), BRASS)).box('base', (12.2, 3.9, 0.8), (12.8, 5, 1.4), solid(BRASS)).box('base', (12.1, 6, 1.1), (12.9, 7.2, 1.6), solid('7a2a20'))
    gauge(m, 3.6, 8.2, 1.4, 2.5)
    m.anim('run', 4.0, {'drive': {'rotation': {0: (0, 0, 0), 4: (0, 360, 0)}}, 'bubbles': {'position': lambda t: (0.15 * math.sin(t * math.pi * 3), 0.9 * (t % 1), 0)},
                        'needle': {'rotation': lambda t: (0, 0, 30 + 8 * math.sin(t * math.pi))}}, n=32)
    return m


def fermentation_vat():
    """Fabric only: steel tank with a conical bottom for the yeast, sight glass and an airlock that bubbles."""
    m, c = Model('fermentation_vat'), (8, 8)
    st = lambda **k: tube('y', c, 'b4bcc4', **k)
    for x, z in CORNERS(3.6, 12.4):
        m.box('base', (x - 0.5, 0.5, z - 0.5), (x + 0.5, 6, z + 0.5), tube('y', (x, z), STEEL)).box('base', (x - 0.8, 0, z - 0.8), (x + 0.8, 0.5, z + 0.8), solid(RUBBER))
    for d, y0, y1 in ((3, 1.75, 2.75), (6, 2.75, 3.75), (9, 3.75, 4.75)): m.round('base', 'y', c, d, y0, y1, st())
    m.round('base', 'y', c, 12, 4.75, 12, st(bands=((5.25, 5.75, '7d858f'), (11, 11.5, '7d858f'))))
    m.round('base', 'y', c, 10, 12, 12.75, st()).round('base', 'y', c, 5, 12.75, 13.25, tube('y', c, CHROME))
    # valve for the yeast
    m.box('base', (7.5, 0.75, 7.5), (8.5, 1.75, 8.5), tube('y', c, CHROME)).box('base', (7.6, 0.9, 4.8), (8.4, 1.6, 7.5), tube('z', (8, 1.25), CHROME)).box('base', (7.2, 1.6, 5.2), (8.8, 1.9, 5.8), solid('3a6ea5'))
    # sight glass: beer below, foam on top
    m.box('base', (6, 5.75, 1.5), (10, 11, 2.2), plate('7d858f', rivets=False))
    m.box('base', (6.5, 6.25, 1.35), (9.5, 9.2, 1.6), liquid('c98f2c')).box('base', (6.5, 9.2, 1.35), (9.5, 10.1, 1.6), powder('f4ead0'))
    m.box('base', (6.5, 6.25, 1.1), (9.5, 10.5, 1.35), glass('e6f2f4', 40), solid=False)
    m.bone('bubbles', (8, 6.4, 1.3), moving=True)
    for x, y in ((6.9, 6.4), (8.7, 7.0), (7.8, 7.6), (9.0, 8.0)): m.box('bubbles', (x, y, 1.2), (x + 0.35, y + 0.35, 1.35), solid('ffe9b0', 0))
    # thermostat
    m.box('base', (11.4, 6.5, 2), (14, 9.5, 3.4), plate('2f343b', rivets=False), detail={'north': both(at(0, 1, 4, 3, lambda p, *r: p.rect(*r, '0d1613').light(1, 2, 3, 2, '43e88d', '1a4a30')), leds((2, 4, 'e8a33d')))})
    # airlock: two chambers on a cork, the float jumps when gas gets out
    m.round('base', 'y', c, 2, 13.25, 14, solid('9c7a4e'), step=0.5).round('base', 'y', c, 1.5, 14.05, 14.7, liquid('7fc4e8'), step=0.5)
    m.round('base', 'y', c, 2, 14, 16, glass('e2f1f5', 60), solid=False, step=0.5)
    m.bone('float', (8, 14.6, 8), moving=True)
    m.box('float', (7.6, 14.5, 7.6), (8.4, 15, 8.4), solid('d8443a'))
    m.anim('run', 2.0, {'bubbles': {'position': lambda t: (0.1 * math.sin(t * math.pi * 4), 1.6 * (t / 2 % 1), 0)},
                        'float': {'position': lambda t: (0, 0.7 * max(0, math.sin((t % 1) * math.pi * 2.5)) if t % 1 < 0.4 else 0, 0)}}, n=40)
    return m


def pot_still():
    """Fabric only: copper pot over a fire, swan neck, condenser in a cask of cold water, the spirit drips into a bottle."""
    m, c, k = Model('pot_still'), (5.5, 8.5), (12.5, 9.5)
    m.box('base', (0.5, 0, 1), (15.5, 1, 15.5), plate('3a3f46', rivets=False))
    # brick hearth
    def bricks(p):
        p.rgb[:] = col('8a4a38') * (0.88 + 0.2 * p.rng.random((p.h, p.w)))[..., None]
        if p.n[1] == 0:
            row = np.floor(p.j / 3).astype(int)
            p.rgb[(p.j % 3 == 2) | ((p.i + row * 3) % 6 == 5)] = col('b7a894')
    m.box('base', (1, 1, 4), (10, 4, 13), bricks, detail={'north': at(5, 1, 12, 5, grille), 'up': lambda p: p.rgb.__imul__(0.6)})
    cop = lambda ce=c, ax='y', **kw: tube(ax, ce, 'c0703f', **kw)
    brass = tube('y', c, BRASS)
    for d, y0, y1, mat in ((8, 4, 5, cop()), (9, 5, 5.5, brass), (9, 5.5, 8.5, cop()), (8, 8.5, 9.25, cop()), (6, 9.25, 10, cop()), (4, 10, 10.75, cop())): m.round('base', 'y', c, d, y0, y1, mat)
    m.round('base', 'y', c, 3, 10.75, 13, cop()).round('base', 'y', c, 4, 13, 13.5, brass).round('base', 'y', c, 4, 13.5, 14.75, cop()).round('base', 'y', c, 2, 14.75, 15.5, cop())
    # swan neck, falling a little towards the condenser
    m.box('base', (6.2, 13.7, 8), (13.2, 14.8, 9.2), cop((14.25, 8.6), 'x'), rot=(0, 0, -9), pivot=(6.2, 14.25, 8.6))
    m.box('base', (12, 11.5, 8), (13, 13.6, 9.2), cop((12.5, 8.6)))
    # condenser: wooden tub, water, the coil shows at the top
    m.round('base', 'y', k, 6, 1, 10.5, staves('y', k, '80562f', bands=((2, 2.75), (8.5, 9.25))))
    m.round('base', 'y', k, 5, 10.5, 10.8, liquid('4f9fd0', top='8fd0f0'))
    m.round('base', 'y', k, 3, 10.8, 11.5, cop(k))
    # outlet and bottle
    m.box('base', (12.1, 4.6, 4.4), (12.9, 5.4, 6.8), cop((12.5, 5), 'z')).box('base', (12.2, 4.1, 4.4), (12.8, 4.6, 5), solid('c0703f'))
    j = (12.5, 4.2)
    m.round('base', 'y', j, 2.5, 1.05, 2, liquid('d9eef5', top='f4fbff'), step=0.5).round('base', 'y', j, 3, 1, 3, glass('e2f1f5', 50), solid=False, step=0.5)
    m.round('base', 'y', j, 1.5, 3, 3.7, glass('e2f1f5', 60), solid=False, step=0.5)
    m.bone('lit_drop', (12.5, 4, 4.6), moving=True)
    m.box('lit_drop', (12.35, 3.7, 4.45), (12.65, 4.1, 4.75), solid('c8ecff', 0))
    gauge(m, 5.5, 7, 3.4, 2.5)
    m.anim('run', 1.6, {'needle': {'rotation': lambda t: (0, 0, 20 + 10 * math.sin(t * math.pi * 1.25))},
                        'lit_drop': {'position': {0: (0, 0, 0), 0.8: (0, 0, 0), 1.2: (0, -1.9, 0), 1.6: (0, -1.9, 0)},
                                     'scale': {0: (0, 0, 0), 0.8: (1, 1, 1), 1.19: (1, 1, 1), 1.2: (0, 0, 0), 1.6: (0, 0, 0)}}}, n=16)
    return m


def oak_cask():
    """Fabric only: a barrel lying on its cradle, with a tap; while something matures in it, a drop falls into the glass now and then."""
    m, c = Model('oak_cask'), (8, 8.75)
    beam = wood('6b4526', 'x')
    for z in (3, 11.5):
        m.box('base', (1.5, 0, z), (14.5, 1.5, z + 1.75), beam)
        for x, r in ((1.5, 18), (11.75, -18)): m.box('base', (x, 1.2, z + 0.1), (x + 2.75, 4.2, z + 1.65), beam, rot=(0, 0, r))
    oak = lambda *b: staves('z', c, bands=b)
    for d, z0, z1, b in ((11, 1.5, 3.5, ((1.75, 2.75),)), (12, 3.5, 6, ((4, 4.75),)), (13, 6, 10.5, ()), (12, 10.5, 13, ((11.5, 12.25),)), (11, 13, 15, ((13.75, 14.75),))):
        m.round('base', 'z', c, d, z0, z1, oak(*b))
    # rim in front of the head, bung on top, brand on the head
    m.round('base', 'z', c, 9, 1.25, 1.5, staves('z', c, '7c5029'))
    m.round('base', 'y', (8, 8.25), 2, 15, 15.75, solid('b98a55'), step=0.5)
    m.box('base', (6.5, 10, 1.1), (9.5, 11.5, 1.25), solid('3f2814'), detail={'north': lambda p: [p.px(x, y, 'c99a5e') for x, y in ((0, 0), (0, 1), (0, 2), (1, 1), (2, 0), (2, 1), (2, 2), (4, 0), (5, 0), (4, 1), (4, 2), (5, 2))]})
    # tap and a glass
    m.box('base', (7.5, 5, -0.5), (8.5, 6, 1.25), tube('z', (8, 5.5), BRASS)).box('base', (7.65, 4, -0.5), (8.35, 5, 0.2), solid(BRASS)).box('base', (7.6, 6, -0.2), (8.4, 7.2, 0.3), solid('6b4526'))
    g = (8, -0.15 + 0.6)
    m.round('base', 'y', g, 1.5, 0.05, 0.9, liquid('5e1226', top='74182f'), step=0.5).round('base', 'y', g, 2, 0, 2, glass('e2f1f5', 50), solid=False, step=0.5)
    m.bone('lit_drop', (8, 3.9, 0), moving=True)
    m.box('lit_drop', (7.85, 3.6, -0.3), (8.15, 4, 0), solid('6e162c', 0))
    m.anim('run', 4.0, {'lit_drop': {'position': {0: (0, 0, 0), 2: (0, 0, 0), 2.4: (0, -2.6, 0), 4: (0, -2.6, 0)},
                                     'scale': {0: (0, 0, 0), 2: (1, 1, 1), 2.39: (1, 1, 1), 2.4: (0, 0, 0), 4: (0, 0, 0)}}}, n=16)
    return m


def exhaust_fan():
    m = Model('exhaust_fan')
    fr, c = plate('8f98a1'), (8, 8)
    def louvres(p):
        p.rgb[:] = col('1a1d21')
        for y in range(2, p.h, 4): p.rect(0, y, -1, y, '3a4048').rect(0, y + 1, -1, y + 1, '0e1012')
    m.box('base', (0, 0, 15), (16, 16, 16), {'north': louvres, '*': fr})
    tray2 = lambda x0, y0, x1, y1, z0, z1, t: [m.box('base', *b, fr) for b in (((x0, y1 - t, z0), (x1, y1, z1)), ((x0, y0, z0), (x1, y0 + t, z1)), ((x0, y0 + t, z0), (x0 + t, y1 - t, z1)), ((x1 - t, y0 + t, z0), (x1, y1 - t, z1)))]
    tray2(0, 0, 16, 16, 12, 15, 1)
    inner = plate('5f6770', rivets=False)
    for sx, sy in ((1, 1), (-1, 1), (1, -1), (-1, -1)):                 # rounds the opening
        for w, h in ((4, 1), (2, 1), (1, 2)):
            y = {(4, 1): 1, (2, 1): 2, (1, 2): 3}[(w, h)]
            x0, x1 = (1, 1 + w) if sx > 0 else (15 - w, 15)
            y0, y1 = (y, y + h) if sy > 0 else (16 - y - h, 16 - y)
            m.box('base', (x0, y0, 12.25), (x1, y1, 15), inner)
    m.box('base', (7, 7, 14.25), (9, 9, 15), solid('30343a'))
    m.bone('blades', (8, 8, 13.6), moving=True)
    for k in range(5):
        b = m.bone(f'blade{k}', (8, 8, 13.6), parent='blades', rot=(0, 0, 72 * k))
        m.box(b, (6.9, 9.2, 13.5), (9.3, 14.2, 13.75), plate('c5ccd3', rivets=False), rot=(0, 28, 0), pivot=(8.1, 11.7, 13.6))
    m.round('blades', 'z', c, 3, 12.75, 14.25, tube('z', c, '3f6485', cap='4f7ba5'))
    wire = tube('x', (8, 12.1), 'b9c0c7')
    for y in (3.4, 5.6, 7.8, 10, 12.2): m.box('base', (1 + abs(y - 7.8) * 0.25, y, 12), (15 - abs(y - 7.8) * 0.25, y + 0.4, 12.25), solid('aeb5bd'))
    m.box('base', (7.8, 1, 11.9), (8.2, 15, 12.1), solid('aeb5bd'))
    m.box('base', (13.25, 0.2, 11.75), (15.5, 0.9, 12), solid('23272c'), detail={'north': leds((1, 0, '43e88d'))})
    m.anim('run', 0.8, {'blades': {'rotation': {0: (0, 0, 0), 0.8: (0, 0, -360)}}})
    return m


def fume_hood():
    m = Model('fume_hood')
    white = plate(ENAMEL, lo='7f878f', rivets=False)
    m.box('base', (0.5, 0, 1.5), (15.5, 1, 15.5), solid('2b2f35'))
    m.box('base', (0, 1, 1), (16, 7, 16), white, detail={'north': seam(('v', 16)), 'east west': seam(('v', 15))})
    for x in (6.75, 8.75): m.box('base', (x, 3, 0.5), (x + 0.5, 6, 1), plate(CHROME, rivets=False))
    m.box('base', (0, 7, 0.5), (16, 8, 16), plate('343940', hi='6d757f', rivets=False))
    baffle = lambda p: (p.rgb.__setitem__(slice(None), col('c4cbd1')), [p.rect(2, y, -3, y, '30343a') for y in (3, 9)], [p.rect(x, 0, x, -1, 'aab2b9') for x in (9, 18)])[0]
    m.box('base', (0, 8, 2), (1, 16, 16), white).box('base', (15, 8, 2), (16, 16, 16), white)
    m.box('base', (1, 8, 15), (15, 16, 16), {'north': baffle, '*': white}).box('base', (1, 14.75, 2.5), (15, 16, 15), white)
    m.box('base', (0, 13.25, 1.25), (16, 16, 2.5), white, detail={'north': both(at(19, 1, 28, 4, screen, '7bd4ff', seed=6), leds((3, 2, '43e88d'), (5, 2, 'e8a33d')), lambda p: p.rect(8, 1, 10, 3, '2a2e34').px(9, 1, 'e6e9ec'))})
    m.box('base', (3, 14.4, 7), (13, 14.75, 9), solid('f4f7fa'), detail={'down north south': lambda p: p.light(0, 0, -1, -1, 'fdfdf2', 'c9cdd0')})
    # sash with handle and counterweight cables
    m.box('base', (1, 10, 2), (15, 13.25, 2.3), glass('d5ecf0', 20), solid=False)
    m.box('base', (1, 9.5, 1.75), (15, 10, 2.5), plate(CHROME, rivets=False)).box('base', (5, 9.5, 1.25), (11, 9.9, 1.75), solid('30343a'))
    # inside: beaker, bottle, gas taps
    m.round('base', 'y', (10.8, 9), 3, 8.1, 9.6, liquid('57c05a', top='a4eb9c'), step=0.5).round('base', 'y', (10.8, 9), 3.5, 8, 11, glass('e2f1f5', 44), solid=False, step=0.5)
    m.box('base', (4, 8, 9), (6.5, 10.5, 11.5), solid('7a4a22')).box('base', (4.75, 10.5, 9.75), (5.75, 11.5, 10.75), solid('30343a'))
    m.box('base', (3.95, 8.6, 8.95), (6.55, 9.9, 9), solid('eceff1'))
    for x, k in ((3, RED), (12.5, '3a6ea5')): m.box('base', (x, 6, 0.6), (x + 0.6, 6.6, 1), solid(k))
    # air flow ribbon on the sash
    m.bone('ribbon', (3, 9.5, 2.4), moving=True)
    m.box('ribbon', (2.6, 7.9 + 0.2, 2.38), (3.4, 9.5, 2.42), solid('ff8a3a', 0), solid=False)
    # exhaust collar
    m.round('base', 'y', (8, 9), 6, 16, 16.5, tube('y', (8, 9), '707983')).round('base', 'y', (8, 9), 5, 16.5, 17.5, tube('y', (8, 9), '9aa3ad'))
    m.anim('run', 2.0, {'ribbon': {'rotation': lambda t: (-38 - 9 * math.sin(t * 2 * math.pi) - 5 * math.sin(t * 5 * math.pi), 0, 4 * math.sin(t * 3 * math.pi))}})
    return m


def grow_lamp():
    m = Model('grow_lamp')
    al = plate('c9ced4', rivets=False)
    def diodes(p):
        p.rgb[:] = col('1a1c21')
        cs = ('ff4fc4', '8f63ff', 'ff4fc4', 'fff2dc', 'ff4fc4')
        for y in range(1, p.h - 2, 3):
            for x in range(1, p.w - 2, 3): p.light(x, y, x + 1, y + 1, cs[(x // 3 + y // 3 * 2) % 5], '33293a')
    tray(m, 'base', 1, 11.5, 1, 15, 13, 15, 0.75, al)
    m.box('base', (1.75, 12, 1.75), (14.25, 13, 14.25), {'down': diodes, '*': al})
    for k in range(9): m.box('base', (2 + k * 1.45, 13, 2), (2.4 + k * 1.45, 14, 14), solid('aab1b8'))
    m.box('base', (5, 13, 6), (11, 14.75, 10), plate('30343a', rivets=False), detail={'north south': leds((2, 1, '43e88d'))})
    m.box('base', (6.5, 15.5, 6.5), (9.5, 16, 9.5), plate(STEEL, rivets=False)).box('base', (7.7, 14.75, 7.7), (8.3, 15.5, 8.3), solid('16181b'))
    for s in (-1, 1):                                                    # steel cables from the mount to the panel
        x = 8 + s * 3.25
        m.box('base', (x - 2.4, 14.65, 7.85), (x + 2.4, 14.95, 8.15), solid('8d959f'), rot=(0, 0, -s * 19.6))
    return m


def generator():
    """Fabric only: portable generator, tank above the engine, exhaust at the back right."""
    m = Model('generator')
    red, dark, tube_c = 'c0392b', '2b2f35', '3b4148'
    pipe = lambda ax, c: tube(ax, c, tube_c)
    # frame of bent tubes on rubber feet
    for z in (2.5, 13.5):
        for x in (1.25, 14.75):
            m.round('base', 'y', (x, z), 1.5, 0.75, 12, pipe('y', (x, z)))
            m.box('base', (x - 0.75, 0, z - 1), (x + 0.75, 0.75, z + 1), solid('17191c'))
        m.round('base', 'x', (12.25, z), 1.5, 1.25, 14.75, pipe('x', (12.25, z)))
        m.round('base', 'x', (1.75, z), 1.5, 1.25, 14.75, pipe('x', (1.75, z)))
    # tank with cap and fuel gauge
    m.box('base', (2.5, 9.25, 3.5), (13.5, 12.5, 12.5), plate(red, hi='e2685b', lo='7d1f16', rivets=False), detail={'north south': seam(('h', 3))})
    m.box('base', (3.25, 12.5, 4.25), (12.75, 13, 11.75), plate(red, hi='e2685b', lo='7d1f16', rivets=False))
    m.round('base', 'y', (5.5, 8), 3, 13, 13.75, tube('y', (5.5, 8), '26292e'))
    m.box('base', (9, 13, 7), (11, 13.2, 9), solid('e8e4d6'))
    # alternator on the left, engine with cooling fins on the right: they shake while it runs
    m.bone('engine', (9, 3, 8), moving=True)
    m.round('engine', 'x', (5.5, 8), 6, 2.25, 7.5, tube('x', (5.5, 8), '8d959f', bands=((3, 3.5, '5f6770'), (6.5, 7, '5f6770'))))
    m.box('engine', (7.5, 2.75, 4.5), (13.25, 5.25, 11.5), plate('4a5058', rivets=False))
    for k in range(4): m.box('engine', (8, 5.4 + k, 4.75), (12.75, 5.9 + k, 11.25), solid('a7afb8', 0.03))
    m.box('engine', (8.75, 5.25, 5.5), (12, 9, 10.5), solid('565d66'))
    # recoil starter with its handle, muffler and exhaust
    m.round('base', 'x', (5.5, 8), 5, 13.25, 14.25, tube('x', (5.5, 8), dark, cap='3a4047'))
    m.box('base', (14.25, 6.5, 6.75), (14.75, 7.25, 9.25), solid('e0a92e'))
    m.round('base', 'x', (7.5, 12.75), 2.5, 8, 13, tube('x', (7.5, 12.75), '6d6459'))
    m.round('base', 'y', (13.5, 12), 1.5, 7.5, 17, tube('y', (13.5, 12), '6d6459', bands=((16.25, 17, '2a2622'),)))
    # panel on the front: sockets, display, lamps
    m.box('base', (2, 2.5, 1.75), (8.5, 8.5, 2.75), plate('343a42', rivets=False), detail={'north': both(
        at(1, 1, 8, 5, screen, '43e88d', seed=3), leds((10, 2, '43e88d'), (10, 4, 'ffb03a')),
        lambda p: [p.rect(x, 7, x + 3, 10, 'd8dbde').px(x + 1, 8, '1a1c20').px(x + 2, 8, '1a1c20') for x in (1, 7)])})
    shake = lambda f, a: (lambda t: (a * math.sin(t * f * 2 * math.pi), a * abs(math.sin(t * f * 2 * math.pi + 1)), 0))
    m.anim('run', 0.5, {'engine': {'position': shake(6, 0.12), 'rotation': lambda t: (0, 0, 0.6 * math.sin(t * 16 * math.pi))}})
    return m


def biogas_tank():
    """Fabric only: green drum, the slurry bubbles behind the window."""
    m = Model('biogas_tank')
    green, c = '4d7a3a', (8, 8)
    m.box('base', (1, 0, 1), (15, 1, 15), plate('3a4047', rivets=False))
    body = tube('y', c, green, bands=((1.5, 2, '33542a'), (12.5, 13, '33542a')))
    m.round('base', 'y', c, 13, 1, 3.5, body).round('base', 'y', c, 13, 11.5, 13.5, body).round('base', 'y', c, 11, 13.5, 14.5, body)
    m.box('base', (2, 3.5, 6), (4.5, 11.5, 10.5), body).box('base', (11.5, 3.5, 6), (14, 11.5, 10.5), body)
    m.box('base', (3.25, 3.5, 10.5), (12.75, 11.5, 12.75), body).box('base', (5.5, 3.5, 12.75), (10.5, 11.5, 14.25), body)
    m.box('base', (3, 3.5, 3.5), (4.5, 11.5, 6), body).box('base', (11.5, 3.5, 3.5), (13, 11.5, 6), body)
    # window: slurry, bubbles, glass with a steel rim
    m.box('base', (4.5, 3.5, 4), (11.5, 9.25, 11), liquid('6b7a24', top='9fb03a'))
    m.box('base', (4.5, 3.5, 2.25), (11.5, 11.5, 2.75), glass('dfeedd', 34), solid=False)
    rim = plate('8f98a1', rivets=False)
    for b in (((4, 3, 1.75), (12, 3.75, 3.5)), ((4, 11.25, 1.75), (12, 12, 3.5)), ((4, 3.75, 1.75), (4.75, 11.25, 3.5)), ((11.25, 3.75, 1.75), (12, 11.25, 3.5))): m.box('base', *b, rim)
    m.bone('bubbles', (8, 3.5, 3.6), moving=True)
    for x, y, s in ((5.6, 3.9, 0.7), (7.4, 5.2, 0.5), (9.2, 4.3, 0.8), (10.3, 6.1, 0.5), (6.5, 7.0, 0.6), (8.6, 7.4, 0.4)):
        m.box('bubbles', (x, y, 3.4), (x + s, y + s, 3.9), solid('c8d870', 0))
    # hatch, gas dome with pipe down the side, gauge
    m.round('base', 'y', (5.5, 9.5), 4, 14.5, 15.25, tube('y', (5.5, 9.5), '6b747d')).box('base', (5.1, 15.25, 8), (5.9, 15.75, 11), solid('c9a23a'))
    m.round('base', 'y', (11, 9), 2, 14.5, 16, tube('y', (11, 9), BRASS))
    m.box('base', (11.5, 15, 8.6), (15, 15.8, 9.4), tube('x', (15.4, 9), COPPER)).box('base', (14.2, 1, 8.6), (15, 15, 9.4), tube('y', (14.6, 9), COPPER))
    m.box('base', (12, 4.5, 2.6), (14, 6.5, 4.6), plate('343a42', rivets=False), detail={'north': leds((1, 1, '43e88d'), (2, 1, 'ffb03a'))})
    m.anim('run', 1.6, {'bubbles': {'position': lambda t: (0.15 * math.sin(t * 2.5 * math.pi), 1.9 * (t / 1.6), 0)}})
    return m


def wind_turbine():
    """Fabric only: two blocks of mast, three blades that reach half a block to each side."""
    m = Model('wind_turbine')
    white, hub = 'e6e9ec', (8, 27)
    m.box('base', (3, 0, 3), (13, 1, 13), plate('8b9299'))
    m.round('base', 'y', (8, 8), 6, 1, 3, tube('y', (8, 8), '9aa3ad'))
    m.round('base', 'y', (8, 8), 4, 3, 13, tube('y', (8, 8), white)).round('base', 'y', (8, 8), 3, 13, 25.5, tube('y', (8, 8), white))
    m.box('base', (6.6, 4, 5.4), (9.4, 8.5, 6.2), plate('343a42', rivets=False), detail={'north': both(at(1, 1, 4, 4, screen, '7bd4ff', seed=2), leds((1, 6, '43e88d'), (3, 6, 'ffb03a')))})
    m.box('base', (6, 25.25, 4.5), (10, 28.75, 12), plate(white, rivets=False), detail={'east west': both(at(3, 2, -4, 3, vents))})
    m.box('base', (6.6, 25.75, 12), (9.4, 28.25, 13), plate('c22b22', rivets=False))
    m.box('base', (7.75, 28.75, 10), (8.25, 30.5, 10.5), solid('30343a')).box('base', (7.6, 30.5, 9.85), (8.4, 31.2, 10.65), solid('d8322a'), detail={'north south east west': leds((0, 0, 'ff4a3a'))})
    m.bone('rotor', (8, 27, 3.5), moving=True)
    m.round('rotor', 'z', hub, 3, 2.25, 4.5, tube('z', hub, 'c9ced4', cap='d8322a'))
    for k in range(3):
        b = m.bone(f'wing{k}', (8, 27, 3.5), parent='rotor', rot=(0, 0, 120 * k))
        m.box(b, (7.3, 28, 3.2), (8.7, 30, 3.8), solid('aab2ba'))
        m.box(b, (6.9, 30, 3.3), (9.3, 35.5, 3.7), plate(white, rivets=False), rot=(0, 16, 0), pivot=(8, 32, 3.5))
        m.box(b, (7.2, 35.5, 3.3), (8.8, 40, 3.7), {'*': plate(white, rivets=False)}, detail={'north south': lambda p: p.rect(0, 1, -1, 3, 'd8322a')}, rot=(0, 16, 0), pivot=(8, 32, 3.5))
    m.anim('run', 3.0, {'rotor': {'rotation': {0: (0, 0, 0), 3.0: (0, 0, -360)}}})
    return m


def exercise_bike():
    """Fabric only: flywheel with a dynamo in front, display on the handlebar. The saddle is 11 high."""
    m = Model('exercise_bike')
    frame, black = plate('d9dde1', rivets=False), solid('1d2024')
    for z in (1.5, 13): m.box('base', (4, 0, z), (12, 1, z + 1.5), plate('343a42', rivets=False)).box('base', (3.5, 0, z), (4, 1.2, z + 1.5), black).box('base', (12, 0, z), (12.5, 1.2, z + 1.5), black)
    m.box('base', (7.25, 1, 2), (8.75, 2, 14), frame)
    m.box('base', (7.25, 1.5, 9.3), (8.75, 9.5, 10.8), frame, rot=(8, 0, 0), pivot=(8, 2, 10))
    m.box('base', (7.25, 2, 3.4), (8.75, 14.5, 4.9), frame, rot=(-6, 0, 0), pivot=(8, 2, 4))
    m.box('base', (7.3, 5.6, 4), (8.7, 6.9, 10.5), plate('c0392b', hi='e2685b', rivets=False))
    # saddle
    m.box('base', (5.6, 10, 8), (10.4, 11, 12), solid('24272b', 0.06)).box('base', (6.9, 10, 5.2), (9.1, 10.9, 8), solid('24272b', 0.06))
    # handlebar and display
    m.box('base', (3.2, 14, 3.4), (12.8, 14.8, 4.2), tube('x', (14.4, 3.8), CHROME))
    for x in (3, 11): m.box('base', (x, 13.8, 3.2), (x + 2, 15, 6.6), black)
    m.box('base', (6, 14.4, 2.2), (10, 17, 3.2), plate('343a42', rivets=False), detail={'south': at(1, 1, -2, -2, screen, '43e88d', seed=5)}, rot=(-20, 0, 0), pivot=(8, 14.5, 3))
    # flywheel, dynamo with a cable
    m.bone('wheel', (8, 5, 3.6), moving=True)
    m.round('wheel', 'x', (5, 3.6), 7, 6.2, 7, tube('x', (5, 3.6), '3a4047', cap='59626b'))
    m.round('wheel', 'x', (5, 3.6), 7, 9, 9.8, tube('x', (5, 3.6), '3a4047', cap='59626b'))
    for a, b in ((6.1, 6.2), (9.8, 9.9)): m.box('wheel', (a, 6.6, 3.1), (b, 8, 4.1), solid('d8322a'))
    m.box('base', (9.9, 2, 5.6), (12, 5, 8), plate('c9a23a', rivets=False), detail={'east north': leds((1, 1, '43e88d'))})
    m.box('base', (11, 0.4, 8), (11.5, 0.9, 14.5), black).box('base', (11, 0.4, 7.4), (11.5, 2, 8), black)
    # cranks and pedals
    m.bone('crank', (8, 4, 8), moving=True)
    m.box('crank', (5.6, 3.6, 7.6), (10.4, 4.4, 8.4), tube('x', (4, 8), CHROME))
    m.box('crank', (5.2, 3.6, 7.6), (5.8, 6.8, 8.4), solid('8d959f')).box('crank', (10.2, 1.2, 7.6), (10.8, 4.4, 8.4), solid('8d959f'))
    m.bone('pedal_l', (4.4, 6.4, 8), parent='crank', moving=True)
    m.bone('pedal_r', (11.6, 1.6, 8), parent='crank', moving=True)
    m.box('pedal_l', (3.4, 6.1, 6.9), (5.2, 6.7, 9.1), black).box('pedal_r', (10.8, 1.3, 6.9), (12.6, 1.9, 9.1), black)
    m.anim('run', 1.0, {'crank': {'rotation': {0: (0, 0, 0), 1: (-360, 0, 0)}}, 'pedal_l': {'rotation': {0: (0, 0, 0), 1: (360, 0, 0)}},
                        'pedal_r': {'rotation': {0: (0, 0, 0), 1: (360, 0, 0)}}, 'wheel': {'rotation': {0: (0, 0, 0), 1: (-720, 0, 0)}}})
    return m


def lightning_catcher():
    """Fabric only: a slender mast of two blocks that ends in a copper tip; the coil sits in a glass tube halfway up."""
    m = Model('lightning_catcher')
    c = (8, 8)
    mast = lambda k: tube('y', c, k)
    m.box('base', (4, 0, 4), (12, 1, 12), plate('4a5058', rivets=False))
    for x, z in CORNERS(4.75, 11.25): m.box('base', (x - 0.4, 1, z - 0.4), (x + 0.4, 1.4, z + 0.4), solid(CHROME))
    m.box('base', (6, 1, 6), (10, 6, 10), plate('343a42', rivets=False), detail={'north': both(at(1, 1, 6, 5, screen, '7bd4ff', seed=8), leds((2, 7, '43e88d'), (5, 7, 'ffb03a')))})
    m.round('base', 'y', c, 3, 6, 9, mast('8d959f'))
    # coil between two brass rings, glass around it
    m.round('base', 'y', c, 5, 9, 10, mast(BRASS)).round('base', 'y', c, 5, 19, 20, mast(BRASS))
    m.box('base', (7.5, 10, 7.5), (8.5, 19, 8.5), solid('5a6169'))
    for k in range(6): m.round('base', 'y', c, 3, 10.5 + k * 1.4, 11.3 + k * 1.4, mast(COPPER))
    m.round('base', 'y', c, 5, 10, 19, glass('d5ecff', 40), solid=False)
    # ceramic insulators, then the rod with its tip
    for k, d in enumerate((4, 3, 4, 3, 4)): m.round('base', 'y', c, d, 20 + k * 0.8, 20.8 + k * 0.8, mast('ece7dc'))
    m.round('base', 'y', c, 2, 24, 30, mast(COPPER))
    m.box('base', (6.6, 27, 6.6), (9.4, 27.8, 9.4), plate(BRASS, rivets=False)).box('base', (7.5, 30, 7.5), (8.5, 32, 8.5), solid('d98a55'))
    # after a strike: sparks climb the coil
    def bolt(p): p.light(0, 0, -1, -1, 'bfe6ff')
    for i, turn in enumerate((0, 120, 240)):
        arc = m.bone(f'lit_arc{i}', (8, 14.5, 8), rot=(0, turn, 0), moving=True)
        for k, dx in enumerate((-0.4, 0.3, -0.2, 0.4, -0.35, 0.2)): m.box(arc, (7.8 + dx, 10.2 + k * 1.45, 5.95), (8.2 + dx, 11.65 + k * 1.45, 6.3), solid('bfe6ff', 0), detail={'*': bolt}, solid=False)
    m.anim('run', 1.2, {f'lit_arc{i}': {'rotation': (lambda i: lambda t: (0, 40 * math.floor(t * 10 + i), 0))(i),
                                       'scale': (lambda i: lambda t: (1, 1, 1) if (math.floor(t * 10) + i) % 3 else (0.7, 0.5, 0.7))(i)} for i in range(3)})
    return m


MODELS = (grinder, extractor, lab_station, press, grow_tent, chemical_reactor, crystallizer, pill_press, exhaust_fan, fume_hood, grow_lamp)
# only the Fabric version has them, fabric_items.py fetches the files
FABRIC = (rosin_press, breeding_station, generator, biogas_tank, wind_turbine, exercise_bike, lightning_catcher, brew_kettle, fermentation_vat, pot_still, oak_cask)


def _write(job):
    (MODELS + FABRIC)[job[0]]().bake().write(job[1])


def _preview(job):
    f, out = (MODELS + FABRIC)[job[0]], job[1]
    m = f().bake()
    views = ((-32, 24), (32, 24), (148, 24), (0, 8)) if f.__name__ != 'grow_lamp' else ((-32, 24), (32, -30), (148, 24), (0, -60))
    tall = dict(focus=(8, 16, 8), zoom=0.62) if f.__name__ == 'grow_tent' else dict(focus=(8, 20, 8), zoom=0.5) if f.__name__ in ('wind_turbine', 'lightning_catcher') else dict(focus=(8, 14, 8), zoom=0.42) if f.__name__ == 'breeding_station' else {}
    if f.__name__ == 'breeding_station': views = ((-32, 24), (32, 12), (148, 24), (0, 8), (0, 70))
    m.preview(views, time=job[2], **tall).save(os.path.join(out, f.__name__ + '.png'))
    return f'{f.__name__}: {len(m.boxes)} boxes, {len(m.patches)} quads, {m.separated} flush faces separated, atlas {m.tw}x{m.th}, glow {m.has(1)}, glass {m.has(2)}'


def build_fabric(assets):
    for i in range(len(FABRIC)): _write((len(MODELS) + i, assets))


def build(assets):
    with Pool() as pool: pool.map(_write, [(i, assets) for i in range(len(MODELS))])


if __name__ == '__main__':
    out, names = sys.argv[2], sys.argv[3:]
    os.makedirs(out, exist_ok=True)
    with Pool() as pool:
        for line in pool.imap(_preview, [(i, out, {'crystallizer': 5.0, 'rosin_press': 2.9, 'breeding_station': 2.6}.get(f.__name__, 0.35)) for i, f in enumerate(MODELS + FABRIC) if not names or f.__name__ in names]): print(line)
