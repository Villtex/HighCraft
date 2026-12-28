"""Drug lab in a caravan, desert and badlands (Fabric version only): two templates with their worldgen files, loot and a chemist.

Called by tools/port/convert_data.py like gen_plantation.py, whose shapes are used here (design rules: skill structures-264).

  caravan  round caravan of the sixties, white and turquoise with rust, striped awning, a camp, an old pickup; a chemist cooks inside
  wreck    the same one after an accident at the reactor: torn open, broken in two, burnt; nobody there, the chest was thrown out

y 0 is the ground, people stand at y 1. The caravan stands on wheels: floor at y 2, people inside stand at y 3. The ground is only touched
in patches of colours that fit sand and red sand. Copper is waxed, or it would change its colour.
"""
import math
import random

import nbt
from gen_plantation import AIR, EMERALD, NS, SIDES, blob, clear, connect_fences, loot_item, noise, offer, pool, rect, ring, trail, villager
from gen_structures import S, Template, door, hc, lantern, log, slab, stairs, trapdoor

NAME = 'caravan_lab'
BX, BZ = 7, 5                                                                       # rear left corner of the caravan
LONG, WIDE = 11, 5
FLOOR = 2
WHITE, BLUE, RUST = 'smooth_quartz', 'waxed_oxidized_cut_copper', 'waxed_exposed_cut_copper'
BLACK = 'polished_blackstone'
TYRE = slab('polished_blackstone_slab')                                             # lying on the ground
BARREL, CHEMICAL, HAZARD, GAS = S('barrel', facing='up', open=False), f'{NS}:chemical_barrel', f'{NS}:hazard_barrel', f'{NS}:gas_cylinder'


# ---------------------------------------------------------------- ground
def camp(t, cells, seed):
    """trodden in patches, in between the sand stays"""
    rnd, n = random.Random(seed), noise(seed, 3.2)
    for x, z in sorted(cells):
        v = n(x, z) + rnd.uniform(-0.1, 0.1)
        if v < 0.3:
            t.set(x, 0, z, 'packed_mud')
        elif v > 0.68:
            t.set(x, 0, z, 'gravel' if v < 0.8 else 'coarse_dirt')


def ruts(t, seed):
    """two wheel tracks that come out of the desert and end below the caravan"""
    rnd = random.Random(seed)
    for side in (0, WIDE - 1):
        for x, z in trail(((0, 1 + side), (3, 2 + side), (BX + 2, BZ + side)), 0.9, seed + side):
            if 0 <= x < BX and z >= 0 and rnd.random() < 0.9:
                t.set(x, 0, z, 'packed_mud' if rnd.random() < 0.7 else 'coarse_dirt')


def warning(t, x, z):
    """hazard sign on a post"""
    for y in (1, 2):
        t.set(x, y, z, log('stripped_spruce_log'))
    t.set(x - 1, 2, z, hc('hazard_sign', 'west'))


