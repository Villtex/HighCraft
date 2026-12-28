"""Smugglers' cove on the beach (Fabric version only): jigsaw pieces with their worldgen files, loot and people.

Called by tools/port/convert_data.py like gen_plantation.py, whose shapes, roofs and jigsaws are used here (design rules: skill structures-264).

  shore  (start)  the landing place: campfire, crates, nets, a rowing boat turned over. Every column lies on the ground or, as a bank
                  of sand, on the water, so that the camp stays dry on low beaches.
  sea             crooked jetty, half unloaded cutter, boathouse on piles, lighthouse on a rock. Always at the height of the sea.

How the jetty finds the water: the shore wants two corners in the sea and two on land and has a way out on all four sides; the sea piece
only fits where its corners are in the water. The heights are absolute (the sea is at y 62), nothing levels the land.
"""
import math
import random

import nbt
from gen_plantation import (AIR, EMERALD, NS, SIDES, blob, clear, connect, connect_fences, loot_item, no_magma, noise, offer, rect, ring, roof, trail, villager)
from gen_structures import CHAIN, S, Template, door, hc, lantern, log, slab, stairs, trapdoor

NAME = 'smugglers_cove'
SEA = 62                                                                            # the highest block of water
W = 10                                                                              # the same block in the sea piece: piles reach 10 down
DECK = W + 2                                                                        # boards of the jetty
BARREL = S('barrel', facing='up', open=False)


def pick(rnd, *kinds):
    return rnd.choice(kinds)


# ---------------------------------------------------------------- shore
SHORE = 21
BANK = 3                                                                            # layers of sand below the ground of the shore


def shore():
    t, rnd, n, mid = Template(), random.Random(5), noise(6, 3.0), SHORE // 2
    cells = blob(mid, mid, 6.4, 5.8, 7, 0.16)
    for i, (dx, dz) in enumerate(SIDES.values()):
        end = (mid + dx * mid, mid + dz * mid)
        cells |= trail((end, (mid + dx * 6 + dz * 1.4, mid + dz * 6 + dx * 1.4), (mid, mid)), 2.3, 11 + i)
    for x, z in sorted(cells):
        if not (0 <= x < SHORE and 0 <= z < SHORE):
            continue
        v = n(x, z) + rnd.uniform(-0.15, 0.15)
        t.set(x, 0, z, 'gravel' if v > 0.66 else 'packed_mud' if v < 0.24 else 'sand')
    # fire with driftwood to sit on
    for x, z in blob(mid, mid, 1.6, 1.6, 8, 0.1):
        t.set(x, 0, z, 'cobblestone')
    t.set(mid, 1, mid, S('campfire', facing='north', lit=True, signal_fire=False, waterlogged=False))
    for x, z, axis in ((mid - 2, mid - 3, 'x'), (mid - 1, mid - 3, 'x'), (mid + 3, mid, 'z'), (mid + 3, mid + 1, 'z')):
        t.set(x, 1, z, log('stripped_spruce_log', axis))
    # crates under a tarpaulin, the last ones still on the way
    for x, y, z, b in ((5, 1, 5, BARREL), (6, 1, 5, 'spruce_planks'), (5, 1, 6, 'spruce_planks'), (6, 1, 6, BARREL), (5, 2, 5, 'spruce_planks'),
                       (6, 2, 5, 'green_carpet'), (5, 2, 6, 'green_carpet'), (5, 3, 5, 'green_carpet'), (6, 2, 6, 'green_carpet'), (4, 1, 6, BARREL),
                       (7, 1, 4, S('hay_block', axis='x')), (12, 1, 14, BARREL), (13, 1, 14, S('barrel', facing='north', open=False)), (13, 2, 14, 'green_carpet')):
        t.set(x, y, z, b)
    # nets hung up to dry on a long rack
    for i, x in enumerate(range(11, 18)):
        post = i % 3 == 0
        for y in (1, 2, 3):
            if post:
                t.set(x, y, 5, 'spruce_fence')
            elif y > 1:
                t.set(x, y, 5, 'cobweb')
        t.set(x, 4, 5, slab('spruce_slab'))
    # rowing boat, keel up
    for x in range(4, 9):
        end = x in (4, 8)
        if not end:
            t.set(x, 1, 14, stairs('spruce_stairs', 'south'))
            t.set(x, 1, 16, stairs('spruce_stairs', 'north'))
        t.set(x, 1, 15, stairs('spruce_stairs', 'east' if x == 4 else 'west') if end else 'spruce_planks')
        if not end:
            t.set(x, 2, 15, slab('dark_oak_slab'))
    for x, z in ((15, 15), (4, 10)):
        t.set(x, 1, z, 'spruce_fence')
        t.set(x, 2, z, 'spruce_fence')
        t.set(x, 3, z, lantern(False))
    clear(t, {(x, z) for x, z in cells if 0 <= x < SHORE and 0 <= z < SHORE}, 5)
    for x, z, side in ((0, mid, 'west'), (SHORE - 1, mid, 'east'), (mid, 0, 'north'), (mid, SHORE - 1, 'south')):
        connect(t, x, z, side, 'sea', final='sand', name=NAME)
    connect_fences(t)
    blocks, t.blocks = t.blocks, {}
    for (x, y, z), block in blocks.items():
        t.blocks[(x, y + BANK, z)] = block
        if y == 0:
            t.set(x, 0, z, 'sandstone')                                             # carries the sand over water and caves
            for below in range(1, BANK):
                t.set(x, below, z, 'sand')
    return t


