"""Mushroom grotto below swamp and dark forest (Fabric version only): one template per biome with worldgen files, loot and a hermit.

Called by tools/port/convert_data.py like gen_plantation.py, whose shapes are used here (design rules: skill structures-264).

A dead giant tree stands on a mound, hollow, with an opening at its foot. Inside a spiral way leads down through its roots into a cave: halfway
out onto a balcony with a hanging bridge over a pond to the hut in the cap of a giant mushroom, further down to the floor of the cave with
beds of magic mushrooms and, in the south, an altar with the chest.

Heights: G is the ground of the world, L the level of balcony, bridge and hut, F the floor of the cave (people stand one above).
Everything open is wrapped in a shell of two blocks, so that no water comes in. The inner one is never bare stone or dirt: the game puts springs of
water and lava into those later. Every spot to stand on has light, light() checks it: monsters come where there is none.
"""
import math
import random
from collections import deque

import nbt
from gen_plantation import AIR, EMERALD, NS, SIDES, blob, connect_fences, loot_item, no_magma, noise, offer, pool, rack, rect, ring, villager
from gen_structures import CHAIN, S, Template, lantern, log, slab, stairs

NAME = 'mushroom_grotto'
SX, SZ = 45, 40
F, L, G = 5, 10, 25
TX, TZ = 13, 20                                                                     # the tree
CX, CZ, RX, RZ = 22.5, 20, 20, 16.5                                                 # the cave
HX, HZ = 34, 20                                                                     # the hut
TOP, START = G + 1, math.radians(90)                                                # spiral: begins at the opening in the south ..
PITCH = (TOP - L - 1) / 1.75                                                        # .. and passes the balcony in the east after 1 3/4 turns
LOW = (START + math.tau * (TOP - F - 1) / PITCH) % math.tau                         # where it reaches the floor of the cave
WATER = S('water', level=0)
BARREL = S('barrel', facing='up', open=False)

STYLES = {
    'dark_forest': dict(wood='dark_oak', leaves='dark_oak_leaves', cap='red_mushroom_block', small='brown_mushroom_block', plank='dark_oak', bed='purple', seed=100, kind='plains'),
    'swamp': dict(wood='oak', leaves='oak_leaves', cap='brown_mushroom_block', small='red_mushroom_block', plank='spruce', bed='green', seed=200, kind='swamp'),
}


def polar(x, z, cx=TX, cz=TZ):
    return math.hypot(x - cx, z - cz), math.atan2(z - cz, x - cx) % math.tau


def steps(angle):
    """heights of the spiral above a direction, from the top down (where the feet are)"""
    h = TOP - PITCH * ((angle - START) % math.tau) / math.tau
    while h > F + 0.5:
        yield h
        h -= PITCH


# ---------------------------------------------------------------- cave
def pond_cells(seed):
    return blob(22.5, 22, 4.6, 7.4, seed + 7, 0.16)


def cave(t, p):
    seed = p['seed']
    rnd, bumps, roof = random.Random(seed), noise(seed + 1, 4.0), noise(seed + 2, 3.2)
    area = {c for c in blob(CX, CZ, RX, RZ, seed + 3, 0.09) if 2 <= c[0] < SX - 2 and 2 <= c[1] < SZ - 2}
    # the hut grows out of the wall: from a corner behind it or from below bed and rack the hermit does not find the way round
    area = {(x, z) for x, z in area if not (x > HX - 2 and abs(z - HZ) < 13)}
    pond = pond_cells(seed) & area
    shore = ring(pond) | ring(ring(pond) | pond)
    floor, ceiling = {}, {}
    for x, z in area:
        d = min(1.0, math.hypot((x - CX) / RX, (z - CZ) / RZ))
        flat = (x, z) in shore or polar(x, z)[0] < 7 or math.hypot(x - HX, z - HZ) < 4 or z > 27 and abs(x - 24) < 4
        rise = 0 if flat else round(max(0, d - 0.72) * 9 + 1.3 * bumps(x, z) - 0.4)
        floor[(x, z)] = F + max(0, rise)
        ceiling[(x, z)] = max(floor[(x, z)] + 3, round(F + 4.5 + 10.2 * math.sqrt(max(0, 1 - d * d)) + 2.4 * (roof(x, z) - 0.6)))
    for (x, z), low in floor.items():
        for y in range(low + 1, min(ceiling[(x, z)], G - 6) + 1):
            t.set(x, y, z, AIR)
    for x, z in pond:
        deep = 2 if all((x + dx, z + dz) in pond for dx, dz in SIDES.values()) else 1
        for y in range(F + 1 - deep, F + 1):
            t.set(x, y, z, WATER)
        if deep == 2 and (x * 5 + z * 3) % 17 == 0:                                 # it glows from below
            t.set(x, F - 2, z, 'shroomlight')
    return floor, pond