# ---------------------------------------------------------------- caravan
def body(t):
    """round at both ends and along the roof; stripe that sweeps up at the rear, fins, wheels, drawbar with gas bottles"""
    rnd, n = random.Random(3), noise(4, 2.2)
    def paint(x, y, z, kind):
        return RUST if n(x + z * 0.7, y * 1.6) + rnd.uniform(-0.12, 0.12) > 0.78 else kind
    for i, k in rect(0, 0, LONG - 1, WIDE - 1):
        x, z = BX + i, BZ + k
        rear, front, left, right = i == 0, i == LONG - 1, k == 0, k == WIDE - 1
        if rear or front:
            facing = 'east' if rear else 'west'
            shape = 'straight' if not (left or right) else 'outer_right' if rear == left else 'outer_left'
            t.set(x, FLOOR, z, stairs(f'{RUST}_stairs', facing, 'top', shape))
            t.set(x, FLOOR + 3, z, stairs(f'{WHITE}_stairs', facing, 'bottom', shape))
        else:
            t.set(x, FLOOR, z, paint(x, FLOOR, z, 'light_gray_concrete') if left or right else f'{NS}:lab_tiles')
            t.set(x, FLOOR + 3, z, stairs(f'{WHITE}_stairs', 'south' if left else 'north') if left or right else AIR)
            if not (left or right):
                t.set(x, FLOOR + 4, z, slab(f'{WHITE}_slab'))
        for y in (FLOOR + 1, FLOOR + 2):
            if rear or front or left or right:
                blue = y == FLOOR + 1 or i <= 1 and (left or right)
                t.set(x, y, z, paint(x, y, z, BLUE if blue else WHITE))
            else:
                t.set(x, y, z, AIR)
    y = FLOOR + 2                                                                   # windows, one high
    for k in (1, 2, 3):
        t.set(BX, y, BZ + k, 'glass')
        t.set(BX + LONG - 1, y, BZ + k, 'glass')
    for i, k in ((3, 0), (4, 0), (8, 0), (3, 4), (4, 4), (8, 4)):
        t.set(BX + i, y, BZ + k, 'glass')
    for k, side in ((-1, 'south'), (WIDE, 'north')):                                # fins at the rear
        t.set(BX, FLOOR + 3, BZ + k, slab(f'{BLUE}_slab'))
        t.set(BX + 1, FLOOR + 3, BZ + k, slab(f'{BLUE}_slab'))
    for k, side in ((0, 'north'), (WIDE - 1, 'south')):                             # wheels with hub caps, bricks below the corners
        for i in (3, 5):
            t.set(BX + i, 1, BZ + k, 'black_concrete')
            dz = SIDES[side][1]
            t.set(BX + i, 1, BZ + k + dz, S('polished_blackstone_button', face='wall', facing=side, powered=False))
        for i in (1, 9):
            t.set(BX + i, 1, BZ + k, 'bricks' if i + k != 5 else 'cobblestone')
    for i, k in ((11, 1), (11, 2), (11, 3), (12, 2), (13, 2)):
        t.set(BX + i, 1, BZ + k, slab(f'{BLACK}_slab', 'top') if i < 13 else S(f'{BLACK}_wall', up=True, north='none', south='none', east='none', west='none', waterlogged=False))
    for k in (1, 3):
        t.set(BX + 11, FLOOR, BZ + k, GAS)


def cooking(t):
    """What stands inside: along the wall counter, reactor with hood and flue, crystallizer on its ice; bed at the rear, chest in the nose"""
    y, f = FLOOR + 1, 'south'
    at = lambda i, dy, k, state, data=None: t.set(BX + i, y + dy, BZ + k, state, data)
    for part, k in (('head', 1), ('foot', 2)):
        at(1, 0, k, S('orange_bed', facing='north', occupied=False, part=part), {'id': 'minecraft:bed'})
    at(2, 0, 1, BARREL)
    at(2, 1, 1, lantern(False))
    at(3, 0, 1, hc('lab_counter', f))
    at(3, 1, 1, S('brewing_stand', has_bottle_0=True, has_bottle_1=False, has_bottle_2=True))
    at(4, 0, 1, hc('lab_counter', f))
    at(5, 0, 1, hc('chemical_reactor', f, False))
    at(6, 0, 1, hc('fume_hood', f))
    at(7, 0, 1, hc('lab_counter', f))
    at(7, 1, 1, hc('glassware_shelf', f))
    at(8, 0, 1, hc('crystallizer', f, False))
    at(8, -1, 1, 'packed_ice')
    at(9, 0, 1, S('chest', facing=f, type='single', waterlogged=False), {'id': 'minecraft:chest', 'LootTable': f'{NS}:chests/{NAME}'})
    at(9, 0, 3, CHEMICAL)
    at(8, 0, 3, hc('lab_counter', 'north'))
    at(3, 0, 3, HAZARD)
    for i in (4, 5, 6):
        at(i, -1, 2, f'{NS}:hazard_stripes')
    for i in (3, 7):
        at(i, 2, 2, f'{NS}:lab_light')


