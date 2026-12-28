"""Cartel villa in the savanna and the sparse jungle (Fabric version only): jigsaw pieces with their worldgen files, loot and guards.

Called by tools/port/convert_data.py like gen_plantation.py, whose shapes, roofs and jigsaws are used here (design rules: skill structures-264).

  villa   (start, rigid)  white hacienda with a tower, wings of different heights, arcade, pool, court with a golden hippo, helicopter, wall with a gate
  cellar  (rigid)         hangs below the villa: the lab, whose window looks into the pool, the vault and a hidden tunnel from there to the outside.
                          It also holds the water of the pool
  drive   (terrain matching)  the way to the gate

Both rigid pieces use the same x and z. y 0 of the villa is the ground; the floors lie one higher, people in the house stand at y 2 and y 7.
Heights in the cellar are written as seen from the villa (-8 .. -1), `Below` moves them. The land is levelled at the ground of the start
piece also for the cellar: a rigid child gets the ground level of its parent.
"""
import math
import random

import nbt
from gen_grower_house import connect_walls
from gen_plantation import AIR, NS, OPPOSITE, SIDES, blob, clear, connect, connect_fences, level_ground, loot_item, noise, rect, ring, roof, trail
from gen_structures import S, Template, door, hc, lantern, log, pane, slab, stairs, trapdoor

NAME = 'cartel_villa'
W, D = 48, 48
DEEP = 8                                                                            # layers of the cellar
CX, CZ = 22, 38                                                                     # fountain in the court
GATE = 31                                                                           # x of the gate in the south wall
MAIN, WEST, EAST, TOWER = (13, 17, 31, 26), (6, 22, 14, 35), (30, 7, 38, 17), (30, 17, 35, 22)      # x0, z0, x1, z1 of the walls
TOP = 15                                                                            # floor of the belvedere
WATER = S('water', level=0)
PETALS = S('cherry_leaves', distance=1, persistent=True, waterlogged=False)         # bougainvillea
PALM = S('jungle_leaves', distance=1, persistent=True, waterlogged=False)
TILES = ('waxed_cut_copper', 'waxed_cut_copper', 'acacia', 'waxed_cut_copper')
BARREL = S('barrel', facing='up', open=False)
_white = noise(5, 3.0)


def white(x, y, z):
    v = _white(x + z * 0.8, y * 1.4)
    return 'quartz_bricks' if v > 0.8 else 'smooth_quartz'


class Below:
    """the cellar, written in the heights of the villa"""
    def __init__(self, t):
        self.t = t

    def set(self, x, y, z, state, data=None):
        self.t.set(x, y + DEEP, z, state, data)

    def get(self, x, y, z):
        return self.t.get(x, y + DEEP, z)


# ---------------------------------------------------------------- walls and openings
def edge(x0, z0, x1, z1):
    return {(x, z) for x, z in rect(x0, z0, x1, z1) if x in (x0, x1) or z in (z0, z1)}


def box(t, area, y0, y1, floor, ceiling=None):
    """white walls on a plinth, corners of brick, air inside"""
    x0, z0, x1, z1 = area
    for x, z in rect(*area):
        wall, corner = (x, z) in edge(*area), x in (x0, x1) and z in (z0, z1)
        t.set(x, 0, z, 'polished_granite' if wall else 'stone')
        for y in range(y0, y1 + 1):
            t.set(x, y, z, ('quartz_bricks' if corner else white(x, y, z)) if wall else AIR)
        t.set(x, y0, z, 'polished_granite' if wall else floor)
        if ceiling and not wall:
            t.set(x, y1, z, ceiling)


def arch(t, cells, y0, y1, fill=AIR):
    """opening in a wall: the upper corners are rounded with stairs. fill: what stands in it"""
    axis = 'x' if cells[0][1] == cells[-1][1] else 'z'
    for i, (x, z) in enumerate(cells):
        for y in range(y0, y1 + 1):
            t.set(x, y, z, fill)
        if len(cells) > 1 and i in (0, len(cells) - 1):
            out = ('west', 'east') if axis == 'x' else ('north', 'south')
            t.set(x, y1, z, stairs('smooth_quartz_stairs', out[i > 0], 'top'))


def window(t, x, z, y0, y1, facing, shutters=True, bars=False):
    """one wide, with a sill and shutters"""
    dx, dz = SIDES[facing]
    axis = 'x' if dz else 'z'
    for y in range(y0, y1 + 1):
        t.set(x, y, z, pane('iron_bars' if bars else 'glass_pane', axis))
        for s in (-1, 1) if shutters else ():
            sx, sz = x + dx + (s if dz else 0), z + dz + (s if dx else 0)
            if t.get(sx, y, sz) in (None, AIR):
                t.set(sx, y, sz, trapdoor('dark_oak_trapdoor', facing))
    if t.get(x + dx, y0 - 1, z + dz) in (None, AIR):
        t.set(x + dx, y0 - 1, z + dz, stairs('brick_stairs', OPPOSITE[facing], 'top'))


def hip(area, eave, slope=0.5, over=1):
    """tiled roof that rises from all sides; the first step is higher, so that the top of the wall lies below it"""
    x0, z0, x1, z1 = area
    out = {}
    for x, z in rect(x0 - over, z0 - over, x1 + over, z1 + over):
        d = min(x - x0 + over, x1 + over - x, z - z0 + over, z1 + over - z)
        out[(x, z)] = eave + d * slope + (0.5 if d else 0)
    return out


def tiles(t, heights, seed):
    roof(t, heights, seed, moss=0, wood=TILES, trim='brick')


def bars(t, cells, y, name='iron_bars'):
    for x, z in cells:
        t.set(x, y, z, S(name, waterlogged=False, north=False, south=False, east=False, west=False))


def connect_bars(t):
    for (x, y, z), (state, _) in list(t.blocks.items()):
        name = state.split('[')[0]
        if name.endswith(('_bars', 'glass_pane')):
            def joins(dx, dz):
                other = (t.get(x + dx, y, z + dz) or AIR).split('[')[0]
                return other == name or other.endswith(('_bricks', '_concrete', 'calcite', 'smooth_quartz', '_pillar', '_planks', '_log'))
            t.set(x, y, z, S(name, waterlogged=False, **{side: joins(*d) for side, d in SIDES.items()}))


# ---------------------------------------------------------------- the house
def west_wing(t):
    """garage: two gates to the court"""
    x0, z0, x1, z1 = WEST
    box(t, WEST, 1, 6, 'smooth_stone', 'dark_oak_planks')
    tiles(t, hip(WEST, 6.5), 11)
    for x, z in edge(*WEST):
        t.set(x, 6, z, 'bricks')
    for a in (28, 32):
        arch(t, [(x1, z) for z in range(a, a + 3)], 1, 5)
        for z in range(a, a + 3):
            t.set(x1, 0, z, 'smooth_stone')
            t.set(x1 - 1, 5, z, trapdoor('iron_trapdoor', 'west', 'top', False))
    for x, z in rect(x0 + 1, z0 + 1, x1 - 1, z1 - 1):                               # cars stand at the level of the court
        t.set(x, 0, z, 'smooth_stone')
        t.set(x, 1, z, AIR)
    for z in (25, 29, 33):
        window(t, x0, z, 3, 4, 'west')
    for x in (9, 11):
        window(t, x, z1, 3, 4, 'south')
    car(t, 8, 31, 'gold_block', 'waxed_cut_copper')
    for x, y, z, b in ((7, 1, 24, BARREL), (7, 2, 24, BARREL), (8, 1, 24, f'{NS}:chemical_barrel'), (7, 1, 34, f'{NS}:gas_cylinder'), (10, 5, 26, lantern()), (10, 5, 31, lantern())):
        t.set(x, y, z, b)