def shell(t, p):
    """two layers around everything that is open below the ground"""
    seed = p['seed']
    rnd, a, b = random.Random(seed + 20), noise(seed + 21, 3.4), noise(seed + 22, 2.6)
    def pick(x, y, z, up, down):
        v = a(x + y * 0.6, z - y * 0.6) + rnd.uniform(-0.1, 0.1)
        w = b(x - y * 0.5, z + y * 0.8)
        if up == WATER:
            return 'mud' if v < 0.5 else 'clay' if w < 0.4 else 'moss_block'
        if up:                                                                      # floor
            return 'moss_block' if v < 0.42 else 'mycelium' if v < 0.62 else 'podzol' if w < 0.6 else 'mud'
        if down:                                                                    # ceiling
            return 'rooted_dirt' if v < 0.45 else 'moss_block' if v < 0.68 else 'packed_mud'
        return 'mossy_cobblestone' if v < 0.36 else 'moss_block' if v < 0.52 else 'cobblestone' if w < 0.45 else 'packed_mud' if w < 0.7 else 'rooted_dirt'
    is_open = lambda c: t.get(*c) in (AIR, WATER)
    around = [(0, 1, 0), (0, -1, 0), *((dx, 0, dz) for dx, dz in SIDES.values())]
    inner = {}
    for (x, y, z), (state, _) in list(t.blocks.items()):
        if state in (AIR, WATER):
            for dx, dy, dz in around:
                c = (x + dx, y + dy, z + dz)
                if t.get(*c) is None and c not in inner and c[1] < G:
                    up, down = t.get(c[0], c[1] + 1, c[2]), t.get(c[0], c[1] - 1, c[2])
                    inner[c] = pick(*c, up if up in (AIR, WATER) else None, down == AIR)
    for c, state in sorted(inner.items()):
        t.set(*c, state)
    for x, y, z in inner:
        for dx, dy, dz in around:
            if t.get(x + dx, y + dy, z + dz) is None and y + dy < G - 3:
                t.set(x + dx, y + dy, z + dz, 'stone' if y + dy < G - 8 else 'dirt')


