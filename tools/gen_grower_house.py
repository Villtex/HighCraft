"""Homes of single growers (Fabric version only): rare, every biome of the land has a house of its own with a garden.

Called by tools/port/convert_data.py like gen_plantation.py, whose shapes, roofs and jigsaws are used here (design rules: skill structures-264).
A template is put together from three parts:

  HOUSES   nine shapes: cottage, gable house, log cabin, A-frame, adobe, round hut, house on stilts, pavilion, mushroom, all in the left half
  GARDENS  round with a well, rows between logs, greenhouse with a bed in front, raised boxes, all in the right half
  BIOMES   which of them, woods, walls, plants and colours; `mirror` swaps left and right

y=0 is the ground, the floor of the houses is y=1 (people stand at 2). The way in is in the south, from there a path (terrain matching) winds away.
Farmland needs water within 4 blocks, or it dries out and the plants pop off. In frozen biomes only water below a roof stays water: `wheel` or `glass`.
Cells that are not set keep the land.
"""
import math
import random

import nbt
from gen_plantation import (AIR, NS, OPPOSITE, SIDES, blob, clear, connect, connect_fences, level_ground, loot_item, noise, overgrow, pool, rack, rect, ring, roof, swell,
                            trail, villager)
from gen_structures import CHAIN, S, Template, door, hc, lantern, log, pane, slab, stairs, trapdoor, wire

NAME = 'grower_house'
FL = 1                                                                              # floor, people stand at FL + 1
W, D = 30, 23
DOUBLE = ('rose_bush', 'peony', 'lilac', 'large_fern', 'tall_grass', 'sunflower')
RACK = ('cannabis_bud', 'dried_cannabis_bud', 'cannabis_bud')
FIRE = S('campfire', facing='north', lit=True, signal_fire=False, waterlogged=False)


def outside(cells, x, z):
    return [side for side, (dx, dz) in SIDES.items() if (x + dx, z + dz) not in cells]


def logs(wood, stripped=False):
    name = 'bamboo_block' if wood == 'bamboo' else f'{wood}_log'
    return f'stripped_{name}' if stripped else name


def leaves(name):
    return S(f'{name}_leaves', distance=1, persistent=True, waterlogged=False)


# ---------------------------------------------------------------- ground and plants
def lane(t, cells, p, seed, stones=0.15):
    """trodden way in patches; nothing on it that trees grow on"""
    rnd, n = random.Random(seed), noise(seed, 3.0)
    way, rough, stone = p['lane']
    for x, z in sorted(cells):
        v = n(x, z) + rnd.uniform(-0.1, 0.1)
        t.set(x, 0, z, rough if v < 0.28 else rnd.choice(stone) if v > 1 - stones else way)


def flowers(t, cells, p, seed, share):
    """clumps: neighbours tend to be the same flower"""
    rnd, n, kind, kinds = random.Random(seed), noise(seed, 2.5), noise(seed + 1, 3.5), p['flowers']
    for x, z in sorted(cells):
        if t.get(x, 0, z) is None and t.get(x, 1, z) is None and n(x, z) + rnd.uniform(-0.2, 0.2) > 1 - share:
            name = kinds[min(len(kinds) - 1, max(0, int((kind(x, z) + rnd.uniform(-0.12, 0.12)) * len(kinds))))]
            t.set(x, 0, z, p['soil'])
            if name in DOUBLE:
                t.set(x, 1, z, S(name, half='lower'))
                t.set(x, 2, z, S(name, half='upper'))
            else:
                t.set(x, 1, z, name)


def crop(t, x, z, name, rnd, y=0):
    t.set(x, y, z, S('farmland', moisture=7))
    if name == 'coca_bush':
        t.set(x, y + 1, z, S(f'{NS}:coca_bush', age=rnd.choice((2, 3, 4)), fertilized=False))
    elif name in ('carrots', 'potatoes', 'wheat'):
        t.set(x, y + 1, z, S(name, age=rnd.choice((3, 5, 7))))
    elif name == 'beetroots':
        t.set(x, y + 1, z, S(name, age=rnd.choice((1, 2, 3))))
    else:
        age = rnd.choice((3, 5, 6, 7, 7))
        props = {'half': 'lower'} if name == 'cannabis_crop' else {}
        t.set(x, y + 1, z, S(f'{NS}:{name}', age=age, fertilized=False, **props))
        if props and age >= 4:
            t.set(x, y + 2, z, S(f'{NS}:{name}', age=age, fertilized=False, half='upper'))


def beds(t, plan, seed, y=0, gaps=0.07):
    """plan: {(x, z): crop}"""
    rnd = random.Random(seed)
    for (x, z), name in sorted(plan.items()):
        if rnd.random() < gaps:
            t.set(x, y, z, S('farmland', moisture=7))
        else:
            crop(t, x, z, name, rnd, y)


def well(t, x, z, p):
    """water in the ground, over it a small roof (which also keeps it from freezing)"""
    wood, stone = p['wood'], p['stones'][0]
    t.set(x, 0, z, S('water', level=0))
    for dx in (-1, 1):
        t.set(x + dx, 0, z, stone)
        t.set(x + dx, 1, z, stone)
        t.set(x + dx, 2, z, f'{wood}_fence')
        t.set(x + dx, 3, z, stairs(f"{p['roof'][0]}_stairs", 'east' if dx < 0 else 'west'))
    t.set(x, 3, z, log(logs(wood, True), 'x'))
    t.set(x, 4, z, slab(f"{p['roof'][0]}_slab"))
    t.set(x, 2, z, lantern())


def fence(t, garden, gates, p, seed):
    """around the garden, here and there a bush instead; the gates stay open (villagers do not open any)"""
    rnd = random.Random(seed)
    for x, z in sorted(ring(garden)):
        if (x, z) not in gates and not t.get(x, 1, z):
            t.set(x, 0, z, p['base'])
            t.set(x, 1, z, rnd.choice((p['leaf'], p['bloom'])) if rnd.random() < 0.14 else p['fence'])