def main_house(t):
    x0, z0, x1, z1 = MAIN
    box(t, MAIN, 1, 6, 'polished_calcite', 'dark_oak_planks')
    for x, z in rect(x0, z0, x1, z1):
        wall = (x, z) in edge(*MAIN)
        for y in range(7, 11):
            t.set(x, y, z, (white(x, y, z) if (x not in (x0, x1) or z not in (z0, z1)) else 'quartz_bricks') if wall else AIR)
    tiles(t, hip(MAIN, 10.5), 12)
    for x, z in rect(*MAIN):
        t.set(x, 10, z, 'bricks' if (x, z) in edge(*MAIN) else 'dark_oak_planks')
    for x in range(x0, x1 + 1):                                                     # a band below the upper floor
        for z, side in ((z0, 'north'), (z1, 'south')):
            t.set(x, 6, z, 'quartz_bricks')
    # front: windows beside the porch, balcony door above it
    for x in (16, 28):
        arch(t, [(x - 1, z1), (x, z1), (x + 1, z1)], 3, 5, pane('glass_pane', 'x'))
    for x in (15, 18, 26, 29):
        window(t, x, z1, 8, 9, 'south')
    arch(t, [(21, z1), (22, z1), (23, z1)], 7, 9)
    for z in (20,):
        window(t, x0, z, 3, 4, 'west')
        window(t, x0, z + 3, 8, 9, 'west')
        window(t, x0, z - 1, 8, 9, 'west')
    window(t, x1, 24, 3, 4, 'east')
    window(t, x1, 24, 8, 9, 'east')
    # back: open to the arcade and the balcony
    for a in (15, 19, 23):
        arch(t, [(x, z0) for x in range(a, a + 3)], 2, 5)
    for x in (16, 24):
        window(t, x, z0, 8, 9, 'north')
    arch(t, [(19, z0), (20, z0), (21, z0)], 7, 9)


def way_in(t, x, z, y, facing):
    """door in a wall between two rooms"""
    t.set(x, y, z, door('dark_oak_door', facing, 'lower'))
    t.set(x, y + 1, z, door('dark_oak_door', facing, 'upper'))


def sofas(t, y, cells, facing, color):
    """one sofa over the cells, from its left to its right end"""
    for i, (x, z) in enumerate(cells):
        t.set(x, y, z, S(f'{NS}:sofa', facing=facing, color=color, shape='left' if i == 0 else 'right' if i == len(cells) - 1 else 'middle'))


def carpet(t, y, cells, color, rim=None):
    for x, z in cells:
        outer = any((x + dx, z + dz) not in cells for dx, dz in SIDES.values())
        if t.get(x, y, z) in (None, AIR):
            t.set(x, y, z, f'{rim if rim and outer else color}_carpet')


def table(t, y, cells, wood='dark_oak'):
    for x, z in cells:
        t.set(x, y, z, slab(f'{wood}_slab', 'top'))


def chair(t, x, y, z, back):
    t.set(x, y, z, stairs('dark_oak_stairs', back))


def lamps(t, y, spots):
    """lantern on a chain below the ceiling"""
    for x, z in spots:
        t.set(x, y, z, S('chain', axis='y', waterlogged=False))
        t.set(x, y - 1, z, lantern())


SHELF = S('bookshelf')
POT = 'potted_fern'


def furnish(t):
    """salon with kitchen, club room in the east wing; upstairs gallery, bedroom and the office of the boss"""
    # ground floor: ways to garage and club room
    way_in(t, 13, 24, 2, 'west')
    t.set(12, 1, 24, stairs('polished_calcite_stairs', 'east'))
    way_in(t, 30, 15, 2, 'east')
    bars(t, {(21, 23), (21, 24), (21, 25)}, 2)
    # kitchen along the west wall
    for z, b in ((18, S('smoker', facing='east', lit=False)), (19, 'polished_andesite'), (20, S('water_cauldron', level=3)), (21, 'polished_andesite'), (22, BARREL)):
        t.set(14, 2, z, b)
    t.set(14, 3, 19, S('potted_red_tulip'))
    t.set(14, 3, 21, S('brewing_stand', has_bottle_0=True, has_bottle_1=False, has_bottle_2=True))
    table(t, 2, rect(17, 20, 20, 20))
    for x in (17, 20):
        chair(t, x, 2, 19, 'north')
        chair(t, x, 2, 21, 'south')
    t.set(18, 3, 20, S('candle', candles=3, lit=True, waterlogged=False))
    # salon: white sofas around a table, a screen on the wall of the tower
    sofas(t, 2, [(24, 20), (24, 21), (24, 22)], 'east', 'white')
    sofas(t, 2, [(26, 24), (27, 24)], 'north', 'white')
    t.set(26, 2, 21, hc('pallet_table', 'west'))
    carpet(t, 2, rect(25, 19, 28, 23), 'red', 'black')
    for z in (21, 22):
        for y in (3, 4):
            t.set(29, y, z, 'polished_blackstone')
        t.set(29, 2, z, 'dark_oak_planks')
    t.set(29, 2, 25, 'dark_oak_planks')
    t.set(29, 3, 25, POT)
    lamps(t, 5, ((19, 20), (26, 21), (15, 22)))
    # club room: pool table, bar, a sofa at the window
    for x, z in rect(33, 11, 35, 12):
        t.set(x, 2, z, 'green_wool')
    for x in (33, 35):
        for z, side in ((10, 'north'), (13, 'south')):
            t.set(x, 2, z, trapdoor('dark_oak_trapdoor', side))
    t.set(34, 2, 10, trapdoor('dark_oak_trapdoor', 'north'))
    t.set(34, 2, 13, trapdoor('dark_oak_trapdoor', 'south'))
    for z in (11, 12):
        t.set(32, 2, z, trapdoor('dark_oak_trapdoor', 'west'))
        t.set(36, 2, z, trapdoor('dark_oak_trapdoor', 'east'))
    for x in range(34, 38):
        t.set(x, 2, 16, BARREL if x % 2 else SHELF)
        t.set(x, 3, 16, S('brewing_stand', has_bottle_0=True, has_bottle_1=True, has_bottle_2=x % 2 == 0) if x in (34, 36) else hc('glassware_shelf', 'north'))
    sofas(t, 2, [(35, 8), (34, 8), (33, 8)], 'south', 'black')
    t.set(31, 2, 8, 'gold_block')
    t.set(31, 3, 8, S('decorated_pot', cracked=False, facing='south', waterlogged=False))
    t.set(37, 2, 8, POT)
    lamps(t, 5, ((34, 11), (33, 15)))
    # upstairs: walls between bedroom, gallery and office; the corridor to the tower runs along the north
    for z in range(18, 26):
        for y in (7, 8, 9):
            t.set(17, y, z, 'smooth_quartz')
    for x in range(25, 30):
        for y in (7, 8, 9):
            t.set(x, y, 20, 'smooth_quartz')
    for z in range(21, 26):
        for y in (7, 8, 9):
            t.set(25, y, z, 'smooth_quartz')
    way_in(t, 17, 20, 7, 'west')
    way_in(t, 25, 22, 7, 'east')
    for z in (22, 23):                                                              # bedroom
        for x, part in ((14, 'head'), (15, 'foot')):
            t.set(x, 7, z, S('red_bed', facing='west', occupied=False, part=part), {'id': 'minecraft:bed'})
    for z in (21, 24):
        t.set(14, 7, z, 'gold_block' if z == 21 else 'dark_oak_planks')
        t.set(14, 8, z, lantern(False))
    for x in (14, 15):
        t.set(x, 7, 25, BARREL)
    carpet(t, 7, rect(14, 18, 16, 25) - {(16, 20)}, 'white')            # nothing in front of a door, not even a carpet
    sofas(t, 7, [(24, 24), (24, 23)], 'west', 'red')      # gallery
    carpet(t, 7, rect(20, 19, 22, 24), 'red', 'black')
    for x, z in ((18, 25), (24, 18), (18, 18)):
        t.set(x, 7, z, 'dark_oak_planks')
        t.set(x, 8, z, POT)
    for z in (22, 23, 24):                                                          # office: the desk with a heap of the goods, shelves behind it
        t.set(28, 7, z, slab('dark_oak_slab', 'top') if z != 23 else 'dark_oak_planks')
    t.set(28, 8, 23, 'white_carpet')
    t.set(28, 8, 24, hc('precision_scale', 'west'))
    t.set(28, 8, 22, 'white_carpet')
    chair(t, 29, 7, 23, 'east')
    for x, z in ((26, 25), (27, 25), (28, 25), (26, 21), (27, 21), (28, 21)):
        for y in (7, 8) if x != 26 or z != 25 else (7,):
            t.set(x, y, z, SHELF)
    t.set(27, 8, 21, 'gold_block')
    carpet(t, 7, rect(26, 23, 27, 24), 'black')
    lamps(t, 9, ((21, 21), (15, 19), (27, 23)))