# ---------------------------------------------------------------- tree with the way down
def tree(t, p):
    seed, wood = p['seed'], f"minecraft:{p['wood']}_wood[axis=y]"
    rnd, n = random.Random(seed + 40), noise(seed + 41, 2.0)
    lobes = lambda a: 0.35 * math.sin(5 * a + seed) + 0.25 * math.sin(3 * a + 1)
    rim = lambda a, r=4: G + 13 + 2.8 * math.sin(a + 2) + 0.7 * math.sin(3 * a) - 1.6 * max(0, r - 3.6)      # broken off, highest at the inner edge
    near = [(x, z) for x in range(TX - 9, TX + 10) for z in range(TZ - 9, TZ + 10)]
    # mound, on the water of a swamp or on uneven ground; no open earth in front of the opening
    for x, z in blob(TX + 0.5, TZ + 0.5, 7.8, 7.4, seed + 42, 0.14):
        for y in range(G - 4, G + 1):
            if t.get(x, y, z) is None:
                t.set(x, y, z, 'dirt' if y < G else 'podzol' if n(x, z) < 0.55 else 'moss_block')
        for y in range(G + 1, G + 6):
            if t.get(x, y, z) is None:
                t.set(x, y, z, AIR)
    for x, z in near:
        r, a = polar(x, z)
        for y in range(F, G + 18):
            flare = 2.6 * math.exp(-abs(y - G) / 1.1) * (0.55 + 0.45 * math.sin(5 * a + seed)) if y >= G else 1.4 * math.exp(-(y - F) / 1.3) if y < L else 0
            outer = (4.9 - (y - G) * 0.025 if y >= G else 4.3) + lobes(a) + flare
            if r > outer or y > rim(a, r) and y >= G:
                continue
            if 0.8 <= r <= 3.0 and y > F:
                t.set(x, y, z, AIR)
            elif y < G and r <= 3.8 and r > 0.8:
                v = n(x + y, z - y)
                t.set(x, y, z, 'packed_mud' if v < 0.35 else 'rooted_dirt' if v < 0.6 else wood)
            elif r > 0.8 or y <= G:
                t.set(x, y, z, wood if y >= G or n(x - y, z) < 0.8 else 'mossy_cobblestone')
            else:
                t.set(x, y, z, AIR)
    # the way: half steps around the root in the middle
    for x, z in near:
        r, a = polar(x, z)
        if not 0.8 <= r <= 3.0:
            continue
        for h in steps(a):
            for level in (L + 1, F + 1):                                            # landings in front of the ways out
                if abs(h - level) <= 0.55:
                    h = level
            half = round(h * 2) / 2
            y = math.floor(half)
            t.set(x, y - 1, z, f"{p['plank']}_planks" if rnd.random() < 0.5 else 'packed_mud')
            if half > y:
                t.set(x, y, z, slab(f"{p['plank']}_slab"))
    # beside the first step it is a long way down: rail
    for x, z in near:
        r, a = polar(x, z)
        back = (START - a) % math.tau
        if 0.8 <= r <= 3.0 and back < 1.2 and back > 0:
            t.set(x, G, z, f"{p['plank']}_planks")
            if back > 0.55:
                t.set(x, G + 1, z, f"{p['plank']}_fence")
    # openings: into the tree, onto the balcony, to the floor of the cave
    for level, angle, wide in ((G + 1, START, 1.3), (L + 1, 0.0, 1.4), (F + 1, LOW, 1.3)):
        ux, uz = math.cos(angle), math.sin(angle)
        for x, z in near:
            along, across = (x - TX) * ux + (z - TZ) * uz, abs(-(x - TX) * uz + (z - TZ) * ux)
            if 2.6 < along < 9 and across <= wide and polar(x, z)[0] > 3.0:
                for y in range(level, level + (4 if across < 0.8 and level > G else 3)):
                    t.set(x, y, z, AIR)
                if along < 6.2 or level > G:
                    t.set(x, level - 1, z, 'packed_mud' if level != L + 1 else f"{p['plank']}_planks")
    # light in the wall of the shaft
    for i in range(9):
        a, y = START + 0.9 + i * 1.75, G + 1 - i * 2.2
        x, z = round(TX + 3.5 * math.cos(a)), round(TZ + 3.5 * math.sin(a))
        if y > F + 2 and t.get(x, round(y), z) not in (None, AIR):
            t.set(x, round(y), z, 'shroomlight')
    # what is left of the crown
    leaves = S(p['leaves'], distance=1, persistent=True, waterlogged=False)
    for a, length, y0, rise in ((0.2, 7, G + 9, 4), (1.9, 6, G + 8, 4), (3.1, 6, G + 7, 5), (4.7, 6, G + 10, 4)):
        ex, ez, ey = TX + math.cos(a) * (3.5 + length), TZ + math.sin(a) * (3.5 + length), y0 + rise
        for i in range(length * 2 + 1):
            f = i / (length * 2)
            c = (round(TX + math.cos(a) * (3.5 + length * f)), round(y0 + rise * f * f), round(TZ + math.sin(a) * (3.5 + length * f)))
            t.set(*c, wood)
            if f < 0.5:
                t.set(c[0], c[1] - 1, c[2], wood)
        for x in range(round(ex) - 5, round(ex) + 6):
            for z in range(round(ez) - 5, round(ez) + 6):
                for y in range(ey - 2, ey + 4):
                    d = math.hypot((x - ex) / 4.0, (z - ez) / 3.7, (y - ey - 0.5) / 2.0)
                    if d < 1 + rnd.uniform(-0.25, 0.05) and t.get(x, y, z) is None:
                        t.set(x, y, z, leaves)
    # moss and vines on the bark, mushrooms like shelves
    for (x, y, z), (state, _) in sorted(t.blocks.items()):
        if y > G + 1 and state == wood and polar(x, z)[0] < 7:
            for side, (dx, dz) in SIDES.items():
                if t.get(x + dx, y, z + dz) in (None, AIR) and polar(x + dx, z + dz)[0] > 4.4:
                    v = n(x * 1.3 + y * 0.5, z * 1.3 - y * 0.5)
                    if v > 0.72:
                        t.set(x + dx, y, z + dz, S('vine', up=False, **{s: s == {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}[side] for s in SIDES}))
                    elif v < 0.2 and rnd.random() < 0.25 and y < G + 9:
                        t.set(x + dx, y, z + dz, p['small'])
                    break
    # mushrooms show the way
    for x, z in sorted(blob(TX + 0.5, TZ + 0.5, 7.4, 7.0, seed + 42, 0.14)):
        if t.get(x, G + 1, z) == AIR and t.get(x, G, z) in ('minecraft:podzol', 'minecraft:moss_block'):
            v = rnd.random()
            if v < 0.1 and t.get(x, G, z) == 'minecraft:podzol':
                t.set(x, G + 1, z, S(f'{NS}:magic_mushroom', age=2))
            elif v < 0.2:
                t.set(x, G + 1, z, rnd.choice(('brown_mushroom', 'red_mushroom')) if t.get(x, G, z) == 'minecraft:podzol' else 'moss_carpet')
            elif v < 0.34:
                t.set(x, G + 1, z, 'fern')