# ---------------------------------------------------------------- sea
MID = 12


def pile(t, x, z, top, wood='spruce_log'):
    for y in range(0, top + 1):
        t.set(x, y, z, log(wood))


def stage(t, outer, inner):
    """Steps out of the water up to the deck: a block level with the surface, a stair one higher. The way finding of the villagers climbs one
    block from cell to cell, and a slab on the surface counts as two: with anything higher nobody who fell in gets back."""
    (x0, z0), (x1, z1) = outer, inner
    t.set(x0, W, z0, 'spruce_planks')
    t.set(x1, W, z1, 'spruce_planks')
    t.set(x1, W + 1, z1, stairs('spruce_stairs', next(side for side, d in SIDES.items() if d == (x1 - x0, z1 - z0))))
    for x, z, low in ((x0, z0, W + 1), (x1, z1, W + 2)):
        for y in range(low, DECK + 3):
            t.set(x, y, z, AIR)


STAGES = ((5, -1), (6, -1), (3, 1), (28, 1), (29, 1))                               # x of the jetty and side


def jetty(t):
    """crooked and mended with boards of other woods; posts and a rail at both edges.
    Whole blocks only: below a board of half a block villagers who swim get pushed into the gap and never come out."""
    rnd = random.Random(21)
    way = trail(((0, MID), (7, MID - 2), (15, MID + 1), (24, MID - 1), (33, MID + 2)), 3.0, 22) | rect(9, MID, 10, MID + 5)
    way = {(x, z) for x, z in way if x >= 0}
    for x, z in sorted(way):
        v = rnd.random()
        t.set(x, DECK, z, 'spruce_planks' if v < 0.62 else 'stripped_spruce_wood' if v < 0.8 else 'dark_oak_planks')
    rim = sorted(c for c in ring(way) if c[0] > 0 and any((c[0] + dx, c[1] + dz) in way for dx, dz in SIDES.values()))
    posts = []
    for x, z in sorted(rim, key=lambda c: (c[0], c[1])):
        if all(math.hypot(x - a, z - b) > 3.4 for a, b in posts) and x < 32 and not (7 < x < 13 and z > MID) and (x, 1 if z > MID else -1) not in STAGES:
            posts.append((x, z))
            top = DECK + rnd.choice((0, 1, 1))
            pile(t, x, z, top)
            if len(posts) % 3 == 1:
                t.set(x, top + 1, z, lantern(False))
    for x, z in rim:                                                                # rail; open where the cutter lies
        if (x, z) not in posts and 1 < x < 32 and not (20 <= x <= 23 and z < MID):
            t.set(x, DECK, z, log('stripped_spruce_log', 'x'))
            t.set(x, DECK + 1, z, 'spruce_fence')
    for x, side in STAGES:
        z = MID
        while (x, z) in way or (x, z + side) in way:
            z += side
        stage(t, (x, z + side), (x, z))
    for z in (MID + 3, MID + 4):                                                    # and on both sides of the way to the boathouse
        stage(t, (7, z), (8, z))
        stage(t, (12, z), (11, z))
    # up from the beach, wherever it ends
    for z in (MID - 1, MID, MID + 1):
        for x, top in ((0, DECK - 1), (1, DECK)):
            t.set(x, top, z, stairs('spruce_stairs', 'east'))
            for y in range(W - 3, top):
                t.set(x, y, z, 'cobblestone')
        way |= {(0, z), (1, z)}
    return way