def porch(t):
    """columns, a balcony on top, wide steps"""
    x0, x1, z0, z1 = 19, 25, 27, 30
    for x, z in rect(x0, z0, x1, z1):
        t.set(x, 0, z, 'stone')
        t.set(x, 1, z, 'polished_granite' if (x, z) in edge(x0, z0 - 1, x1, z1) else 'polished_calcite')
        for y in range(2, 6):
            t.set(x, y, z, AIR)
        t.set(x, 6, z, 'quartz_bricks')
    for x in (x0, x1):
        t.set(x, 5, z0, stairs('smooth_quartz_stairs', 'north', 'top'))
        for y in range(2, 6):
            t.set(x, y, z1, 'quartz_pillar[axis=y]' if y < 5 else 'smooth_quartz')
        t.set(x, 5, z1 - 1, stairs('smooth_quartz_stairs', 'south', 'top'))
        t.set(x, 5, z0 + 1, slab('smooth_quartz_slab', 'top'))
    for x in range(x0 + 1, x1):
        t.set(x, 5, z1, slab('smooth_quartz_slab', 'top'))
    t.set(x0 + 1, 5, z1, stairs('smooth_quartz_stairs', 'west', 'top'))
    t.set(x1 - 1, 5, z1, stairs('smooth_quartz_stairs', 'east', 'top'))
    rail = {(x, z) for x, z in edge(x0, z0 - 1, x1, z1) if z >= z0}
    bars(t, rail, 7)
    for x in (x0, x1):
        t.set(x, 7, z1, 'quartz_bricks')
        t.set(x, 8, z1, lantern(False))
    for x in range(x0, x1 + 1):
        t.set(x, 1, z1 + 1, stairs('polished_granite_stairs', 'north') if x not in (x0, x1) else 'polished_granite')
        t.set(x, 0, z1 + 1, 'stone')
    for x in (x0, x1):
        t.set(x, 2, z1 + 1, PETALS)
    for x, half in ((22, 'left'),):
        t.set(x, 2, 26, door('dark_oak_door', 'north', 'lower', half))
        t.set(x, 3, 26, door('dark_oak_door', 'north', 'upper', half))
    for x in (21, 23):
        for y in (2, 3):
            t.set(x, y, 26, pane('glass_pane', 'x'))
    t.set(22, 5, 29, lantern())


def arcade(t):
    """walk with arches along the pool, balcony on top"""
    x0, x1, z0, z1 = 13, 29, 14, 16
    for x, z in rect(x0, z0, x1, z1):
        t.set(x, 0, z, 'stone')
        t.set(x, 1, z, 'polished_granite' if z == z0 or x == x0 else 'polished_calcite')
        for y in range(2, 6):
            t.set(x, y, z, AIR)
        t.set(x, 6, z, 'quartz_bricks' if z == z0 or x == x0 else 'smooth_quartz')
    for x in (13, 17, 21, 25, 29):
        for y in range(2, 6):
            t.set(x, y, z0, 'quartz_pillar[axis=y]' if y < 5 else 'smooth_quartz')
        if x < 29:
            t.set(x + 1, 5, z0, stairs('smooth_quartz_stairs', 'west', 'top'))
            t.set(x + 2, 5, z0, slab('smooth_quartz_slab', 'top'))
            t.set(x + 3, 5, z0, stairs('smooth_quartz_stairs', 'east', 'top'))
            t.set(x + 2, 5, z0 + 1, lantern())
    t.set(x0, 5, z0 + 1, stairs('smooth_quartz_stairs', 'north', 'top'))
    t.set(x0, 5, z1, stairs('smooth_quartz_stairs', 'south', 'top'))
    bars(t, {(x, z0) for x in range(x0, x1 + 1)} | {(x0, 15), (x0, 16)}, 7)
    for x in (13, 21, 29):
        t.set(x, 7, z0, 'quartz_bricks')
    for x in range(x0, x1 + 1):                                                     # steps down to the terrace
        t.set(x, 1, z0 - 1, slab('polished_granite_slab')) if x in range(18, 21) or x in range(26, 29) else None
    for x, y, h in ((13, 8, 1), (14, 7, 2), (22, 7, 1), (28, 7, 1), (27, 7, 1)):
        for i in range(h):
            t.set(x, y + i, 16 if x == 14 else z0, PETALS)


def east_wing(t):
    """flat roof as a terrace with a pergola, reached from the balcony"""
    x0, z0, x1, z1 = EAST
    box(t, EAST, 1, 6, 'polished_calcite')
    for x, z in rect(*EAST):
        wall = (x, z) in edge(*EAST)
        t.set(x, 6, z, 'quartz_bricks' if wall else 'smooth_sandstone')
        if wall:
            t.set(x, 7, z, white(x, 7, z))
            t.set(x, 8, z, slab('brick_slab'))
    for z in (15, 16):                                                              # from the balcony
        t.set(x0, 7, z, AIR)
        t.set(x0, 8, z, AIR)
    # a wide window front to the pool, arches at the end
    arch(t, [(x0, z) for z in range(9, 13)], 2, 5, pane('glass_pane', 'z'))
    arch(t, [(x, z0) for x in range(32, 37)], 2, 5, pane('glass_pane', 'x'))
    for z in (10, 14):
        window(t, x1, z, 3, 4, 'east')
    for x in (32, 36):                                                              # pergola
        for z in (8, 12):
            for y in (7, 8):
                t.set(x, y, z, 'dark_oak_fence')
        for z in range(7, 14):
            t.set(x, 9, z, log('stripped_dark_oak_log', 'z'))
    for z in (8, 10, 12):
        for x in range(31, 38):
            if x not in (32, 36):
                t.set(x, 9, z, slab('dark_oak_slab', 'top'))
    for x, z in ((33, 9), (34, 9), (33, 11), (36, 13), (35, 11), (32, 7)):
        t.set(x, 10, z, PETALS) if x in (32, 36) else t.set(x, 9, z, PETALS)
    for x in (33, 35):
        lounger(t, x, 7, 11, 'north')


ROUND = [(32, 21), (33, 21), (34, 21), (34, 20), (34, 19), (34, 18), (33, 18), (32, 18), (31, 18), (31, 19), (31, 20), (31, 21)]


