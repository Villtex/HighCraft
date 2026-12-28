"""Coca plantation in the jungle (Fabric version only): jigsaw pieces with their worldgen files, loot and people.

Called by tools/port/convert_data.py; everything but the templates is written in the formats of 26.4.1 (skill data-264). The templates
use the block names and data version of 1.21.1 like the village labs, the game converts them on loading.

Built like a village, so that it sits in the jungle instead of on top of it:
  yard   (rigid)             open drying hall, stone drying patio, pond, giant tree with a platform; paths leave on all four sides
  paths  (terrain matching)  winding, with a field or a hut on both sides and at the end
  fields (terrain matching)  curved rows that follow the slope; holes in the field keep the jungle floor, shade trees grow there
  huts   (rigid)             on stilts, each with a grower, a drying rack and two beds
Design rules: no straight edge longer than a few blocks (outlines come from blob()), ground in patches of related blocks (ground()),
roofs as smooth height fields of half blocks (roof()), leaves and vines over the edges. A cell that is not set keeps the jungle as it is.

y=0 is the ground block, people stand at y=1. Trees come after the structure: open ground that is meant to stay open must not be grass,
dirt, mud or moss. Pieces are placed with "known shape": every fence and vine gets its final state here (connect_fences()).
"""
import math
import random

import nbt
from gen_structures import CHAIN, S, Template, door, generator, hc, lantern, log, slab, stairs, trapdoor
from nbt import COMPOUND, FLOAT, LIST, Tag

NS = 'highcraft'
NAME = 'coca_plantation'
AIR = 'minecraft:air'
SIDES = {'north': (0, -1), 'south': (0, 1), 'west': (-1, 0), 'east': (1, 0)}
OPPOSITE = {'north': 'south', 'south': 'north', 'west': 'east', 'east': 'west'}


# ---------------------------------------------------------------- shapes
def blob(cx, cz, rx, rz, seed, rough=0.13):
    """cells of an uneven ellipse"""
    rnd = random.Random(seed)
    waves = [(n, rough * rnd.uniform(0.6, 1) * 2 / n, rnd.uniform(0, math.tau)) for n in (2, 3, 5)]
    cells = set()
    for x in range(int(cx - rx * 1.5), int(cx + rx * 1.5) + 1):
        for z in range(int(cz - rz * 1.5), int(cz + rz * 1.5) + 1):
            u, v = (x - cx) / rx, (z - cz) / rz
            angle = math.atan2(v, u)
            if math.hypot(u, v) <= 1 + sum(a * math.sin(n * angle + p) for n, a, p in waves):
                cells.add((x, z))
    return cells


def trail(points, width, seed):
    """cells of a winding band through the points (Catmull-Rom), its width changes a little on the way"""
    rnd = random.Random(seed)
    phase = rnd.uniform(0, math.tau)
    pts = [points[0], *points, points[-1]]
    cells = set()
    for (x0, z0), (x1, z1), (x2, z2), (x3, z3) in zip(pts, pts[1:], pts[2:], pts[3:]):
        steps = int(math.hypot(x2 - x1, z2 - z1) * 3) + 1
        for i in range(steps + 1):
            t = i / steps
            def c(a, b, d, e):
                return 0.5 * (2 * b + (d - a) * t + (2 * a - 5 * b + 4 * d - e) * t * t + (3 * b - a - 3 * d + e) * t ** 3)
            px, pz = c(x0, x1, x2, x3), c(z0, z1, z2, z3)
            r = width / 2 + 0.35 * math.sin((px + pz) * 0.7 + phase)
            for x in range(int(px - 3), int(px + 4)):
                for z in range(int(pz - 3), int(pz + 4)):
                    if math.hypot(x - px, z - pz) <= r:
                        cells.add((x, z))
    return cells


def noise(seed, scale=4.0):
    """smooth noise 0..1 over (x, z)"""
    rnd = random.Random(seed)
    grid = {}
    def corner(i, j):
        if (i, j) not in grid:
            grid[(i, j)] = random.Random(f'{seed}/{i}/{j}').random()
        return grid[(i, j)]
    ox, oz = rnd.uniform(0, 50), rnd.uniform(0, 50)
    def at(x, z):
        u, v = (x + ox) / scale, (z + oz) / scale
        i, j = math.floor(u), math.floor(v)
        a, b = u - i, v - j
        a, b = a * a * (3 - 2 * a), b * b * (3 - 2 * b)
        return ((corner(i, j) * (1 - a) + corner(i + 1, j) * a) * (1 - b) + (corner(i, j + 1) * (1 - a) + corner(i + 1, j + 1) * a) * b)
    return at


def ring(cells):
    """cells right outside"""
    return {(x + dx, z + dz) for x, z in cells for dx in (-1, 0, 1) for dz in (-1, 0, 1)} - cells


# ---------------------------------------------------------------- ground and plants
def ground(t, cells, seed, carpet=0.1):
    """trodden earth in patches, moss creeping in from the edges"""
    rnd, n = random.Random(seed), noise(seed, 3.5)
    inner = {(x, z) for x, z in cells if all((x + dx, z + dz) in cells for dx, dz in SIDES.values())}
    for x, z in sorted(cells):
        v = n(x, z) + rnd.uniform(-0.12, 0.12)
        t.set(x, 0, z, 'packed_mud' if v < 0.34 else 'gravel' if v > 0.8 else 'dirt_path')
        if rnd.random() < (carpet if (x, z) in inner else 0.35):
            t.set(x, 0, z, 'packed_mud')                                        # a dirt path under a block turns to dirt
            t.set(x, 1, z, 'moss_carpet')


LEAVES = S('jungle_leaves', distance=1, persistent=True, waterlogged=False)
AZALEA = S('flowering_azalea_leaves', distance=1, persistent=True, waterlogged=False)


def shrubs(t, cells, seed, share):
    """bushes on the jungle floor around a clearing; only where nothing stands yet"""
    rnd, n = random.Random(seed), noise(seed + 1, 3.0)
    for x, z in sorted(cells):
        if n(x, z) + rnd.uniform(-0.1, 0.1) < 1 - share or t.get(x, 1, z) or t.get(x, 0, z):
            continue
        t.set(x, 1, z, AZALEA if rnd.random() < 0.2 else LEAVES)
        if rnd.random() < 0.25:
            t.set(x, 2, z, LEAVES)