def balcony(t, p):
    """planks around the tree at the height of the hut, rail at the edge, and the bridge that sags over the pond"""
    planks = f"{p['plank']}_planks"
    deck = set()
    for x in range(TX, TX + 8):
        for z in range(TZ - 7, TZ + 8):
            r, a = polar(x, z)
            if 3.0 < r <= 6.3 and (a < 1.0 or a > math.tau - 1.0):
                deck.add((x, z))
                if t.get(x, L, z) in (None, AIR):
                    t.set(x, L, z, planks)
                for y in range(L + 1, L + 4):
                    if r > 4.9:
                        t.set(x, y, z, AIR)
    for x, z in deck:
        if any((x + dx, z + dz) not in deck for dx, dz in SIDES.values()) and polar(x, z)[0] > 5 and not (abs(z - TZ) <= 1):
            t.set(x, L + 1, z, f"{p['plank']}_fence")
    start, end = max(x for x, z in deck if z == TZ) + 1, HX - 6
    for x in range(start, end + 1):
        f = (x - start) / (end - start)
        top = round((L + 1 - 1.5 * math.sin(math.pi * f) ** 0.8) * 2) / 2
        y = math.floor(top)
        for z in range(TZ - 1, TZ + 2):
            if top > y:
                t.set(x, y, z, slab(f"{p['plank']}_slab"))
            else:
                t.set(x, y - 1, z, slab(f"{p['plank']}_slab", 'top'))
        for z in (TZ - 2, TZ + 2):                                                  # ropes
            t.set(x, y - (top == y), z, log(f"stripped_{p['wood']}_log", 'x'))
            t.set(x, y - (top == y) + 1, z, f"{p['plank']}_fence")
    # short way down to the floor: over the balcony and through the tree is too far for the hermit to find home
    for x in (end - 3, end - 2):
        for i in range(5):
            z, y = TZ - 2 - i, L - 1 - i
            if i < 4:
                t.set(x, y, z, stairs(f"{p['plank']}_stairs", 'south') if i else f"{p['plank']}_planks")
            for low in range(F - 1, min(y, F + 1) if i == 4 else y):
                t.set(x, low, z, 'mossy_cobblestone')
            for up in range(y + 1, L + 3):
                t.set(x, up, z, AIR)
            if i == 4:
                t.set(x, F, z, 'mossy_cobblestone')
    for x in (start, end):
        for z in (TZ - 2, TZ + 2):
            for y in range(L, L + 3):
                t.set(x, y, z, log(f"{p['wood']}_log"))
            t.set(x, L + 3, z, lantern(False))


# ---------------------------------------------------------------- mushrooms
def stem(t, x, z, y0, y1, r):
    for dx in range(-3, 4):
        for dz in range(-3, 4):
            for y in range(y0, y1 + 1):
                if math.hypot(dx, dz) <= r + (0.7 if y <= y0 + 1 and r > 1 else 0):
                    t.set(x + dx, y, z + dz, 'mushroom_stem')


def mushroom(t, x, z, floor, high, r, kind, glow='shroomlight'):
    """round cap, hanging a little at the edge, light below it"""
    base = floor[(x, z)] + 1
    top = base + high
    for dx in range(-r - 1, r + 2):
        for dz in range(-r - 1, r + 2):
            d = math.hypot(dx, dz) / (r + (0.35 if r > 1 else 0.5))
            if d > 1:
                continue
            y = top + round(math.sqrt(1 - d * d) * r * 0.62)
            low = top - (1 if d > 0.82 and r > 2 else 0)
            for yy in range(low if d > 0.62 else y, y + 1):
                if t.get(x + dx, yy, z + dz) == AIR:
                    t.set(x + dx, yy, z + dz, kind)
    stem(t, x, z, base, top - 1 + (r > 2), 0.6 if r < 4 else 1.0)
    if glow:
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))[:2 + (r > 2) * 2]:
            y = top + (r > 2)
            if t.get(x + dx, y, z + dz) in (AIR, f'minecraft:{kind}'):
                t.set(x + dx, y, z + dz, glow)