def tower(t):
    """winding stairs around a pillar, a door to the upper floor, belvedere with a guard on top"""
    x0, z0, x1, z1 = TOWER
    for x, z in rect(*TOWER):
        wall, corner = (x, z) in edge(*TOWER), x in (x0, x1) and z in (z0, z1)
        for y in range(0, TOP + 4):
            t.set(x, y, z, ('quartz_bricks' if corner else white(x, y, z)) if wall else AIR if y > 1 else 'polished_calcite')
        if wall:
            t.set(x, 1, z, 'polished_granite')
    for x, z in rect(32, 19, 33, 20):
        for y in range(2, TOP):
            t.set(x, y, z, white(x, y, z))
    for x, z in rect(x0 + 1, z0 + 1, x1 - 1, z1 - 1):
        t.set(x, TOP, z, 'smooth_sandstone')
    stand, i = 2, 0                                                                 # height of the feet
    corners = {(31, 18), (34, 18), (34, 21), (31, 21)}
    while stand < TOP + 1:
        i += 1
        (x, z), (px, pz) = ROUND[i % 12], ROUND[(i - 1) % 12]
        side = next(s for s, d in SIDES.items() if d == (x - px, z - pz))
        if (x, z) in corners:
            t.set(x, stand - 1, z, 'smooth_quartz')
        else:
            stand += 1
            t.set(x, stand - 1, z, stairs('smooth_quartz_stairs', side))
        if stand >= TOP - 1:
            for y in (stand, stand + 1):
                if y <= TOP:
                    t.set(x, y, z, AIR)
    for z, y in ((20, 2), (18, 7)):                                                 # from the hall, from the upper floor
        for h in (0, 1):
            t.set(x0, y + h, z, AIR)
    for x, z, y, side in ((x1, 20, 4, 'east'), (x1, 19, 10, 'east'), (33, z1, 7, 'south'), (32, z1, 12, 'south'), (32, z0, 11, 'north'), (x0, 20, 13, 'west')):
        window(t, x, z, y, y + 1, side, shutters=False)
    # belvedere: arches on all sides above a parapet
    for a in range(x0, x1 + 1):
        for x, z in ((a, z0), (a, z1), (x0, a - x0 + z0), (x1, a - x0 + z0)):
            t.set(x, TOP, z, 'quartz_bricks')
    for x, z in edge(*TOWER):
        if not (x in (x0, x1) and z in (z0, z1)):
            t.set(x, TOP + 1, z, slab('brick_slab'))
            for y in (TOP + 2, TOP + 3):
                t.set(x, y, z, AIR)
            first, last = (x == x0 + 1 or z == z0 + 1), (x == x1 - 1 or z == z1 - 1)
            if first or last:
                out = ('west' if first else 'east') if z in (z0, z1) else ('north' if first else 'south')
                t.set(x, TOP + 3, z, stairs('smooth_quartz_stairs', out, 'top'))
            else:
                t.set(x, TOP + 3, z, slab('smooth_quartz_slab', 'top'))
    y = TOP + 4
    for x, z in rect(*TOWER):
        t.set(x, y, z, 'quartz_bricks' if (x, z) in edge(*TOWER) else 'dark_oak_planks')
    tiles(t, hip(TOWER, y + 0.5, 0.9), 13)
    for x, z in edge(*TOWER):
        t.set(x, y, z, 'bricks')
    top = max(p[1] for p in t.blocks if p[0] == 32 and p[2] == 19)
    t.set(32, top + 1, 19, S('lightning_rod', facing='up', powered=False, waterlogged=False))
    t.set(33, TOP + 3, 20, lantern())
    for h in (1, 2):                                                                # searchlight
        t.set(34, TOP + h, 21, 'dark_oak_fence' if h == 1 else S('sea_lantern'))


# ---------------------------------------------------------------- outside
def lounger(t, x, y, z, facing):
    dx, dz = SIDES[facing]
    t.set(x, y, z, stairs('smooth_quartz_stairs', OPPOSITE[facing]))
    t.set(x + dx, y, z + dz, slab('white_wool_slab'))


def parasol(t, x, z, color):
    for y in (1, 2):
        t.set(x, y, z, 'dark_oak_fence')
    for dx, dz in rect(-1, -1, 1, 1):
        t.set(x + dx, 3, z + dz, slab(f'{color}_wool_slab' if dx * dz == 0 else 'white_wool_slab'))


def palm(t, x, z, high, lean, seed):
    """leaning trunk, fronds that hang over"""
    rnd = random.Random(seed)
    lx, lz = lean
    for y in range(0, high + 1):
        f = (y / high) ** 2
        px, pz = round(x + lx * f), round(z + lz * f)
        t.set(px, y, pz, 'jungle_wood[axis=y]')
    y = high + 1
    t.set(px, y, pz, PALM)
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (1, -1), (-1, 1), (-1, -1)):
        long = rnd.choice((3, 4)) if dx * dz == 0 else rnd.choice((2, 3))
        for i in range(1, long + 1):
            drop = 0 if i < 3 - (dx * dz != 0) else i - 2 + (dx * dz != 0)
            c = (px + dx * i, y - drop + (1 if i in (1, 2) and dx * dz == 0 and rnd.random() < 0.5 else 0), pz + dz * i)
            if t.get(*c) in (None, AIR):
                t.set(*c, PALM)
            if dx * dz and t.get(px + dx * i, y - drop, pz + dz * (i - 1)) in (None, AIR):      # leaves have to touch
                t.set(px + dx * i, y - drop, pz + dz * (i - 1), PALM)


def car(t, x0, z0, paint, dark):
    """5 x 3, nose to the east"""
    for i, k in rect(0, 0, 4, 2):
        x, z = x0 + i, z0 + k
        wheel = i in (1, 3) and k != 1
        t.set(x, 1, z, 'black_wool' if wheel else slab(f'{dark}_slab', 'top') if paint == 'gold_block' else paint)
        if i in (1, 2):
            t.set(x, 2, z, 'tinted_glass' if i == 1 or k == 1 else 'black_stained_glass')
            t.set(x, 3, z, slab('polished_blackstone_slab') if paint != 'gold_block' else slab('waxed_cut_copper_slab'))
        elif i == 3:
            t.set(x, 2, z, slab('polished_blackstone_slab') if paint != 'gold_block' else slab('waxed_cut_copper_slab'))
        if wheel:
            t.set(x, 1, z, paint if paint != 'gold_block' else 'gold_block')


def pool_cells():
    cells = blob(16, 7.5, 7.0, 4.0, 6, 0.1) | blob(23, 8.6, 4.3, 3.2, 8, 0.1) | rect(14, 8, 21, 12)
    return {(x, z) for x, z in cells if 2 <= z <= 12 and x < 28}


def deep(x, z):
    """height of the lowest water: steps from the east, deep in front of the window of the lab"""
    if 14 <= x <= 21 and z >= 9:
        return -6
    return -1 if x > 23 else -3 if x > 21 or z < 5 else -4


def pool(t):
    n = noise(61, 3.0)
    water = pool_cells()
    paved = {(x, z) for x, z in blob(20, 8, 13.5, 8.2, 62, 0.1) | rect(12, 13, 29, 13) if 0 <= z <= 13 and 0 <= x < EAST[0]}
    for x, z in sorted(paved - water):
        v = n(x, z)
        t.set(x, 0, z, 'smooth_sandstone' if v < 0.5 else 'cut_sandstone' if v < 0.75 else 'polished_calcite')
    for x, z in ring(water):
        if z >= 0 and not ((t.get(x, 0, z) or '') == 'minecraft:stone'):
            t.set(x, 0, z, 'smooth_quartz')
    for x, z in water:
        t.set(x, 0, z, WATER)
    for x, z in ((6, 8), (6, 11), (10, 13)):
        if (x, z) not in water:
            lounger(t, x, 1, z, 'east' if x < 9 else 'north')
    parasol(t, 5, 10, 'orange')
    lounger(t, 27, 1, 5, 'west')
    parasol(t, 27, 3, 'pink')
    # bar at the shallow end
    for x, y, z, b in ((28, 1, 9, 'smooth_quartz'), (28, 1, 10, 'smooth_quartz'), (28, 1, 11, 'smooth_quartz'), (28, 2, 9, slab('dark_oak_slab')),
                       (28, 2, 10, slab('dark_oak_slab')), (28, 2, 11, slab('dark_oak_slab')), (27, 1, 9, f'{NS}:lab_stool[facing=east]'), (27, 1, 11, f'{NS}:lab_stool[facing=east]')):
        t.set(x, y, z, b)
    return paved | water


