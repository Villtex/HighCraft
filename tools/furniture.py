#!/usr/bin/env python3
"""Furniture of the Fabric version: sofa, bean bag, park bench, pallet table, lab stool. Textures, models, blockstates, items, recipes, loot, tags, texts.

convert_data.py calls merge(). Blocks and sitting: SeatBlock.java. Look at it without the game: python3 tools/furniture.py preview <file.png>

All models look north. Faces take the part of the texture that lies at their own place in the block (like models without "uv"), so every texture is a plain
picture of the block from above, from the front or from the side. The upholstery is one 32x32 sheet per colour with four such pictures: TOP, FRONT, SIDE, PLAIN.
"""
import io
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_structures
import nbt
from px import Canvas, hexc, mix, shade

NS = 'highcraft'
# upholstery, a little calmer than the wool of the game
COLORS = {'white': '#dcdcd6', 'orange': '#d9772b', 'magenta': '#b04aa6', 'light_blue': '#5fa3cf', 'yellow': '#dfb23a', 'lime': '#7fae35', 'pink': '#dc8fa6',
          'gray': '#4b5056', 'light_gray': '#96978f', 'cyan': '#2b8587', 'purple': '#6f3b99', 'blue': '#38489a', 'brown': '#754a2f', 'green': '#51692b',
          'red': '#9c2f2c', 'black': '#26262b'}
SHAPES = ('single', 'left', 'right', 'middle', 'corner_left', 'corner_right')
TOP, FRONT, SIDE, PLAIN = (0, 0), (8, 0), (0, 8), (8, 8)        # place on the sheet in uv units

LANG = {
    'block.highcraft.sofa': 'Sofa',
    'block.highcraft.bean_bag': 'Bean Bag',
    'block.highcraft.park_bench': 'Park Bench',
    'block.highcraft.pallet_table': 'Pallet Table',
    'block.highcraft.lab_stool': 'Lab Stool',
    'entity.highcraft.seat': 'Seat',
    'tooltip.highcraft.dyeable': 'Right-click with a dye to change the colour',
}


# =====================================================================
# Textures
# =====================================================================
def upholstery(color):
    base = hexc(COLORS[color])
    dark = sum(base[:3]) < 150
    light = lambda t: mix(base, (255, 244, 224, 255), t * (0.55 if dark else 1))
    deep = lambda t: mix(base, (18, 10, 30, 255), t)
    rnd = random.Random(7)
    cv = Canvas(32, 32)
    weave = [[rnd.choice((-1, 0, 0, 0, 1)) for _ in range(16)] for _ in range(16)]

    def cloth(x, y, k):
        k += weave[y % 16][x % 16] * 0.025
        return light(k) if k > 0 else deep(-k)

    for y in range(16):
        for x in range(16):
            edge = min(x, 15 - x)
            # from above: seat cushion between z 1 and 11, seam at the borders, light piping inside
            dip = 0.10 - 0.012 * (abs(x - 7.5) + abs(y - 5.5))
            cv.set(x, y, cloth(x, y, -0.38 if edge == 0 else 0.20 if edge == 1 or y == 1 else dip))
            # from the front: back cushion (rows 0 to 7) with two buttons, seat cushion (rows 7 to 10), frame below
            if y < 8:
                k = -0.38 if edge == 0 else 0.26 if y == 0 else 0.16 if edge == 1 else 0.08 - 0.03 * y
            else:
                k = (0.05, -0.02, -0.12, -0.34, -0.10, -0.16, -0.22, -0.28)[y - 8]
                if edge == 0 and y < 11: k = -0.38
            cv.set(16 + x, y, cloth(x, y, k))
            # from the side: light upper edge, darker towards the floor
            cv.set(x, 16 + y, cloth(x, y, 0.16 if y == 4 else 0.04 - 0.02 * y))
            cv.set(16 + x, 16 + y, cloth(x, y, 0.03))
    for x in (5, 10):                                                       # buttons with creases
        cv.set(16 + x, 4, deep(0.55)); cv.set(16 + x, 3, deep(0.2)); cv.set(16 + x, 5, light(0.22))
        cv.set(15 + x, 4, deep(0.16)); cv.set(17 + x, 4, deep(0.16)); cv.set(16 + x, 2, deep(0.08)); cv.set(16 + x, 6, deep(0.08))
    return cv