def hut(t, p):
    """room in the cap of the biggest mushroom, its door looks at the bridge"""
    rnd, cap, planks = random.Random(p['seed'] + 60), p['cap'], f"{p['plank']}_planks"
    stem(t, HX, HZ, F + 1, L - 1, 1.9)
    spots = [(a, e) for a, e in ((0.3, 0.5), (1.3, 0.75), (2.2, 0.4), (3.9, 0.55), (5.0, 0.8), (5.7, 0.35), (4.4, 1.2), (1.9, 1.25), (0.2, 1.15))]
    for x in range(HX - 8, HX + 9):
        for z in range(HZ - 8, HZ + 9):
            r, a = polar(x, z, HX, HZ)
            for y in range(L - 1, L + 8):
                out = math.hypot(r / 6.8, (y - L) / 6.4)
                into = math.hypot(r / 5.75, (y - L) / 5.3)
                if y == L - 1:
                    if 5.6 < r <= 6.9:
                        t.set(x, y, z, cap)
                elif y == L and r <= 5.8:
                    t.set(x, y, z, planks if (x + z * 2) % 5 else f"stripped_{p['wood']}_wood")
                elif out <= 1 and into >= 1:
                    e = math.atan2(y - L, r)
                    white = any(math.hypot((abs(a - sa) if abs(a - sa) < math.pi else math.tau - abs(a - sa)) * math.cos(e), e - se) < 0.24 for sa, se in spots)
                    t.set(x, y, z, 'mushroom_stem' if white else cap)
                elif out <= 1:
                    t.set(x, y, z, AIR)
    for x in range(HX - 7, HX - 3):                                                 # way in
        for z in (HZ - 1, HZ, HZ + 1):
            for y in (L + 1, L + 2):
                t.set(x, y, z, AIR)
            t.set(x, L, z, planks)
        t.set(x, L + 3, HZ, AIR)
        for z in (HZ - 2, HZ + 2):
            for y in (L + 1, L + 2):
                if t.get(x, y, z) == AIR and x < HX - 4:
                    t.set(x, y, z, 'mushroom_stem')
    for a in (0.0, 1.05, -1.05, 2.0, -2.0):                                         # windows
        for r in (4.8, 5.3, 5.8, 6.3):
            x, z = round(HX + r * math.cos(a)), round(HZ + r * math.sin(a))
            if t.get(x, L + 2, z) in (f'minecraft:{cap}', 'minecraft:mushroom_stem'):
                t.set(x, L + 2, z, 'orange_stained_glass')
    # inside
    rack(t, HX + 2, L + 1, HZ + 3, 'north', 'west', ('dried_magic_mushroom', 'magic_mushroom', 'magic_mushroom'))
    for part, dx in (('head', 3), ('foot', 2)):
        t.set(HX + dx, L + 1, HZ - 1, S(f"{p['bed']}_bed", facing='east', occupied=False, part=part), {'id': 'minecraft:bed'})
    for x, y, z, b in ((HX - 1, 1, HZ - 4, BARREL), (HX, 1, HZ - 4, 'bookshelf'), (HX + 1, 1, HZ - 4, 'bookshelf'), (HX, 2, HZ - 4, 'potted_brown_mushroom'), (HX - 1, 2, HZ - 4, lantern(False)),
                       (HX + 4, 1, HZ + 1, BARREL), (HX + 4, 2, HZ + 1, 'potted_red_mushroom'), (HX - 2, 1, HZ + 3, S(f'{NS}:bean_bag', facing='north', color=p['bed'])),
                       (HX, 1, HZ, 'purple_carpet'), (HX + 1, 1, HZ, 'purple_carpet'), (HX, 1, HZ + 1, 'purple_carpet'), (HX + 1, 1, HZ + 1, 'purple_carpet')):
        t.set(x, L + y, z, b)
    y = L + 5
    while t.get(HX, y, HZ) == AIR:
        t.set(HX, y, HZ, CHAIN)
        y += 1
    t.set(HX, L + 4, HZ, lantern())