def cutter(t, x0, z0):
    """19 long, bow to the open sea, moored on its south side; mast with a sail, wheelhouse, hold with the goods."""
    length, rnd = 19, random.Random(31)
    def half(i, y):
        """half of the beam at frame i: round stern, long bow; narrower below the water"""
        f = i / (length - 1)
        width = 3.1 * min(1.0, 0.68 + f * 1.6) if f < 0.5 else 3.1 * math.sqrt(max(0.0, 1 - ((f - 0.5) / 0.5) ** 2.4))
        return width - {0: 1.7, 1: 0.7}.get(y, 0) + (0.25 if y > 2 else 0)
    def sheer(i):
        """height of the rail over the keel"""
        f = i / (length - 1)
        return 5 + (1 if f > 0.68 or f < 0.12 else 0) + (1 if f > 0.9 else 0)
    keel = W - 2                                                                    # so the deck is level with the jetty
    hull = {}
    for y in range(0, 8):
        for i in range(length):
            if y <= sheer(i) and not (y == 0 and not 3 <= i <= 13) and not (y == 1 and i in (0, 17, 18)):
                for z in range(-4, 5):
                    if abs(z) <= half(i, y) + 0.3:
                        hull[(i, y, z)] = True
    deck_y = 4                                                                      # boards, one above the water
    for i, y, z in hull:
        shell = (i, y - 1, z) not in hull or any((i + dx, y, z + dz) not in hull for dx, dz in SIDES.values())
        x, h, zz = x0 + i, keel + y, z0 + z
        if shell:
            if y == sheer(i):
                kind = 'stripped_spruce_wood'
            else:
                kind = ('dark_oak_wood', 'dark_oak_wood', 'red_terracotta', 'dark_oak_planks', 'warped_planks')[min(y, 4)]
            t.set(x, h, zz, kind)
        elif y == deck_y:
            t.set(x, h, zz, 'spruce_planks' if (z + 9) % 3 else 'stripped_oak_wood')
        else:
            t.set(x, h, zz, AIR)
            if y > deck_y:
                for up in range(1, 3):
                    t.set(x, h + up, zz, AIR)
    dy = keel + deck_y
    for i in (9, 10):                                                               # way on board from the jetty
        for z in range(2, 7):
            if z > 3:
                if t.get(x0 + i, DECK, z0 + z) is None:
                    t.set(x0 + i, DECK, z0 + z, 'spruce_planks')
                t.set(x0 + i, DECK + 2, z0 + z, AIR)
            t.set(x0 + i, DECK + 1, z0 + z, AIR)
    # hold: a hatch, ladder, goods, the hidden chest in the bow
    for i in (6, 7):
        for z in (0, 1):
            t.set(x0 + i, dy, z0 + z, trapdoor('spruce_trapdoor', 'east', 'top', False))
    for y in (keel + 1, keel + 2, keel + 3):
        t.set(x0 + 6, y, z0, S('ladder', facing='east', waterlogged=False))
        t.set(x0 + 5, y, z0, 'spruce_planks')
    for i, y, z, b in ((8, 1, -1, BARREL), (9, 1, -1, 'spruce_planks'), (9, 2, -1, BARREL), (9, 1, 1, S('hay_block', axis='z')), (10, 1, 1, BARREL),
                       (11, 1, 0, 'spruce_planks')):
        t.set(x0 + i, keel + y, z0 + z, b)
    t.set(x0 + 12, keel + 1, z0, S('chest', facing='west', type='single', waterlogged=False), {'id': 'minecraft:chest', 'LootTable': f'{NS}:chests/{NAME}'})
    t.set(x0 + 8, dy - 1, z0, lantern())
    # wheelhouse
    for i in range(1, 5):
        for z in range(-1, 2):
            edge = i in (1, 4) or z != 0
            for y in (1, 2):
                if edge:
                    t.set(x0 + i, dy + y, z0 + z, 'spruce_planks' if y == 1 else 'glass' if (i in (2, 3) or z == 0) else 'stripped_spruce_wood')
                else:
                    t.set(x0 + i, dy + y, z0 + z, AIR)
    for i in range(0, 6):
        for z in range(-2, 3):
            t.set(x0 + i, dy + 3, z0 + z, slab('dark_oak_slab'))
    t.set(x0 + 2, dy + 1, z0, BARREL)
    t.set(x0 + 2, dy + 2, z0, lantern(False))
    for z in (-2, 2):                                                               # lights at the stern
        t.set(x0 + 5, dy + 4, z0 + z, lantern(False)) if t.get(x0 + 5, dy + 4, z0 + z) is None else None
    t.set(x0 + 4, dy + 1, z0, door('spruce_door', 'west', 'lower'))
    t.set(x0 + 4, dy + 2, z0, door('spruce_door', 'west', 'upper'))
    # mast, boom, gaff and a patched sail with a belly
    mast, top = 11, dy + 15
    for y in range(keel + 1, top + 1):
        t.set(x0 + mast, y, z0, log('stripped_spruce_log'))
    t.set(x0 + mast, top + 1, z0, 'spruce_fence')
    for i in range(1, 10):
        t.set(x0 + mast - i, dy + 4, z0, log('stripped_spruce_log', 'x'))
    n = noise(33, 2.6)
    for i in range(1, 10):
        peak = dy + 11 + round(i * 0.35)
        for y in range(dy + 5, peak + 1):
            f = (y - dy - 5) / (peak - dy - 5)
            if i > 9.4 - 3.2 * f:
                continue
            belly = 1 if 0.12 < f < 0.8 and 2 <= i <= 7 else 0
            v = n(i, y) + rnd.uniform(-0.1, 0.1)
            t.set(x0 + mast - i, y, z0 - belly, 'light_gray_wool' if v > 0.72 else 'brown_wool' if v < 0.16 else 'white_wool')
    for i in range(1, 7):                                                           # gaff along the upper edge
        t.set(x0 + mast - i, dy + 12 + round(i * 0.35), z0, 'spruce_fence')
    # bowsprit and jib
    for i in range(length - 1, length + 4):
        t.set(x0 + i, keel + 7, z0, log('stripped_spruce_log', 'x'))
    for i in range(1, 9):
        low, high = keel + 8 + (i < 3), top - 2 - round(i * 1.35)
        for y in range(low, high + 1):
            if i <= 7:
                t.set(x0 + mast + 1 + i, y, z0 + (1 if 2 <= i <= 5 and y < high - 1 else 0), 'white_wool' if n(y, i) < 0.7 else 'light_gray_wool')
    # pennant, anchor chain at the bow
    for i, y in ((1, 0), (2, 0), (3, 0), (1, 1), (2, 1)):
        t.set(x0 + mast - i, top + y, z0, 'red_wool')
    for y in range(W + 1, keel + 6):
        for z in range(z0 - 3, z0):
            if t.get(x0 + 16, y, z) is None and t.get(x0 + 16, y, z + 1) not in (None, AIR, CHAIN):
                t.set(x0 + 16, y, z, CHAIN)
    # half unloaded: goods on deck, one crate on the hook over the jetty, high enough to walk below it
    for i, y, z, b in ((13, 1, 1, BARREL), (13, 1, 0, 'spruce_planks'), (14, 1, 0, BARREL), (13, 2, 0, 'green_carpet'), (14, 2, 0, 'green_carpet')):
        t.set(x0 + i, dy + y, z0 + z, b)
    for z in range(1, 7):
        t.set(x0 + mast, dy + 8, z0 + z, log('stripped_spruce_log', 'z') if z < 6 else 'spruce_fence')
    for y in (5, 6, 7):
        t.set(x0 + mast, dy + y, z0 + 5, CHAIN)
    t.set(x0 + mast, dy + 4, z0 + 5, BARREL)
    t.set(x0 + mast, dy + 3, z0 + 5, trapdoor('spruce_trapdoor', 'north', 'top', False))