def arch(t, garden, way, p, seed):
    """over the gate in the west of the garden: two posts, a beam, leaves. Returns the cells that stay open."""
    rnd = random.Random(seed)
    gates = {c for c in ring(garden) if c in way}
    gx = min(x for x, z in gates)
    zs = [z for x, z in gates if x <= gx + 1]
    z0, z1 = min(zs) - 1, max(zs) + 1
    for z in range(z0, z1 + 1):
        if z in (z0, z1):
            t.set(gx, 0, z, p['stones'][0])
            for y in (1, 2, 3):
                t.set(gx, y, z, f"{p['wood']}_fence")
        t.set(gx, 4, z, p['leaf'] if p['green'] else log(logs(p['wood'], True), 'z'))
        if p['green'] and rnd.random() < 0.4:
            t.set(gx, 5, z, p['bloom'])
    t.set(gx, 3, (z0 + z1) // 2, lantern())
    return gates


def lamp(t, x, z, wood):
    t.set(x, 0, z, 'cobblestone')
    t.set(x, 1, z, f'{wood}_fence')
    t.set(x, 2, z, f'{wood}_fence')
    t.set(x, 3, z, lantern(False))


def connect_walls(t):
    for (x, y, z), (state, _) in list(t.blocks.items()):
        name = state.split('[')[0]
        if name.endswith('_wall'):
            sides = {side: 'low' if (t.get(x + dx, y, z + dz) or AIR).split('[')[0].endswith('_wall') else 'none' for side, (dx, dz) in SIDES.items()}
            straight = [s for s in sides if sides[s] == 'low'] in (['north', 'south'], ['west', 'east'])
            t.set(x, y, z, S(name, up=not straight or t.get(x, y + 1, z) not in (None, AIR), waterlogged=False, **sides))


# ---------------------------------------------------------------- parts of a house
def thatch(heights, p, seed):
    """the roof and its lowest block in every cell"""
    top = Template()
    roof(top, heights, seed, p['moss'], p['roof'], p['trim'])
    return top, lowest(top)


def lowest(top):
    low = {}
    for x, y, z in top.blocks:
        if 'carpet' not in top.get(x, y, z):
            low[(x, z)] = min(y, low.get((x, z), 99))
    return low


def shell(t, room, top, low, p, seed, posts=(), wall=None):
    """floor, walls up to the roof, the roof itself"""
    rnd, n = random.Random(seed), noise(seed, 2.0)
    def plaster(x, y, z):
        return p['wall'][min(len(p['wall']) - 1, int(n(x + z, y * 1.8) * len(p['wall'])))]
    for x, z in sorted(room):
        out = outside(room, x, z)
        t.set(x, 0, z, p['stones'][0])
        if not out:
            t.set(x, FL, z, rnd.choice(p['floor']))
            continue
        t.set(x, FL, z, rnd.choice(p['stones']))
        axis = 'x' if out[0] in ('north', 'south') else 'z'
        post = p['post'] and (len(out) > 1 or (x, z) in posts)
        for y in range(FL + 1, low[(x, z)]):
            if wall:
                t.set(x, y, z, wall(x, y, z, axis))
            elif post and y < FL + 4:
                t.set(x, y, z, log(p['post']))
            elif y == FL + 4 and p['beam']:
                t.set(x, y, z, log(p['beam'], axis))
            else:
                t.set(x, y, z, p['gable'] if y > FL + 4 and p['gable'] else plaster(x, y, z))
    for (x, y, z), (state, data) in top.blocks.items():
        if t.get(x, y, z) in (None, AIR):
            t.set(x, y, z, state, data)


def window(t, room, cells, p, box=False, height=2):
    """panes in the wall cells, shutters beside them, a box with flowers below. Higher than one block: whole glass, villagers take two panes
    on top of each other for a way out and push against them for ever"""
    wood, side = p['wood'], outside(room, *cells[0])[0]
    dx, dz = SIDES[side]
    for i, (x, z) in enumerate(cells):
        for y in range(FL + 2, FL + 2 + height):
            t.set(x, y, z, 'glass' if height > 1 else pane('glass_pane', 'x' if dz else 'z'))
        if box:
            low = [f for f in p['flowers'] if f not in DOUBLE and f != 'short_grass'] or ['fern']
            t.set(x + dx, FL, z + dz, p['soil'] if 'sand' not in p['soil'] else 'coarse_dirt')
            t.set(x + dx, FL + 1, z + dz, low[i % len(low)])
            t.set(x + 2 * dx, FL, z + 2 * dz, trapdoor(f'{wood}_trapdoor', side))
    for sign, (x, z) in zip((-1, 1), (min(cells), max(cells))):
        sx, sz = (x + sign, z) if dz else (x, z + sign)
        for y in range(FL + 2, FL + 2 + height):
            if t.get(sx + dx, y, sz + dz) is None and (sx, sz) in room:
                t.set(sx + dx, y, sz + dz, trapdoor(f'{wood}_trapdoor', side))


def entrance(t, x, z, p):
    """door in the south wall"""
    for y, half in ((FL + 1, 'lower'), (FL + 2, 'upper')):
        t.set(x, y, z, door(f"{p['wood']}_door", 'north', half))


def deck(t, cells, p, edge=None):
    for x, z in cells:
        t.set(x, 0, z, p['stones'][0])
        t.set(x, FL, z, edge if edge and outside(cells, x, z) else p['floor'][0])


def steps(t, xs, z, p):
    for x in xs:
        t.set(x, FL, z, stairs(p['steps'], 'north'))


def column(t, x, z, low, block, foot=None):
    """from the floor to the roof"""
    for y in range(FL + 1, low[(x, z)]):
        t.set(x, y, z, foot if foot and y == FL + 1 else block)


def chimney(t, x, zs, side, top, p, seed):
    """x: wall cell, zs: two cells. Hearth with a fire behind bars, the shaft stands outside of the wall and smokes."""
    rnd, dx, stones = random.Random(seed), SIDES[side][0], p['stones']
    z0, z1 = zs
    for z in range(z0 - 1, z1 + 2):
        for y in range(0, FL + 4):
            for i in (0, 1, 2):
                if i == 2 and (y > FL + 2 or not z0 <= z <= z1 and y > FL):
                    continue
                if i == 1 and not z0 <= z <= z1 and y > FL + 2:
                    t.set(x + dx, y, z, stairs(p['steps'], 'south' if z < z0 else 'north'))
                else:
                    t.set(x + i * dx, y, z, rnd.choice(stones))
    for z in zs:
        t.set(x + 2 * dx, FL + 2, z, stairs(p['steps'], OPPOSITE[side]))
        for y in range(FL + 4, top):
            t.set(x + dx, y, z, rnd.choice(stones))
        t.set(x + dx, top, z, FIRE)
        t.set(x + dx, FL + 1, z, FIRE)
        t.set(x + dx, FL + 2, z, AIR)
        t.set(x, FL + 1, z, pane('iron_bars', 'z'))
        t.set(x, FL + 2, z, slab('stone_brick_slab', 'top'))


def stove(t, x, z, top, p, seed):
    """furnace in the room, its stack goes through the roof"""
    rnd = random.Random(seed)
    t.set(x, FL + 1, z, S('furnace', facing='south', lit=False))
    for y in range(FL + 2, top):
        t.set(x, y, z, rnd.choice(p['stones']))
    t.set(x, top, z, FIRE)


def furnish(t, p, bed, chest, table, barrel, work, lamp_at, rug, seed, beam=None):
    """bed: head and the side it points to; everything else is one cell (or None)"""
    (x, z), facing = bed
    dx, dz = SIDES[facing]
    for part, k in (('head', 0), ('foot', 1)):
        t.set(x - k * dx, FL + 1, z - k * dz, S(f"{p['bed']}_bed", facing=facing, occupied=False, part=part), {'id': 'minecraft:bed'})
    (x, z), facing = chest
    t.set(x, FL + 1, z, S('chest', facing=facing, type='single', waterlogged=False), {'id': 'minecraft:chest', 'LootTable': f'{NS}:chests/{NAME}'})
    x, z = table
    t.set(x, FL + 1, z, f"{p['wood']}_fence")
    t.set(x, FL + 2, z, S(f'{NS}:bong', facing='north', load='cannabis', quality=3, water=True))
    if barrel:
        t.set(*barrel[:1], FL + 1, barrel[1], S('barrel', facing='up', open=False))
        t.set(*barrel[:1], FL + 2, barrel[1], f"potted_{p['pot']}")
    if work:
        t.set(*work[:1], FL + 1, work[1], 'crafting_table')
    x, z = lamp_at
    if beam:                                                                        # tie beam, the lamp hangs below it
        for a, b in beam:
            t.set(a, FL + 4, b, log(p['beam'] or logs(p['wood'], True), 'x' if beam[0][1] == beam[-1][1] else 'z'))
        t.set(x, FL + 3, z, lantern())
    else:
        y = FL + 4
        while t.get(x, y, z) is None:
            t.set(x, y, z, CHAIN)
            y += 1
        t.set(x, FL + 3, z, lantern())
    rnd = random.Random(seed)
    for x, z in sorted(rug):
        if t.get(x, FL + 1, z) is None:
            t.set(x, FL + 1, z, f"{rnd.choice(p['rug'])}_carpet")


def shelf(t, p, x, z):
    """with a pot on it: from a free shelf at the wall villagers try to get to the rack behind it, and stay there for ever"""
    t.set(x, FL + 1, z, 'bookshelf')
    t.set(x, FL + 2, z, f"potted_{p['pot']}")


def bushes(t, p, spots):
    for x, z, height in spots:
        for y in range(1, height + 1):
            if t.get(x, y, z) is None:
                t.set(x, y, z, p['bloom'] if (x + z) % 3 == 0 else p['leaf'])


# ---------------------------------------------------------------- houses: left half, x 1 to 15, z 1 to 15. They return where the way ends, the cells to clear, the home of the grower
def cottage(t, p, seed):
    """steep roof along x that swings up to its ends, a second gable over the porch"""
    room, cz = rect(5, 4, 13, 9), 6.5
    heights = {}
    for x, z in rect(3, 2, 15, 11):
        e = 4.5 - abs(z - cz)
        if e >= 0 and 4 - 0.25 * e <= x <= 14 + 0.25 * e:
            heights[(x, z)] = 4.5 + swell(e, 0.72, 0.13) + p['swing'] * ((x - 9) / 5) ** 2 * e / 4.5
    for x in range(5, 14):
        for z in range(6, 13 if x in (5, 13) else 14):
            heights[(x, z)] = max(heights.get((x, z), 0), 4.5 + swell(4 - abs(x - 9), 0.8, 0.09))
    top, low = thatch(heights, p, seed)
    shell(t, room, top, low, p, seed, posts=((8, 9), (10, 9), (9, 4)))
    deck(t, rect(7, 10, 11, 12), p)
    for x in (7, 11):
        column(t, x, 12, low, f"{p['wood']}_fence", foot=p['stones'][0])
        t.set(x, FL, 12, p['stones'][0])
    for x in range(7, 12):
        t.set(x, FL + 4, 12, log(p['beam'], 'x'))
        for y in range(FL + 5, low[(x, 12)]):
            t.set(x, y, 12, pane('glass_pane', 'x') if x == 9 and y in (FL + 5, FL + 6) else p['wall'][0])
    steps(t, (8, 9, 10), 12, p)
    t.set(9, FL + 3, 12, lantern())
    entrance(t, 9, 9, p)
    rack(t, 11, FL + 1, 10, 'west', 'south', RACK)
    t.set(7, FL + 1, 10, stairs(f"{p['wood']}_stairs", 'west'))
    t.set(7, FL + 1, 11, f"potted_{p['pot']}")
    for cells in ([(6, 9)], [(12, 9)], [(7, 4)], [(11, 4)], [(13, 6), (13, 7)]):
        window(t, room, cells, p, box=True)
    chimney(t, 5, (6, 7), 'west', 12, p, seed)
    furnish(t, p, ((12, 5), 'east'), ((12, 6), 'west'), (6, 8), (10, 5), (6, 5), (9, 7), rect(7, 6, 10, 7), seed, beam=[(9, z) for z in range(5, 9)])
    t.set(7, FL + 1, 5, S('furnace', facing='south', lit=False))
    shelf(t, p, 12, 8)
    bushes(t, p, ((4, 9, 1), (4, 10, 1), (14, 4, 1), (14, 3, 2), (13, 2, 1), (4, 3, 1), (3, 3, 1)))
    if p['green']:
        overgrow(t, heights, ((14, 10, 1.7), (5, 2, 1.4)), seed, p['leaf'])
    return (9, 13), set(heights) | rect(2, 3, 5, 9), (8, FL + 1, 8)


def gable(t, p, seed):
    """tall front gable that reaches far over the porch"""
    room = rect(4, 3, 10, 10)
    heights = {(x, z): 4.0 + swell(5 - abs(x - 7), 0.7, 0.1) + p['swing'] * ((z - 7) / 6) ** 2 * (5 - abs(x - 7)) / 5 for x, z in rect(2, 1, 12, 13)}
    top, low = thatch(heights, p, seed)
    shell(t, room, top, low, p, seed)
    deck(t, rect(4, 11, 10, 12), p)
    for x in (4, 10):
        column(t, x, 12, low, log(p['post']))
    for x in range(5, 10):
        t.set(x, FL + 4, 12, log(p['beam'], 'x'))
    for y in range(FL + 5, low[(7, 12)]):
        t.set(7, y, 12, log(p['post']))
    for x, side in ((5, 'west'), (9, 'east')):
        t.set(x, FL + 3, 12, stairs(f"{p['wood']}_stairs", side, 'top'))
        t.set(x, FL + 1, 12, f"{p['wood']}_fence")
    steps(t, (6, 7, 8), 13, p)
    t.set(7, FL + 3, 12, lantern())
    entrance(t, 7, 10, p)
    rack(t, 10, FL + 1, 11, 'west', 'west', RACK)
    t.set(4, FL + 1, 11, stairs(f"{p['wood']}_stairs", 'west'))
    for y, z in ((FL + 6, 10), (FL + 7, 10), (FL + 6, 3)):
        t.set(7, y, z, pane('glass_pane', 'x'))
    window(t, room, [(10, 5)], p, box=True)
    window(t, room, [(10, 8)], p, box=True)
    window(t, room, [(6, 3), (7, 3), (8, 3)], p, box=True, height=1)
    window(t, room, [(5, 10)], p, height=1)
    window(t, room, [(9, 10)], p, height=1)
    chimney(t, 4, (6, 7), 'west', 11, p, seed)
    furnish(t, p, ((9, 4), 'east'), ((9, 5), 'west'), (5, 9), (5, 4), (6, 4), (7, 6), rect(6, 6, 8, 7), seed, beam=[(x, 6) for x in range(5, 10)])
    shelf(t, p, 9, 9)
    shelf(t, p, 9, 8)
    bushes(t, p, ((3, 10, 1), (3, 11, 2), (3, 12, 1), (11, 3, 1), (11, 2, 2), (10, 1, 1), (11, 12, 1)))
    if p['green']:
        overgrow(t, heights, ((12, 12, 1.8), (2, 2, 1.6)), seed, p['leaf'])
    return (7, 14), set(heights) | rect(1, 4, 4, 9), (7, FL + 1, 8)


def cabin(t, p, seed):
    """logs; one long roof, short at the back, far over the porch along the whole front"""
    room = rect(5, 3, 13, 8)
    heights = {}
    for x, z in rect(3, 1, 15, 11):
        e = 1 - (5.5 - z) / 4.5 if z < 5.5 else 1 - (z - 5.5) / 5.5
        if 3.6 - 0.5 * e <= x <= 14.4 + 0.5 * e:
            heights[(x, z)] = (4.9 if z < 5.5 else 4.5) + swell(e, 2.9, 1.6 if z < 5.5 else 2.0) + p['swing'] * ((x - 9) / 6) ** 2 * e
    top, low = thatch(heights, p, seed)
    trunk = logs(p['logs'])
    shell(t, room, top, low, p, seed, wall=lambda x, y, z, axis: log(trunk, axis))
    for x, z in ((5, 3), (5, 8), (13, 3), (13, 8)):                                  # corners: the logs lie across each other
        for y in range(FL + 1, FL + 5):
            along = 'xz'[y % 2]
            t.set(x, y, z, log(trunk, along))
            ox, oz = (x + (1 if x > 9 else -1), z) if along == 'x' else (x, z + (1 if z > 5 else -1))
            if y < low.get((ox, oz), 0):
                t.set(ox, y, oz, log(trunk, along))
    deck(t, rect(4, 9, 14, 10), p)
    for x in (4, 7, 10, 14):
        column(t, x, 10, low, log(logs(p['wood'], True)))
        t.set(x, FL, 10, p['stones'][0])
    for x in (5, 6, 11, 12, 13):
        t.set(x, FL + 1, 10, f"{p['wood']}_fence")
    steps(t, (8, 9), 11, p)
    t.set(9, low[(9, 9)] - 1, 9, lantern())
    entrance(t, 8, 8, p)
    rack(t, 13, FL + 1, 9, 'west', 'west', RACK)
    for x in (5, 6):
        t.set(x, FL + 1, 9, stairs(f"{p['wood']}_stairs", 'north'))
    t.set(11, FL + 1, 9, f"potted_{p['pot']}")
    window(t, room, [(6, 8)], p, height=1)
    window(t, room, [(10, 8), (11, 8)], p, height=1)
    for cells in ([(7, 3)], [(10, 3), (11, 3)], [(5, 5), (5, 6)]):
        window(t, room, cells, p, box=True, height=1)
    chimney(t, 13, (5, 6), 'east', 11, p, seed)
    furnish(t, p, ((6, 4), 'west'), ((6, 5), 'east'), (12, 7), (6, 7), (11, 4), (9, 6), rect(8, 5, 11, 6), seed, beam=[(9, z) for z in range(4, 8)])
    t.set(12, FL + 1, 4, S('smoker', facing='south', lit=False))
    bushes(t, p, ((15, 3, 1), (15, 2, 2), (14, 1, 1), (3, 8, 1), (3, 9, 2)))
    if p['green']:
        overgrow(t, heights, ((4, 2, 1.6), (14, 11, 1.4)), seed, p['leaf'])
    return (8, 12), set(heights) | rect(13, 3, 16, 8), (8, FL + 1, 6)


def aframe(t, p, seed):
    """the roof reaches down to the ground, the front is glass"""
    room = rect(6, 4, 12, 10)
    heights = {(x, z): 1.5 + 1.75 * (5 - abs(x - 9)) + p['swing'] * (((z - 7.5) / 4.5) ** 2) * (5 - abs(x - 9)) / 5 for x, z in rect(4, 3, 14, 12)}
    top, low = thatch(heights, p, seed)
    shell(t, room, top, low, p, seed)
    deck(t, rect(7, 11, 11, 12), p)
    for x, z in ((6, 11), (6, 12), (12, 11), (12, 12)):
        t.set(x, 0, z, p['stones'][0])
        t.set(x, FL, z, p['stones'][0])
    steps(t, (8, 9, 10), 13, p)
    entrance(t, 9, 10, p)
    for x in (7, 8, 10, 11):
        t.set(x, FL + 2, 10, 'glass')
        t.set(x, FL + 3, 10, 'glass') if x in (8, 10) else None
    for y in range(FL + 5, low[(9, 10)]):
        for x in (8, 9, 10):
            if y < low[(x, 10)]:
                t.set(x, y, 10, pane('glass_pane', 'x'))
    for x in range(7, 12):
        if FL + 4 < low[(x, 12)]:
            t.set(x, FL + 4, 12, log(p['beam'], 'x'))
    t.set(9, FL + 3, 12, lantern())
    rack(t, 11, FL + 1, 11, 'west', 'south', RACK)
    t.set(7, FL + 1, 11, S('barrel', facing='up', open=False))
    window(t, room, [(9, 4)], p, box=True)
    stove(t, 7, 5, 11, p, seed)
    furnish(t, p, ((11, 5), 'east'), ((11, 6), 'west'), (7, 9), (11, 8), (7, 7), (9, 7), rect(8, 6, 10, 8), seed, beam=[(x, 7) for x in range(7, 12)])
    bushes(t, p, ((3, 11, 1), (3, 12, 2), (15, 3, 1), (15, 4, 2), (8, 2, 1), (3, 5, 1)))
    if p['green']:
        overgrow(t, heights, ((5, 4, 1.8), (13, 11, 1.4)), seed, p['leaf'])
    return (9, 14), set(heights), (9, FL + 1, 8)


def adobe(t, p, seed):
    """two blocks of clay or sandstone, one higher, flat roofs with a parapet, beam ends in the wall, an awning over the door"""
    rnd = random.Random(seed)
    room = rect(5, 4, 13, 9)
    low = {(x, z): 6 if x < 9 else 8 for x, z in room}
    top = Template()
    for (x, z), y in low.items():
        top.set(x, y, z, p['gable'])
        lower = [(x + dx, z + dz) for dx, dz in SIDES.values() if low.get((x + dx, z + dz), 0) < y]
        if lower:
            for yy in range(6, y):
                top.set(x, yy, z, p['wall'][0])
            corner = len(lower) > 1
            top.set(x, y + 1, z, p['wall'][0] if corner else rnd.choice([slab(p['slab']), slab(p['slab']), p['wall'][0]]))
            if corner:
                top.set(x, y + 2, z, slab(p['slab']))
    shell(t, room, top, low, p, seed)
    for x in (9, 11, 13):
        t.set(x, 7, 10, log(logs(p['wood'], True), 'z'))
    for x in (5, 7):
        t.set(x, 5, 10, log(logs(p['wood'], True), 'z'))
    deck(t, rect(8, 10, 12, 12), p)
    awning = {(x, z): 5 for x, z in rect(7, 10, 13, 13)}
    for x, z in awning:
        t.set(x, 5, z, slab(f"{p['wood']}_slab") if p['rug'][0] != 'awning' and (x + z) % 5 else slab(f"{p['roof'][0]}_slab"))
    for x in (8, 12):
        column(t, x, 12, awning, f"{p['wood']}_fence")
    steps(t, (9, 10, 11), 13, p)
    t.set(10, 4, 11, lantern())
    entrance(t, 10, 9, p)
    rack(t, 12, FL + 1, 10, 'west', 'south', RACK)
    t.set(8, FL + 1, 10, S('decorated_pot', cracked=False, facing='south', waterlogged=False))
    window(t, room, [(6, 9)], p, box=True)
    window(t, room, [(7, 4)], p, height=1)
    window(t, room, [(11, 4)], p, height=1)
    window(t, room, [(13, 6), (13, 7)], p, height=2)
    window(t, room, [(5, 7)], p, height=1)
    stove(t, 6, 5, 9, p, seed)
    furnish(t, p, ((12, 5), 'east'), ((12, 6), 'west'), (12, 8), (9, 5), (6, 6), (9, 7), rect(7, 6, 10, 7), seed)
    for x, z in ((4, 9), (4, 8), (14, 5)):
        t.set(x, 0, z, p['base'])
        t.set(x, 1, z, S('decorated_pot', cracked=False, facing='south', waterlogged=False))
    return (10, 14), set(low) | set(awning) | ring(room), (10, FL + 1, 8)


def disc(cx, cz, r):
    return {(x, z) for x, z in rect(cx - 8, cz - 8, cx + 8, cz + 8) if math.hypot(x - cx, z - cz) <= r}


def terrace(t, p, room):
    """in front of a round house, with the rack"""
    cells = {(x, z) for x, z in disc(9, 7, 5.2) if z >= 10} - room
    deck(t, cells, p)
    steps(t, (8, 9, 10), 13, p)
    rack(t, 12, FL + 1, 10, 'west', 'south', RACK)
    t.set(6, FL + 1, 10, stairs(f"{p['wood']}_stairs", 'north'))
    return cells


def roundhut(t, p, seed):
    """clay walls in a ring under a big cone of thatch"""
    room = disc(9, 7, 3.9)
    heights = {(x, z): 4.5 + swell(6.2 - math.hypot(x - 9, z - 7), 0.4, p['swing'] * 0.1) for x, z in disc(9, 7, 6.2)}
    top, low = thatch(heights, p, seed)
    shell(t, room, top, low, p, seed)
    terrace(t, p, room)
    for x, z in ((5, 10), (13, 10)):                                                 # not at (12, 11), nobody would get to the rack
        column(t, x, z, low, f"{p['wood']}_fence")
    entrance(t, 9, 10, p)
    for cells in ([(12, 7)], [(6, 7)], [(9, 4)]):
        window(t, room, cells, p, box=True, height=1)
    t.set(9, round(max(heights.values()) * 2 + 1) // 2, 7, f"{p['wood']}_fence")
    stove(t, 7, 5, 10, p, seed)
    furnish(t, p, ((11, 5), 'east'), ((11, 6), 'west'), (7, 9), (11, 9), (7, 6), (9, 7), rect(8, 6, 10, 8), seed)
    bushes(t, p, ((3, 4, 1), (3, 5, 1), (15, 9, 1)))
    return (9, 14), set(heights), (9, FL + 1, 8)


SPOTS = {(-3, 7, 5), (-3, 6, 5), (-2, 7, 5), (2, 6, 6), (1, 6, 6), (6, 6, 1), (6, 6, 0), (6, 7, 0), (-6, 6, -1), (-6, 7, -1), (0, 6, -6), (1, 6, -6), (5, 7, -3)}      # on the rim


def mushroom(t, p, seed):
    """a giant mushroom with a door, a small one beside it"""
    room = disc(9, 7, 3.9)
    def cap(top, cx, cz, r, y0, h, block, dots):
        tops = {(x, z): y0 + round(h * math.sqrt(max(0, 1 - (math.hypot(x - cx, z - cz) / (r + 0.3)) ** 2))) for x, z in disc(cx, cz, r)}
        for (x, z), y in tops.items():
            for yy in range(min([tops.get((x + dx, z + dz), y0 - 1) + 1 for dx, dz in SIDES.values()] + [y]), y + 1):
                spot = yy == y and any(math.hypot(x - cx - a, z - cz - b) < 1.2 for a, b in dots) or (x - cx, yy, z - cz) in SPOTS
                top.set(x, yy, z, 'mushroom_stem' if spot else block)
    top = Template()
    cap(top, 9, 7, 6.3, 5, 5, 'red_mushroom_block', ((-3, 1), (2, 3), (1, -3), (4, -1), (-1, 5), (-4, -3)))
    low = lowest(top)
    shell(t, room, top, low, {**p, 'post': None, 'beam': None, 'wall': ('mushroom_stem',), 'gable': 'mushroom_stem'}, seed)
    terrace(t, p, room)
    entrance(t, 9, 10, p)
    for cells in ([(12, 7)], [(6, 7)], [(9, 4)]):
        window(t, room, cells, p, box=True, height=1)
    t.set(9, FL + 3, 11, lantern()) if low[(9, 11)] == FL + 4 else None
    stove(t, 7, 5, 11, p, seed)
    furnish(t, p, ((11, 5), 'east'), ((11, 6), 'west'), (7, 9), (11, 9), (7, 6), (9, 7), rect(8, 6, 10, 8), seed)
    small = Template()
    cap(small, 3, 15, 2.4, 4, 2, 'brown_mushroom_block', ())
    for y in range(0, 6):
        small.set(3, y, 15, 'mushroom_stem')
    t.blocks.update(small.blocks)
    return (9, 14), {(x, z) for x, y, z in top.blocks} | disc(3, 15, 2.4), (9, FL + 1, 8)


def hip(cells, x0, x1, z0, z1, swing):
    """hipped roof in two tiers whose corners turn up. Eaves at 5: whoever stands on the rack must get off it below them"""
    heights = {}
    for x, z in cells:
        ex, ez = min(x - x0, x1 - x), min(z - z0, z1 - z)
        e = min(ex, ez)
        heights[(x, z)] = 5 + 0.5 * e + (1.5 + 0.35 * (e - 3) if e >= 3 else 0) + max(0, swing - 0.4 * (ex + ez))
    return heights


def pavilion(t, p, seed):
    """veranda all around below a hipped roof in two tiers"""
    room, floor = rect(6, 4, 12, 9), rect(4, 2, 14, 11)
    heights = hip(rect(3, 1, 15, 12), 3, 15, 1, 12, p['swing'])
    top, low = thatch(heights, p, seed)
    shell(t, room, top, low, p, seed, posts=((8, 9), (10, 9)))
    deck(t, floor - room, p, p['edge'])
    for x, z in ((4, 2), (9, 2), (14, 2), (4, 7), (14, 7), (4, 11), (7, 11), (11, 11), (14, 11)):
        column(t, x, z, low, log(logs(p['wood'], True)))
    steps(t, (8, 9, 10), 12, p)
    entrance(t, 9, 9, p)
    rack(t, 13, FL + 1, 10, 'west', 'west', RACK)
    t.set(6, FL + 1, 10, stairs(f"{p['wood']}_stairs", 'north'))
    for x in (5, 13):
        t.set(x, low[(x, 11)] - 1, 11, lantern())
    for cells in ([(7, 9)], [(11, 9)], [(12, 6), (12, 7)], [(8, 4), (9, 4), (10, 4)], [(6, 6), (6, 7)]):
        window(t, room, cells, p, height=1 if cells[0][1] == 9 else 2)
    stove(t, 7, 5, 10, p, seed)
    furnish(t, p, ((11, 5), 'east'), ((11, 6), 'west'), (7, 8), (11, 8), (7, 6), (9, 7), rect(8, 6, 10, 7), seed)
    bushes(t, p, ((3, 3, 1), (15, 3, 1), (15, 4, 2), (3, 10, 1)))
    if p['green']:
        overgrow(t, heights, ((14, 3, 1.5),), seed, p['leaf'])
    return (9, 13), set(heights), (9, FL + 1, 7)


def stilts(t, p, seed):
    """house on a deck two blocks above the ground"""
    h, lift, rnd = Template(), 2, random.Random(seed)
    room, floor = rect(6, 4, 12, 8), rect(4, 2, 14, 10)
    if p['swing'] < 0:                                                              # low hipped roof, else a swung saddle
        heights = {c: 5 + 0.8 * min(c[0] - 3, 15 - c[0], c[1] - 1, 11 - c[1]) for c in rect(3, 1, 15, 11)}
    else:
        heights = {}
        for x, z in rect(1, 1, 16, 11):
            e = 5 - abs(z - 6)
            if 4 - 0.4 * e <= x <= 14 + 0.3 * e:
                heights[(x, z)] = 5 + swell(e, 0.5, 0.12) + p['swing'] * ((x - 9) / 6) ** 2 * e / 5
    top, low = thatch(heights, p, seed)
    shell(h, room, top, low, p, seed)
    rim = {c for c in floor if outside(floor, *c)}
    for x, z in floor - room:
        h.set(x, FL, z, log(logs(p['wood'], True), 'x' if z in (2, 10) else 'z') if (x, z) in rim else rnd.choice(p['floor']))
    posts = ((4, 2), (9, 2), (14, 2), (4, 6), (14, 6), (4, 10), (11, 10), (14, 10))
    for x, z in rim - {(8, 10), (9, 10)}:
        if math.hypot(x - 13, z - 9) > 1.5:
            h.set(x, FL + 1, z, f"{p['wood']}_fence")
    for x, z in posts:
        column(h, x, z, low, log(logs(p['wood'])) if len(outside(floor, x, z)) > 1 else f"{p['wood']}_fence")
    entrance(h, 9, 8, p)
    rack(h, 13, FL + 1, 9, 'west', 'west', RACK)
    for x in (7, 11):
        h.set(x, FL + 2, 10, lantern(False)) if x == 7 else None
    for cells in ([(7, 8)], [(11, 8)], [(12, 6)], [(8, 4), (9, 4), (10, 4)], [(6, 6)]):
        window(h, room, cells, p, height=1)
    stove(h, 7, 5, 11, p, seed)
    furnish(h, p, ((11, 5), 'east'), ((11, 6), 'west'), (7, 7), (11, 7), (7, 6), (9, 6), rect(8, 6, 10, 7) - {(9, 7)}, seed)
    if p['green']:
        overgrow(h, heights, ((14, 10, 1.8), (4, 2, 1.4)), seed, p['leaf'])
    for (x, y, z), (state, data) in h.blocks.items():
        if y >= FL:
            t.set(x, y + lift, z, state, data)
    for x, z in (*posts, (6, 4), (12, 4), (6, 8), (12, 8)):
        t.set(x, 0, z, p['stones'][0])
        t.set(x, 1, z, p['stones'][-1])
        t.set(x, 2, z, log(logs(p['wood'])))
    for i in range(3):                                                              # stairs, two wide
        for x in (8, 9):
            t.set(x, 3 - i, 11 + i, stairs(f"{p['wood']}_stairs", 'north'))
            if i < 2:
                t.set(x, 2 - i, 11 + i, stairs(f"{p['wood']}_stairs", 'south', 'top'))
    for x, y, z, b in ((5, 1, 4, log(logs(p['wood']), 'x')), (6, 1, 5, log(logs(p['wood']), 'x')), (12, 1, 5, S('barrel', facing='up', open=False)), (12, 1, 6, S('hay_block', axis='x'))):
        t.set(x, y, z, b)
    bushes(t, p, ((3, 3, 1), (3, 4, 2), (15, 3, 1), (15, 8, 1), (5, 11, 1)))
    return (8, 14), set(heights), (9, FL + 1 + lift, 7)


# ---------------------------------------------------------------- gardens: right half, x 16 to 28. They return their cells
def wheel(t, p, way, seed):
    """four beds around a well"""
    cx, cz = 22, 12
    garden = blob(cx, cz, 4.9, 4.7, seed, 0.06)
    plan, walk = {}, set()
    for x, z in garden:
        dx, dz = x - cx, z - cz
        if min(abs(dx), abs(dz)) == 0 or math.hypot(dx, dz) < 1.6:
            walk.add((x, z))
        elif math.hypot(dx, dz) < 3.9:
            plan[(x, z)] = p['crops'][(dx > 0) + 2 * (dz > 0)]
    plan[(cx + 1, cz + 2)] = plan[(cx + 2, cz + 1)] = 'coca_bush'
    lane(t, walk, p, seed, 0.3)
    beds(t, plan, seed)
    well(t, cx, cz, p)
    fence(t, garden, arch(t, garden, way, p, seed), p, seed)
    return garden


def rows(t, p, way, seed):
    """double rows between logs in the ground, with a scarecrow"""
    cx, cz = 22, 11
    garden = blob(cx, cz, 5.2, 4.9, seed, 0.07)
    plan = {}
    for x, z in garden - way:
        column_ = (x - cx) % 3
        if (x, z) == (cx, cz - 1):
            t.set(x, 0, z, S('water', level=0))
        elif column_ == 1:
            t.set(x, 0, z, log(logs(p['wood']), 'z') if z % 4 else p['lane'][0])
        elif max(abs(x - cx), abs(z - cz + 1)) <= 4 and not outside(garden, x, z):
            plan[(x, z)] = p['crops'][(x > cx) + 2 * (z > cz)]
    beds(t, plan, seed)
    fence(t, garden, arch(t, garden, way, p, seed), p, seed)
    x, z = max(plan)
    t.set(x, 0, z, 'coarse_dirt')
    t.blocks.pop((x, 2, z), None)
    for y, b in ((1, f"{p['wood']}_fence"), (2, S('hay_block', axis='y')), (3, S('carved_pumpkin', facing='south'))):
        t.set(x, y, z, b)
    return garden


def glass(t, p, way, seed):
    """greenhouse with a grow lamp: stone foot, wooden frame, glass; a bed with a well in front of it"""
    x0, x1, z0, z1, mid, wood = 16, 22, 3, 9, 19, p['wood']
    rnd = random.Random(seed)
    for x, z in sorted(rect(x0, z0, x1, z1)):
        post = x in (x0, x1) and z in (z0, 6, z1) or z in (z0, z1) and x in (mid - 1, mid + 1)
        top = 7 - abs(x - mid)
        if x in (x0, x1) or z in (z0, z1):
            t.set(x, 0, z, p['stones'][0])
            t.set(x, 1, z, log(logs(wood)) if post else rnd.choice(p['stones']))
            for y in range(2, top):
                beam = y == 4 and x not in (x0, x1)
                t.set(x, y, z, log(logs(wood)) if post and y < 4 else log(logs(wood, True), 'x') if beam else 'glass')
        if x == mid:
            t.set(x, top, z, log(logs(wood, True), 'z'))
        elif z in (z0, 6, z1):
            t.set(x, top, z, stairs(f'{wood}_stairs', 'east' if x < mid else 'west'))
        else:
            t.set(x, top, z, 'glass')
    lane(t, rect(mid, z0 + 1, mid, z1 - 1), p, seed)
    beds(t, {(x, z): 'cannabis_crop' for x, z in rect(x0 + 1, z0 + 1, x1 - 1, z1 - 1) if x != mid and (x, z) != (mid + 1, z1 - 1)}, seed, gaps=0.12)
    t.set(mid, 0, z0 + 1, S('water', level=0))
    # three solar panels in the ridge, a battery at the door for the night, and the lamp between them
    t.set(mid, 6, 6, hc('grow_lamp', lit=True), {'id': f'{NS}:grow_lamp', 'Energy': 1000})
    for z in (5, 6, 7):
        t.set(mid, 7, z, S(f'{NS}:solar_panel', facing='north', north=z != 5, south=z != 7, west=False, east=False))
    t.set(mid + 1, 0, z1 - 1, p['stones'][0])
    t.set(mid + 1, 1, z1 - 1, S(f'{NS}:battery', facing='north', charge=3), {'id': f'{NS}:battery', 'Energy': 120000})
    wire(t, {(mid, 6, 7): 'up', (mid, 6, 8): 'up', (mid, 5, 8): 'south', **{(mid + 1, y, 8): 'south' for y in range(2, 6)}}, {(mid, 6, 6), (mid + 1, 1, 8)})
    t.set(mid, 0, z1, p['stones'][0])
    t.set(mid, 1, z1, door(f'{wood}_door', 'north', 'lower'))
    t.set(mid, 2, z1, door(f'{wood}_door', 'north', 'upper'))
    cx, cz = 21, 16
    garden = blob(cx, cz, 4.9, 3.9, seed, 0.08)
    lane(t, garden & way, p, seed)
    plan = {}
    for x, z in garden - way:
        if abs(x - cx - 1) <= 1 and z == cz + 1:
            continue
        if max(abs(x - cx - 1), abs(z - cz - 1)) <= 4 and not outside(garden, x, z):
            plan[(x, z)] = 'coca_bush' if z == cz - 1 and x > cx else p['crops'][(x > cx) + 2 * (z > cz)]
    beds(t, plan, seed + 1)
    well(t, cx + 1, cz + 1, p)
    fence(t, garden, {c for c in ring(garden) if c in way or c[1] <= 13 and 17 <= c[0] <= 21}, p, seed)
    return garden | rect(x0 - 1, z0 - 1, x1 + 1, z1 + 1)


def boxes(t, p, way, seed):
    """raised beds in frames of logs, on open ground"""
    garden = blob(22, 12, 5.2, 4.9, seed, 0.08)
    lane(t, garden, p, seed, 0.25)
    plan = {}
    for x0, x1 in ((18, 20), (22, 25)):
        for x, z in rect(x0, 9, x1, 15):
            if x in (x0, x1) or z in (9, 15):
                t.set(x, 1, z, log(logs(p['wood'], True), 'x' if z in (9, 15) else 'z'))
            else:
                plan[(x, z)] = p['crops'][(x0 > 18) + 2 * (z > 12)]
            t.set(x, 0, z, p['base'])
    plan.pop((23, 12))
    t.set(23, 1, 12, S('water', level=0))
    beds(t, plan, seed, y=1)
    fence(t, garden, arch(t, garden, way, p, seed), p, seed)
    return garden


# ---------------------------------------------------------------- one style per biome
STONES = ('cobblestone', 'cobblestone', 'mossy_cobblestone', 'stone_bricks', 'andesite')
MOSSY = ('mossy_cobblestone', 'cobblestone', 'mossy_cobblestone', 'mossy_stone_bricks')
FIELD = ('cobblestone', 'mossy_cobblestone', 'stone', 'andesite', 'stone_bricks')
COLD = ('stone_bricks', 'cobblestone', 'andesite', 'cracked_stone_bricks')
SAND = ('sandstone', 'cut_sandstone', 'smooth_sandstone')
RED = ('red_sandstone', 'cut_red_sandstone', 'smooth_red_sandstone')
CLAY = ('mud_bricks', 'packed_mud', 'mud_bricks')
EARTH = ('dirt_path', 'gravel', ('cobblestone', 'mossy_cobblestone'))
C, T, P, K = 'cannabis_crop', 'tobacco_crop', 'poppy_crop', 'coca_bush'
MEADOW = ('oxeye_daisy', 'cornflower', 'azure_bluet', 'short_grass')


def style(house, garden, wood, roof_, wall, stones=STONES, **more):
    """wood: posts, doors, fences; roof_: woods of the roof, its last one is also the edge (`trim`)"""
    p = dict(house=house, garden=garden, wood=wood, logs=wood, roof=roof_, trim=roof_[-1], wall=wall, stones=stones, post=logs(wood), beam=logs(wood, True), gable=f'{wood}_planks',
             floor=(f'{wood}_planks',), steps='cobblestone_stairs', slab='cobblestone_slab', edge=None, leaf='oak', bloom='flowering_azalea', green=True, moss=0.22, swing=0.9,
             flowers=MEADOW, soil='grass_block', base='grass_block', lane=EARTH, crops=(T, C, C, P), bed='green', rug=('green', 'lime', 'brown'), pot='fern', kind='plains',
             fence=f'{wood}_fence', extras=('wood',), mirror=False, path='earth')
    p.update(more)
    p['leaf'], p['bloom'] = leaves(p['leaf']), leaves(p['bloom'])
    return p


DESERT = dict(steps='sandstone_stairs', slab='sandstone_slab', post=None, beam=None, gable='smooth_sandstone', floor=('smooth_sandstone',), soil='sand', base='sandstone', green=False, moss=0,
              lane=('smooth_sandstone', 'packed_mud', ('sandstone', 'cut_sandstone')), flowers=('dead_bush', f'{NS}:wild_coca', 'dead_bush', f'{NS}:wild_poppy'), leaf='acacia', bloom='acacia',
              path='sand', kind='desert', pot='cactus', bed='orange', rug=('orange', 'yellow', 'red'))
BADLANDS = {**DESERT, **dict(steps='red_sandstone_stairs', slab='red_sandstone_slab', gable='smooth_red_sandstone', floor=('smooth_red_sandstone',), soil='red_sand', base='red_sandstone', pot='dead_bush', path='red',
                             lane=('packed_mud', 'coarse_dirt', ('red_sandstone', 'terracotta')), flowers=('dead_bush', 'dead_bush', f'{NS}:wild_poppy'))}
SAVANNA = dict(kind='savanna', leaf='acacia', bloom='acacia', green=False, moss=0, steps='mud_brick_stairs', swing=1.0, floor=('packed_mud',), pot='orange_tulip',
               flowers=('short_grass', f'{NS}:wild_tobacco', 'tall_grass', 'orange_tulip'), lane=('dirt_path', 'packed_mud', ('coarse_dirt', 'mud_bricks')), extras=('hay', 'fire'), crops=(T, C, T, C))
JUNGLE = dict(kind='jungle', leaf='jungle', flowers=('fern', 'large_fern', f'{NS}:wild_coca', 'short_grass'), lane=('dirt_path', 'packed_mud', ('mossy_cobblestone', 'gravel')), crops=(K, C, C, T), moss=0.35)
TAIGA = dict(kind='taiga', leaf='spruce', bloom='spruce', flowers=('fern', 'large_fern', 'short_grass', 'lily_of_the_valley'), pot='spruce_sapling', bed='red', rug=('white', 'white', 'light_gray'), moss=0.35)
SNOW = dict(kind='snow', leaf='spruce', bloom='spruce', flowers=('fern', 'short_grass', 'large_fern'), pot='spruce_sapling', moss=0, steps='stone_brick_stairs', green=False, crops=('potatoes', C, 'beetroots', C),
            bed='light_blue', rug=('white', 'light_blue', 'light_gray'), floor=('spruce_planks',))

BIOMES = {
    # open land
    'plains': style('cottage', 'wheel', 'dark_oak', ('spruce', 'spruce', 'spruce', 'dark_oak'), ('calcite', 'calcite', 'white_terracotta'), flowers=('peony', 'oxeye_daisy', 'cornflower', 'rose_bush', 'azure_bluet', 'lilac'),
                    gable='spruce_planks', extras=('wood', 'bees')),
    'sunflower_plains': style('gable', 'rows', 'oak', ('oak', 'oak', 'spruce'), ('birch_planks', 'oak_planks', 'birch_planks'), flowers=('sunflower', 'dandelion', 'short_grass', 'sunflower'), pot='dandelion', bed='yellow',
                              rug=('yellow', 'orange', 'white'), crops=(C, 'wheat', C, T), extras=('hay', 'bees'), mirror=True),
    'meadow': style('cabin', 'wheel', 'spruce', ('dark_oak', 'spruce', 'dark_oak'), ('calcite',), FIELD, flowers=('cornflower', 'allium', 'oxeye_daisy', 'azure_bluet', 'poppy'), pot='allium', bed='white', rug=('red', 'white'),
                    logs='oak', extras=('bees', 'wood')),
    'cherry_grove': style('pavilion', 'boxes', 'cherry', ('cherry',), ('white_terracotta', 'calcite'), ('stone_bricks', 'andesite', 'polished_andesite'), edge='stripped_cherry_wood', swing=1.4, trim='dark_oak',
                          leaf='cherry', bloom='cherry', flowers=('pink_tulip', 'short_grass', 'white_tulip', 'peony'), pot='cherry_sapling', bed='pink', rug=('pink', 'white', 'pink'), steps='stone_brick_stairs',
                          lane=('gravel', 'dirt_path', ('stone', 'andesite')), moss=0.05, extras=('bees',)),
    # forests
    'forest': style('gable', 'glass', 'oak', ('dark_oak', 'dark_oak', 'spruce'), FIELD, MOSSY, moss=0.3, flowers=('red_tulip', 'white_tulip', 'rose_bush', 'short_grass', 'dandelion', 'cornflower'), pot='azalea_bush', bed='yellow',
                    rug=('yellow', 'orange', 'white'), bloom='birch'),
    'flower_forest': style('cottage', 'boxes', 'oak', ('oak', 'birch', 'oak'), ('pink_terracotta', 'white_terracotta', 'calcite'), bloom='azalea', flowers=('allium', 'pink_tulip', 'lilac', 'lily_of_the_valley', 'peony', 'red_tulip', 'rose_bush'),
                           pot='pink_tulip', bed='magenta', rug=('magenta', 'pink', 'purple'), extras=('bees',), mirror=True),
    'birch_forest': style('gable', 'wheel', 'birch', ('spruce', 'oak', 'spruce'), ('bricks', 'bricks', 'granite'), ('bricks', 'cobblestone', 'granite'), leaf='birch', bloom='birch', steps='brick_stairs', swing=0.4,
                          flowers=('lily_of_the_valley', 'oxeye_daisy', 'short_grass', 'lilac'), pot='birch_sapling', bed='white', rug=('white', 'yellow'), mirror=True),
    'old_growth_birch_forest': style('aframe', 'rows', 'birch', ('birch', 'birch', 'spruce'), ('stripped_birch_wood',), MOSSY, leaf='birch', bloom='flowering_azalea', flowers=('fern', 'lily_of_the_valley', 'peony', 'short_grass'),
                                     pot='lily_of_the_valley', bed='lime', rug=('lime', 'white')),
    'dappled_forest': style('cabin', 'glass', 'poplar', ('spruce', 'poplar', 'poplar'), ('poplar_planks',), leaf='orange_poplar', bloom='yellow_poplar', flowers=('fern', 'short_grass', 'orange_tulip'), pot='poplar_sapling',
                            bed='orange', rug=('orange', 'yellow', 'brown'), extras=('wood', 'fire'), mirror=True),
    'dark_forest': style('cottage', 'glass', 'dark_oak', ('dark_oak', 'dark_oak', 'spruce', 'dark_oak'), ('mossy_stone_bricks', 'stone_bricks', 'cobblestone'), MOSSY, leaf='dark_oak', bloom='dark_oak', gable='dark_oak_planks', moss=0.4,
                         flowers=('fern', 'brown_mushroom', 'red_mushroom', 'large_fern', 'rose_bush'), pot='brown_mushroom', bed='purple', rug=('purple', 'black', 'gray'), swing=1.6),
    'pale_garden': style('pavilion', 'wheel', 'pale_oak', ('pale_oak',), ('calcite', 'diorite', 'calcite'), ('andesite', 'stone', 'tuff'), leaf='pale_oak', bloom='pale_oak', flowers=('closed_eyeblossom', 'short_grass'),
                         pot='closed_eyeblossom', bed='light_gray', rug=('white', 'light_gray', 'gray'), swing=0.4, moss=0, edge='stripped_pale_oak_wood', trim='dark_oak'),
    # north
    'taiga': style('cabin', 'rows', 'spruce', ('dark_oak', 'spruce', 'spruce', 'dark_oak'), ('spruce_planks',), MOSSY, **TAIGA, extras=('fire', 'wood', 'berries')),
    'old_growth_pine_taiga': style('gable', 'boxes', 'spruce', ('dark_oak', 'spruce', 'dark_oak'), ('stripped_spruce_wood', 'spruce_planks'), MOSSY, **TAIGA, extras=('fire', 'berries')),
    'old_growth_spruce_taiga': style('stilts', 'rows', 'spruce', ('spruce', 'dark_oak', 'spruce'), ('dark_oak_planks', 'spruce_planks'), MOSSY, **{**TAIGA, 'bed': 'brown', 'swing': 1.2}, extras=('wood', 'berries'), mirror=True),
    'snowy_taiga': style('cabin', 'glass', 'spruce', ('dark_oak', 'dark_oak', 'spruce'), ('spruce_planks',), COLD, **SNOW, extras=('fire', 'wood', 'berries'), mirror=True),
    'snowy_plains': style('aframe', 'glass', 'spruce', ('spruce', 'spruce', 'dark_oak'), ('spruce_planks',), COLD, **SNOW, extras=('fire', 'wood')),
    'ice_spikes': style('aframe', 'wheel', 'dark_oak', ('dark_oak', 'dark_oak', 'spruce'), ('packed_ice', 'calcite'), ('stone_bricks', 'andesite', 'packed_ice'), **{**SNOW, 'soil': 'snow_block', 'base': 'snow_block', 'flowers': (), 'bed': 'blue'},
                        extras=('fire',), mirror=True),
    'grove': style('gable', 'glass', 'spruce', ('dark_oak', 'spruce', 'dark_oak'), ('stone_bricks', 'andesite', 'spruce_planks'), COLD, **SNOW, extras=('wood',), mirror=True),
    # windswept
    'windswept_hills': style('cottage', 'rows', 'spruce', ('dark_oak', 'cobbled_deepslate', 'dark_oak'), FIELD, FIELD, gable='spruce_planks', leaf='spruce', bloom='oak', flowers=('short_grass', 'fern', 'azure_bluet'), swing=0.3, bed='gray',
                             rug=('gray', 'red')),
    'windswept_gravelly_hills': style('cabin', 'boxes', 'spruce', ('cobbled_deepslate', 'cobbled_deepslate', 'spruce'), ('stone',), FIELD, soil='coarse_dirt', leaf='spruce', bloom='spruce', flowers=('fern', 'short_grass'), bed='cyan',
                                      rug=('cyan', 'gray'), lane=('gravel', 'coarse_dirt', ('stone', 'andesite')), extras=('fire',)),
    'windswept_forest': style('aframe', 'boxes', 'oak', ('spruce', 'dark_oak', 'oak'), ('oak_planks',), FIELD, flowers=('fern', 'short_grass', 'poppy'), bed='red', rug=('red', 'brown'), extras=('wood', 'fire'), mirror=True),
    # hot
    'savanna': style('roundhut', 'rows', 'acacia', ('jungle', 'spruce', 'jungle'), ('packed_mud', 'mud_bricks', 'packed_mud'), CLAY, **SAVANNA, bed='orange', rug=('orange', 'brown')),
    'savanna_plateau': style('roundhut', 'boxes', 'acacia', ('spruce', 'spruce', 'acacia'), ('orange_terracotta', 'yellow_terracotta', 'orange_terracotta'), CLAY, **SAVANNA, bed='red', rug=('red', 'yellow'), mirror=True),
    'windswept_savanna': style('stilts', 'boxes', 'acacia', ('spruce', 'jungle', 'acacia'), ('mud_bricks', 'acacia_planks'), CLAY, **{**SAVANNA, 'floor': ('acacia_planks', 'jungle_planks'), 'swing': -1}, bed='yellow', rug=('yellow', 'orange')),
    'desert': style('adobe', 'wheel', 'jungle', ('jungle', 'jungle'), ('smooth_sandstone', 'cut_sandstone', 'smooth_sandstone'), SAND, **DESERT, fence='sandstone_wall', crops=(P, C, C, K), extras=('pots',)),
    'badlands': style('adobe', 'boxes', 'dark_oak', ('dark_oak', 'dark_oak'), ('terracotta', 'orange_terracotta', 'terracotta'), RED, **BADLANDS, fence='red_sandstone_wall', crops=(P, C, C, T), extras=('pots', 'fire'), mirror=True),
    'eroded_badlands': style('adobe', 'rows', 'acacia', ('acacia', 'acacia'), ('white_terracotta', 'yellow_terracotta', 'light_gray_terracotta'), RED, **BADLANDS, fence='red_sandstone_wall', crops=(C, K, C, P), extras=('pots',)),
    'wooded_badlands': style('cabin', 'wheel', 'dark_oak', ('spruce', 'dark_oak', 'dark_oak'), ('terracotta',), ('terracotta', 'red_sandstone', 'brown_terracotta'), kind='desert', soil='coarse_dirt', logs='oak', steps='red_sandstone_stairs',
                             flowers=('dead_bush', 'short_grass', f'{NS}:wild_poppy'), lane=('packed_mud', 'coarse_dirt', ('red_sandstone', 'terracotta')), bed='red', rug=('red', 'orange'), pot='dead_bush', bloom='oak', moss=0),
    # wet and green
    'jungle': style('stilts', 'wheel', 'jungle', ('spruce', 'spruce', 'spruce', 'dark_oak'), ('jungle_planks', 'mud_bricks', 'jungle_planks'), MOSSY, **JUNGLE, bed='lime', extras=('wood',)),
    'sparse_jungle': style('roundhut', 'glass', 'jungle', ('spruce', 'jungle', 'spruce'), ('packed_mud', 'jungle_planks', 'mud_bricks'), MOSSY, **JUNGLE, swing=1.0, floor=('jungle_planks',), extras=('fire',)),
    'bamboo_jungle': style('pavilion', 'rows', 'bamboo', ('bamboo_mosaic', 'bamboo'), ('bamboo_planks', 'bamboo_mosaic', 'bamboo_planks'), MOSSY, **{**JUNGLE, 'moss': 0.1}, swing=1.6, trim='jungle', bed='green', extras=(), mirror=True),
    'swamp': style('stilts', 'glass', 'oak', ('spruce', 'dark_oak', 'spruce'), ('oak_planks', 'mossy_cobblestone', 'oak_planks'), MOSSY, kind='swamp', flowers=('blue_orchid', 'fern', 'short_grass', 'brown_mushroom'), pot='blue_orchid', bed='cyan',
                   rug=('cyan', 'green'), swing=-1, moss=0.45, lane=('packed_mud', 'gravel', ('mossy_cobblestone', 'cobblestone')), mirror=True),
    'mangrove_swamp': style('stilts', 'boxes', 'mangrove', ('spruce', 'spruce', 'mangrove'), ('mud_bricks', 'mangrove_planks', 'mud_bricks'), ('mud_bricks', 'packed_mud', 'mossy_cobblestone'), kind='swamp', leaf='mangrove', bloom='mangrove',
                            flowers=('blue_orchid', 'fern', 'short_grass'), pot='mangrove_propagule', bed='red', rug=('red', 'brown'), swing=0.6, moss=0.35, steps='mud_brick_stairs', lane=('packed_mud', 'gravel', ('mud_bricks', 'mossy_cobblestone'))),
    'mushroom_fields': style('mushroom', 'wheel', 'spruce', ('spruce', 'dark_oak'), ('mushroom_stem',), MOSSY, soil='mycelium', base='mycelium', leaf='oak', bloom='oak', green=False, flowers=('red_mushroom', 'brown_mushroom'),
                             pot='red_mushroom', bed='red', rug=('red', 'white'), extras=('fire',)),
}
HOUSES = {f.__name__: f for f in (cottage, gable, cabin, aframe, adobe, roundhut, stilts, pavilion, mushroom)}
GARDENS = {f.__name__: f for f in (wheel, rows, glass, boxes)}


# ---------------------------------------------------------------- putting it together
def extras(t, p, way, seed):
    def free(x, z):
        return t.get(x, 1, z) is None and (x, z) not in way
    if 'fire' in p['extras']:
        cells = {c for c in blob(3, 18, 2.4, 2.2, seed, 0.1) if c[0] >= 0 and c not in way}
        for x, z in cells:
            t.set(x, 0, z, p['lane'][1])
        t.set(3, 1, 18, FIRE)
        for x, z, axis in ((2, 16, 'x'), (3, 16, 'x'), (5, 18, 'z'), (5, 19, 'z')):
            if (x, z) not in way:
                t.set(x, 0, z, p['lane'][1])
                t.set(x, 1, z, log(logs(p['wood'], True), axis))
    if 'wood' in p['extras']:
        for x, y, z in ((1, 1, 13), (2, 1, 13), (3, 1, 13), (1, 2, 13), (2, 2, 13)):
            if free(x, z) or y == 2:
                t.set(x, y, z, log(logs(p['logs']), 'z'))
    if 'bees' in p['extras'] and free(2, 15):
        t.set(2, 0, 15, 'grass_block')
        t.set(2, 1, 15, S('beehive', facing='south', honey_level=0))
    if 'hay' in p['extras']:
        for x, y, z, axis in ((13, 1, 15, 'y'), (14, 1, 15, 'x'), (13, 2, 15, 'z')):
            if (x, z) not in way:
                t.set(x, y, z, S('hay_block', axis=axis))
    if 'pots' in p['extras']:
        for x, z in ((13, 15), (14, 15), (4, 13)):
            if free(x, z):
                t.set(x, 0, z, p['base'])
                t.set(x, 1, z, S('decorated_pot', cracked=False, facing='south', waterlogged=False))
    if 'berries' in p['extras']:
        for x, z in ((13, 20), (14, 20), (13, 21), (1, 11), (2, 11)):
            if free(x, z):
                t.set(x, 0, z, 'podzol')
                t.set(x, 1, z, S('sweet_berry_bush', age=3))


def mirror(t):
    """left and right swapped"""
    swap = {'east': 'west', 'west': 'east'}
    def state(s):
        if '[' not in s:
            return s
        name, props = s[:-1].split('[', 1)
        props = dict(q.split('=') for q in props.split(','))
        out = {swap.get(k, k): swap.get(v, v) for k, v in props.items()}
        if name == f'{NS}:power_cable' and out['facing'] not in ('west', 'east'):       # arms c and d are west and east
            out['arm_c'], out['arm_d'] = out['arm_d'], out['arm_c']
        if 'hinge' in out:
            out['hinge'] = 'right' if out['hinge'] == 'left' else 'left'
        return S(name, **out)
    t.blocks = {(W - 1 - x, y, z): (state(s), data) for (x, y, z), (s, data) in t.blocks.items()}
    for e in t.entities:
        e['pos'][0] = W - e['pos'][0]
        e['blockPos'][0] = W - 1 - e['blockPos'][0]


def home(biome, seed):
    p, t = BIOMES[biome], Template()
    (sx, sz), high, bed_side = HOUSES[p['house']](t, p, seed)
    way = trail(((sx, D - 1), (sx - 1, D - 4), (sx, sz)), 2.6, seed) | trail(((sx, 18), (13, 17), (17, 14), (21, 12)) if p['garden'] != 'glass' else ((sx, 18), (13, 17), (18, 15), (19, 10)), 2.2, seed + 1)
    way = {(x, z) for x, z in way if 0 <= z < D and (z >= sz or x > 15) and t.get(x, 1, z) is None}
    lane(t, way, p, seed)
    garden = GARDENS[p['garden']](t, p, way, seed)
    extras(t, p, way, seed)
    for x, z in ((11, 15), (sx - 3, 20)):
        if t.get(x, 1, z) is None and (x, z) not in way:
            lamp(t, x, z, p['wood'])
    if p['flowers']:
        flowers(t, garden, p, seed + 2, 0.75)
        flowers(t, (blob(9, 18, 8, 4, seed) | rect(24, 3, 26, 6)) - way, p, seed + 3, 0.42)
    connect(t, sx, D - 1, 'south', f"path_{p['path']}", name=NAME)
    clear(t, high | way, 14)
    clear(t, garden | ring(garden), 8)
    villager(t, *bed_side, 'grower', kind=p['kind'])
    connect_fences(t)
    connect_walls(t)
    t.blocks = {(x, y, z): b for (x, y, z), b in t.blocks.items() if 0 <= x < W and 0 <= z < D}
    if p['mirror']:
        mirror(t)
    return t


def path(seed, lane_):
    """winds away over the land, gets narrower and ends somewhere"""
    rnd = random.Random(seed)
    length, mid = 22, 4
    bend = rnd.choice((-1, 1)) * 2.4
    points = ((0, mid), (6, mid + bend), (13, mid - bend * 0.4), (length - 2, mid + bend * 0.6))
    cells = trail(points[:3], 2.6, seed) | trail(points[1:], 1.8, seed + 1)
    cells = {(x, z) for x, z in cells if 0 <= x < length and 0 <= z <= 2 * mid and (x < 13 or rnd.random() < 1.3 - x / length)}
    t = Template()
    lane(t, cells, {'lane': lane_}, seed)
    x, z = next(c for c in sorted(ring(cells)) if c[0] == 8 and 0 <= c[1] <= 2 * mid)
    lamp(t, x, z, 'spruce')
    connect(t, 0, mid, 'west', name=NAME)
    connect_fences(t)
    return t


PATHS = {'earth': EARTH, 'sand': DESERT['lane'], 'red': BADLANDS['lane']}


# ---------------------------------------------------------------- data files (formats of 26.4.1)
def pieces():
    return {**{biome: home(biome, 100 + 10 * i) for i, biome in enumerate(BIOMES)}, **{f'path_{lane_}_{i}': path(91 + i, PATHS[lane_]) for lane_ in PATHS for i in (0, 1)}}


def loot():
    item = loot_item
    return {'type': 'minecraft:chest', 'random_sequence': f'{NS}:chests/{NAME}', 'pools': [
        {'rolls': {'type': 'minecraft:uniform', 'min': 4, 'max': 6}, 'entries': [
            item('dried_cannabis_bud', 1, 4, 10), item('cannabis_seeds', 1, 3, 10), item('tobacco_seeds', 1, 3, 6), item('fertilizer', 2, 5, 8),
            item('rolling_paper', 2, 6, 8), item('minecraft:bread', 1, 4, 8), item('minecraft:emerald', 1, 3, 6), item('minecraft:honey_bottle', 1, 2, 4)]},
        {'rolls': 1, 'entries': [item('joint', 1, 2, 3), item('lighter', 1, 1, 3), item('cigar', 1, 1, 2), item('grow_lamp', 1, 1, 1), {'type': 'minecraft:empty', 'weight': 3}]}]}


# two sets: a set can keep away from only one other one
SETS = {NAME: ('minecraft:villages', [b for b in BIOMES if 'jungle' not in b]), f'{NAME}_jungle': (f'{NS}:coca_plantation', [b for b in BIOMES if 'jungle' in b])}


def files():
    """{path below resources: JSON object or bytes}"""
    data = f'data/{NS}'
    out = {f'{data}/structure/{NAME}/{name}.nbt': nbt.dumps(t.root()) for name, t in pieces().items()}
    for lane_ in PATHS:
        out[f'{data}/worldgen/template_pool/{NAME}/path_{lane_}.json'] = pool({f'path_{lane_}_0': 1, f'path_{lane_}_1': 1}, NAME)
    out[f'{data}/loot_table/chests/{NAME}.json'] = loot()
    for biome in BIOMES:
        out[f'{data}/worldgen/template_pool/{NAME}/{biome}.json'] = pool({biome: 1}, NAME)
        out[f'{data}/worldgen/structure/{NAME}/{biome}.json'] = {
            'type': 'minecraft:jigsaw', 'biomes': f'minecraft:{biome}', 'max_distance_from_center': 80, 'project_start_to_heightmap': 'WORLD_SURFACE_WG',
            'size': 1, 'spawn_overrides': {}, 'start_height': {'absolute': 0}, 'start_pool': f'{NS}:{NAME}/{biome}', 'step': 'surface_structures',
            'terrain_adaptation': 'beard_thin', 'use_expansion_hack': False}
    out[f'{data}/tags/worldgen/structure/{NAME}.json'] = {'values': [f'{NS}:{NAME}/{biome}' for biome in BIOMES]}      # /locate structure #highcraft:grower_house
    for i, (name, (other, biomes)) in enumerate(SETS.items()):
        out[f'{data}/worldgen/structure_set/{name}.json'] = {
            'placement': {'type': 'minecraft:random_spread', 'salt': 264140027 + i, 'separation': 16, 'spacing': 44, 'exclusion_zone': {'chunk_count': 7, 'other_set': other}},
            'structures': [{'structure': f'{NS}:{NAME}/{biome}', 'weight': 1} for biome in biomes]}
    return out


if __name__ == '__main__':
    for name, t in pieces().items():
        plants = sum(state.startswith((f'{NS}:coca_bush', f'{NS}:tobacco_crop', f'{NS}:poppy_crop')) or f'{NS}:cannabis_crop' in state and 'half=lower' in state
                     for state, _ in t.blocks.values())
        print(f'{name}: {t.size()}, {len(t.blocks)} blocks, {plants} plants, from {[min(p[i] for p in t.blocks) for i in range(3)]}')