# ---------------------------------------------------------------- floor of the cave
def altar(t, p, floor):
    """steps of old stone in the south, candles, magic mushrooms and the chest"""
    x0, z0 = 24, 32
    for x, z in blob(x0, z0, 3.7, 3.0, p['seed'] + 80, 0.08):
        if (x, z) not in floor:
            continue
        for y in range(F + 1, F + 8):
            if t.get(x, y, z) is not None:
                t.set(x, y, z, AIR)
        inner = math.hypot(x - x0, (z - z0) * 1.2) < 2.3
        t.set(x, F, z, 'mossy_stone_bricks')
        t.set(x, F + 1, z, 'mossy_stone_bricks' if inner else slab('mossy_stone_brick_slab'))
    y = F + 2
    t.set(x0, F + 1, z0, 'chiseled_stone_bricks')
    t.set(x0, y, z0, S('chest', facing='north', type='single', waterlogged=False), {'id': 'minecraft:chest', 'LootTable': f'{NS}:chests/{NAME}'})
    for x, z in ((x0 - 2, z0), (x0 + 2, z0)):
        t.set(x, F + 1, z, 'mycelium')
        t.set(x, y, z, S(f'{NS}:magic_mushroom', age=2))
    for x, z, n, c in ((x0 - 1, z0 + 1, 4, 'purple'), (x0 + 1, z0 + 1, 3, 'magenta'), (x0 - 1, z0 - 1, 2, 'magenta'), (x0 + 1, z0 - 1, 3, 'purple')):
        t.set(x, y, z, S(f'{c}_candle', candles=n, lit=True, waterlogged=False))
    for x in (x0 - 4, x0 + 4):                                                      # two standing stones with crystals
        if (x, z0) in floor:
            for y in range(floor[(x, z0)], F + 4):
                t.set(x, y, z0, 'mossy_stone_bricks' if y < F + 3 else 'amethyst_block')
            t.set(x, F + 4, z0, S('amethyst_cluster', facing='up', waterlogged=False))


def beds(t, p, floor):
    """two beds of mycelium between logs, where the hermit grows his mushrooms"""
    rnd = random.Random(p['seed'] + 90)
    for x0, z0 in ((21, 8), (28, 8)):
        for x, z in rect(x0 - 1, z0 - 1, x0 + 4, z0 + 3):
            for y in range(F + 1, F + 5):
                if t.get(x, y, z) is not None or y < F + 3:
                    t.set(x, y, z, AIR)
            edge = x in (x0 - 1, x0 + 4) or z in (z0 - 1, z0 + 3)
            for y in range(F - 1, F + 1):
                t.set(x, y, z, 'podzol' if y == F else 'packed_mud')
            if edge:
                t.set(x, F + 1, z, slab(f"{p['wood']}_slab") if z == z0 + 3 else log(f"{p['wood']}_log", 'x' if z == z0 - 1 else 'z'))
            else:
                t.set(x, F, z, 'mycelium')
                if rnd.random() < 0.62:
                    t.set(x, F + 1, z, S(f'{NS}:magic_mushroom', age=rnd.choice((1, 2, 2))))
        t.set(x0 - 1, F + 2, z0 - 1, lantern(False))
        t.set(x0 + 4, F + 2, z0 - 1, lantern(False))
    for x, y, z, b in ((26, 1, 7, S('composter', level=5)), (26, 1, 8, BARREL)):
        t.set(x, F, z, 'podzol')
        t.set(x, F + y, z, b)
        for up in (2, 3):
            if t.get(x, F + up, z) is None:
                t.set(x, F + up, z, AIR)


def plants(t, p, floor, pond):
    """what grows on floor and ceiling and in the pond; no azaleas, villagers plan their way through them and stand there"""
    seed = p['seed']
    rnd, n = random.Random(seed + 70), noise(seed + 71, 3.0)
    for x, z in sorted(pond):
        if t.get(x, F, z) == WATER and t.get(x, F + 1, z) == AIR and rnd.random() < 0.13:
            t.set(x, F + 1, z, 'lily_pad')
    for (x, z), y in sorted(floor.items()):
        ground = t.get(x, y, z)
        if t.get(x, y + 1, z) != AIR or polar(x, z)[0] < 6.5 and z < TZ or not ground:
            continue
        v, kind = rnd.random(), ground.split(':')[1]
        patch = n(x, z) > 0.55
        if kind == 'mycelium' or kind == 'podzol':
            if v < (0.3 if patch else 0.06):
                t.set(x, y + 1, z, S(f'{NS}:magic_mushroom', age=rnd.choice((0, 1, 2, 2))))
            elif v < 0.42:
                t.set(x, y + 1, z, rnd.choice(('red_mushroom', 'brown_mushroom', 'brown_mushroom')))
        elif kind == 'moss_block':
            if v < 0.2:
                t.set(x, y + 1, z, 'moss_carpet')
            elif v < 0.36:
                t.set(x, y + 1, z, 'fern' if patch else 'short_grass')
    # ceiling
    for (x, z) in sorted(floor):
        y = F + 3
        while t.get(x, y, z) in (None, AIR) and y < G - 2 and t.get(x, y + 1, z) == AIR:
            y += 1
        above = t.get(x, y + 1, z)
        if t.get(x, y, z) != AIR or not above or above.split(':')[1] not in ('rooted_dirt', 'moss_block', 'packed_mud') or y < F + 5:
            continue
        v = rnd.random()
        if v < 0.05:
            t.set(x, y, z, S('spore_blossom'))
        elif v < 0.17:                                                              # cave vines, their berries are the light of the cave
            long = min(rnd.randint(1, 5), y - F - 4)
            for i in range(long):
                if t.get(x, y - i, z) != AIR:
                    break
                last = i == long - 1 or t.get(x, y - i - 1, z) != AIR
                lit = rnd.random() < 0.4
                t.set(x, y - i, z, S('cave_vines', age=25, berries=lit) if last else S('cave_vines_plant', berries=lit))
                if last:
                    break
        elif v < 0.4 and 'moss' not in above:
            t.set(x, y, z, S('hanging_roots', waterlogged=False))