def boathouse(t, x0, z0):
    """On a quay of old stones, open to the sea; a dock with water inside, at the back the room of the two dealers.
    No water below the floor: whoever swims to his bed or scales would end up right below them and stay there."""
    rnd, n = random.Random(41), noise(42, 2.6)
    x1, z1 = x0 + 12, z0 + 9
    dock = rect(x0 + 6, z0 + 3, x1, z1 - 3)
    floor = rect(x0, z0, x1, z1) - dock
    for x, z in floor:
        t.set(x, DECK, z, 'spruce_planks' if n(x, z) < 0.6 else 'stripped_spruce_wood')
        for y in range(0, DECK):
            v = n(x + y, z - y) + rnd.uniform(-0.15, 0.15)
            t.set(x, y, z, 'mossy_cobblestone' if v < 0.35 else 'cobblestone' if v < 0.65 else 'andesite' if v < 0.8 else 'stone')
    for x in (x0, x0 + 4, x0 + 8, x1):
        for z in (z0, z1):
            pile(t, x, z, DECK + 4)
    for x, z in ((x0, z0 + 5), (x0 + 5, z0 + 3), (x0 + 5, z1 - 3), (x1, z0 + 2), (x1, z1 - 2)):
        pile(t, x, z, DECK - 1)
    for x, z in dock:                                                               # also where the house stands on the beach
        for y in (W - 2, W - 1, W, W + 1, W + 2):
            t.set(x, y, z, 'sand' if y < W - 1 else S('water', level=0) if y <= W else AIR)
    for x, z in floor | dock:
        for y in range(DECK + 1, DECK + 5):
            if t.get(x, y, z) != log('spruce_log'):
                t.set(x, y, z, AIR)
    # walls: weathered boards, gaps towards the sea
    walls = {(x, z) for x, z in rect(x0, z0, x1, z1) if z in (z0, z1) or x == x0}
    way_in = {(x0 + 5, z0), (x0 + 6, z0)}
    for x, z in sorted(walls):
        for y in range(DECK + 1, DECK + 5):
            if t.get(x, y, z) != log('spruce_log') and not ((x, z) in way_in and y < DECK + 3):
                v = n(x + z, y * 2) + rnd.uniform(-0.2, 0.2)
                t.set(x, y, z, 'spruce_planks' if v < 0.55 else 'stripped_spruce_wood' if v < 0.8 else 'dark_oak_planks')
    for x, z, side in ((x0 + 2, z0, 'north'), (x0 + 10, z0, 'north'), (x0 + 2, z1, 'south'), (x0 + 6, z1, 'south'), (x0 + 10, z1, 'south')):
        t.set(x, DECK + 2, z, 'glass')
        dx, dz = SIDES[side]
        t.set(x - 1, DECK + 2, z + dz, trapdoor('dark_oak_trapdoor', side))
        t.set(x + 1, DECK + 2, z + dz, trapdoor('dark_oak_trapdoor', side))
    # roof: steep, a little hollow in the middle of the ridge, darker towards the eaves
    heights, cz, cx = {}, (z0 + z1) / 2, (x0 + x1) / 2
    for x, z in rect(x0 - 1, z0 - 2, x1 + 2, z1 + 2):
        e = 6.5 - abs(z - cz)
        heights[(x, z)] = DECK + 4.0 + 0.55 * e + 0.055 * e * e + 0.9 * ((x - cx) / 7) ** 2 * e / 6.5
    roof(t, heights, 43, moss=0.12, wood=('dark_oak', 'spruce', 'dark_oak', 'cobbled_deepslate'), trim='spruce')
    for x in (x0, x1):                                                              # gables: closed at the back, a beam and a window to the sea
        for z in range(z0, z1 + 1):
            y = DECK + 5
            while y < heights[(x, z)] - 1 and t.get(x, y, z) in (None, AIR):
                if x == x0 or y > DECK + 5:
                    t.set(x, y, z, 'spruce_planks')
                elif y == DECK + 5:
                    t.set(x, y, z, log('stripped_spruce_log', 'z'))
                y += 1
    for z in range(z0 + 3, z1 - 2):
        stage(t, (x0 + 7, z), (x0 + 6, z))
    for x in range(x0 + 9, x0 + 13):                                                # the dinghy
        end = x in (x0 + 9, x0 + 12)
        t.set(x, W, z0 + 5, 'spruce_planks')
        if end:
            t.set(x, W + 1, z0 + 5, slab('dark_oak_slab'))
        else:
            for z, side in ((z0 + 4, 'south'), (z0 + 6, 'north')):
                t.set(x, W, z, stairs('spruce_stairs', side, 'top'))
                t.set(x, W + 1, z, slab('dark_oak_slab'))
    for x, hinge in ((x0 + 5, 'left'), (x0 + 6, 'right')):
        t.set(x, DECK + 1, z0, door('spruce_door', 'south', 'lower', hinge))
        t.set(x, DECK + 2, z0, door('spruce_door', 'south', 'upper', hinge))
    # back door towards the beach: without it they stand behind the wall of their room and do not find the way round over the jetty
    t.set(x0, DECK + 1, z0 + 7, door('spruce_door', 'east', 'lower'))
    t.set(x0, DECK + 2, z0 + 7, door('spruce_door', 'east', 'upper'))
    for z in (z0 + 6, z0 + 7):
        for x, top in ((x0 - 1, DECK), (x0 - 2, DECK - 1)):
            t.set(x, top, z, stairs('cobblestone_stairs', 'east'))
            for y in range(W - 4, top):
                t.set(x, y, z, 'cobblestone')
        t.set(x0 - 3, W, z, 'cobblestone')
        for x in range(x0 - 3, x0):
            for y in range(DECK + 1 - (x < x0 - 1), DECK + 4):
                if t.get(x, y, z) is None:
                    t.set(x, y, z, AIR)
    # room at the back: beds, two scales with a step in front of each, stores
    for z, color in ((z0 + 1, 'blue'), (z1 - 1, 'gray')):
        for part, x in (('head', x0 + 1), ('foot', x0 + 2)):
            t.set(x, DECK + 1, z, S(f'{color}_bed', facing='west', occupied=False, part=part), {'id': 'minecraft:bed'})
    for z in (z0 + 4, z0 + 5):
        t.set(x0 + 1, DECK + 1, z, hc('lab_counter', 'east'))
        t.set(x0 + 1, DECK + 2, z, hc('precision_scale', 'east'))
        t.set(x0 + 2, DECK + 1, z, slab('spruce_slab'))
    for x, y, z, b in ((x0 + 8, 1, z1 - 1, BARREL), (x0 + 9, 1, z1 - 1, BARREL), (x0 + 9, 2, z1 - 1, BARREL), (x0 + 10, 1, z1 - 1, 'spruce_planks'),
                       (x0 + 10, 1, z0 + 1, S('hay_block', axis='x')), (x0 + 11, 1, z0 + 1, BARREL)):
        t.set(x, DECK + y, z, b)
    for x in (x0 + 3, x0 + 9):
        t.set(x, DECK + 5, z0 + 4, CHAIN)
        t.set(x, DECK + 4, z0 + 4, lantern())
        y = DECK + 6
        while t.get(x, y, z0 + 4) in (None, AIR):
            t.set(x, y, z0 + 4, CHAIN)
            y += 1