def on_top(t):
    """flue with smoke that is seen from afar, antenna, fan in the wall"""
    y = FLOOR + 4
    x, z = BX + 6, BZ + 1
    t.set(x, y, z, RUST)                                                            # signal_fire: a high column of smoke, stays without a hay bale
    t.set(x, y + 1, z, S('campfire', facing='north', lit=True, signal_fire=True, waterlogged=False))
    for side, (dx, dz) in SIDES.items():
        t.set(x + dx, y + 1, z + dz, trapdoor('waxed_exposed_copper_trapdoor', side))
    t.set(BX + 2, y, BZ + 3, WHITE)
    t.set(BX + 2, y + 1, BZ + 3, S('iron_bars', north=False, south=False, east=True, west=False, waterlogged=False))
    t.set(BX + 3, y + 1, BZ + 3, S('iron_bars', north=False, south=False, east=False, west=True, waterlogged=False))
    t.set(BX + 2, y + 2, BZ + 3, S('lightning_rod', facing='up', powered=False, waterlogged=False))
    t.set(BX + 6, FLOOR + 2, BZ - 1, hc('exhaust_fan', 'north'))


def entrance(t):
    """door with a landing of pallets and one step"""
    x, z = BX + 6, BZ + WIDE - 1
    t.set(x, FLOOR + 1, z, door('spruce_door', 'north', 'lower'))
    t.set(x, FLOOR + 2, z, door('spruce_door', 'north', 'upper'))
    for dx in (-1, 0, 1):
        t.set(x + dx, 1, z + 1, 'spruce_planks' if dx else log('stripped_spruce_log', 'x'))
        t.set(x + dx, FLOOR, z + 1, slab('spruce_slab', 'top'))
    for dx in (-1, 0):
        t.set(x + dx, 1, z + 2, stairs('spruce_stairs', 'north'))


def awning(t, torn=()):
    """faded stripes, hanging lower and lower towards the poles"""
    z = BZ + WIDE
    for i in range(2, 10):
        kind = 'smooth_quartz_slab' if i % 2 else 'waxed_cut_copper_slab'
        for k, (y, half) in enumerate(((FLOOR + 3, 'top'), (FLOOR + 3, 'bottom'), (FLOOR + 2, 'top'), (FLOOR + 2, 'bottom'))):
            if (i, k) not in torn:
                t.set(BX + i, y, z + k, slab(kind, half))
    for i in (2, 6, 9):
        for y in range(1, FLOOR + 2):
            t.set(BX + i, y, z + 3, 'spruce_fence')


def pickup(t, x0, z0):
    """rusty pickup, 3 x 7, its nose to the north; barrels in the bed"""
    paint = lambda i, k: 'brown_terracotta' if (i * 3 + k * 5) % 7 == 0 else 'red_terracotta'
    for i, k in rect(0, 0, 2, 6):
        x, z = x0 + i, z0 + k
        if k in (1, 5) and i != 1:
            t.set(x, 1, z, 'black_concrete')
            t.set(x + i - 1, 1, z, S('polished_blackstone_button', face='wall', facing='east' if i else 'west', powered=False))
        else:
            t.set(x, 1, z, slab(f'{BLACK}_slab', 'top') if k not in (2, 3) else paint(i, k))
        if k < 2:
            t.set(x, 2, z, slab('cut_red_sandstone_slab') if (i, k) != (1, 1) else slab(f'{RUST}_slab'))
        elif k < 4:
            t.set(x, 2, z, paint(i, k) if i != 1 else AIR)
            t.set(x, 3, z, 'tinted_glass' if i == 1 or k == 2 else 'glass')
            t.set(x, 4, z, slab('cut_red_sandstone_slab'))
        elif i != 1 or k == 6:
            side = 'east' if i == 0 else 'west' if i == 2 else 'north'
            t.set(x, 2, z, trapdoor('waxed_exposed_copper_trapdoor', side))
    t.set(x0 + 1, 2, z0 + 2, paint(1, 1))
    t.set(x0 + 1, 2, z0 + 3, paint(1, 1))
    t.set(x0 + 1, 2, z0 + 4, CHEMICAL)
    t.set(x0 + 1, 2, z0 + 5, HAZARD)


