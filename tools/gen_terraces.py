"""Poppy terraces in meadows and cherry groves (Fabric version only): jigsaw pieces with their worldgen files, loot and people.

Called by tools/port/convert_data.py like gen_plantation.py, whose shapes, roofs and jigsaws are used here (design rules: skill structures-264).

  green   (start, terrain matching)  the middle of the hamlet: trodden ground, bell, lamps, hay
  paths   (terrain matching)         four gravel ways, each with a building on the left, a field on the right and something at the end (WAYS)
  tower   (rigid)                    watchtower with the room of the headman (a dealer) and the chest on top
  shelter (rigid)                    open drying shelter with two racks and a grower
  spring  (rigid)                    basin of stone with running water
  fields  (rigid)                    three steps with dry stone walls, a channel on each and water that falls from step to step.
                                     `up` and `down` for the two sides of a slope, `level` where neither fits
  houses  (rigid)                    two houses of field stone with one or two growers and two beds

Where the land is too steep for a way, its building stands right at the green (fallback of the pool).
Nothing levels the land (terrain_adaptation none). A piece that hangs on a terrain matching one gets the height of the ground at its entrance, so every
door and every field can be reached; behind the entrance the piece digs into the slope or stands on walls of stone (footing()).
y = N is the ground block at the entrance, people stand at N + 1.
"""
import math
import random

import nbt
from gen_grower_house import connect_walls
from gen_plantation import (AIR, EMERALD, NS, SIDES, blob, connect, connect_fences, loot_item, no_magma, noise, offer, rack, rect, ring, roof, trail, villager)
from gen_structures import CHAIN, S, Template, door, hc, lantern, log, slab, stairs, trapdoor

NAME = 'poppy_terraces'
N = 10                                                                              # so deep reach the walls below the ground of a rigid piece
WATER, FALL = S('water', level=0), S('water', level=8)
BARREL = S('barrel', facing='up', open=False)
WALL = 'cobblestone_wall'


def stones(rnd, n, x, y, z):
    v = n(x + y * 0.8, z - y * 0.8) + rnd.uniform(-0.14, 0.14)
    return 'mossy_cobblestone' if v < 0.28 else 'cobblestone' if v < 0.55 else 'andesite' if v < 0.7 else 'stone' if v < 0.82 else 'tuff'


def footing(t, cells, seed, level=lambda x, z: N, high=9, soil='dirt'):
    """Every cell stands on something: earth, at the edge a dry stone wall. Above it the slope is dug away."""
    rnd, n = random.Random(seed), noise(seed + 1, 2.4)
    for x, z in sorted(cells):
        top = level(x, z)
        edge = any((x + dx, z + dz) not in cells for dx, dz in SIDES.values())
        for y in range(0, top + 1):
            if t.get(x, y, z) is None:
                t.set(x, y, z, stones(rnd, n, x, y, z) if edge else soil if y < top else 'grass_block')
        for y in range(top + 1, top + high + 1):
            if t.get(x, y, z) is None:
                t.set(x, y, z, AIR)


def way(t, cells, seed, y=0):
    """trodden: gravel, path and single stones"""
    rnd, n = random.Random(seed), noise(seed, 3.2)
    for x, z in sorted(cells):
        v = n(x, z) + rnd.uniform(-0.14, 0.14)
        t.set(x, y, z, 'dirt_path' if v < 0.5 else 'gravel' if v < 0.74 else 'cobblestone' if v < 0.86 else 'mossy_cobblestone')


def lamp(t, x, z, y=0):
    t.set(x, y, z, 'cobblestone')
    t.set(x, y + 1, z, WALL)
    t.set(x, y + 2, z, 'spruce_fence')
    t.set(x, y + 3, z, lantern(False))


def bed(t, x, y, z, facing, color):
    dx, dz = SIDES[facing]
    for part, k in (('head', 0), ('foot', -1)):
        t.set(x + k * dx, y, z + k * dz, S(f'{color}_bed', facing=facing, occupied=False, part=part), {'id': 'minecraft:bed'})


def leave(t, x, z, side, to):
    """Way on to a piece of that pool. Its name differs from the one of the ways in: else a path may be hung on by its side and there is no room for the rest."""
    connect(t, x, z, side, to, name=NAME)
    t.blocks[(x, 0, z)][1]['name'] = f'{NS}:way_out'


def finish(t):
    no_magma(t)
    connect_fences(t)
    connect_walls(t)
    return t


# ---------------------------------------------------------------- green and paths (they follow the ground)
GREEN = 17