def hippo(t):
    """fountain with the pride of the boss: a gilded hippo, its mouth wide open towards the gate"""
    basin = blob(CX, CZ, 4.4, 3.5, 0, 0)
    inner = {c for c in basin if all((c[0] + dx, c[1] + dz) in basin for dx, dz in SIDES.values())}
    for x, z in basin:
        t.set(x, 0, z, 'smooth_quartz')
        t.set(x, 1, z, WATER if (x, z) in inner else slab('smooth_quartz_slab', 'top') if (x + z) % 5 == 0 else 'quartz_bricks')
    for x, z in rect(CX - 2, CZ - 1, CX + 1, CZ + 1):
        t.set(x, 1, z, 'smooth_quartz')
    gold, soft = 'gold_block', 'yellow_concrete'                                    # there are no slabs and stairs of gold, and nobody sees the inside
    side = {CZ - 1: 'south', CZ + 1: 'north'}
    for x in range(CX - 2, CX + 2):
        for z in range(CZ - 1, CZ + 2):
            flank = z in side
            t.set(x, 3, z, gold if flank or x == CX - 2 else soft)
            t.set(x, 4, z, stairs(f'{soft}_stairs', side[z]) if flank else soft)
        t.set(x, 5, CZ, slab(f'{soft}_slab'))
    for x in (CX - 2, CX + 1):
        for z in side:
            t.set(x, 2, z, gold)
    x = CX + 2                                                                      # head: lower jaw with teeth, a pink throat, upper jaw, ears
    for i in range(3):
        for z in range(CZ - 1, CZ + 2):
            t.set(x + i, 2, z, slab(f'{soft}_slab', 'top')) if i else t.set(x, 2, z, gold)
            t.set(x + i, 4, z, gold if i < 2 else slab(f'{soft}_slab'))
            if i == 0:
                t.set(x, 3, z, 'pink_concrete' if z == CZ else gold)
    for z in side:
        t.set(x + 2, 3, z, S('white_candle', candles=1, lit=False, waterlogged=False))
        t.set(x, 5, z, S('yellow_candle', candles=1, lit=False, waterlogged=False))
        t.set(x + 1, 4, z + (1 if z > CZ else -1), S('polished_blackstone_button', face='wall', facing='south' if z > CZ else 'north', powered=False))


def helicopter(t, x, z):
    """black, on skids, its nose to the south; the blades are thin trapdoors"""
    black, dark = 'black_concrete', 'polished_blackstone'
    for s in (-1, 1):
        for k in range(-1, 4):
            t.set(x + s, 1, z + k, S('chain', axis='z', waterlogged=False))
    for i, k in rect(-1, -1, 1, 2):
        t.set(x + i, 2, z + k, black)
        t.set(x + i, 3, z + k, black if k < 1 or i == 0 and k == 1 else 'tinted_glass')
        t.set(x + i, 4, z + k, (black if k < 1 else slab(f'{black}_slab')) if i == 0 else slab(f'{black}_slab') if k < 2 else stairs(f'{black}_stairs', 'north'))
    t.set(x, 4, z + 2, slab(f'{black}_slab'))
    for i in (-1, 0, 1):                                                            # nose
        t.set(x + i, 2, z + 3, stairs(f'{black}_stairs', 'north') if i else black)
    t.set(x, 3, z + 3, 'tinted_glass')
    for i in (-1, 1):                                                               # golden stripe, only paint
        t.set(x + i, 2, z, 'yellow_concrete')
        t.set(x + i, 2, z + 1, 'yellow_concrete')
    for k in range(-2, -7, -1):                                                     # tail
        t.set(x, 3, z + k, black if k > -4 else slab(f'{black}_slab', 'top'))
    t.set(x, 3, z - 7, black)
    t.set(x, 4, z - 7, black)
    t.set(x, 5, z - 7, stairs(f'{black}_stairs', 'south'))
    for i in (-1, 1):
        t.set(x + i, 3, z - 5, slab(f'{black}_slab', 'top'))
    t.set(x + 1, 4, z - 7, trapdoor('iron_trapdoor', 'east'))
    t.set(x, 5, z, S('lightning_rod', facing='up', powered=False, waterlogged=False))
    t.set(x, 6, z, slab(f'{dark}_slab'))
    for i in range(1, 5):
        for dx, dz in SIDES.values():
            t.set(x + dx * i, 6, z + dz * i, trapdoor('iron_trapdoor', 'north', 'bottom', False))


def court(t):
    """round court with a fountain, the way to the gate, a landing place for a helicopter"""
    n = noise(71, 3.0)
    way = trail(((GATE, D - 1), (GATE - 1, 43), (CX + 5, 40), (CX, CZ)), 4.6, 72)
    cells = {(x, z) for x, z in blob(CX, CZ, 7.6, 6.4, 73, 0.06) | way | rect(15, 28, 18, 38) | rect(15, 31, 28, 34) | blob(28, 35, 3.6, 2.6, 75, 0.1) if z < D}
    for x, z in sorted(cells):
        if t.get(x, 0, z) is None:
            v = n(x, z)
            t.set(x, 0, z, 'gravel' if v < 0.25 else 'smooth_sandstone' if v < 0.6 else 'cut_sandstone')
    hippo(t)
    pad = blob(40, 30, 4.6, 4.6, 0, 0)
    for x, z in pad:
        d = math.hypot(x - 40, z - 30)
        t.set(x, 0, z, 'yellow_concrete' if 3.6 < d else 'gray_concrete')
    for dz in range(-2, 3):
        for dx in (-1, 1):
            t.set(40 + dx, 0, 30 + dz, 'white_concrete')
    t.set(40, 0, 30, 'white_concrete')
    for x, z in ((36, 26), (44, 26), (36, 34), (44, 34)):
        t.set(x, 0, z, 'sea_lantern')
    path = {(x, z) for x, z in trail(((36, 31), (30, 33), (26, 34)), 2.2, 74)} - cells - pad
    for x, z in path:
        if t.get(x, 0, z) is None and t.get(x, 1, z) is None:
            t.set(x, 0, z, 'smooth_sandstone' if n(x, z) < 0.6 else 'gravel')
    car(t, 26, 33, 'black_concrete', 'polished_blackstone')
    helicopter(t, 40, 30)
    return cells | pad | path


FENCE = ((4, 13), (2, 20), (2, 33), (5, 41), (11, 45), (19, D - 1), (40, D - 1), (45, 43), (47, 35), (46, 22), (44, 14))


def line(points):
    """cells of a line that can not be crossed diagonally"""
    out = []
    for (x0, z0), (x1, z1) in zip(points, points[1:]):
        steps = max(abs(x1 - x0), abs(z1 - z0))
        for i in range(steps + 1):
            x, z = round(x0 + (x1 - x0) * i / steps), round(z0 + (z1 - z0) * i / steps)
            if out and out[-1] == (x, z):
                continue
            if out and x != out[-1][0] and z != out[-1][1]:
                out.append((x, out[-1][1]))
            out.append((x, z))
    return out