def vine(t, x, y, z, side, length):
    """hangs on the block at that side of it, the rest below"""
    for i in range(length):
        if t.get(x, y - i, z) not in (None, AIR):
            break
        t.set(x, y - i, z, S('vine', up=False, **{s: s == side for s in SIDES}))


def vines(t, seed, share, ymin=3, ymax=99, longest=4):
    """on the outer leaves"""
    rnd = random.Random(seed)
    for (x, y, z), (state, _) in sorted(t.blocks.items(), key=lambda b: b[0]):
        if not state.startswith('minecraft:jungle_leaves') or not ymin <= y <= ymax:
            continue
        for side, (dx, dz) in SIDES.items():
            if rnd.random() < share and t.get(x + dx, y, z + dz) in (None, AIR):
                vine(t, x + dx, y, z + dz, OPPOSITE[side], min(y - 1, rnd.randint(1, longest)))


def lamp(t, x, z, height=2):
    t.set(x, 0, z, 'mossy_cobblestone')
    for y in range(1, height + 1):
        t.set(x, y, z, 'jungle_fence')
    t.set(x, height + 1, z, lantern(False))


def clear(t, cells, height):
    """air above cells where the terrain may be higher; existing blocks stay"""
    for x, z in cells:
        for y in range(1, height + 1):
            if t.get(x, y, z) is None:
                t.set(x, y, z, AIR)


def no_magma(t):
    """Below the ground the game puts magma into the beds of ponds and channels after the structures (feature underwater_magma), it hurts and pulls people down.
    It needs a full block below it: half a block under the bed keeps it away."""
    for x, y, z in [c for c, (state, _) in t.blocks.items() if state.startswith('minecraft:water')]:
        bed, low = t.get(x, y - 1, z), (x, y - 2, z)
        if bed and bed != AIR and not bed.startswith('minecraft:water') and low[1] >= 0 and (t.get(*low) or 'minecraft:stone').split('[')[0] in SOLID:
            t.set(*low, slab('cobblestone_slab'))


SOLID = {f'minecraft:{name}' for name in ('stone', 'dirt', 'cobblestone', 'mossy_cobblestone', 'andesite', 'tuff', 'mud', 'clay', 'moss_block', 'packed_mud', 'rooted_dirt', 'sand', 'sandstone')}


# ---------------------------------------------------------------- roofs
FULL_BLOCK = {'cobbled_deepslate': 'cobbled_deepslate', 'bamboo_mosaic': 'bamboo_mosaic', 'waxed_cut_copper': 'waxed_cut_copper', 'brick': 'bricks'}      # roofs that are not of planks
THATCH = ('spruce', 'spruce', 'spruce', 'dark_oak')