LIGHTS = {'shroomlight': 15, 'lantern': 15, 'glow_lichen': 7, 'cave_vines': 14, 'cave_vines_plant': 14, 'amethyst_cluster': 5, 'magic_mushroom': 1}
CLEAR = ('_fence', '_slab', 'carpet', 'vines', 'vines_plant', 'roots', 'mushroom', 'lantern', 'chain', 'candle', 'fern', 'grass', 'lily_pad', 'glass', 'lichen', 'blossom', 'bed',
         'chest', 'bean_bag', 'rack', 'cluster', 'azalea', 'composter', 'hopper', 'air', 'leaves')


def light(t):
    """light of the blocks in every open cell: glow lichen where nothing reaches the floor"""
    def level(state):
        name = state.split(':')[1].split('[')[0]
        if 'candle' in name:
            return 3 * int(state.split('candles=')[1][0])
        if 'berries=false' in state:
            return 0
        return LIGHTS.get(name, 0)
    see = lambda c: (s := t.get(*c)) is not None and (s == WATER or s.split('[')[0].endswith(CLEAR))
    lit, todo = {}, deque()
    def shine(c, v):
        todo.append((c, v))
        while todo:
            (x, y, z), v = todo.popleft()
            if lit.get((x, y, z), 0) >= v:
                continue
            lit[(x, y, z)] = v
            if v > 1:
                for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
                    c = (x + d[0], y + d[1], z + d[2])
                    if see(c):
                        todo.append((c, v - 1 - (t.get(*c) == WATER)))
    for c, (state, _) in list(t.blocks.items()):
        if level(state):
            shine(c, level(state))
    added = 0
    for (x, y, z), (state, _) in sorted(t.blocks.items()):
        below = t.get(x, y - 1, z)
        if state == AIR and y < G and below and not see((x, y - 1, z)) and lit.get((x, y, z), 0) < 2:
            t.set(x, y, z, S('glow_lichen', down=True, up=False, north=False, south=False, east=False, west=False, waterlogged=False))
            shine((x, y, z), 7)
            added += 1
    return added


def grotto(biome):
    p, t = STYLES[biome], Template()
    floor, pond = cave(t, p)
    tree(t, p)
    shell(t, p)
    for x, z, high, r, kind, glow in ((9, 9, 6, 3, p['small'], 'shroomlight'), (15, 33, 7, 4, p['small'], 'shroomlight'), (34, 9, 5, 3, p['cap'], 'shroomlight'),
                                      (29, 32, 4, 2, p['small'], 'shroomlight'), (18, 10, 3, 1, 'shroomlight', None), (33, 29, 3, 1, 'shroomlight', None),
                                      (6, 27, 3, 2, p['cap'], 'shroomlight'), (28, 28, 2, 1, 'shroomlight', None), (8, 13, 2, 1, 'shroomlight', None)):
        if (x, z) in floor:
            mushroom(t, x, z, floor, high, r, kind, glow)
    beds(t, p, floor)
    altar(t, p, floor)
    hut(t, p)
    balcony(t, p)
    shell(t, p)                                                                     # once more, the hut reaches into the wall
    plants(t, p, floor, pond)
    no_magma(t)
    p['lichen'] = light(t)
    villager(t, HX - 1, L + 1, HZ + 2, 'grower', HERMIT, p['kind'])
    connect_fences(t)
    for dx in (-1, 0, 1):                                                           # gate: the hermit stays below, monsters outside
        t.set(TX + dx, G + 1, TZ + 4, S(f"{p['plank']}_fence_gate", facing='south', in_wall=False, open=False, powered=False) if dx == 0 else
              S(f"{p['plank']}_fence", waterlogged=False, north=False, south=False, east=True, west=True))
    t.blocks = {(x, y, z): b for (x, y, z), b in t.blocks.items() if 0 <= x < SX and 0 <= z < SZ}
    if biome == 'swamp':
        turn(t)
    return t