def boards(tones, seed, gaps=(), nails=()):
    """Planks along x: one tone per row, gaps are dark rows."""
    cv, rnd = Canvas(), random.Random(seed)
    for y in range(16):
        tone = hexc(tones[y % len(tones)])
        grain = [rnd.random() for _ in range(4)]
        for x in range(16):
            k = 0.92 + 0.12 * grain[x // 4] + (0.05 if (x * 5 + y * 3) % 11 == 0 else 0)
            cv.set(x, y, shade(tone, 0.55 if y in gaps else min(1.08, k)))
        for x in nails: cv.set(x, y, shade(tone, 0.6)) if y % 3 == 1 else None
    return cv


def iron():
    cv = Canvas()
    for y in range(16):
        for x in range(16): cv.set(x, y, hexc(('#3d464b', '#333b40', '#2b3236', '#333b40')[(x + y // 2) % 4]))
    return cv


def vinyl():
    cv = Canvas()
    for y in range(16):
        for x in range(16):
            d = ((x - 6.5) ** 2 + (y - 6) ** 2) ** 0.5
            cv.set(x, y, mix(hexc('#565c69'), hexc('#262930'), min(1, d / 7)))
    return cv


def clutter():
    """Upper half: magazine (8x8), dark glass and ash; lower half: paper, filter, glow."""
    cv = Canvas(fill=hexc('#2a3034'))
    cv.rect(0, 0, 7, 7, hexc('#e8e2d2')); cv.rect(0, 0, 7, 1, hexc('#c8342f')); cv.rect(1, 3, 6, 6, hexc('#4f8f4a')); cv.rect(3, 4, 4, 5, hexc('#a6dc78'))
    for x in range(8, 16):
        for y in range(8): cv.set(x, y, hexc('#46525a') if x in (8, 15) or y in (0, 7) else hexc('#8b8a86' if (x * 3 + y * 5) % 4 else '#b9b6ae'))
    cv.rect(0, 8, 7, 11, hexc('#f0ece0')); cv.rect(0, 12, 7, 15, hexc('#d59a52')); cv.rect(8, 8, 15, 11, hexc('#ff7a2a'))
    return cv


def textures():
    out = {f'upholstery_{c}': upholstery(c) for c in COLORS}
    out['bench_wood'] = boards(['#a8693a', '#9c5f33', '#91562d'], 3)
    out['pallet_wood'] = boards(['#c9a36b', '#bd965f', '#b18a55'], 5, nails=(1, 8, 14))
    out['wrought_iron'], out['stool_vinyl'], out['table_clutter'] = iron(), vinyl(), clutter()
    return out


# =====================================================================
# Models
# =====================================================================
SIDES = ('north', 'south', 'west', 'east')


def box(frm, to, tex, up=PLAIN, north=SIDE, side=SIDE, without='', turn=None, origin=None, uv=None):
    """tex 'cloth' is the 32x32 sheet and takes its pictures from up, north and side. without: letters of faces nobody sees (n s w e u d).
    turn: angles around x, y, z. uv: the same piece of texture for all faces."""
    (x0, y0, z0), (x1, y1, z1) = frm, to
    place = {'north': (16 - x1, 16 - y1, 16 - x0, 16 - y0), 'south': (x0, 16 - y1, x1, 16 - y0), 'west': (z0, 16 - y1, z1, 16 - y0),
             'east': (16 - z1, 16 - y1, 16 - z0, 16 - y0), 'up': (x0, z0, x1, z1), 'down': (x0, 16 - z1, x1, 16 - z0)}
    faces = {}
    for f, r in place.items():
        if f[0] in without: continue
        r = [min(16, max(0, v)) for v in r]
        if tex == 'cloth':
            ou, ov = up if f == 'up' else north if f == 'north' else PLAIN if f == 'down' else side
            r = [r[0] / 2 + ou, r[1] / 2 + ov, r[2] / 2 + ou, r[3] / 2 + ov]
        faces[f] = {'uv': [round(v, 3) for v in uv or r], 'texture': '#' + tex}
    e = {'from': list(frm), 'to': list(to), 'faces': faces}
    if turn: e['rotation'] = {'origin': list(origin or [(a + b) / 2 for a, b in zip(frm, to)]), 'x': turn[0], 'y': turn[1], 'z': turn[2]}
    return e


def drum(cx, cz, r, y0, y1, tex, **k):
    """Eight-sided: two boxes and the same two turned by 45 degrees; heights differ a hair so that the lids do not flicker."""
    w, out = r * 0.414, []
    for i, (dx, dz, a) in enumerate(((r, w, 0), (w, r, 0), (r, w, 45), (w, r, 45))):
        out.append(box((cx - dx, y0 + 0.015 * i, cz - dz), (cx + dx, y1 - 0.015 * i, cz + dz), tex, turn=(0, a, 0) if a else None, origin=(cx, y0, cz), **k))
    return out


def mirrored(els):
    """The same thing with left and right exchanged."""
    out = []
    for e in els:
        a, b = e['from'], e['to']
        faces = {{'west': 'east', 'east': 'west'}.get(f, f): {**v, 'uv': [v['uv'][2], v['uv'][1], v['uv'][0], v['uv'][3]]} for f, v in e['faces'].items()}
        m = {'from': [16 - b[0], a[1], a[2]], 'to': [16 - a[0], b[1], b[2]], 'faces': faces}
        if 'rotation' in e:
            r = e['rotation']
            m['rotation'] = {'origin': [16 - r['origin'][0], *r['origin'][1:]], 'x': r['x'], 'y': -r['y'], 'z': -r['z']}
        out.append(m)
    return out


def sofa(shape):
    if shape == 'corner_right': return mirrored(sofa('corner_left'))
    foot = lambda x, z: box((x, 0, z), (x + 2, 2, z + 2), 'wood', without='u')
    if shape == 'corner_left':          # backs in the south and west, open to the north and east
        return [foot(1, 13), foot(1, 1), foot(13, 13), foot(12.5, 1.5),
                box((0.5, 2, 0), (16, 5, 15.5), 'cloth', without='nu'),
                box((5, 5, 0), (16, 9, 11.5), 'cloth', up=TOP, without='nsd'), box((6.2, 9, 0), (14.8, 9.5, 9.8), 'cloth', without='nsd'),
                box((0.5, 5, 12), (16, 14.5, 15.5), 'cloth', without='d'), box((0.5, 5, 0), (4, 14.5, 12), 'cloth', without='dsn'),
                box((4, 8.5, 9.6), (16, 16, 12.4), 'cloth', north=FRONT, turn=(8, 0, 0), origin=(8, 8.5, 12)),
                box((3.6, 8.5, 0), (6.4, 15.95, 12), 'cloth', without='n', turn=(0, 0, 8), origin=(4, 8.5, 8))]
    left, right = shape in ('single', 'left'), shape in ('single', 'right')
    x0, x1 = 3 if left else 0, 13 if right else 16
    hide = ('' if left else 'w') + ('' if right else 'e')
    els = [box((0.5 if left else 0, 2, 1.3), (15.5 if right else 16, 5, 15.5), 'cloth', north=FRONT, without='u' + hide),
           box((x0, 5, 1), (x1, 9, 11.5), 'cloth', up=TOP, north=FRONT, without='dswe'),
           box((x0 + 1.2, 9, 2.2), (x1 - 1.2, 9.5, 9.8), 'cloth', without='ds'),
           box((x0, 5, 12), (x1, 14.5, 15.5), 'cloth', without='dwe'),
           box((x0, 8.5, 9.6), (x1, 16, 12.4), 'cloth', north=FRONT, turn=(8, 0, 0), origin=(8, 8.5, 12)),
           box((x0 + 1.2, 9.8, 9.1), (x1 - 1.2, 15, 9.7), 'cloth', north=FRONT, without='s', turn=(8, 0, 0), origin=(8, 8.5, 12))]
    arm = [foot(0.8, 1.5), foot(0.8, 13), box((0.4, 2, 0.8), (3, 11, 15.6), 'cloth', without='u'), box((0, 11, 0.3), (3.5, 12.6, 15.8), 'cloth')]
    return els + (arm if left else []) + (mirrored(arm) if right else [])


def bean_bag():
    """A round sack that somebody has sat in: full below, a dent in front, the back narrows to the knot."""
    k = dict(up=PLAIN, side=PLAIN, north=PLAIN)
    els = drum(8, 8, 6.4, 0, 1, 'cloth', without='ud', **k) + drum(8, 8, 7.5, 1, 4.4, 'cloth', **k) + drum(8, 8.2, 6.8, 4.4, 5.6, 'cloth', without='d', **k)
    y = 4.6
    for w, d, h in ((6.3, 2.9, 3.2), (5.7, 2.6, 2.2), (4.7, 2.2, 1.6), (3.3, 1.6, 1.1), (1.0, 0.7, 0.9)):   # half width, half depth, height
        for i, (x, z) in enumerate(((w, d * 0.62), (w * 0.86, d))):
            els.append(box((8 - x, y - 0.6, 11.4 - z), (8 + x, y + h - 0.02 * i, 11.4 + z), 'cloth', without='d', turn=(14, 0, 0), origin=(8, 5, 11.4), **k))
        y += h
    return els


def bench(shape):
    left, right = shape in ('single', 'left'), shape in ('single', 'right')
    x0, x1 = 0.5 if left else 0, 15.5 if right else 16
    hide = ('' if left else 'w') + ('' if right else 'e')
    lean = dict(turn=(9, 0, 0), origin=(8, 8, 12.6))
    els = [box((x0, 7, z), (x1, 8, z + 2.6), 'wood', without=hide) for z in (1.6, 4.9, 8.2)]
    els += [box((x0, y, 11.8), (x1, y + 2.3, 12.7), 'wood', without=hide, **lean) for y in (9.2, 12.4)]
    end = [box((1.4, 0, 2.4), (2.6, 7, 3.6), 'iron', without='u'), box((1.4, 0, 11.6), (2.6, 7, 12.8), 'iron', without='u'),
           box((1.2, 6.2, 1.8), (2.8, 7, 12.8), 'iron', without='u'), box((1.0, 0, 1.6), (3.0, 0.8, 4.4), 'iron'), box((1.0, 0, 10.8), (3.0, 0.8, 13.6), 'iron'),
           box((1.4, 7, 12.7), (2.6, 14.4, 13.5), 'iron', **lean), box((1.5, 7, 2.2), (2.5, 11, 3.2), 'iron'), box((1.2, 11, 1.4), (2.8, 11.8, 12.8), 'iron'),
           box((1.6, 2.6, 3.6), (2.4, 3.4, 11.6), 'iron', without='ns')]
    joint = [{**e, 'from': [e['from'][0] + 14, *e['from'][1:]], 'to': [e['to'][0] + 14, *e['to'][1:]]} for i, e in enumerate(end) if i not in (6, 7)]
    return els + (end if left else []) + (mirrored(end) if right else joint)


def pallet_table():
    els = []
    for y in (0, 4):
        els += [box((0.5, y, z), (15.5, y + 0.8, z + 2.4), 'wood') for z in (0.6, 6.8, 13.0)]
        els += [box((x, y + 0.8, z + 0.1), (x + 2.6, y + 3.1, z + 2.3), 'wood', without='ud') for z in (0.6, 6.8, 13.0) for x in (0.6, 6.7, 12.8)]
        els += [box((0.5, y + 3.1, z), (15.5, y + 3.95, z + w), 'wood') for z, w in ((0.6, 2.6), (3.7, 2.3), (6.6, 2.8), (10, 2.3), (12.8, 2.6))]
    glass, ash, paper, filt, glow = (8, 0, 8.9, 1), (9.2, 1.2, 14.8, 6.8), (0, 8, 4, 9), (0, 12, 1.6, 13), (8, 8, 9, 9)
    els += [box((10, 7.95, 4), (13.2, 8.25, 7.2), 'clutter', uv=ash, without='dnswe')]
    for a in ((9.6, 3.6, 13.6, 4.2), (9.6, 7.0, 13.6, 7.6), (9.6, 4.2, 10.2, 7.0), (13.0, 4.2, 13.6, 7.0)):
        els.append(box((a[0], 7.95, a[1]), (a[2], 9, a[3]), 'clutter', uv=glass, without='d'))
    lie = dict(turn=(0, 24, 12), origin=(10, 9, 5))
    els += [box((7.6, 9, 4.7), (8.5, 9.6, 5.3), 'clutter', uv=filt, **lie), box((8.5, 9, 4.7), (11, 9.6, 5.3), 'clutter', uv=paper, **lie),
            box((11, 9, 4.7), (11.3, 9.6, 5.3), 'clutter', uv=glow, **lie)]
    mag = box((2.6, 7.95, 8.2), (7.2, 8.3, 14), 'clutter', uv=(0, 4, 1, 4.4), without='d', turn=(0, -16, 0))
    mag['faces']['up']['uv'] = [0, 0, 8, 8]
    return els + [mag]


def lab_stool():
    els = []
    for i, a in enumerate((0, 72, 144, -144, -72)):
        els.append(box((7.4, 0.9, 2.4), (8.6, 1.9 - i * 0.01, 8), 'steel', without='s', turn=(0, a, 0), origin=(8, 0, 8)))
        els.append(box((7.5, 0, 2.2), (8.5, 0.9, 3.4), 'iron', turn=(0, a, 0), origin=(8, 0, 8)))
    els += [box((7.1, 1.5, 7.1), (8.9, 6, 8.9), 'iron', without='d'), box((7.4, 6, 7.4), (8.6, 9.4, 8.6), 'steel', without='ud')]
    return els + drum(8, 8, 4.6, 9.2, 9.8, 'steel') + drum(8, 8, 5.2, 9.8, 11.2, 'vinyl') + drum(8, 8, 4.4, 11.2, 11.6, 'vinyl', without='d')


STEEL, WOOD = f'{NS}:block/lab_steel', 'minecraft:block/dark_oak_planks'


def model(els, particle, tex):
    used = {f['texture'][1:] for e in els for f in e['faces'].values()}
    return {'parent': 'minecraft:block/block', 'textures': {'particle': particle, **{k: v for k, v in tex.items() if k in used}}, 'elements': els}


def models():
    b = lambda n: f'{NS}:block/{n}'
    cloth = {'cloth': b('upholstery_brown'), 'wood': WOOD}
    out = {f'sofa_{s}': model(sofa(s), cloth['cloth'], cloth) for s in SHAPES}
    out['bean_bag'] = model(bean_bag(), cloth['cloth'], cloth)
    for s in SHAPES[:4]: out[f'park_bench_{s}'] = model(bench(s), b('bench_wood'), {'wood': b('bench_wood'), 'iron': b('wrought_iron')})
    out['pallet_table'] = model(pallet_table(), b('pallet_wood'), {'wood': b('pallet_wood'), 'clutter': b('table_clutter')})
    out['lab_stool'] = model(lab_stool(), STEEL, {'steel': STEEL, 'iron': b('wrought_iron'), 'vinyl': b('stool_vinyl')})
    return out


# =====================================================================
# Files
# =====================================================================
def labs():
    """The village labs with two stools at the bench in the middle and a generator; 1.21.1 does not have them. The aisles beside the stools stay free."""
    for vtype, style in gen_structures.STYLES.items():
        t = gen_structures.drug_lab(vtype, style)
        for x, z, facing in ((4, 4, 'north'), (5, 6, 'south')):
            t.set(x, 2, z, gen_structures.hc('lab_stool', facing))
        # generator next to the pill press; from there up to the fuse box at the back wall (instead of the sign) and down to the other machines.
        # What stands on the counters makes room for the cable to the reactor: shelf and scale change places, the brewing stand goes to the corner.
        gen_structures.generator(t, 7, 2, 2, 'west')
        fuse = (8, 4, 4)
        t.set(*fuse, gen_structures.hc('fuse_box', 'west', True))
        stand = t.blocks.pop((8, 3, 6))[0]
        t.set(7, 3, 8, stand)
        t.set(8, 3, 3, gen_structures.hc('glassware_shelf', 'west'))
        t.set(8, 3, 5, gen_structures.hc('precision_scale', 'west'))
        t.set(8, 3, 6, 'air')
        for y in (2, 3):                                    # the lab station one further, or its cable goes through the counter
            a, b = t.blocks.get((3, y, 8), ('minecraft:air', None)), t.blocks[(4, y, 8)]
            t.blocks[(3, y, 8)], t.blocks[(4, y, 8)] = b, a
        for machine in ((7, 2, 2), (8, 2, 4), (8, 2, 7), (4, 2, 8)): gen_structures.hang(t, fuse, machine)
        yield f'data/{NS}/structure/village/{vtype}/drug_lab.nbt', nbt.dumps(t.root())


def merge(out):
    """Adds everything to the converted files; tags and texts exist there already."""
    out.update(labs())
    a, d = f'assets/{NS}', f'data/{NS}'
    for name, cv in textures().items():
        png = io.BytesIO()
        cv.image().save(png, 'PNG')
        out[f'{a}/textures/block/{name}.png'] = png.getvalue()
    for name, m in models().items():
        out[f'{a}/models/block/{name}.json'] = m
        if 'cloth' in m['textures']:        # brown is the model itself, the other colours only change the texture
            for c in COLORS:
                cloth = f'{NS}:block/upholstery_{c}'
                out[f'{a}/models/block/{name}_{c}.json'] = {'parent': f'{NS}:block/{name}', 'textures': {'particle': cloth, 'cloth': cloth}}

    turns = {'north': {}, 'east': {'y': 90}, 'south': {'y': 180}, 'west': {'y': 270}}
    variant = lambda name, f: {'model': f'{NS}:block/{name}', **turns[f]}
    plain = lambda name: {'type': 'minecraft:model', 'model': f'{NS}:block/{name}'}
    states = {
        'sofa': {f'color={c},facing={f},shape={s}': variant(f'sofa_{s}_{c}', f) for c in COLORS for f in turns for s in SHAPES},
        'bean_bag': {f'color={c},facing={f}': variant(f'bean_bag_{c}', f) for c in COLORS for f in turns},
        'park_bench': {f'facing={f},shape={s}': variant(f'park_bench_{s}', f) for f in turns for s in SHAPES[:4]},
        'pallet_table': {f'facing={f}': variant('pallet_table', f) for f in turns},
        'lab_stool': {f'facing={f}': variant('lab_stool', f) for f in turns}}
    for name, variants in states.items():
        out[f'{a}/blockstates/{name}.json'] = {'variants': variants}
        first = {'sofa': 'sofa_single', 'park_bench': 'park_bench_single'}.get(name, name)
        dyed = name in ('sofa', 'bean_bag')
        out[f'{a}/items/{name}.json'] = {'model': {
            'type': 'minecraft:select', 'property': 'minecraft:block_state', 'block_state_property': 'color',
            'cases': [{'when': c, 'model': plain(f'{first}_{c}')} for c in COLORS], 'fallback': plain(first)} if dyed else plain(first)}
        item = {'type': 'minecraft:item', 'name': f'{NS}:{name}'}
        if dyed: item['modifier'] = {'type': 'minecraft:copy_state', 'block': f'{NS}:{name}', 'properties': ['color']}
        out[f'{d}/loot_table/blocks/{name}.json'] = {'type': 'minecraft:block', 'pools': [{
            'rolls': 1, 'entries': [item], 'condition': {'type': 'minecraft:survives_explosion'}}], 'random_sequence': f'{NS}:blocks/{name}'}

    wool, slab, planks, nugget = '#minecraft:wool', '#minecraft:wooden_slabs', '#minecraft:planks', 'minecraft:iron_nugget'
    for name, count, pattern, key in (
            ('sofa', 2, ['W W', 'WHW', 'PPP'], {'W': wool, 'H': f'{NS}:hemp_fiber', 'P': planks}),
            ('bean_bag', 1, [' W ', 'WHW', ' W '], {'W': wool, 'H': f'{NS}:hemp_fiber'}),
            ('park_bench', 2, ['SSS', 'SSS', 'N N'], {'S': slab, 'N': nugget}),
            ('pallet_table', 1, ['SSS', 'P P', 'SSS'], {'S': slab, 'P': planks}),
            ('lab_stool', 1, [' W ', ' I ', 'NNN'], {'W': wool, 'I': 'minecraft:iron_ingot', 'N': nugget})):
        out[f'{d}/recipe/{name}.json'] = {'type': 'minecraft:crafting_shaped', 'category': 'building', 'pattern': pattern, 'key': key,
                                          'result': {'id': f'{NS}:{name}', 'count': count}}
    out['data/minecraft/tags/block/mineable/axe.json']['values'] += [f'{NS}:{n}' for n in ('sofa', 'park_bench', 'pallet_table')]
    out['data/minecraft/tags/block/mineable/pickaxe.json']['values'].append(f'{NS}:lab_stool')
    out[f'{a}/lang/en_us.json'] = dict(sorted({**out[f'{a}/lang/en_us.json'], **LANG}.items()))


def preview(path):
    import numpy as np
    from PIL import Image
    from plants3d import picture
    tex = {k: v.a for k, v in textures().items()}
    tex['dark_oak_planks'] = np.array(Image.new('RGBA', (16, 16), '#432b14'))
    tex['lab_steel'] = np.array(Image.open(Path(__file__).resolve().parents[1] / f'src/main/resources/assets/{NS}/textures/block/lab_steel.png').convert('RGBA'))
    ms = models()
    for n, m in ms.items(): print(n, len(m['elements']), 'elements', sum(len(e['faces']) for e in m['elements']), 'faces')
    dyed = lambda n, c: {**ms[n], 'textures': {**ms[n]['textures'], 'cloth': f'x/upholstery_{c}'}}
    # seen from the front, x grows to the left
    shots = [([(dyed('sofa_single', 'brown'), (0, 0, 0))], 1), ([(dyed('sofa_corner_left', 'green'), (0, 0, 0))], 1), ([(dyed('bean_bag', 'purple'), (0, 0, 0))], 1),
             ([(dyed('sofa_left', 'red'), (-16, 0, 0)), (dyed('sofa_middle', 'red'), (0, 0, 0)), (dyed('sofa_right', 'red'), (16, 0, 0))], 0.45),
             ([(ms['park_bench_single'], (0, 0, 0))], 1), ([(ms['park_bench_left'], (-16, 0, 0)), (ms['park_bench_middle'], (0, 0, 0)), (ms['park_bench_right'], (16, 0, 0))], 0.45),
             ([(ms['pallet_table'], (0, 0, 0))], 1), ([(ms['lab_stool'], (0, 0, 0))], 1)]
    sheet = Image.new('RGB', (4 * 420, 4 * 420))
    for i, (group, zoom) in enumerate(shots):
        for k, view in enumerate(((28, 26), (205, 24))):
            sheet.paste(picture(group, tex, view, 420, zoom), (i % 4 * 420, (i // 4 * 2 + k) * 420))
    sheet.save(path)


if __name__ == '__main__':
    if sys.argv[1:2] != ['preview'] or len(sys.argv) != 3: sys.exit(__doc__)
    preview(sys.argv[2])