def green():
    t, mid, rnd = Template(), GREEN // 2, random.Random(3)
    cells = blob(mid, mid, 5.0, 4.6, 4, 0.18)
    for i, points in enumerate((((0, mid), (3, mid - 1), (mid, mid)), ((GREEN - 1, mid), (13, mid + 1), (mid, mid)), ((mid, 0), (mid + 1, 3), (mid, mid)), ((mid, GREEN - 1), (mid - 1, 13), (mid, mid)))):
        cells |= trail(points, 2.8, 5 + i)
    cells = {(x, z) for x, z in cells if 0 <= x < GREEN and 0 <= z < GREEN}
    way(t, cells, 6)
    t.set(mid, 0, mid, 'cobblestone')
    t.set(mid, 1, mid, 'mossy_stone_bricks')
    t.set(mid, 2, mid, S('bell', attachment='floor', facing='north', powered=False))
    for x, z in ((3, 3), (13, 13)):
        lamp(t, x, z)
    for x, y, z, b in ((13, 1, 3, S('hay_block', axis='y')), (14, 1, 3, S('hay_block', axis='x')), (13, 1, 2, S('hay_block', axis='z')), (13, 2, 3, S('hay_block', axis='y')),
                       (3, 1, 13, S('composter', level=6)), (2, 1, 12, 'mossy_cobblestone'), (3, 1, 14, slab('mossy_cobblestone_slab'))):
        t.set(x, y, z, b)
    for x, z in sorted(ring(cells)):                                                # flowers along the ways
        if 0 <= x < GREEN and 0 <= z < GREEN and t.get(x, 1, z) is None and t.get(x, 0, z) is None and rnd.random() < 0.3:
            t.set(x, 1, z, rnd.choice(('poppy', 'poppy', 'oxeye_daisy', 'fern', 'short_grass')))
    for x, z, side, to in ((mid, 0, 'north', 'way_tower'), (GREEN - 1, mid, 'east', 'way_shelter'), (0, mid, 'west', 'way_houses'), (mid, GREEN - 1, 'south', 'way_houses')):
        leave(t, x, z, side, to)
    return finish(t)


HOUSE_AT, FIELD_AT, LONG, MID = 9, 20, 29, 4
WAYS = {'tower': ('tower', 'spring'), 'shelter': ('shelter', 'fields'), 'houses': ('houses', 'fields')}       # what stands on the left and at the end


def path(seed, left, end):
    """building on the left, field on the right; the four of them form a pinwheel, HOUSE_AT and FIELD_AT keep the boxes apart (see gen_plantation.path)"""
    rnd, t = random.Random(seed), Template()
    bend = rnd.choice((-1, 1)) * 2.0
    cells = trail(((0, MID), (6, MID + bend), (14, MID), (21, MID - bend), (LONG - 1, MID)), 2.8, seed)
    cells |= trail(((HOUSE_AT, 0), (HOUSE_AT, MID)), 2.4, seed + 1) | trail(((FIELD_AT, MID), (FIELD_AT, 2 * MID)), 2.4, seed + 2)
    cells = {(x, z) for x, z in cells if 0 <= x < LONG and 0 <= z <= 2 * MID}
    way(t, cells, seed)
    lamps = []
    for x, z in sorted(ring(cells), key=lambda c: rnd.random()):
        if 0 <= z <= 2 * MID and 2 < x < LONG - 2 and all(abs(x - a) > 9 for a in lamps) and len(lamps) < 2:
            lamps.append(x)
            lamp(t, x, z)
        elif 0 <= z <= 2 * MID and 0 <= x < LONG and rnd.random() < 0.18:
            t.set(x, 1, z, rnd.choice(('poppy', 'oxeye_daisy', 'short_grass', 'fern')))
    connect(t, 0, MID, 'west', name=NAME)
    leave(t, LONG - 1, MID, 'east', end)
    leave(t, HOUSE_AT, 0, 'north', left)
    leave(t, FIELD_AT, 2 * MID, 'south', 'fields')
    return finish(t)


# ---------------------------------------------------------------- terraces
FIELD_W, FIELD_D = 17, 18