def turn(t):
    """front and back swapped, so that the two are not the same way round"""
    swap = {'north': 'south', 'south': 'north'}
    def state(s):
        if '[' not in s:
            return s
        name, props = s[:-1].split('[', 1)
        props = dict(q.split('=') for q in props.split(','))
        props = {swap.get(k, k): swap.get(v, v) for k, v in props.items()}
        return name + '[' + ','.join(f'{k}={v}' for k, v in sorted(props.items())) + ']'
    t.blocks = {(x, y, SZ - 1 - z): (state(s), data) for (x, y, z), (s, data) in t.blocks.items()}
    for e in t.entities:
        e['pos'][2] = SZ - e['pos'][2]
        e['blockPos'][2] = SZ - 1 - e['blockPos'][2]


# first offers of the hermit. Nobody else buys or sells mushrooms, only the spores cost 8 and 10
HERMIT = [offer(('minecraft:bread', 5), (EMERALD, 1), 16, 2), offer((EMERALD, 3), ('dried_magic_mushroom', 2), 12, 3), offer((EMERALD, 5), ('mushroom_tea', 1), 6, 5),
          offer((EMERALD, 9), ('mushroom_spores', 2), 4, 8)]


# ---------------------------------------------------------------- data files (formats of 26.4.1)
def pieces():
    return {biome: grotto(biome) for biome in STYLES}


def loot():
    item = loot_item
    return {'type': 'minecraft:chest', 'random_sequence': f'{NS}:chests/{NAME}', 'pools': [
        {'rolls': 1, 'entries': [item('junkie_handbook', 1, 1, 1)]},
        {'rolls': 1, 'entries': [item('dried_magic_mushroom', 3, 8, 1)]},
        {'rolls': {'type': 'minecraft:uniform', 'min': 4, 'max': 7}, 'entries': [
            item('mushroom_spores', 1, 3, 10), item('mushroom_tea', 1, 1, 6), item('mushroom_chocolate', 1, 3, 8), item('minecraft:amethyst_shard', 2, 6, 8),
            item('minecraft:glow_berries', 2, 6, 6), item('minecraft:emerald', 2, 5, 6), item('minecraft:golden_apple', 1, 1, 1), item('eye_drops', 1, 1, 3)]}]}


def files():
    """{path below resources: JSON object or bytes}"""
    data = f'data/{NS}'
    out = {f'{data}/structure/{NAME}/{name}.nbt': nbt.dumps(t.root()) for name, t in pieces().items()}
    out[f'{data}/loot_table/chests/{NAME}.json'] = loot()
    out[f'{data}/tags/worldgen/structure/{NAME}.json'] = {'values': [f'{NS}:{NAME}/{biome}' for biome in STYLES]}         # /locate structure #highcraft:mushroom_grotto
    for biome in STYLES:
        start = pool({biome: 1}, NAME)
        # `depth` x 128 is how far the bottom of the box lies below the land: level enough that the cave stays below the ground on all sides
        start['elements'][0]['element']['corner_constraint'] = [{
            'density_function': 'minecraft:overworld/depth', 'acceptable_density': {'min_inclusive': (G - 4) / 128, 'max_inclusive': (G + 6) / 128}, 'corners': 'bottom',
            'padding': 0, 'required_corners': {'min_inclusive': 4, 'max_inclusive': 4}}]
        out[f'{data}/worldgen/template_pool/{NAME}/{biome}.json'] = start
        out[f'{data}/worldgen/structure/{NAME}/{biome}.json'] = {
            'type': 'minecraft:jigsaw', 'biomes': f'minecraft:{biome}', 'max_distance_from_center': 80, 'project_start_to_heightmap': 'WORLD_SURFACE_WG', 'size': 1,
            'spawn_overrides': {}, 'start_height': {'absolute': -G}, 'start_pool': f'{NS}:{NAME}/{biome}', 'step': 'surface_structures', 'terrain_adaptation': 'none',
            'use_expansion_hack': False, 'liquid_settings': 'ignore_waterlogging'}        # or fences and roots in ground water become springs
    out[f'{data}/worldgen/structure_set/{NAME}.json'] = {
        'placement': {'type': 'minecraft:random_spread', 'salt': 264140031, 'separation': 8, 'spacing': 24, 'exclusion_zone': {'chunk_count': 6, 'other_set': 'minecraft:woodland_mansions'}},
        'structures': [{'structure': f'{NS}:{NAME}/{biome}', 'weight': 1} for biome in STYLES]}
    return out


if __name__ == '__main__':
    for name, t in pieces().items():
        print(f"{name}: {t.size()}, {len(t.blocks)} blocks, from {[min(p[i] for p in t.blocks) for i in range(3)]}, {STYLES[name]['lichen']} glow lichen")