def lighthouse(t, cx, cz):
    """Small and weathered, white with two red bands, on a rock at the end of the jetty"""
    rnd, n = random.Random(51), noise(52, 2.4)
    def stone(x, y, z):
        v = n(x + y * 0.7, z - y * 0.7) + rnd.uniform(-0.12, 0.12)
        return 'mossy_cobblestone' if v < 0.25 else 'cobblestone' if v < 0.42 else 'andesite' if v < 0.62 else 'stone'
    for y in range(0, DECK + 1):
        r = 5.0 + 0.28 * (DECK - y) if y > W - 2 else 6.4 + 0.12 * (W - 2 - y)
        for x, z in blob(cx, cz, r, r * 0.92, 53, 0.17):
            t.set(x, y, z, stone(x, y, z))
    def disc(r):
        return {(x, z) for x in range(cx - 5, cx + 6) for z in range(cz - 5, cz + 6) if math.hypot(x - cx, z - cz) <= r}
    base, top = DECK + 1, DECK + 15
    for y in range(base, top):
        r = 3.3 if y < base + 3 else 2.5
        wall = disc(r)
        inner = disc(1.5)
        for x, z in wall:
            if (x, z) in inner:
                t.set(x, y, z, AIR)
            elif y < base + 1:
                t.set(x, y, z, stone(x, y, z))
            else:
                red = y - base in (5, 6, 10, 11)
                v = rnd.random()
                t.set(x, y, z, ('red_terracotta' if v < 0.75 else 'bricks') if red else ('calcite' if v < 0.6 else 'diorite' if v < 0.75 else 'white_terracotta'))
        if y == base + 2:                                                           # sloped foot
            for x, z in disc(3.3) - disc(2.5):
                side = max(SIDES, key=lambda s: (cx - x) * SIDES[s][0] + (cz - z) * SIDES[s][1])
                t.set(x, y, z, stairs('diorite_stairs', side))
    for x, z in inner:
        t.set(x, DECK, z, 'spruce_planks')
    # gallery, lamp room, copper cap
    for x, z in disc(3.6):
        t.set(x, top, z, 'spruce_planks' if (x, z) in disc(2.5) else slab('dark_oak_slab', 'top'))
        if (x, z) not in disc(2.7):
            t.set(x, top + 1, z, 'spruce_fence')
    for y in (top + 1, top + 2, top + 3):
        for x, z in disc(1.5):
            corner = abs(x - cx) == 1 and abs(z - cz) == 1
            t.set(x, y, z, 'dark_oak_log[axis=y]' if corner else 'glass')
    for y in (top + 1, top + 2, top + 3):
        t.set(cx, y, cz, 'shroomlight' if y == top + 2 else S('dark_oak_fence', waterlogged=False))
    for x, z in disc(2.3):
        t.set(x, top + 4, z, 'oxidized_cut_copper' if (x, z) in disc(1.5) else slab('oxidized_cut_copper_slab'))
    for x, z in disc(1.1):
        t.set(x, top + 5, z, slab('oxidized_cut_copper_slab') if (x, z) != (cx, cz) else 'oxidized_cut_copper')
    t.set(cx, top + 6, cz, S('lightning_rod', facing='up', powered=False, waterlogged=False))
    # door towards the jetty, ladder to the gallery, windows
    for x in range(cx - 3, cx - 1):
        for y in (base, base + 1):
            t.set(x, y, cz, AIR)
    t.set(cx - 2, base, cz, door('spruce_door', 'east', 'lower'))
    t.set(cx - 2, base + 1, cz, door('spruce_door', 'east', 'upper'))
    for y in range(base, top + 1):
        t.set(cx + 1, y, cz, S('ladder', facing='west', waterlogged=False))
        t.set(cx + 2, y, cz, 'calcite' if y < top else 'spruce_planks')
    for y in (top + 1, top + 2):
        t.set(cx + 1, y, cz, AIR)
    for y, x, z in ((base + 4, cx, cz + 2), (base + 8, cx, cz - 2), (base + 12, cx, cz + 2)):
        t.set(x, y, z, 'glass')
    t.set(cx - 1, base + 1, cz + 1, lantern(False))
    t.set(cx - 1, base, cz + 1, BARREL)