def field(kind, seed):
    """Three steps along the slope. The middle way climbs from step to step, on both sides grow poppies in curved rows along a channel."""
    rnd, t = random.Random(seed), Template()
    rise = {'up': 2, 'down': -2, 'level': 0}[kind]
    base = N if rise >= 0 else N + 4
    mid, amp, turn = FIELD_W // 2, rnd.uniform(0.9, 1.5), rnd.uniform(0, 6)
    curve = [round(amp * math.sin(z / 4.6 + turn)) for z in range(FIELD_W)]
    curve[mid] = curve[mid + 1] = curve[mid - 1]                                    # the steps of the way lie side by side
    def step(x, z):
        return max(0, min(2, (x - 2 - curve[z]) // 5))
    def level(x, z):
        return base + rise * step(x, z)
    margin = lambda x: 0 if 5 <= x <= 12 else 1 if 3 <= x <= 14 else 2 if x < 16 else 3
    cells = {(x, z) for x in range(1, FIELD_D) for z in range(FIELD_W) if margin(x) <= z < FIELD_W - margin(x) and x - curve[z] < FIELD_D - 1}
    lane = {(x, z) for x, z in cells if z in (mid, mid + 1)} | {(0, mid), (0, mid + 1)}
    cells |= lane
    footing(t, cells, seed, level, high=7)
    way(t, lane, seed + 2, 0)
    for x, z in lane:                                                               # way() wrote to y 0, lift it
        state = t.get(x, 0, z)
        t.set(x, 0, z, 'cobblestone')
        t.set(x, level(x, z) if x else base, z, state)
    edge = {c for c in cells if any((c[0] + dx, c[1] + dz) not in cells for dx, dz in SIDES.values())}
    for x, z in sorted(cells):
        y, s = level(x, z), step(x, z)
        inner = x - 2 - curve[z] - 5 * s                                            # 0 .. 4 across the step, towards the back
        near, far = (x - 1, z), (x + 1, z)
        if (x, z) in lane:
            lower = far if rise < 0 else near
            if rise and x > 0 and lower in cells and level(*lower) < y:             # one stair on the lower step
                t.set(lower[0], level(*lower) + 1, z, stairs('cobblestone_stairs', 'east' if rise > 0 else 'west'))
            continue
        brink = rise and any((c in cells and level(*c) < y) for c in ((x - 1, z), (x + 1, z), (x, z - 1), (x, z + 1)))
        if (x, z) in edge or brink:                                                 # coping: nobody falls down, nobody jumps onto the farmland
            for low in range(y - abs(rise), y + 1):
                t.set(x, low, z, stones(rnd, lambda a, b: rnd.random(), x, low, z))
            t.set(x, y + 1, z, WALL if rnd.random() < 0.65 else 'mossy_cobblestone_wall')
        elif inner == 2 or x < 2 + curve[z]:
            t.set(x, y, z, WATER if inner == 2 else 'grass_block')
            if inner != 2 and rnd.random() < 0.5:
                t.set(x, y + 1, z, rnd.choice(('poppy', 'short_grass', 'oxeye_daisy')))
        else:
            t.set(x, y, z, S('farmland', moisture=7))
            if rnd.random() < 0.94:
                t.set(x, y + 1, z, S(f'{NS}:poppy_crop', age=rnd.choices((5, 6, 7), (5, 4, 3))[0], fertilized=False))
    # the water falls from step to step
    if rise:
        z = mid + (5 if rnd.random() < 0.5 else -4)
        for s in (1, 2):
            hi, lo = (s, s - 1) if rise > 0 else (s - 1, s)
            xs = [x for x in range(FIELD_D) if (x, z) in cells and step(x, z) == hi and (x, z) not in edge]
            row = 2 + curve[z] + 5 * hi + 2
            brink = min(xs) if rise > 0 else max(xs)
            for x in range(min(row, brink), max(row, brink) + 1):
                t.set(x, level(x, z), z, WATER)
                t.set(x, level(x, z) + 1, z, AIR)
            below = brink + (-1 if rise > 0 else 1)
            for y in range(level(below, z) + 1, level(brink, z) + 1):
                t.set(below, y, z, FALL)
            row = 2 + curve[z] + 5 * lo + 2
            for x in range(min(row, below), max(row, below) + 1):
                t.set(x, level(x, z), z, WATER)
                if x != below:
                    t.set(x, level(x, z) + 1, z, AIR)
    # lamp and scarecrow
    x, z = 9 + curve[mid - 2], mid - 2
    for x, z, what in ((5, mid - 1, 'lamp'), (13, mid + 2, 'lamp'), (9, mid - 5, 'crow')):
        if (x, z) not in cells or t.get(x, level(x, z), z) == WATER or (x, z) in edge:
            continue
        y = level(x, z)
        if what == 'lamp':
            lamp(t, x, z, y)
        else:
            t.set(x, y, z, 'coarse_dirt')
            for dy, b in ((1, 'spruce_fence'), (2, S('hay_block', axis='y')), (3, S('carved_pumpkin', facing='west'))):
                t.set(x, y + dy, z, b)
    connect(t, 0, mid, 'west', name=NAME, final='cobblestone')
    lift(t, 0, mid, base)
    return finish(t)


def lift(t, x, z, y):
    """connect() works on y 0, here the ground lies higher"""
    t.set(x, y, z, *t.blocks[(x, 0, z)])
    t.set(x, 0, z, 'cobblestone')


# ---------------------------------------------------------------- buildings
def walls(t, room, high, seed, doorway, windows, stone_up=9, beam='spruce', y0=N):
    """field stone with corner stones of brick, a band of beams on top; windows are one high with shutters.
    No sills of closed trapdoors: villagers take them for a way and walk against them for days."""
    rnd, n = random.Random(seed), noise(seed, 2.2)
    shell = {c for c in room if any((c[0] + dx, c[1] + dz) not in room for dx, dz in SIDES.values())}
    for x, z in room:
        t.set(x, y0, z, 'spruce_planks' if (x, z) not in shell else 'cobblestone')
        for y in range(1, high + 1):
            t.set(x, y0 + y, z, AIR)
    for x, z in sorted(shell):
        out = [s for s, (dx, dz) in SIDES.items() if (x + dx, z + dz) not in room]
        for y in range(1, high + 1):
            corner = len(out) > 1
            t.set(x, y0 + y, z, ('stone_bricks' if y % 2 else 'andesite') if corner else stones(rnd, n, x, y, z) if y <= stone_up else 'white_terracotta' if n(x, z + y) < 0.6 else 'calcite')
        if beam and out and len(out) == 1:
            t.set(x, y0 + high, z, log(f'stripped_{beam}_log', 'x' if out[0] in ('north', 'south') else 'z'))
    for x, z, side, y in windows:
        dx, dz = SIDES[side]
        t.set(x, y0 + y, z, 'glass')
        for k in (-1, 1):
            sx, sz = x + dx + k * abs(dz), z + dz + k * abs(dx)
            if t.get(sx, y0 + y, sz) in (None, AIR):
                t.set(sx, y0 + y, sz, trapdoor('spruce_trapdoor', side))
    if doorway:
        x, z = doorway
        t.set(x, y0 + 1, z, door('spruce_door', 'east', 'lower'))
        t.set(x, y0 + 2, z, door('spruce_door', 'east', 'upper'))
        t.set(x, y0 + 3, z, log(f'stripped_{beam or "spruce"}_log', 'z'))
    return shell


def chimney(t, x, z, top, seed):
    rnd, n = random.Random(seed), noise(seed, 2.0)
    for y in range(0, top + 1):
        t.set(x, y, z, stones(rnd, n, x, y, z))
    t.set(x, top + 1, z, S('campfire', facing='north', lit=True, signal_fire=False, waterlogged=False))


HOUSE_W, HOUSE_D = 15, 16


def yard(t, seed):
    """ground around a house"""
    mid = HOUSE_W // 2
    cells = {(x, z) for x, z in blob(8.3, mid, 7.2, 7.0, seed, 0.09) if 1 <= x < HOUSE_D and 0 <= z < HOUSE_W}
    lane = {(x, z) for x, z in trail(((0, mid), (4, mid), (6, mid)), 2.6, seed) if x >= 0}
    footing(t, cells | lane, seed, high=12)
    for x, z in lane:
        t.set(x, 0, z, 'cobblestone')
    way(t, lane, seed + 1, N)
    return cells, mid


def garden(t, cells, seed):
    rnd = random.Random(seed)
    edge = {c for c in cells if any((c[0] + dx, c[1] + dz) not in cells for dx, dz in SIDES.values())}
    for x, z in sorted(cells):
        if t.get(x, N, z) in ('minecraft:grass_block',) and t.get(x, N + 1, z) == AIR:
            if rnd.random() < 0.3:
                t.set(x, N + 1, z, rnd.choice(('poppy', 'short_grass', 'short_grass', 'fern', 'oxeye_daisy')))
        if (x, z) in edge and x > 3 and t.get(x, N + 1, z) in (AIR, 'minecraft:poppy', 'minecraft:short_grass', 'minecraft:fern', 'minecraft:oxeye_daisy') and rnd.random() < 0.8:
            t.set(x, N + 1, z, WALL if rnd.random() < 0.6 else 'mossy_cobblestone_wall')


def furnish(t, x0, x1, z0, z1, colors):
    """room between these inner cells: beds at the back, stove, table, shelf"""
    y = N + 1
    bed(t, x1, y, z0, 'east', colors[0])
    bed(t, x1, y, z1, 'east', colors[1])
    t.set(x1, y, (z0 + z1) // 2, BARREL)
    t.set(x1, y + 1, (z0 + z1) // 2, lantern(False))
    t.set(x0, y, z0, S('furnace', facing='south', lit=False))
    t.set(x0 + 1, y, z0, S('water_cauldron', level=2))
    t.set(x0, y, z1, 'bookshelf')
    t.set(x0, y + 1, z1, 'potted_poppy')
    for x in (x0 + 2, x0 + 3):
        for z in ((z0 + z1) // 2, (z0 + z1) // 2 + 1):
            t.set(x, y, z, 'red_carpet')


def house_a():
    """long house with a steep roof of slate, porch with the rack"""
    t, seed = Template(), 41
    cells, mid = yard(t, seed)
    room = rect(6, 3, 13, 11)
    walls(t, room, 4, seed, (6, mid), ((6, 4, 'west', 2), (6, 10, 'west', 2), (9, 3, 'north', 2), (12, 3, 'north', 2), (9, 11, 'south', 2), (13, 6, 'east', 2), (13, 8, 'east', 2)))
    heights = {}
    for x, z in rect(4, 1, 14, 13):
        e = 6.4 - abs(z - 7)
        heights[(x, z)] = N + 4.0 + 0.62 * e + 0.05 * e * e
    roof(t, heights, seed, moss=0.1, wood=('cobbled_deepslate', 'cobbled_deepslate', 'dark_oak', 'cobbled_deepslate'), trim='spruce')
    for x in (6, 13):                                                               # gables
        for z in range(3, 12):
            y = N + 5
            while y < heights[(x, z)] and t.get(x, y, z) in (None, AIR):
                t.set(x, y, z, 'spruce_planks' if z != 7 or y != N + 6 else 'glass')
                y += 1
    for z in (2, 12):
        for y in range(N + 1, N + 5):
            if t.get(4, y, z) in (None, AIR):
                t.set(4, y, z, log('stripped_spruce_log'))
        t.set(4, N, z, 'cobblestone')
    chimney(t, 14, 7, N + 11, seed + 3)
    furnish(t, 7, 12, 4, 10, ('red', 'white'))
    rack(t, 5, N + 1, 10, 'west', 'north', ('raw_opium', 'raw_opium'))
    t.set(5, N + 1, 4, S('hay_block', axis='x'))
    t.set(5, N + 1, 3, S('composter', level=4))
    t.set(5, N + 4, 7, lantern())
    garden(t, cells, seed + 5)
    villager(t, 9, N + 1, 7, 'grower', PICKER, 'plains')
    connect(t, 0, mid, 'west', name=NAME, final='cobblestone')
    lift(t, 0, mid, N)
    return finish(t)


def house_b():
    """tall house with two flat roofs, one above the other; the lower one is where the pods dry"""
    t, seed = Template(), 51
    cells, mid = yard(t, seed)
    room, upper = rect(6, 3, 13, 11), rect(9, 3, 13, 11)
    walls(t, room, 4, seed, (6, mid), ((6, 4, 'west', 2), (6, 10, 'west', 2), (8, 3, 'north', 2), (11, 3, 'north', 2), (8, 11, 'south', 2), (13, 6, 'east', 2)), beam=None)
    walls(t, upper, 4, seed + 1, None, ((9, 5, 'west', 2), (9, 9, 'west', 2), (11, 3, 'north', 2), (11, 11, 'south', 2), (13, 7, 'east', 2)), stone_up=1, y0=N + 5)
    for cs, y in ((room - upper, N + 5), (upper, N + 10)):
        for x, z in cs:
            t.set(x, y, z, 'packed_mud' if (x * 3 + z) % 4 else 'mud_bricks')
    for cs, y in ((room, N + 5), (upper, N + 10)):                                  # eaves of slabs, beams stick out, parapet
        for x, z in ring(cs):
            if (x, z) not in room or y > N + 5:
                if y == N + 5 or (x, z) not in cs:
                    t.set(x, y, z, slab('spruce_slab', 'top'))
        for x, z in cs:
            if (y > N + 5 or (x, z) not in upper) and any((x + dx, z + dz) not in cs for dx, dz in SIDES.values()):
                t.set(x, y + 1, z, slab('cobblestone_slab') if (x + z) % 3 else 'cobblestone')
    for x, z in ((7, 5), (7, 6), (8, 9), (7, 9), (8, 8)):                            # the harvest on the lower roof
        t.set(x, N + 6, z, 'red_carpet' if (x + z) % 2 else 'green_carpet')
    for z in (5, 9):
        t.set(5, N + 4, z, log('stripped_spruce_log', 'x'))
    chimney(t, 14, 9, N + 11, seed + 3)
    furnish(t, 7, 12, 4, 10, ('yellow', 'red'))
    rack(t, 5, N + 1, 10, 'west', 'north', ('raw_opium', 'raw_opium', 'raw_opium'))
    for x in range(3, 6):                                                           # vine arbour over the door
        for z in (5, 9):
            if x == 3:
                for y in range(N + 1, N + 4):
                    t.set(x, y, z, 'spruce_fence')
        for z in range(5, 10):
            t.set(x, N + 4, z, S('spruce_leaves', distance=1, persistent=True, waterlogged=False) if (x + z) % 3 else 'spruce_fence')
    t.set(5, N + 3, 7, lantern())
    rack(t, 5, N + 1, 4, 'west', 'south', ('raw_opium', 'raw_opium'))
    garden(t, cells, seed + 5)
    villager(t, 9, N + 1, 7, 'grower', SOWER, 'plains')
    villager(t, 8, N + 1, 8, 'grower', PICKER, 'plains')
    connect(t, 0, mid, 'west', name=NAME, final='cobblestone')
    lift(t, 0, mid, N)
    return finish(t)


SIDE = 11                                                                           # the small pieces


def plot(t, seed, rx=5.2, rz=5.2, side=SIDE):
    mid = side // 2
    cells = {(x, z) for x, z in blob(mid + 0.4, mid, rx, rz, seed, 0.06) if 1 <= x < side and 0 <= z < side} | {(0, mid), (1, mid), (0, mid + 1), (1, mid + 1)}
    footing(t, cells, seed, high=8)
    return cells, mid


def tower():
    """round watchtower; below the room of the headman, a ladder leads up to the platform with chest and fire basket. There is room to walk
    all the way round: else the headman stands behind the tower and does not find his door."""
    t, seed, top, side_ = Template(), 61, N + 15, 13
    cells, mid = plot(t, seed, 6.0, 6.0, side_)
    rnd, n, cx, cz = random.Random(seed), noise(seed, 2.4), 7, mid
    disc = lambda r: {(x, z) for x in range(side_) for z in range(side_) if math.hypot(x - cx, z - cz) <= r}
    inner = disc(2.3)
    for y in range(0, top):
        for x, z in disc(3.4):
            if (x, z) in inner and y > N:
                t.set(x, y, z, AIR)
            else:
                t.set(x, y, z, stones(rnd, n, x, y, z))
    for y in (N, N + 7, top):                                                       # floors
        for x, z in inner:
            t.set(x, y, z, 'spruce_planks')
    for x, z in disc(4.4):                                                          # platform on corbels
        if (x, z) not in inner:
            t.set(x, top, z, 'stone_bricks' if (x + z) % 3 else 'cracked_stone_bricks')
        if (x, z) not in disc(3.4):
            side = max(SIDES, key=lambda s: (cx - x) * SIDES[s][0] + (cz - z) * SIDES[s][1])
            t.set(x, top - 1, z, stairs('stone_brick_stairs', side, 'top'))
            t.set(x, top + 1, z, 'stone_bricks' if (x * 2 + z) % 3 == 0 else slab('stone_brick_slab') if (x * 2 + z) % 3 == 1 else 'stone_brick_wall')
    heights = {(x, z): top + 4.6 + 0.9 * (4.7 - math.hypot(x - cx, z - cz)) for x, z in {(x, z) for x in range(side_) for z in range(side_) if math.hypot(x - cx, z - cz) <= 4.7}}
    roof(t, heights, seed, moss=0.05, wood=('cobbled_deepslate', 'dark_oak', 'cobbled_deepslate'), trim='spruce')
    for dx, dz in ((-3, 0), (3, 0), (0, -3), (0, 3)):
        y = top + 1
        while t.get(cx + dx, y, cz + dz) in (None, AIR) or t.get(cx + dx, y, cz + dz).endswith(('_wall', '_bricks')) or 'slab' in t.get(cx + dx, y, cz + dz) and y == top + 1:
            t.set(cx + dx, y, cz + dz, log('spruce_log'))
            y += 1
    for y in range(N + 1, top + 1):                                                 # ladder
        t.set(cx + 1, y, cz + 2, S('ladder', facing='north', waterlogged=False))
        t.set(cx + 1, y, cz + 3, stones(rnd, n, cx + 1, y, cz + 3))
    t.set(cx + 1, top + 1, cz + 3, slab('stone_brick_slab'))
    front = min(x for x, z in disc(3.4) if z == cz)
    for x in range(front, cx - 2):                                                  # way in through the thick foot
        for y in (N + 1, N + 2):
            t.set(x, y, cz, AIR)
        t.set(x, N, cz, 'cobblestone')
    t.set(cx - 3, N + 1, cz, door('spruce_door', 'east', 'lower'))
    t.set(cx - 3, N + 2, cz, door('spruce_door', 'east', 'upper'))
    for y, x, z in ((N + 4, cx, cz - 3), (N + 9, cx - 3, cz), (N + 12, cx, cz - 3), (N + 10, cx + 3, cz), (N + 4, cx + 3, cz)):
        t.set(x, y, z, 'glass')
    # room of the headman
    bed(t, cx + 1, N + 1, cz - 2, 'east', 'red')
    t.set(cx - 1, N + 1, cz + 2, hc('lab_counter', 'north'))
    t.set(cx - 1, N + 2, cz + 2, hc('precision_scale', 'north'))
    t.set(cx - 1, N + 1, cz + 1, slab('spruce_slab'))
    t.set(cx + 2, N + 1, cz, BARREL)
    t.set(cx + 2, N + 2, cz, 'potted_poppy')
    t.set(cx, N + 6, cz, lantern())
    t.set(cx - 1, N + 8, cz - 1, BARREL)
    t.set(cx, N + 14, cz, lantern())
    t.set(cx - 1, top + 1, cz - 1, S('chest', facing='south', type='single', waterlogged=False), {'id': 'minecraft:chest', 'LootTable': f'{NS}:chests/{NAME}'})
    t.set(cx + 2, top + 1, cz - 1, 'cobblestone')
    t.set(cx + 2, top + 2, cz - 1, S('campfire', facing='north', lit=True, signal_fire=False, waterlogged=False))
    villager(t, cx, N + 1, cz, 'dealer', HEADMAN, 'plains')
    connect(t, 0, mid, 'west', name=NAME, final='cobblestone')
    lift(t, 0, mid, N)
    return finish(t)


def shelter():
    """drying shelter on pillars of stone, open on all sides: behind a wall the grower stands beside his rack and does not find the way in"""
    t, seed = Template(), 71
    cells, mid = plot(t, seed, 5.4, 5.4)
    rnd, n = random.Random(seed), noise(seed, 2.4)
    floor = rect(2, 1, 9, 9)
    for x, z in floor:
        for y in range(0, N + 1):
            t.set(x, y, z, stones(rnd, n, x, y, z) if y < N else 'andesite' if n(x, z) < 0.4 else 'cobblestone' if n(x, z) < 0.7 else 'packed_mud')
        for y in range(N + 1, N + 5):
            t.set(x, y, z, AIR)
    for x, z in ((2, 1), (2, 9), (5, 1), (5, 9), (9, 1), (9, 9)):
        for y in range(N + 1, N + 5):
            t.set(x, y, z, stones(rnd, n, x, y, z) if y < N + 3 else log('spruce_log'))
    heights = {}
    for x, z in rect(1, 0, 10, 10):
        e = 5.4 - abs(z - 5)
        heights[(x, z)] = N + 4.6 + 0.55 * e + 0.05 * e * e
    roof(t, heights, seed, moss=0.12, wood=('spruce', 'dark_oak', 'cobbled_deepslate', 'spruce'), trim='dark_oak')
    for x in (2, 9):
        for z in range(2, 9):
            t.set(x, N + 5, z, log('stripped_spruce_log', 'z')) if t.get(x, N + 5, z) in (None, AIR) else None
    rack(t, 7, N + 1, 7, 'west', 'east', ('raw_opium', 'opium', 'raw_opium'))
    rack(t, 7, N + 1, 3, 'west', 'east', ('raw_opium', 'raw_opium'))
    for x, y, z, b in ((8, 1, 5, S('hay_block', axis='z')), (8, 2, 5, S('hay_block', axis='x')), (3, 1, 2, S('composter', level=7)), (3, 1, 8, BARREL), (4, 1, 8, BARREL),
                       (4, 2, 8, lantern(False))):
        t.set(x, N + y, z, b)
    t.set(5, N + 5, 5, CHAIN)
    y = N + 6
    while t.get(5, y, 5) in (None, AIR):
        t.set(5, y, 5, CHAIN)
        y += 1
    t.set(5, N + 4, 5, lantern())
    villager(t, 5, N + 1, 5, 'grower', DRYER, 'plains')
    connect(t, 0, mid, 'west', name=NAME, final='cobblestone')
    lift(t, 0, mid, N)
    return finish(t)


def spring():
    """water runs out of an old wall into a basin"""
    t, seed = Template(), 81
    cells, mid = plot(t, seed)
    rnd, n = random.Random(seed), noise(seed, 2.4)
    basin = rect(4, 3, 7, 7)
    for x, z in rect(3, 2, 8, 8):
        for y in range(0, N + 1):
            t.set(x, y, z, stones(rnd, n, x, y, z))
        if (x, z) in basin:
            t.set(x, N, z, WATER)
        else:
            t.set(x, N + 1, z, slab('cobblestone_slab') if x < 8 and (x + z) % 4 else 'mossy_cobblestone')
    for z in range(2, 9):
        for y in range(N + 1, N + 3 + (3 <= z <= 7) + (z == 5)):
            t.set(8, y, z, stones(rnd, n, 8, y, z))
    t.set(8, N + 3, 5, WATER)
    for x, y in ((9, N + 3), (8, N + 4), (8, N + 2)):
        t.set(x, y, 5, 'mossy_stone_bricks')
    for y in (N + 1, N + 2, N + 3):
        t.set(7, y, 5, FALL)
    for x, z in ((4, 3), (6, 7)):
        t.set(x, N + 1, z, 'lily_pad')
    for x, z in ((2, 1), (2, 9)):
        if (x, z) in cells:
            lamp(t, x, z, N)
    for x, z in sorted(cells):
        if t.get(x, N, z) == 'minecraft:grass_block' and t.get(x, N + 1, z) == AIR and rnd.random() < 0.4:
            t.set(x, N + 1, z, rnd.choice(('fern', 'poppy', 'short_grass', 'moss_carpet')))
    connect(t, 0, mid, 'west', name=NAME, final='cobblestone')
    lift(t, 0, mid, N)
    return finish(t)


# First offers of the people; prices above what grower and dealer pay for the same goods
PICKER = [offer(('minecraft:bread', 6), (EMERALD, 1), 16, 2), offer((EMERALD, 2), ('poppy_pod', 4), 16, 2)]
SOWER = [offer(('minecraft:bone_meal', 24), (EMERALD, 1), 16, 2), offer((EMERALD, 5), ('poppy_seeds', 2), 12, 2)]
DRYER = [offer((EMERALD, 7), ('raw_opium', 1), 8, 4), offer((EMERALD, 1), ('fertilizer', 4), 16, 1)]
HEADMAN = [offer(('opium', 1), (EMERALD, 6), 10, 5), offer((EMERALD, 5), ('scoring_knife', 1), 4, 4), offer((EMERALD, 10), ('opium', 1), 6, 8, quality=3)]


# ---------------------------------------------------------------- data files (formats of 26.4.1)
def pieces():
    return {'green': green(), **{f'path_{name}_{i}': path(21 + i, *to) for name, to in WAYS.items() for i in (0, 1)}, 'up_a': field('up', 31), 'up_b': field('up', 32), 'down_a': field('down', 33), 'down_b': field('down', 34),
            'level': field('level', 35), 'house_a': house_a(), 'house_b': house_b(), 'tower': tower(), 'shelter': shelter(), 'spring': spring()}


def corners(low, high, least, most):
    """`depth` x 128 is the height of the land above the bottom of the box, roughly"""
    return {'density_function': 'minecraft:overworld/depth', 'acceptable_density': {'min_inclusive': low / 128, 'max_inclusive': high / 128}, 'corners': 'bottom', 'padding': 0,
            'required_corners': {'min_inclusive': least, 'max_inclusive': most}}


# On a slope two corners of a field lie higher or lower than its entrance
FITS = {'up': [corners(N + 1.5, N + 11, 2, 3)], 'down': [corners(N + 4 - 11, N + 4 - 1.5, 2, 3)], 'level': [corners(1, N + 9, 4, 4)], 'house': [corners(-3, N + 16, 3, 4)],
        'path': [corners(-12, 12, 4, 4)], 'green': [corners(-7, 7, 4, 4)]}


def pool(weights, fallback='minecraft:empty'):
    out = []
    for piece, weight in weights.items():
        kind = piece.split('_')[0]
        element = {'element_type': 'minecraft:single_pool_element', 'location': f'{NS}:{NAME}/{piece}', 'processors': 'minecraft:empty',
                   'projection': 'terrain_matching' if kind in ('green', 'path') else 'rigid'}
        if kind in FITS:
            element['corner_constraint'] = FITS[kind]
        out.append({'weight': weight, 'element': element})
    return {'fallback': fallback, 'elements': out}


def loot():
    item, count = loot_item, lambda lo, hi: {'type': 'minecraft:uniform', 'min': lo, 'max': hi}
    return {'type': 'minecraft:chest', 'random_sequence': f'{NS}:chests/{NAME}', 'pools': [
        {'rolls': 1, 'entries': [item('raw_opium', 3, 7, 1)]},
        {'rolls': count(4, 7), 'entries': [
            item('poppy_pod', 2, 8, 10), item('poppy_seeds', 1, 4, 8), item('opium', 1, 2, 5), item('fertilizer', 2, 6, 6), item('minecraft:bread', 1, 4, 6), item('minecraft:emerald', 2, 6, 7),
            item('scoring_knife', 1, 1, 3), item('minecraft:arrow', 4, 12, 5)]},
        {'rolls': 1, 'entries': [item('morphine', 1, 1, 1), item('smoking_pipe', 1, 1, 2), {'type': 'minecraft:empty', 'weight': 3}]}]}


def files():
    """{path below resources: JSON object or bytes}"""
    data = f'data/{NS}'
    out = {f'{data}/structure/{NAME}/{name}.nbt': nbt.dumps(t.root()) for name, t in pieces().items()}
    pools = {'start': pool({'green': 1}), **{f'way_{name}': pool({f'path_{name}_0': 1, f'path_{name}_1': 1}, f'{NS}:{NAME}/{to[0]}') for name, to in WAYS.items()}, 'fields': pool({'up_a': 1, 'up_b': 1, 'down_a': 1, 'down_b': 1}, f'{NS}:{NAME}/level'),
             'level': pool({'level': 1}), 'houses': pool({'house_a': 1, 'house_b': 1}), 'tower': pool({'tower': 1}), 'shelter': pool({'shelter': 1}), 'spring': pool({'spring': 1})}
    out.update({f'{data}/worldgen/template_pool/{NAME}/{name}.json': p for name, p in pools.items()})
    out.update({
        f'{data}/loot_table/chests/{NAME}.json': loot(),
        f'{data}/tags/worldgen/biome/has_structure/{NAME}.json': {'values': ['minecraft:meadow', 'minecraft:cherry_grove']},
        f'{data}/worldgen/structure/{NAME}.json': {
            'type': 'minecraft:jigsaw', 'biomes': f'#{NS}:has_structure/{NAME}', 'max_distance_from_center': 80, 'project_start_to_heightmap': 'WORLD_SURFACE_WG',
            'size': 3, 'spawn_overrides': {}, 'start_height': {'absolute': 0}, 'start_pool': f'{NS}:{NAME}/start', 'step': 'surface_structures',
            'terrain_adaptation': 'none', 'use_expansion_hack': False},
        f'{data}/worldgen/structure_set/{NAME}.json': {
            'placement': {'type': 'minecraft:random_spread', 'salt': 264140032, 'separation': 8, 'spacing': 24, 'exclusion_zone': {'chunk_count': 8, 'other_set': 'minecraft:villages'}},
            'structures': [{'structure': f'{NS}:{NAME}', 'weight': 1}]},
    })
    return out


if __name__ == '__main__':
    for name, t in pieces().items():
        plants = sum('poppy_crop' in s for s, _ in t.blocks.values())
        print(f'{name}: {t.size()}, {len(t.blocks)} blocks, {plants} poppies, from {[min(p[i] for p in t.blocks) for i in range(3)]}')