def boundary(t):
    """white wall with a cap of tiles and pillars around the front, its ends sink into bushes; the side of the pool is open"""
    rnd = random.Random(81)
    cells = line(FENCE)
    for i, (x, z) in enumerate(cells):
        if abs(x - GATE) <= 3 and z == D - 1:
            continue
        near = min(i, len(cells) - 1 - i)
        high = 1 if near < 3 else 2 if near < 7 else 3
        pillar = i % 8 == 4
        t.set(x, 0, z, 'polished_granite')
        for y in range(1, high + 1 + pillar):
            t.set(x, y, z, 'quartz_bricks' if pillar else 'polished_granite' if y == 1 else white(x, y, z))
        t.set(x, high + 1 + pillar, z, slab('brick_slab'))
        if pillar and high == 3 and i % 16 == 4:
            t.set(x, high + 2, z, lantern(False))
    # bougainvillea that falls over the wall
    for c in (8, 27, 39, 62, 96, 109):
        if c < len(cells):
            x, z = cells[c]
            if abs(x - GATE) < 7 and z > 40:
                continue
            for dx, dz in rect(-2, -2, 2, 2):
                for y in (2, 3, 4):
                    if 0 <= x + dx < W and 0 <= z + dz < D and math.dist((dx, dz, y), (0, 0, 3.4)) < 1.9 + rnd.uniform(-0.5, 0.3) and t.get(x + dx, y, z + dz) in (None, AIR):
                        t.set(x + dx, y, z + dz, PETALS)
    for s in (-3, 3):                                                               # gate: pillars, a beam with tiles, wings of iron bars that stand open
        for dx in (0, 1 if s > 0 else -1):
            for y in range(0, 6):
                t.set(GATE + s + dx, y, D - 1, 'polished_granite' if y < 2 else 'quartz_bricks')
        for z in (D - 2, D - 3):
            for y in (1, 2, 3):
                bars(t, {(GATE + s - (1 if s > 0 else -1), z)}, y)
        t.set(GATE + s, 4, D - 2, hc('hazard_sign', 'north')) if s < 0 else None
    for x in range(GATE - 4, GATE + 5):
        t.set(x, 6, D - 1, 'quartz_bricks')
        t.set(x, 7, D - 1, 'brick' + 's' if abs(x - GATE) < 3 else slab('brick_slab'))
        if abs(x - GATE) < 3:
            t.set(x, 8, D - 1, slab('brick_slab'))
    t.set(GATE - 2, 5, D - 1, stairs('smooth_quartz_stairs', 'west', 'top'))
    t.set(GATE + 2, 5, D - 1, stairs('smooth_quartz_stairs', 'east', 'top'))
    t.set(GATE, 5, D - 1, lantern())
    return set(cells)


def garden(t):
    for x, z, high, lean, seed in ((3, 3, 8, (2, 1), 1), (29, 2, 7, (-1, 1), 2), (9, 40, 7, (1, -1), 3), (36, 39, 8, (-2, 0), 4), (40, 41, 6, (1, 1), 5), (42, 18, 7, (0, 2), 6), (6, 17, 7, (-1, -1), 7)):
        palm(t, x, z, high, lean, seed)
    rnd = random.Random(91)
    beds = blob(33, 26, 2.6, 1.6, 92, 0.2) | blob(16, 42, 2.4, 1.6, 93, 0.2) | blob(9, 19, 2.0, 2.4, 94, 0.2) | blob(41, 10, 1.8, 3.0, 95, 0.2) | blob(37, 37, 2.2, 1.4, 96, 0.2)
    for x, z in sorted(beds):
        if t.get(x, 0, z) is None and t.get(x, 1, z) is None:
            t.set(x, 0, z, 'grass_block[snowy=false]')
            t.set(x, 1, z, rnd.choice((PETALS, PALM, 'fern', 'orange_tulip', 'red_tulip', 'azalea', 'flowering_azalea', f'{NS}:wild_coca')) if rnd.random() < 0.9 else 'moss_carpet')


# ---------------------------------------------------------------- cellar
STAIR = (16, 24)                                                                    # upper end, 9 steps down to the east, two wide


def stairs_down(t, low):
    x0, z0 = STAIR
    for i in range(1, 10):
        stand, x = 2 - i, x0 + i
        for z in (z0, z0 + 1):
            for y in range(stand, stand + 4):
                (t if y >= 0 else low).set(x, y, z, AIR) if y <= 1 else None
            part = t if stand - 1 >= 0 else low
            part.set(x, stand - 1, z, stairs('polished_calcite_stairs', 'west'))
        for z in (z0 - 1, z0 + 2):
            for y in range(stand - 1, min(stand + 4, 0)):
                low.set(x, y, z, white(x, y, z))
        for z in (z0, z0 + 1):
            if stand + 4 < 0 and low.get(x, stand + 4, z) is None:
                low.set(x, stand + 4, z, 'smooth_quartz')
    for x in range(x0 + 1, x0 + 5):                                                 # railing in the hall
        bars(t, {(x, z0 - 1)}, 2)


def room(low, area, floor, wall, ceiling='smooth_quartz', y0=-8, y1=-3):
    x0, z0, x1, z1 = area
    for x, z in rect(*area):
        rim = (x, z) in edge(*area)
        for y in range(y0, y1 + 1):
            low.set(x, y, z, wall(x, y, z) if callable(wall) and rim else wall if rim else floor if y == y0 else ceiling if y == y1 else AIR)


LAB, HALL, VAULT = (12, 13, 27, 23), (25, 23, 32, 26), (32, 19, 41, 29)


def basin(low):
    """the pool below the ground: every column of water with its bed, half a block below it keeps magma away (no_magma in gen_plantation.py)"""
    water = pool_cells()
    for x, z in water:
        d = deep(x, z)
        for y in range(d, 0):
            low.set(x, y, z, WATER)
        low.set(x, d - 1, z, 'sea_lantern' if (x * 3 + z * 5) % 17 == 0 else 'light_blue_concrete' if (x + z) % 2 else 'light_blue_terracotta')
        low.set(x, d - 2, z, slab('cobblestone_slab'))
    for x, z in water:
        for dx, dz in SIDES.values():
            for y in range(deep(x, z), 0):
                if (low.get(x + dx, y, z + dz) or AIR) == AIR and (x + dx, z + dz) not in LAB_CELLS or low.get(x + dx, y, z + dz) is None:
                    low.set(x + dx, y, z + dz, 'light_blue_concrete')


LAB_CELLS = rect(*LAB)


def laboratory(low):
    room(low, LAB, f'{NS}:lab_tiles', white)
    basin(low)
    for x in range(14, 22):                                                         # window into the pool
        for y in (-6, -5, -4):
            low.set(x, y, 13, 'glass')
    y = -7
    at = lambda x, z, name, facing=None, lit=None, dy=0: low.set(x, y + dy, z, hc(name, facing, lit))
    # process line along the south wall, crystallizers on ice, bench in the middle
    for x, name, lit in ((14, 'lab_counter', None), (15, 'chemical_reactor', False), (16, 'fume_hood', None), (17, 'chemical_reactor', False), (18, 'lab_counter', None),
                         (20, 'crystallizer', False), (21, 'crystallizer', False), (22, 'lab_counter', None)):
        at(x, 22, name, 'north', lit)
    for x in (20, 21):
        low.set(x, y - 1, 22, 'packed_ice')
    for x in (14, 18, 22):
        at(x, 22, 'glassware_shelf', 'north', dy=1)
    for x in range(16, 21):
        at(x, 18, 'lab_counter', 'south')
    at(17, 18, 'precision_scale', 'south', dy=1)
    low.set(19, y + 1, 18, S('brewing_stand', has_bottle_0=True, has_bottle_1=True, has_bottle_2=False))
    for x in (16, 19):
        at(x, 19, 'lab_stool', 'north')
    for x, z, name in ((13, 14, 'chemical_barrel'), (13, 15, 'chemical_barrel'), (13, 16, 'hazard_barrel'), (13, 20, 'gas_cylinder'), (13, 21, 'gas_cylinder'), (26, 14, 'hazard_barrel'), (26, 15, 'chemical_barrel')):
        at(x, z, name)
    for x, z in ((16, 16), (22, 16), (16, 20), (22, 20)):
        low.set(x, -4, z, f'{NS}:lab_light')
    low.set(26, y, 18, S('chest', facing='west', type='single', waterlogged=False), {'id': 'minecraft:chest', 'LootTable': f'{NS}:chests/{NAME}'})
    for x in (25, 26):                                                              # stripes in front of the way out
        low.set(x, -8, 22, f'{NS}:hazard_stripes')