def caravan():
    t = Template()
    cells = blob(12, 12, 10.2, 6.6, 11, 0.16)
    camp(t, cells, 12)
    ruts(t, 13)
    body(t)
    cooking(t)
    on_top(t)
    entrance(t)
    awning(t, torn=((8, 3), (8, 2), (3, 3)))
    pickup(t, 21, 9)
    z = BZ + WIDE
    # below the awning and around the fire
    for x, y, zz, b in ((BX + 3, 1, z, CHEMICAL), (BX + 4, 1, z, GAS), (BX + 9, 1, z, S('water_cauldron', level=2)), (BX + 9, 1, z + 1, BARREL),
                        (BX + 9, 2, z + 1, lantern(False)), (BX + 3, 1, z + 5, hc('pallet_table', 'north')),
                        (BX + 1, 1, z + 5, S(f'{NS}:bean_bag', facing='east', color='orange')), (BX + 4, 1, z + 7, S(f'{NS}:bean_bag', facing='north', color='brown')),
                        (BX + 6, 1, z + 5, S('campfire', facing='north', lit=True, signal_fire=False, waterlogged=False))):
        t.set(x, y, zz, b)
    for x, zz in ring({(BX + 6, z + 5)}):                                           # stones around the fire
        t.set(x, 0, zz, 'cobblestone' if (x + zz) % 2 else 'gravel')
    t.set(BX + 6, 0, z + 5, 'cobblestone')
    # rubbish behind the caravan: barrels, one leaks
    for x, zz in blob(4, 11, 2.0, 1.5, 21, 0.2):
        t.set(x, 0, zz, 'green_terracotta' if (x + zz) % 3 else 'lime_terracotta')
    for x, y, zz, b in ((3, 1, 11, HAZARD), (4, 1, 12, HAZARD), (3, 1, 12, CHEMICAL), (3, 2, 12, HAZARD), (5, 1, 10, TYRE), (2, 1, 14, TYRE), (1, 1, 9, TYRE)):
        t.set(x, y, zz, b)
    for x, zz in ((1, 11), (19, 5), (20, 18), (6, 17), (16, 3)):
        t.set(x, 0, zz, 'coarse_dirt')
        t.set(x, 1, zz, 'dead_bush')
    warning(t, 2, 6)
    clear(t, cells | rect(BX - 1, BZ - 1, BX + 14, BZ + WIDE + 4) | rect(20, 8, 24, 16), 8)
    villager(t, BX + 6, FLOOR + 1, BZ + 2, 'chemist', COOK, 'desert')
    connect_fences(t)
    return t