def sea():
    t = Template()
    lighthouse(t, 38, MID + 2)
    way = jetty(t)
    cutter(t, 12, MID - 8)
    boathouse(t, 4, MID + 6)
    for x, z in sorted(way):                                                        # room to walk, also where the beach is higher
        for y in range(DECK, DECK + 5):
            if t.get(x, y, z) is None:
                t.set(x, y, z, AIR)
    connect(t, 0, MID, 'west', name=NAME, final='cobblestone')
    state, data = t.blocks.pop((0, 0, MID))
    t.set(0, W, MID, state, data)
    no_magma(t)
    villager(t, 13, DECK + 1, MID + 7, 'dealer', BOATMAN, 'plains')
    villager(t, 8, DECK + 1, MID + 7, 'dealer', FENCE, 'plains')
    connect_fences(t)
    return t


# first offers of the two; prices above what dealers pay for the same goods, nobody can earn between them
BOATMAN = [offer(('cocaine', 1), (EMERALD, 7), 10, 5), offer(('minecraft:cooked_cod', 8), (EMERALD, 1), 16, 2), offer((EMERALD, 14), ('cocaine', 1), 4, 10, quality=2)]
FENCE = [offer((EMERALD, 4), ('cigar', 1), 8, 3), offer(('coca_paste', 2), (EMERALD, 3), 12, 5), offer((EMERALD, 3), ('solvent', 2), 12, 3)]