def vault(low):
    room(low, HALL, 'polished_calcite', white)
    for y in (-7, -6, -5, -4):                                                      # stairs, way into the lab
        for z in (24, 25):
            low.set(25, y, z, AIR)
        for x in (25, 26):
            if y < -4:
                low.set(x, y, 23, AIR)
    for x in (25, 26):
        low.set(x, -8, 23, f'{NS}:hazard_stripes')
    low.set(25, -8, 24, 'polished_calcite'), low.set(25, -8, 25, 'polished_calcite')
    low.set(28, -4, 24, f'{NS}:lab_light')
    room(low, VAULT, 'polished_blackstone', lambda x, y, z: 'iron_block' if (x + y + z) % 5 == 0 else 'polished_deepslate', 'polished_deepslate')
    # round door of steel, the small one in it opens with the lever
    x = VAULT[0]
    for z in range(22, 28):
        for y in range(-8, -3):
            if 23 <= z <= 26 and y > -8:
                low.set(x, y, z, 'iron_block' if math.dist((z, y), (24.5, -5.5)) < 1.9 else 'waxed_oxidized_cut_copper')
    for y, half in ((-7, 'lower'), (-6, 'upper')):
        low.set(x, y, 24, door('iron_door', 'east', half))
    low.set(x - 1, -6, 25, S('lever', face='wall', facing='west', powered=False))
    # shelves with gold and goods
    y, x0, z0, x1, z1 = -7, *VAULT
    chest = {'id': 'minecraft:chest', 'LootTable': f'{NS}:chests/{NAME}_vault'}
    for x, z, side in ((37, 20, 'south'), (40, 24, 'west'), (37, 28, 'north')):
        low.set(x, y, z, S('chest', facing=side, type='single', waterlogged=False), chest)
    for x, dy, z, b in ((40, 0, 20, 'gold_block'), (40, 0, 22, 'gold_block'), (40, 1, 20, 'gold_block'), (40, 0, 21, 'gold_block'), (40, 0, 28, BARREL), (39, 0, 28, BARREL),
                        (40, 1, 28, BARREL), (40, 0, 27, BARREL), (34, 0, 20, hc('pallet_table', 'south')), (34, 0, 28, hc('pallet_table', 'north')),
                        (35, 0, 28, S('green_wool')), (36, 0, 28, slab('green_wool_slab')), (35, 0, 20, S('green_wool')), (35, 1, 20, slab('green_wool_slab'))):
        low.set(x, y + dy, z, b)
    for x, z in ((35, 24), (38, 24)):
        low.set(x, -4, z, f'{NS}:lab_light')


def tunnel(low):
    """from the vault, hidden behind two barrels, below the east wing to a hatch in the bushes outside of the wall. A minecart on powered rails:
    redstone in the floor drives it, the rail at each end has no power and stops it until somebody presses the button above."""
    x0, rnd = 39, random.Random(111)
    way = [(x0, z) for z in range(VAULT[1], 5, -1)] + [(x, 6) for x in range(x0 + 1, 43)]
    earth = lambda: rnd.choice(('packed_mud', 'packed_mud', 'coarse_dirt', 'rooted_dirt', 'mud_bricks'))
    for x, z in way:
        for dx, dz in rect(-1, -1, 1, 1):
            for y in range(-8, -4):
                if z + dz < VAULT[1] and (x + dx, z + dz) not in way:
                    low.set(x + dx, y, z + dz, earth())
    for i, (x, z) in enumerate(way):
        low.set(x, -8, z, 'packed_mud' if z < VAULT[1] else 'polished_blackstone')
        low.set(x, -5, z, log('dark_oak_log', 'x') if i % 4 == 2 else 'dark_oak_planks' if z < VAULT[1] else 'polished_deepslate')
        shape = 'south_east' if (x, z) == (x0, 6) else 'north_south' if x == x0 else 'east_west'
        for y in (-7, -6):
            low.set(x, y, z, AIR)
        if x < 42:
            if (x, z) in ((x0, 6), (x0 + 1, 6), (x0, VAULT[1] - 1)):                # plain rails also keep the power away from the brakes
                low.set(x, -7, z, S('rail', shape=shape, waterlogged=False))
            else:
                low.set(x, -7, z, S('powered_rail', shape=shape, powered=x == x0 and z < VAULT[1], waterlogged=False))
        if x == x0 and z in (9, 16):                                                # power reaches 8 rails further
            low.set(x, -8, z, 'redstone_block')
        if i % 4 == 2 and x == x0:                                                  # props in the walls, a light set into each, left and right in turn
            for dx in (-1, 1):
                for y in (-7, -6):
                    low.set(x + dx, y, z, log('dark_oak_log') if y == -7 or (dx > 0) == (i % 8 == 2) else 'shroomlight')
    for y in range(-7, 0):                                                          # shaft with the ladder
        for dx, dz in rect(-1, -1, 1, 1):
            if (dx or dz) and (42 + dx, 6 + dz) not in way:
                low.set(42 + dx, y, 6 + dz, 'packed_mud')
        low.set(42, y, 6, S('ladder', facing='west', waterlogged=False))
    low.set(41, -6, 6, S('oak_button', face='wall', facing='south', powered=False))
    low.set(x0, -6, VAULT[1], S('oak_button', face='wall', facing='east', powered=False))
    low.t.entity(x0, DEEP - 7, VAULT[1], {'id': 'minecraft:minecart'})
    for y in (-7, -6):
        low.set(39, y, 20, BARREL)


def hatch(t):
    """the other end of the tunnel"""
    t.set(42, 0, 6, trapdoor('spruce_trapdoor', 'west', 'top', False))
    for dx, dz in rect(-1, -1, 1, 1):
        if dx or dz:
            t.set(42 + dx, 0, 6 + dz, 'packed_mud' if dz or dx > 0 else 'coarse_dirt')
    for x, y, z in ((43, 1, 5), (43, 1, 6), (43, 1, 7), (42, 1, 7), (41, 1, 7), (43, 2, 6), (43, 2, 7), (42, 1, 5), (41, 1, 4), (42, 2, 7), (44, 1, 6)):
        if t.get(x, y, z) in (None, AIR):
            t.set(x, y, z, PALM)


def below(t, x, z, up):
    """jigsaws that hang the cellar below the house"""
    t.set(x, DEEP - 1 if up else 0, z, S('jigsaw', orientation='up_south' if up else 'down_south'), {
        'id': 'minecraft:jigsaw', 'name': f'{NS}:cellar', 'target': f'{NS}:cellar', 'pool': 'minecraft:empty' if up else f'{NS}:{NAME}/cellar', 'joint': 'aligned',
        'final_state': 'minecraft:stone', 'placement_priority': 0, 'selection_priority': 1})