def wreck():
    whole, t = Template(), Template()
    body(whole)
    cooking(whole)
    entrance(whole)
    awning(whole)
    rnd = random.Random(31)
    cx, cy, cz = BX + 5, FLOOR + 2.5, BZ + 0.6                                      # the reactor
    cells = blob(12, 11, 9.8, 6.8, 32, 0.18)
    camp(t, cells, 33)
    ruts(t, 13)
    burnt = lambda: rnd.choice(('coal_block', 'blackstone', 'black_concrete', 'black_terracotta', 'gray_terracotta', 'cracked_polished_blackstone_bricks'))
    # scorched ground, a rim of what was thrown up
    for x, z in blob(cx, cz + 1, 6.2, 4.6, 34, 0.22):
        d = math.hypot((x - cx) / 6.2, (z - cz - 1) / 4.6)
        if d < 0.5 or rnd.random() < 1.25 - d:
            t.set(x, 0, z, 'magma_block' if d < 0.3 and rnd.random() < 0.2 else rnd.choice(('blackstone', 'black_terracotta', 'gray_terracotta', 'gravel', 'coal_block')))
    for (x, y, z), (state, data) in sorted(whole.blocks.items()):
        d = math.dist((x, y * 1.05, z), (cx, cy, cz)) + rnd.uniform(-0.45, 0.45)
        broken = x > BX + 6
        name = state.split('[')[0]
        if z >= BZ + WIDE and (name.endswith('_slab') and y > 2 and (x > BX + 3) or name.endswith('_fence') and y > 2 - (x < BX + 5)):
            continue                                                                # what is left of the awning
        if d < 3.1 or state == AIR or data or name.startswith(NS) and d < 4.4 or name.endswith('_door') or name.endswith('lantern'):
            continue
        if d < 4.7:
            if rnd.random() < 0.3 and y > FLOOR:
                continue
            if not name.endswith(('_stairs', '_slab', '_button')):
                state = burnt()
            elif name.endswith('_stairs'):
                state = state.replace(name, 'minecraft:blackstone_stairs')
            elif name.endswith('_slab'):
                state = state.replace(name, 'minecraft:blackstone_slab')
        if name == 'minecraft:glass' and rnd.random() < 0.7:
            continue
        if broken:                                                                  # the nose has come off and lies on the ground
            y -= 1
            if y < 1:
                continue
        t.set(x, y, z, state)
    # nothing hangs in the air
    held, todo = set(), [p for p in t.blocks if p[1] <= 1]
    while todo:
        x, y, z = p = todo.pop()
        if p in held or p not in t.blocks:
            continue
        held.add(p)
        todo += [(x, y + 1, z), (x, y - 1, z), *((x + dx, y, z + dz) for dx, dz in SIDES.values())]
    t.blocks = {p: b for p, b in t.blocks.items() if p in held}
    # rubble around it
    for x, z in sorted(blob(cx, cz + 2, 8.6, 7.4, 35, 0.2)):
        if x < 0 or z < 0 or t.get(x, 1, z) or rnd.random() > 0.17 or (x, z) == (4, 15):
            continue
        t.set(x, 1, z, rnd.choice((slab('blackstone_slab'), slab(f'{WHITE}_slab'), slab(f'{RUST}_slab'), stairs(f'{WHITE}_stairs', rnd.choice(tuple(SIDES))),
                                   stairs('blackstone_stairs', rnd.choice(tuple(SIDES)), 'top'), 'coal_block', slab(f'{BLUE}_slab'))))
    for x, y, z, b in ((BX + 5, 1, BZ + 1, S('campfire', facing='north', lit=True, signal_fire=False, waterlogged=False)),
                       (BX + 4, 1, BZ + 3, S('campfire', facing='east', lit=True, signal_fire=False, waterlogged=False)),
                       (3, 1, 11, HAZARD), (4, 1, 12, CHEMICAL), (15, 1, 16, GAS), (17, 1, 13, HAZARD), (13, 1, 14, S('skeleton_skull', rotation=5, powered=False)),
                       (20, 1, 7, TYRE)):
        t.set(x, y, z, b)
    t.set(4, 0, 15, 'packed_mud')
    t.set(4, 1, 15, S('chest', facing='south', type='single', waterlogged=False), {'id': 'minecraft:chest', 'LootTable': f'{NS}:chests/{NAME}'})
    for x, z in ((1, 13), (19, 4), (18, 17), (8, 17)):
        t.set(x, 0, z, 'coarse_dirt')
        t.set(x, 1, z, 'dead_bush')
    warning(t, 2, 6)
    clear(t, cells | rect(BX - 1, BZ - 1, BX + 13, BZ + WIDE + 4), 8)
    connect_fences(t)
    return t