# ---------------------------------------------------------------- data files (formats of 26.4.1)
def pieces():
    return {'shore': shore(), 'sea': sea()}


def corners(low, high, least, most, padding):
    """`depth` is (height of the land - y) / 128, so it tells land and sea apart"""
    return {'density_function': 'minecraft:overworld/depth', 'acceptable_density': {'min_inclusive': low / 128, 'max_inclusive': high / 128},
            'corners': 'bottom', 'padding': padding, 'required_corners': {'min_inclusive': least, 'max_inclusive': most}}


def pool(piece, constraint, processors):
    return {'fallback': 'minecraft:empty', 'elements': [{'weight': 1, 'element': {
        'element_type': 'minecraft:single_pool_element', 'location': f'{NS}:{NAME}/{piece}', 'processors': processors, 'projection': 'rigid',
        'corner_constraint': constraint}}]}


def loot():
    item = loot_item
    return {'type': 'minecraft:chest', 'random_sequence': f'{NS}:chests/{NAME}', 'pools': [
        {'rolls': {'type': 'minecraft:uniform', 'min': 5, 'max': 8}, 'entries': [
            item('coca_paste', 1, 4, 8), item('dried_coca_leaves', 4, 10, 8), item('cigar', 1, 3, 8), item('solvent', 1, 3, 6), item('raw_opium', 1, 3, 5),
            item('minecraft:emerald', 2, 7, 8), item('minecraft:gold_ingot', 1, 4, 5), item('minecraft:cooked_cod', 2, 6, 5)]},
        {'rolls': 1, 'entries': [item('cocaine', 1, 3, 3), item('dealer_phone', 1, 1, 1), {'type': 'minecraft:empty', 'weight': 2}]}]}