# ---------------------------------------------------------------- pieces
def guard(t, x, y, z, glock=False):
    """the game gives every pillager of a new chunk a crossbow, the tag makes ArmedNpcs change it into a Glock"""
    t.entity(x, y, z, {'id': 'minecraft:pillager', 'PersistenceRequired': True, 'HandItems': [{'id': 'minecraft:crossbow', 'count': 1}, {}], **({'Tags': ['highcraft.glock']} if glock else {})})


def house():
    """(villa, cellar): the stairs run through both"""
    t, lower = Template(), Template()
    low = Below(lower)
    around = pool(t)
    west_wing(t)
    main_house(t)
    arcade(t)
    east_wing(t)
    tower(t)
    porch(t)
    stairs_down(t, low)
    around |= court(t)
    around |= boundary(t)
    garden(t)
    laboratory(low)
    vault(low)
    tunnel(low)
    hatch(t)
    furnish(t)
    stairs_down(t, low)
    below(t, 15, 20, False)
    below(lower, 15, 20, True)
    t.set(15, 1, 20, 'polished_calcite')
    clear(t, around | rect(3, 14, 45, 45) | rect(4, 2, 40, 14), 9)
    connect_fences(t)
    connect_walls(t)
    connect_bars(t)
    connect_bars(lower)
    for x, y, z in ((GATE - 5, 1, D - 4), (GATE + 4, 1, D - 4), (31, TOP + 1, 20), (CX - 6, 1, CZ - 2), (10, 1, 13), (20, 7, 15), (23, 2, 19)):
        guard(t, x, y, z, glock=y > TOP or z == 19)
    for x, y, z in ((23, -7, 20), (29, -7, 24)):
        guard(lower, x, y + DEEP, z, glock=x == 29)
    connect(t, GATE, D - 1, 'south', 'drive', 'smooth_sandstone', NAME)
    return t, lower


def drive():
    """winding way through the savanna, lamps, the last palms"""
    t, n = Template(), noise(101, 3.0)
    mid, long = 6, 26
    cells = {(x, z) for x, z in trail(((mid, 0), (mid + 2, 8), (mid - 2, 17), (mid, long - 1)), 4.2, 102) if 0 <= x <= 2 * mid and 0 <= z < long}
    rnd = random.Random(103)
    for x, z in sorted(cells):
        v = n(x, z) + rnd.uniform(-0.1, 0.1)
        if z < long - 6 or rnd.random() < (long - z) / 6:                           # it ends in the grass
            t.set(x, 0, z, 'gravel' if v < 0.35 else 'smooth_sandstone' if v < 0.6 and z < 14 else 'packed_mud' if v < 0.8 else 'coarse_dirt')
    for x, z in ((mid - 3, 4), (mid + 4, 13), (mid - 5, 19)):
        t.set(x, 0, z, 'polished_granite')
        t.set(x, 1, z, 'quartz_bricks')
        t.set(x, 2, z, lantern(False))
    connect(t, mid, 0, 'north', None, 'smooth_sandstone', NAME)
    return t


def pieces():
    villa, cellar = house()
    return {'villa': villa, 'cellar': cellar, 'drive': drive()}


# ---------------------------------------------------------------- data files (formats of 26.4.1)
def loot(name):
    item, count = loot_item, lambda lo, hi: {'type': 'minecraft:uniform', 'min': lo, 'max': hi}
    lab = [{'rolls': count(5, 8), 'entries': [
               item('coca_paste', 1, 4, 10), item('solvent', 1, 4, 10), item('catalyst', 1, 4, 8), item('reagent', 1, 3, 8), item('precursor', 1, 3, 8),
               item('dried_coca_leaves', 4, 10, 6), item('minecraft:emerald', 2, 6, 6)]},
           {'rolls': 1, 'entries': [item('gas_mask', 1, 1, 3), item('hazmat_suit', 1, 1, 1), item('cocaine', 1, 3, 3)]}]
    safe = [{'rolls': count(5, 8), 'entries': [
                item('cocaine', 2, 5, 10), item('crystal_meth', 1, 4, 6), item('opium', 1, 4, 5), item('cigar', 2, 4, 6), item('minecraft:emerald', 6, 16, 10),
                item('minecraft:gold_ingot', 4, 12, 10), item('minecraft:diamond', 1, 4, 5), item('pistol_ammo', 8, 24, 6)]},
            {'rolls': 1, 'entries': [item('glock', 1, 1, 3), item('dealer_phone', 1, 1, 2), item('minecraft:golden_apple', 1, 3, 4), item('minecraft:emerald_block', 1, 3, 3),
                                     item('minecraft:enchanted_golden_apple', 1, 1, 1), item('glock_switch', 1, 1, 1)]}]
    return {'type': 'minecraft:chest', 'random_sequence': f'{NS}:chests/{name}', 'pools': safe if name.endswith('_vault') else lab}


def element(piece, constraint=()):
    return {'fallback': 'minecraft:empty', 'elements': [{'weight': 1, 'element': {
        'element_type': 'minecraft:single_pool_element', 'location': f'{NS}:{NAME}/{piece}', 'processors': 'minecraft:empty',
        'projection': 'terrain_matching' if piece == 'drive' else 'rigid', **({'corner_constraint': list(constraint)} if constraint else {})}}]}


def files():
    """{path below resources: JSON object or bytes}"""
    data = f'data/{NS}'
    out = {f'{data}/structure/{NAME}/{name}.nbt': nbt.dumps(t.root()) for name, t in pieces().items()}
    # folded: rivers are at -1, whatever the sign of the ridges; the sparse jungle only exists where they are above 0
    no_river = {'density_function': 'minecraft:overworld/ridges_folded', 'acceptable_density': {'min_inclusive': -0.79, 'max_inclusive': 10.0}, 'corners': 'bottom', 'padding': 8,
                'required_corners': {'min_inclusive': 4, 'max_inclusive': 4}}
    out.update({
        f'{data}/worldgen/template_pool/{NAME}/start.json': element('villa', [*level_ground('villa'), no_river]),
        f'{data}/worldgen/template_pool/{NAME}/cellar.json': element('cellar'),
        f'{data}/worldgen/template_pool/{NAME}/drive.json': element('drive'),
        f'{data}/loot_table/chests/{NAME}.json': loot(NAME),
        f'{data}/loot_table/chests/{NAME}_vault.json': loot(f'{NAME}_vault'),
        f'{data}/tags/worldgen/biome/has_structure/{NAME}.json': {'values': ['minecraft:savanna', 'minecraft:savanna_plateau', 'minecraft:sparse_jungle']},
        f'{data}/worldgen/structure/{NAME}.json': {
            'type': 'minecraft:jigsaw', 'biomes': f'#{NS}:has_structure/{NAME}', 'max_distance_from_center': 80, 'project_start_to_heightmap': 'WORLD_SURFACE_WG',
            'size': 1, 'spawn_overrides': {'monster': {'bounding_box': 'full', 'spawns': [{'type': 'minecraft:pillager', 'count': 1, 'weight': 1}]}},
            'start_height': {'absolute': 0}, 'start_pool': f'{NS}:{NAME}/start', 'step': 'surface_structures', 'terrain_adaptation': 'beard_thin', 'use_expansion_hack': False},
        f'{data}/worldgen/structure_set/{NAME}.json': {
            'placement': {'type': 'minecraft:random_spread', 'salt': 264140033, 'separation': 6, 'spacing': 15, 'exclusion_zone': {'chunk_count': 8, 'other_set': 'minecraft:villages'}},
            'structures': [{'structure': f'{NS}:{NAME}', 'weight': 1}]},
    })
    return out


if __name__ == '__main__':
    for name, t in pieces().items():
        print(f'{name}: {t.size()}, {len(t.blocks)} blocks, from {[min(p[i] for p in t.blocks) for i in range(3)]}')