def roof(t, heights, seed, moss=0.2, wood=THATCH, trim=None):
    """heights: {(x, z): top in blocks}, rounded to half blocks. Closed shell: every cell reaches down to its lowest neighbour.
    trim: wood of the outer edge."""
    rnd, n = random.Random(seed), noise(seed, 2.5)
    top = {c: round(h * 2) for c, h in heights.items()}
    for (x, z), h in sorted(top.items()):
        low = min([top.get((x + dx, z + dz), h - 1) for dx, dz in SIDES.values()] + [h - 1])
        v = n(x, z) + rnd.uniform(-0.15, 0.15)
        kind = wood[min(len(wood) - 1, max(0, int(v * len(wood))))]
        if trim and any((x + dx, z + dz) not in top for dx, dz in SIDES.values()):
            kind = trim
        for y in range(low // 2, (h - 1) // 2 + 1):
            lower, upper = low <= 2 * y < h, low <= 2 * y + 1 < h
            if lower and upper:
                t.set(x, y, z, FULL_BLOCK.get(kind, kind + '_planks'))
            elif lower or upper:
                t.set(x, y, z, slab(kind + '_slab', 'bottom' if lower else 'top'))
        if h % 2 == 0 and rnd.random() < moss:
            t.set(x, h // 2, z, 'moss_carpet')


def overgrow(t, heights, spots, seed, leaves=LEAVES):
    """clumps of leaves on a roof: spots are (x, z, radius)"""
    rnd = random.Random(seed)
    for cx, cz, r in spots:
        for (x, z), h in heights.items():
            d = math.hypot(x - cx, z - cz)
            if d <= r + rnd.uniform(-0.6, 0.3):
                y = round(h * 2) // 2
                state = t.get(x, y, z)
                if state and 'slab' in state:                                       # half a block would show below the leaves
                    t.set(x, y, z, leaves)
                    y += 1
                if d < r * 0.6 or not (state and 'slab' in state):
                    t.set(x, y, z, leaves)


# ---------------------------------------------------------------- people
def offer(buy, sell, max_uses, xp, quality=None):
    """buy, sell: (item, count). The premium offers for good quality are added by QualityOffers."""
    def stack(item, count):
        return {'id': item if ':' in item else f'{NS}:{item}', 'count': count}
    result = stack(*sell)
    if quality:
        result['components'] = {f'{NS}:quality': quality}
    return {'buy': stack(*buy), 'sell': result, 'maxUses': max_uses, 'xp': xp, 'rewardExp': True, 'priceMultiplier': Tag(FLOAT, 0.05)}


EMERALD = 'minecraft:emerald'
# First offers of the people of the plantation; with every level they get the normal ones of their profession on top.
# Prices are above what grower and dealer pay for the same goods, so nobody can earn by carrying them from one to the other.
PICKER = [offer(('minecraft:bread', 6), (EMERALD, 1), 16, 2), offer((EMERALD, 2), ('coca_leaves', 8), 16, 2),
          offer((EMERALD, 3), ('coca_seeds', 2), 12, 2)]
DRYER = [offer(('coca_leaves', 16), (EMERALD, 1), 16, 2), offer((EMERALD, 2), ('dried_coca_leaves', 6), 16, 2),
         offer((EMERALD, 2), ('coca_tea', 1), 8, 3)]
FIELD_HAND = [offer(('minecraft:bone_meal', 24), (EMERALD, 1), 16, 2), offer((EMERALD, 1), ('fertilizer', 4), 16, 1),
              offer((EMERALD, 3), ('coca_seeds', 2), 12, 2)]
FOREMAN = [offer(('coca_paste', 2), (EMERALD, 3), 12, 5), offer(('cocaine', 1), (EMERALD, 7), 10, 5),
           offer((EMERALD, 3), ('solvent', 2), 12, 3), offer((EMERALD, 16), ('cocaine', 1), 4, 10, quality=3)]


def villager(t, x, y, z, profession, offers=None, kind='jungle'):
    """Xp 1 keeps the profession until the job site is claimed (see gen_structures.py); without offers it gets the normal ones"""
    t.entity(x, y, z, {'id': 'minecraft:villager', 'Xp': 1, **({'Offers': {'Recipes': Tag(LIST, offers, elem=COMPOUND)}} if offers else {}),
                       'VillagerData': {'profession': f'{NS}:{profession}', 'level': 1, 'type': f'minecraft:{kind}'}})


# ---------------------------------------------------------------- jigsaws
def connect(t, x, z, side, pool=None, final='dirt_path', name=NAME):
    """Way into the piece (no pool) or on to a piece of that pool. All of them stand in the ground and have the same name."""
    t.set(x, 0, z, S('jigsaw', orientation=f'{side}_up'), {
        'id': 'minecraft:jigsaw', 'name': f'{NS}:way', 'target': f'{NS}:way', 'pool': f'{NS}:{name}/{pool}' if pool else 'minecraft:empty',
        'joint': 'aligned', 'final_state': f'minecraft:{final}', 'placement_priority': 0, 'selection_priority': 0})


# ---------------------------------------------------------------- equipment
def rack(t, x, y, z, facing, to, items=()):
    """Drying rack at y, the hopper below it takes the dry leaves into the barrel beside it in the floor (side `to`)."""
    dx, dz = SIDES[to]
    t.set(x, y - 1, z, S('hopper', enabled=True, facing=to), {'id': 'minecraft:hopper'})
    t.set(x + dx, y - 1, z + dz, S('barrel', facing='up', open=False), {'id': 'minecraft:barrel'})
    t.set(x, y, z, hc('drying_rack', facing), {'id': f'{NS}:drying_rack', 'Items': [
        {'Slot': Tag(nbt.BYTE, i), 'id': f'{NS}:{item}', 'count': 1} for i, item in enumerate(items)]})


FULL = ('_log', '_planks', 'mud_bricks', 'packed_mud', 'hay_block', 'barrel', 'cobblestone')


def connect_fences(t):
    for (x, y, z), (state, _) in list(t.blocks.items()):
        name = state.split('[')[0]
        if not name.endswith('_fence'):
            continue
        def joins(dx, dz):
            other = (t.get(x + dx, y, z + dz) or AIR).split('[')[0]
            return other.endswith(('_fence', *FULL)) and other != f'{NS}:chemical_barrel'
        t.set(x, y, z, S(name, waterlogged=False, **{side: joins(*d) for side, d in SIDES.items()}))


# ---------------------------------------------------------------- yard
def hall(t, cx, cz):
    """Open drying hall: oval, posts and a high thatched roof that hangs low at the edge."""
    rx, rz = 7.6, 5.8
    floor = blob(cx, cz, rx - 0.6, rz - 0.6, 5, 0.03)
    n = noise(8, 3.0)
    for x, z in floor:
        t.set(x, 0, z, 'mud_bricks' if n(x, z) > 0.6 else 'packed_mud')
        t.blocks.pop((x, 1, z), None)
    heights = {}
    for x in range(int(cx - rx) - 1, int(cx + rx) + 2):
        for z in range(int(cz - rz) - 1, int(cz + rz) + 2):
            ridge = max(0, abs(x - cx) - 2.5) / (rx - 2.5)                          # short ridge along x
            d = math.hypot(ridge, (z - cz) / rz)
            if d <= 1.03:
                heights[(x, z)] = 4.5 + 5.2 * max(0.0, 1 - d) ** 1.25 + (0.4 if d < 0.12 else 0)
    roof(t, heights, 9)
    for dx, dz in ((-5, -3), (-5, 3), (0, -5), (0, 5), (5, -3), (5, 3)):
        x, z = cx + dx, cz + dz
        y = 1
        while (t.get(x, y, z) or AIR) == AIR or t.get(x, y, z).startswith('minecraft:moss_carpet'):
            t.set(x, y, z, log('jungle_log'))
            y += 1
    # tie beams with lanterns
    for x in range(cx - 4, cx + 5):
        t.set(x, 5, cz, log('stripped_jungle_log', 'x'))
    for x in (cx - 3, cx + 3):
        t.set(x, 4, cz, CHAIN)
        t.set(x, 3, cz, lantern())
    # racks in a row, work corner, the foreman's desk (the slabs: or the scale would be too high to work at)
    rack(t, cx - 2, 1, cz + 3, 'north', 'west', ('dried_coca_leaves', 'coca_leaves', 'coca_leaves'))
    rack(t, cx + 1, 1, cz + 3, 'north', 'west', ('coca_leaves', 'dried_coca_leaves'))
    for x, y, z, b in ((cx + 3, 1, cz + 3, S('hay_block', axis='y')), (cx + 4, 1, cz + 2, S('hay_block', axis='x')), (cx + 4, 2, cz + 2, 'moss_carpet'),
                       (cx + 5, 1, cz, hc('extractor', 'west', False)), (cx + 5, 1, cz - 1, f'{NS}:chemical_barrel'),
                       (cx - 2, 1, cz - 4, hc('lab_counter', 'south')), (cx - 3, 1, cz - 4, hc('lab_counter', 'south')),
                       (cx - 2, 2, cz - 4, hc('precision_scale', 'south')), (cx - 3, 2, cz - 4, lantern(False)),
                       (cx - 2, 1, cz - 3, slab('jungle_slab')), (cx - 3, 1, cz - 3, slab('jungle_slab')),
                       (cx + 3, 1, cz - 3, S('barrel', facing='up', open=False)), (cx + 2, 1, cz - 4, S('composter', level=5))):
        t.set(x, y, z, b)
    assert t.get(cx + 5, 1, cz + 1) in (None, AIR), t.get(cx + 5, 1, cz + 1)
    generator(t, cx + 5, 1, cz + 1, 'west')              # right next to the extractor, no cable needed
    overgrow(t, heights, ((cx + 5, cz - 3, 2.4), (cx - 5, cz + 4, 2.0)), 11)
    return set(heights)


def giant_tree(t, cx, cz):
    """Jungle giant (trunk 2 x 2) with roots, a platform around it that a ladder leads to, and lanterns under the branches."""
    top, deck = 19, 8
    rnd = random.Random(21)
    trunk = [(cx, cz), (cx + 1, cz), (cx, cz + 1), (cx + 1, cz + 1)]
    for x, z in trunk:
        for y in range(0, top + 1):
            t.set(x, y, z, log('jungle_log'))
    for x, z, h in ((cx - 1, cz, 3), (cx - 2, cz, 1), (cx + 2, cz + 1, 2), (cx + 3, cz + 1, 1), (cx, cz + 2, 2), (cx, cz + 3, 1), (cx - 1, cz + 3, 1),
                    (cx + 1, cz - 1, 2), (cx + 2, cz - 1, 1), (cx + 2, cz - 2, 1), (cx - 1, cz + 1, 1)):
        for y in range(0, h + 1):
            t.set(x, y, z, 'minecraft:jungle_wood[axis=y]')
    # crown: overlapping flat clouds, branches lead to them
    clouds = [(0.5, top + 1, 0.5, 5.5, 2.3), (-4, top - 3, -2, 4.0, 1.8), (4.5, top - 4, 3, 4.2, 1.8), (3, top - 1, -4, 3.6, 1.7), (-3, top - 1, 4, 3.6, 1.7)]
    for bx, by, bz, *_ in clouds[1:]:
        for i in range(1, 9):
            f = i / 8
            t.set(round(cx + 0.5 + (bx - 0.5) * f), round(by - 3 + 2.4 * f), round(cz + 0.5 + (bz - 0.5) * f), 'minecraft:jungle_wood[axis=y]')
    for bx, by, bz, r, h in clouds:
        for x in range(int(bx - r) - 1, int(bx + r) + 2):
            for z in range(int(bz - r) - 1, int(bz + r) + 2):
                for y in range(int(by - h), int(by + h) + 1):
                    d = math.hypot((x - bx) / r, (z - bz) / r, (y - by) / h * (1.6 if y < by else 1))
                    if d <= 1 + rnd.uniform(-0.18, 0.05) and t.get(cx + x, y, cz + z) in (None, AIR):
                        t.set(cx + x, y, cz + z, LEAVES)
    # platform
    deck_cells = blob(cx + 0.5, cz + 0.5, 4.3, 4.3, 23, 0.08)
    for x, z in deck_cells:
        if (x, z) not in trunk:
            t.set(x, deck, z, slab('jungle_slab', 'top') if rnd.random() < 0.6 else slab('spruce_slab', 'top'))
        if any((x + dx, z + dz) not in deck_cells for dx, dz in SIDES.values()):
            t.set(x, deck + 1, z, 'jungle_fence')
    for x, z in ((cx - 1, cz + 1), (cx + 2, cz)):                                   # struts
        t.set(x, deck - 1, z, stairs('jungle_stairs', 'east' if x < cx else 'west', 'top'))
    for y in range(1, deck + 1):
        t.set(cx + 1, y, cz + 2, S('ladder', facing='south', waterlogged=False))
    t.set(cx - 1, deck + 1, cz, S('chest', facing='west', type='single', waterlogged=False), {'id': 'minecraft:chest', 'LootTable': f'{NS}:chests/{NAME}'})
    t.set(cx + 2, deck + 1, cz + 1, S('barrel', facing='up', open=False))
    t.set(cx + 2, deck + 2, cz + 1, lantern(False))
    for x, z, n in ((cx - 3, cz + 2, 2), (cx + 3, cz - 2, 3), (cx + 4, cz + 2, 1)):       # hang from the platform
        for i in range(n):
            t.set(x, deck - 1 - i, z, CHAIN)
        t.set(x, deck - 1 - n, z, lantern())
    vines(t, 24, 0.10, ymin=deck + 4, longest=7)
    for y in range(3, deck - 1):                                                     # vines and cocoa on the trunk
        t.set(cx - 1, y, cz + 1, S('vine', up=False, north=False, south=False, west=False, east=True)) if t.get(cx - 1, y, cz + 1) is None and y > 3 else None
    for x, y, z, f, age in ((cx - 1, 6, cz, 'east', 2), (cx + 2, 5, cz + 1, 'west', 1), (cx, 5, cz - 1, 'south', 2), (cx + 2, 6, cz, 'west', 0)):
        t.set(x, y, z, S('cocoa', age=age, facing=f))


def pond(t, cx, cz):
    rnd = random.Random(31)
    water = blob(cx, cz, 4.3, 3.3, 33, 0.2)
    for x, z in water:
        t.set(x, 0, z, S('water', level=0))
        t.blocks.pop((x, 1, z), None)
        if rnd.random() < 0.18:
            t.set(x, 1, z, 'lily_pad')
    for x, z in sorted(ring(water)):
        t.blocks.pop((x, 1, z), None)
        v = rnd.random()
        beside = any((x + dx, z + dz) in water for dx, dz in SIDES.values())
        t.set(x, 0, z, 'mossy_cobblestone' if v < 0.45 else 'moss_block' if v < 0.8 else 'stone')
        if v < 0.12:
            t.set(x, 1, z, slab('mossy_cobblestone_slab'))
        elif 0.45 <= v < 0.6 and beside:
            for y in range(1, rnd.randint(2, 4)):
                t.set(x, y, z, S('sugar_cane', age=0))
        elif 0.45 <= v < 0.8:
            t.set(x, 1, z, rnd.choice(['fern', 'flowering_azalea', 'azalea', 'moss_carpet', LEAVES]))
    return water


def patio(t, cx, cz):
    """Stone drying yard: the harvest lies in the sun in green heaps."""
    rnd, n = random.Random(41), noise(42, 2.5)
    cells = blob(cx, cz, 5.0, 4.4, 43, 0.12)
    for x, z in cells:
        v = n(x, z) + rnd.uniform(-0.2, 0.2)
        t.set(x, 0, z, 'mossy_stone_bricks' if v < 0.3 else 'mossy_cobblestone' if v < 0.45 else 'cobblestone' if v < 0.6 else 'stone_bricks' if v < 0.85 else 'andesite')
        t.blocks.pop((x, 1, z), None)
    for px, pz, r in ((cx - 2, cz - 1, 1.5), (cx + 2, cz + 1, 1.5), (cx - 1, cz + 3, 1.1)):
        for x, z in blob(px, pz, r, r, px * 7 + pz, 0.2) & cells:
            t.set(x, 1, z, rnd.choice(['green_carpet', 'moss_carpet', 'moss_carpet']))
    for x, z in sorted(ring(cells)):                                                # broken low wall
        if n(z, x) > 0.62:
            t.set(x, 0, z, 'mossy_cobblestone')
            t.set(x, 1, z, 'mossy_cobblestone' if rnd.random() < 0.3 else slab(rnd.choice(['mossy_cobblestone_slab', 'cobblestone_slab'])))


YARD = 35


def yard():
    t = Template()
    mid = YARD // 2
    cells = blob(mid, mid, 13.8, 13.6, 3, 0.11)
    for points in (((0, mid), (5, mid - 2), (11, mid + 1), (mid, mid)), ((YARD - 1, mid), (28, mid + 1), (23, mid - 2), (mid, mid)),
                   ((mid, 0), (mid + 1, 6), (mid - 2, 11), (mid, mid)), ((mid, YARD - 1), (mid - 2, 29), (mid + 1, 23), (mid, mid))):
        cells |= trail(points, 3.4, sum(points[0]))
    cells = {(x, z) for x, z in cells if 0 <= x < YARD and 0 <= z < YARD}
    ground(t, cells, 4)
    giant_tree(t, 9, 8)
    patio(t, 9, 25)
    pond(t, 26, 8)
    roofed = hall(t, 25, 25)
    # bell in the middle, lamps beside the ways
    for x, z in blob(mid, mid, 1.6, 1.6, 6, 0.1):
        t.blocks.pop((x, 1, z), None)
        t.set(x, 0, z, 'mossy_cobblestone')
    t.set(mid, 1, mid, 'mossy_stone_bricks')
    t.set(mid, 2, mid, S('bell', attachment='floor', facing='north', powered=False))
    for x, z in ((5, 14), (14, 5), (20, 13), (13, 20), (30, 19), (19, 30), (20, 3), (3, 20)):
        lamp(t, x, z, 2 + (x + z) % 2)
    edge = {(x, z) for x, z in ring(ring(cells) | cells) | ring(cells) if 0 <= x < YARD and 0 <= z < YARD}
    shrubs(t, edge, 51, 0.42)
    vines(t, 52, 0.35, ymin=4, ymax=7, longest=3)
    # benches (tools/furniture.py): one looks at the pond, one at the bell with the giant tree behind it
    for x, z, facing, shape in ((23, 12, 'north', 'left'), (24, 12, 'north', 'right'), (13, 13, 'south', 'left'), (12, 13, 'south', 'right')):
        t.set(x, 0, z, 'packed_mud')                                                # a path is a pixel lower
        t.set(x, 1, z, S(f'{NS}:park_bench', facing=facing, shape=shape))
    clear(t, cells | roofed, 11)
    villager(t, 23, 1, 26, 'grower', DRYER)
    villager(t, 15, 1, 14, 'grower', PICKER)
    villager(t, 24, 1, 24, 'dealer', FOREMAN)
    for x, z, side in ((0, mid, 'west'), (YARD - 1, mid, 'east'), (mid, 0, 'north'), (mid, YARD - 1, 'south')):
        connect(t, x, z, side, 'paths')
    connect_fences(t)
    return t


# ---------------------------------------------------------------- paths and fields (they follow the ground)
HUT_AT, FIELD_AT = 9, 16


def path(seed):
    """29 long; a hut on the left, a field on the right, something at the end. The four paths of the yard form a pinwheel: every quarter
    gets the field of one path and the hut of the next, HUT_AT and FIELD_AT keep their boxes apart."""
    rnd = random.Random(seed)
    length, mid = 29, 4
    bend = rnd.choice((-1, 1)) * 2.2
    cells = trail(((0, mid), (7, mid + bend), (14, mid), (21, mid - bend), (length - 1, mid)), 2.9, seed)
    cells |= trail(((HUT_AT, 0), (HUT_AT, mid)), 2.4, seed + 1) | trail(((FIELD_AT, mid), (FIELD_AT, 2 * mid)), 2.4, seed + 2)
    cells = {(x, z) for x, z in cells if 0 <= x < length and 0 <= z <= 2 * mid}
    t = Template()
    ground(t, cells, seed, 0.06)
    lamps = 0
    for x, z in sorted(ring(cells), key=lambda c: rnd.random()):
        if 0 <= z <= 2 * mid and abs(x - (6 + 16 * lamps)) < 2 and lamps < 2:
            lamp(t, x, z)
            lamps += 1
    connect(t, 0, mid, 'west')
    connect(t, length - 1, mid, 'east', 'ends')
    connect(t, HUT_AT, 0, 'north', 'huts')
    connect(t, FIELD_AT, 2 * mid, 'south', 'fields')
    connect_fences(t)
    return t


def field(seed, rx, rz, holes):
    """Curved double rows of coca with trodden aisles; the way in is at x=0"""
    rnd = random.Random(seed)
    w, d = round(2 * rx * 1.12) + 5, round(2 * rz * 1.12) + 3
    cx, cz, mid = w / 2 + 1, d / 2, d // 2
    way = {(x, z) for x, z in trail(((0, mid), (4, mid + 1), (cx, cz)), 2.2, seed) if x >= 0}
    cells = {(x, z) for x, z in blob(cx, cz, rx, rz, seed) if 2 <= x < w - 1 and 1 <= z < d - 1}
    for hx, hz, r in holes:                                                         # jungle floor: shade trees grow here
        cells -= blob(cx + hx, cz + hz, r, r, seed + hx, 0.2)
    t = Template()
    ground(t, cells | way, seed, 0.0)
    amp, bow = rnd.uniform(1.6, 2.6), rnd.uniform(6, 8)
    for x, z in sorted(cells):
        phase = (z + amp * math.sin(x / bow * 2 + seed)) % 4
        if phase >= 2.6 or (x, z) in way and x < cx - rx + 2 or rnd.random() < 0.05:
            continue
        t.set(x, 0, z, rnd.choice(['coarse_dirt', 'coarse_dirt', 'rooted_dirt', 'podzol']))
        t.set(x, 1, z, S(f'{NS}:coca_bush', age=rnd.choices((2, 3, 4), (2, 3, 3))[0], fertilized=False))
    # scarecrow, lamps and baskets in the aisles
    aisles = [c for c in sorted(cells) if t.get(c[0], 1, c[1]) is None]
    rnd.shuffle(aisles)
    x, z = next(c for c in aisles if math.hypot(c[0] - cx, c[1] - cz) < min(rx, rz) * 0.7)
    for y, b in ((1, 'jungle_fence'), (2, S('hay_block', axis='y')), (3, S('carved_pumpkin', facing=rnd.choice(('north', 'west', 'south'))))):
        t.set(x, y, z, b)
    t.set(x, 0, z, 'packed_mud')
    placed = [(x, z)]
    for x, z in aisles:
        if len(placed) < 5 and all(math.hypot(x - a, z - b) > 7 for a, b in placed):
            placed.append((x, z))
            if len(placed) % 2:
                t.set(x, 0, z, 'packed_mud')
                t.set(x, 1, z, S('composter', level=rnd.randint(3, 7)))
            else:
                lamp(t, x, z)
    shrubs(t, {(x, z) for x, z in ring(cells | way) if 0 <= x < w and 0 <= z < d}, seed + 3, 0.38)
    connect(t, 0, mid, 'west')
    connect_fences(t)
    return t


# ---------------------------------------------------------------- huts on stilts
FL = 3                                                                              # floor of the deck, people stand at FL + 1
HUT_W, HUT_D, HUT_MID = 16, 15, 7


def rect(x0, z0, x1, z1):
    return {(x, z) for x in range(x0, x1 + 1) for z in range(z0, z1 + 1)}


def disc(cx, cz, r):
    return {(x, z) for x in range(HUT_W) for z in range(HUT_D) if math.hypot(x - cx, z - cz) <= r}


def swell(e, flat, steep):
    """roof line: flat at the eaves, steeper and steeper towards the ridge (e = distance from the eaves)"""
    return flat * e + steep * e * e


def saddle(x0, x1, half, cz, rise=1.6):
    """Saddle roof, ridge along x: swings up to both gables, which lean out over the ends"""
    heights, cx = {}, (x0 + x1) / 2
    for x, z in rect(0, 0, HUT_W - 1, HUT_D - 1):
        e = half - abs(z - cz)
        if e >= 0 and x0 - 0.4 * e <= x <= x1 + 0.3 * e:
            heights[(x, z)] = FL + 4.5 + swell(e, 0.5, 0.12) + rise * ((x - cx) / (x1 - cx)) ** 2 * e / half
    return heights


def cone(cx, cz, r):
    return {(x, z): FL + 4.5 + swell(r - math.hypot(x - cx, z - cz), 0.4, 0.14) for x, z in disc(cx, cz, r)}


def gable_z(cx, half, z0, z1):
    """plain gable, ridge along z"""
    return {(x, z): FL + 4.5 + swell(half - abs(x - cx), 0.6, 0.13) for x, z in rect(0, z0, HUT_W - 1, z1) if abs(x - cx) <= half}


HUT_PLANS = {
    # longhouse, its swung gable faces the way
    'hut_a': dict(room=rect(7, 4, 12, 10), deck=rect(4, 3, 13, 11), roof=saddle(4, 13.4, 5.5, 7), planks='jungle', walls='mud_bricks',
                  beds=((11, 5, 'east'), (11, 9, 'east')), colors=('lime', 'green'), rack=(6, 9, 'west', 'north'), table=(11, 7), lamp=(9, 7),
                  overgrown=((12, 11, 2.0), (4, 3, 1.3)), offers=PICKER),
    # round hut with a deck all around
    'hut_b': dict(room=disc(9, 7, 3.7), deck=disc(9, 7, 5.6), roof=cone(9, 7, 6.4), planks='bamboo', walls='packed_mud',
                  beds=((9, 5, 'west'), (9, 9, 'west')), colors=('brown', 'green'), rack=(5, 9, 'west', 'north'), table=(11, 7), lamp=(9, 7),
                  overgrown=((13, 10, 1.8), (6, 2, 1.6)), offers=FIELD_HAND),
    # corner house with a chimney and an open terrace, where the rack stands in the sun
    'hut_c': dict(room=rect(7, 3, 12, 8) | rect(8, 8, 12, 11), deck=rect(4, 2, 13, 12), planks='jungle', walls='mossy_cobblestone',
                  roof={**{k: v for k, v in gable_z(10, 4.0, 5, 13).items()}, **{k: max(v, gable_z(10, 4.0, 5, 13).get(k, 0)) for k, v in saddle(4, 13.4, 4.5, 5.5, 0.8).items()}},
                  beds=((9, 4, 'west'), (11, 10, 'south')), colors=('green', 'yellow'), rack=(6, 11, 'west', 'north'), table=(11, 7), lamp=(9, 6),
                  chimney=(13, 5), overgrown=((12, 12, 2.0), (6, 1, 1.3)), offers=DRYER),
}


def hut(name, seed):
    """Deck on stilts with a railing, a room with mixed walls and shutters under a steep thatched roof, a rack beside the door."""
    p, rnd = HUT_PLANS[name], random.Random(seed)
    room, deck, mid = p['room'], p['deck'], HUT_MID
    t = Template()
    way = {c for c in trail(((0, mid), (3, mid), (8, mid)), 3, seed) if c[0] >= 0}
    cells = way | {c for c in blob(8, mid, 6.8, 6.2, seed, 0.12) if 0 < c[0] < HUT_W and 0 <= c[1] < HUT_D}
    ground(t, cells, seed, 0.2)
    for x, z in deck:                                                               # 2 blocks of air: with a carpet villagers get stuck
        t.blocks.pop((x, 1, z), None)
    def outside(cells_, x, z):
        return [side for side, (dx, dz) in SIDES.items() if (x + dx, z + dz) not in cells_]
    front = min(x for x, z in deck if z == mid)
    steps = {(front, mid), (front, mid + 1)}
    wall = min(x for x, z in room if z == mid)
    # deck: mixed boards, rim, stilts on stone feet with braces
    rim = {c for c in deck if outside(deck, *c)}
    for x, z in sorted(deck):
        t.set(x, FL, z, 'minecraft:stripped_jungle_wood[axis=y]' if (x, z) in rim else rnd.choice(['jungle_planks', 'jungle_planks', 'jungle_planks', 'spruce_planks']))
    stilts = []
    for x, z in sorted(rim, key=lambda c: (-len(outside(deck, *c)), c)):
        if (x, z) not in steps and all(math.hypot(x - a, z - b) > 2.9 for a, b in stilts):
            stilts.append((x, z))
    stilts += [c for c in ((wall, mid - 2), (wall + 4, mid)) if c in deck]
    for x, z in stilts:
        t.set(x, 0, z, 'mossy_cobblestone')
        t.set(x, 1, z, 'mossy_cobblestone' if rnd.random() < 0.6 else 'cobblestone')
        t.set(x, 2, z, log('jungle_log'))
        for side, (dx, dz) in SIDES.items():                                        # braces below the rim
            if (x + dx, z + dz) in rim and t.get(x + dx, 2, z + dz) is None and rnd.random() < 0.7:
                t.set(x + dx, 2, z + dz, stairs('jungle_stairs', OPPOSITE[side], 'top'))
    for i in range(3):                                                              # stairs, two wide, with a rail
        for z in (mid, mid + 1):
            t.set(front - 3 + i, i + 1, z, stairs('jungle_stairs', 'east'))
            if i:
                t.set(front - 3 + i, i, z, stairs('jungle_stairs', 'west', 'top'))
    # railing; none where something to climb on stands beside it
    rx, rz, facing, to = p['rack']
    for x, z in sorted(rim - room - steps):
        if math.hypot(x - rx, z - rz) > 1.5:
            t.set(x, FL + 1, z, 'jungle_fence')
    # room: posts, a course of stone or mud, boards, a band of beams; shutters and flower boxes at the windows
    walls = {c for c in room if outside(room, *c)}
    doorway = (wall, mid)
    windows = []
    for x, z in sorted(walls):
        out = outside(room, x, z)
        post = len(out) > 1 or (x, z) in ((wall, mid - 1), (wall, mid + 1))
        for y in range(FL + 1, FL + 4):
            t.set(x, y, z, log('jungle_log') if post else p['walls'] if y == FL + 1 else f"{p['planks']}_planks")
        t.set(x, FL + 4, z, log('stripped_jungle_log', 'x' if out[0] in ('north', 'south') else 'z'))
        if not post and (x, z) != doorway and all(abs(x - a) + abs(z - b) > 1 or abs(x - a) + abs(z - b) == 1 and k < 2 for a, b, _, k in windows):
            run = 1 + max([k for a, b, _, k in windows if abs(x - a) + abs(z - b) == 1] or [0])
            windows.append((x, z, out[0], run))
    chimney = p.get('chimney')
    for x, z, side, _ in windows:
        dx, dz = SIDES[side]
        if chimney and math.hypot(x - chimney[0], z - chimney[1]) < 1.5 or (x + dx, z + dz) in ((rx, rz),):
            continue
        t.set(x, FL + 2, z, trapdoor(f"{p['planks']}_trapdoor", side))
        t.set(x, FL + 3, z, 'jungle_fence')                                         # an opening 2 high: villagers would climb out over the bed
        if (x + dx, z + dz) not in deck or t.get(x + dx, FL + 1, z + dz) is None and (x + dx, z + dz) not in rim:
            t.set(x + dx, FL + 1, z + dz, AZALEA)                                   # flower box
    t.set(*doorway[:1], FL + 1, mid, door('jungle_door', 'east', 'lower'))
    t.set(wall, FL + 2, mid, door('jungle_door', 'east', 'upper'))
    # roof; porch posts carry it, the walls go up to it
    heights = p['roof']
    beams = {k: v for k, v in t.blocks.items() if k[1] == FL + 4}
    roof(t, heights, seed + 1, trim='dark_oak')
    under = {}
    for x, y, z in t.blocks:
        if y > FL + 3 and (x, z) in heights:
            if (x, y, z) not in beams:
                under[(x, z)] = min(y, under.get((x, z), 99))
    for x, z in walls:
        for y in range(FL + 5, under.get((x, z), 0)):
            t.set(x, y, z, 'jungle_fence' if y == FL + 6 and z == mid else f"{p['planks']}_planks")
    t.blocks.update(beams)
    for x, z in stilts:
        if (x, z) in rim and (x, z) not in room and under.get((x, z), 99) < FL + 7:       # not below the high part of the gable
            corner = name != 'hut_b' and len(outside(deck, x, z)) > 1
            for y in range(FL + 1, under[(x, z)]):
                t.set(x, y, z, log('jungle_log') if corner else 'jungle_fence')
    ridge = max(heights, key=heights.get)
    if name == 'hut_b':
        t.set(ridge[0], round(heights[ridge] * 2 + 1) // 2, ridge[1], 'jungle_fence')
    else:                                                                           # lanterns below the tips of the gable
        for x, z in (min(c for c in heights if c[1] == ridge[1]), max(c for c in heights if c[1] == ridge[1])):
            y = min(b[1] for b in t.blocks if (b[0], b[2]) == (x, z) and b[1] > FL + 5)
            t.set(x, y - 1, z, CHAIN)
            t.set(x, y - 2, z, lantern())
    if chimney:
        cx, cz = chimney
        top = max(round(heights.get(chimney, 0)), FL + 8) + 1
        for y in range(0, top):
            t.set(cx, y, cz, rnd.choice(['mossy_cobblestone', 'cobblestone', 'mossy_stone_bricks']))
            if y < FL + 2:
                t.set(cx + 1, y, cz, rnd.choice(['mossy_cobblestone', 'cobblestone']))
        t.set(cx + 1, FL + 2, cz, stairs('mossy_cobblestone_stairs', 'west'))
        t.set(cx, top, cz, S('campfire', facing='north', lit=True, signal_fire=False, waterlogged=False))
        t.set(cx - 1, FL + 1, cz, S('furnace', facing='west', lit=False))
    # inside
    for (x, z, f), color in zip(p['beds'], p['colors']):
        dx, dz = SIDES[f]
        for part, k in (('head', 0), ('foot', -1)):
            t.set(x + k * dx, FL + 1, z + k * dz, S(f'{color}_bed', facing=f, occupied=False, part=part), {'id': 'minecraft:bed'})
    x, z = p['table']
    t.set(x, FL + 1, z, S('barrel', facing='up', open=False))
    t.set(x, FL + 2, z, 'potted_fern')
    x, z = p['lamp']
    t.set(x, FL + 1, z, 'green_carpet')
    y = FL + 4
    while t.get(x, y, z) is None:
        t.set(x, y, z, CHAIN)
        y += 1
    t.set(x, FL + 3, z, lantern())
    # deck: rack, lanterns on the railing beside the stairs, plants
    rack(t, rx, FL + 1, rz, facing, to, ('coca_leaves', 'dried_coca_leaves'))
    for z in (mid - 1, mid + 2):
        if (front, z) in rim:
            t.set(front, FL + 1, z, 'jungle_fence')
            t.set(front, FL + 2, z, lantern(False))
    # below the deck: firewood, hay, baskets
    for x, y, z, b in ((10, 1, 5, log('jungle_log', 'x')), (11, 1, 5, log('jungle_log', 'x')), (10, 2, 5, log('jungle_log', 'x')), (10, 1, 9, S('hay_block', axis='y')),
                       (11, 1, 9, S('hay_block', axis='x')), (8, 1, 10, S('composter', level=6)), (7, 1, 4, S('barrel', facing='up', open=False))):
        if t.get(x, y, z) is None:
            t.set(x, y, z, b)
    # the jungle comes back
    overgrow(t, heights, p['overgrown'], seed + 2)
    vines(t, seed + 4, 0.4, ymin=FL + 4, longest=4)
    shrubs(t, {c for c in ring(cells) if 0 <= c[0] < HUT_W and 0 <= c[1] < HUT_D}, seed + 3, 0.5)
    for x, z in ((front - 1, mid - 2), (front - 1, mid + 3), (14, 12)):
        if t.get(x, 1, z) in (None, 'minecraft:moss_carpet'):
            t.set(x, 0, z, 'moss_block')
            t.set(x, 1, z, 'flowering_azalea')
    clear(t, cells | set(heights), 15)
    villager(t, front + 1, FL + 1, mid, 'grower', p['offers'])
    connect(t, 0, mid, 'west')
    connect_fences(t)
    return t


# ---------------------------------------------------------------- data files (formats of 26.4.1)
def pieces():
    return {
        'yard': yard(),
        'path_a': path(61), 'path_b': path(62), 'path_c': path(65),
        'field_a': field(71, 10.5, 9.0, ((-3, -3, 2.3), (5, 3, 2.0))),
        'field_b': field(72, 12.0, 8.0, ((4, -2, 2.4),)),
        'field_c': field(73, 8.5, 10.5, ((1, 4, 2.2), (0, -5, 1.8))),
        'hut_a': hut('hut_a', 81), 'hut_b': hut('hut_b', 82), 'hut_c': hut('hut_c', 83),
    }


FIELDS = {'field_a': 1, 'field_b': 1, 'field_c': 1}
HUTS = {'hut_a': 1, 'hut_b': 1, 'hut_c': 1}
POOLS = {'start': {'yard': 1}, 'paths': {'path_a': 1, 'path_b': 1, 'path_c': 1}, 'fields': FIELDS, 'huts': HUTS, 'ends': {**FIELDS, **HUTS}}


def level_ground(piece):
    """corner_constraint: all four corners of a piece need ground a few blocks below and air a few blocks above, so no cliffs, pits and
    rivers. Checked against the density of the terrain (> 0 is solid). `depth` is the rough height of the land, 1/128 per block: it
    stands in for the air above the tall pieces."""
    def corners(function, low, high, which, padding=0):
        return {'density_function': f'minecraft:overworld/{function}', 'acceptable_density': {'min_inclusive': low, 'max_inclusive': high},
                'corners': which, 'padding': padding, 'required_corners': {'min_inclusive': 4, 'max_inclusive': 4}}
    if piece.startswith(('path', 'field')):                                        # flat boxes that lie on the slope
        return [corners('final_density', 0.0, 100.0, 'bottom', 4), corners('final_density', -100.0, 0.0, 'top', 3)]
    return [corners('final_density', 0.0, 100.0, 'bottom', 4), corners('depth', -0.05, 0.05, 'bottom')]


def pool(weights, name=NAME):
    return {'fallback': 'minecraft:empty', 'elements': [{'weight': weight, 'element': {
        'element_type': 'minecraft:single_pool_element', 'location': f'{NS}:{name}/{piece}', 'processors': 'minecraft:empty',
        'projection': 'terrain_matching' if piece.startswith(('path', 'field')) else 'rigid', 'corner_constraint': level_ground(piece)}}
        for piece, weight in weights.items()]}


def loot_item(name, lo, hi, weight):
    return {'type': 'minecraft:item', 'name': name if ':' in name else f'{NS}:{name}', 'weight': weight,
            'modifier': {'type': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': lo, 'max': hi}}}


def loot():
    item = loot_item
    return {'type': 'minecraft:chest', 'random_sequence': f'{NS}:chests/{NAME}', 'pools': [
        {'rolls': {'type': 'minecraft:uniform', 'min': 4, 'max': 7}, 'entries': [
            item('coca_leaves', 3, 10, 10), item('dried_coca_leaves', 2, 8, 10), item('coca_seeds', 1, 3, 8), item('fertilizer', 2, 6, 8),
            item('coca_tea', 1, 1, 4), item('solvent', 1, 2, 5), item('coca_paste', 1, 2, 3), item('minecraft:bread', 1, 4, 8),
            item('minecraft:emerald', 1, 4, 6), item('minecraft:cocoa_beans', 2, 6, 4)]},
        {'rolls': 1, 'entries': [item('cocaine', 1, 2, 1), item('lighter', 1, 1, 2), item('cigar', 1, 2, 2), {'type': 'minecraft:empty', 'weight': 3}]}]}


def files():
    """{path below resources: JSON object or bytes}"""
    data, tag = f'data/{NS}', f'{NS}:has_structure/{NAME}'
    out = {f'{data}/structure/{NAME}/{name}.nbt': nbt.dumps(t.root()) for name, t in pieces().items()}
    out.update({f'{data}/worldgen/template_pool/{NAME}/{name}.json': pool(weights) for name, weights in POOLS.items()})
    out.update({
        f'{data}/loot_table/chests/{NAME}.json': loot(),
        f'{data}/tags/worldgen/biome/has_structure/{NAME}.json': {'values': ['#minecraft:is_jungle']},
        f'{data}/worldgen/structure/{NAME}.json': {
            'type': 'minecraft:jigsaw', 'biomes': f'#{tag}', 'max_distance_from_center': 80, 'project_start_to_heightmap': 'WORLD_SURFACE_WG',
            'size': 3, 'spawn_overrides': {}, 'start_height': {'absolute': 0}, 'start_pool': f'{NS}:{NAME}/start', 'step': 'surface_structures',
            'terrain_adaptation': 'beard_thin', 'use_expansion_hack': True},
        f'{data}/worldgen/structure_set/{NAME}.json': {
            'placement': {'type': 'minecraft:random_spread', 'salt': 264140026, 'separation': 8, 'spacing': 24},
            'structures': [{'structure': f'{NS}:{NAME}', 'weight': 1}]},
    })
    return out


if __name__ == '__main__':
    for name, t in pieces().items():
        bushes = sum('coca_bush' in s for s, _ in t.blocks.values())
        print(f'{name}: {t.size()}, {len(t.blocks)} blocks, {bushes} bushes, from {[min(p[i] for p in t.blocks) for i in range(3)]}')