def files():
    """{path below resources: JSON object or bytes}"""
    data = f'data/{NS}'
    out = {f'{data}/structure/{NAME}/{name}.nbt': nbt.dumps(t.root()) for name, t in pieces().items()}
    on_ground = {'processors': [{'processor_type': 'minecraft:gravity', 'heightmap': 'WORLD_SURFACE_WG', 'offset': -1 - BANK}]}
    # shore: bottom at SEA - BANK, with padding 8 the corners are tested 8 below that
    out[f'{data}/worldgen/template_pool/{NAME}/start.json'] = pool('shore', [corners(-40, BANK + 4.5, 2, 2, 8), corners(BANK + 7, BANK + 14, 2, 2, 8)], on_ground)
    out[f'{data}/worldgen/template_pool/{NAME}/sea.json'] = pool('sea', [corners(-60, W - 3, 3, 4, 0), corners(-60, W + 2, 4, 4, 0)], 'minecraft:empty')
    out.update({
        f'{data}/loot_table/chests/{NAME}.json': loot(),
        f'{data}/tags/worldgen/biome/has_structure/{NAME}.json': {'values': ['minecraft:beach']},
        f'{data}/worldgen/structure/{NAME}.json': {
            'type': 'minecraft:jigsaw', 'biomes': f'#{NS}:has_structure/{NAME}', 'max_distance_from_center': 80, 'size': 1, 'spawn_overrides': {},
            'start_height': {'absolute': SEA - BANK + 1}, 'start_pool': f'{NS}:{NAME}/start', 'step': 'surface_structures', 'terrain_adaptation': 'none',
            'use_expansion_hack': False},
        f'{data}/worldgen/structure_set/{NAME}.json': {
            'placement': {'type': 'minecraft:random_spread', 'salt': 264140029, 'separation': 8, 'spacing': 24},
            'structures': [{'structure': f'{NS}:{NAME}', 'weight': 1}]},
    })
    return out


if __name__ == '__main__':
    for name, t in pieces().items():
        print(f'{name}: {t.size()}, {len(t.blocks)} blocks, from {[min(p[i] for p in t.blocks) for i in range(3)]}')