# first offers of the cook; more than dealers and chemists pay for the same goods, nobody can earn between them
COOK = [offer(('minecraft:gunpowder', 6), (EMERALD, 1), 16, 2), offer((EMERALD, 6), ('gas_mask', 1), 4, 5), offer((EMERALD, 14), ('crystal_meth', 1), 4, 10, quality=3)]


# ---------------------------------------------------------------- data files (formats of 26.4.1)
def pieces():
    return {'caravan': caravan(), 'wreck': wreck()}


def loot():
    item, count = loot_item, lambda lo, hi: {'type': 'minecraft:uniform', 'min': lo, 'max': hi}
    return {'type': 'minecraft:chest', 'random_sequence': f'{NS}:chests/{NAME}', 'pools': [
        {'rolls': count(4, 7), 'entries': [
            item('precursor', 1, 3, 10), item('catalyst', 1, 4, 10), item('solvent', 1, 3, 8), item('reagent', 1, 3, 8), item('minecraft:sugar', 2, 6, 6),
            item('minecraft:gunpowder', 2, 5, 6), item('minecraft:glass_bottle', 2, 5, 6), item('minecraft:emerald', 1, 5, 6)]},
        {'rolls': 1, 'entries': [item('crystal_meth', 1, 3, 3), item('meth_batch', 1, 2, 2)]},
        {'rolls': 1, 'entries': [item('gas_mask', 1, 1, 4), item('hazmat_boots', 1, 1, 3), item('hazmat_pants', 1, 1, 2), item('hazmat_suit', 1, 1, 1)]}]}


def files():
    """{path below resources: JSON object or bytes}"""
    data = f'data/{NS}'
    out = {f'{data}/structure/{NAME}/{name}.nbt': nbt.dumps(t.root()) for name, t in pieces().items()}
    start = pool({'caravan': 3, 'wreck': 1}, NAME)
    for entry in start['elements']:                                                # rivers run where the ridges change their sign; above 0 there are only eroded badlands
        entry['element']['corner_constraint'].append({
            'density_function': 'minecraft:overworld/ridges', 'acceptable_density': {'min_inclusive': -10.0, 'max_inclusive': -0.07}, 'corners': 'bottom', 'padding': 8,
            'required_corners': {'min_inclusive': 4, 'max_inclusive': 4}})
    out.update({
        f'{data}/worldgen/template_pool/{NAME}/start.json': start,
        f'{data}/loot_table/chests/{NAME}.json': loot(),
        f'{data}/tags/worldgen/biome/has_structure/{NAME}.json': {'values': ['minecraft:desert', 'minecraft:badlands']},
        f'{data}/worldgen/structure/{NAME}.json': {
            'type': 'minecraft:jigsaw', 'biomes': f'#{NS}:has_structure/{NAME}', 'max_distance_from_center': 80, 'project_start_to_heightmap': 'WORLD_SURFACE_WG',
            'size': 1, 'spawn_overrides': {}, 'start_height': {'absolute': 0}, 'start_pool': f'{NS}:{NAME}/start', 'step': 'surface_structures',
            'terrain_adaptation': 'beard_thin', 'use_expansion_hack': False},
        f'{data}/worldgen/structure_set/{NAME}.json': {
            'placement': {'type': 'minecraft:random_spread', 'salt': 264140030, 'separation': 6, 'spacing': 18,
                          'exclusion_zone': {'chunk_count': 7, 'other_set': 'minecraft:villages'}},
            'structures': [{'structure': f'{NS}:{NAME}', 'weight': 1}]},
    })
    return out


if __name__ == '__main__':
    for name, t in pieces().items():
        print(f'{name}: {t.size()}, {len(t.blocks)} blocks, from {[min(p[i] for p in t.blocks) for i in range(3)]}')
