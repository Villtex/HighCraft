#!/usr/bin/env python3
"""Power (Fabric only): cables, solar panel, batteries, fuse box and what the GeckoLib models of generator, biogas tank, wind turbine, exercise bike and
lightning catcher need (the models themselves: geo_machines.py). Textures, models, blockstates, icons, screens, recipes, loot, tags, texts.

convert_data.py calls merge(). Code: de.highcraft.power. Look at it without the game: python3 tools/power.py preview <file.png>
"""
import io
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from fabric_items import BLOCK_DISPLAY
from furniture import box
from hd import Icon, Mat, capsule, circle, ellipse, rbox
from px import Canvas, hexc, mix, shade
from tex_blocks import bar_frame, flame, gui_panel, gui_texture, slot

NS = 'highcraft'
GEO = ('generator', 'biogas_tank', 'wind_turbine', 'exercise_bike', 'lightning_catcher')
TALL = ('wind_turbine', 'lightning_catcher')       # two blocks high
CASED = ('solar_panel', 'battery', 'car_battery', 'fuse_box')
NAMES = {'generator': 'Generator', 'biogas_tank': 'Biogas Tank', 'wind_turbine': 'Wind Turbine', 'exercise_bike': 'Exercise Bike', 'lightning_catcher': 'Lightning Catcher',
         'solar_panel': 'Solar Panel', 'battery': 'Battery', 'car_battery': 'Car Battery', 'fuse_box': 'Fuse Box', 'power_cable': 'Power Cable'}

LANG = {
    **{f'block.{NS}.{k}': v for k, v in NAMES.items()},
    f'item.{NS}.hanging_cable': 'Hanging Cable',
    f'entity.{NS}.hanging_cable': 'Hanging Cable',
    f'tooltip.{NS}.hanging_cable': 'Click one device, then the other (up to 16 blocks). Sneak-click takes it down',
    f'message.{NS}.cable.start': 'Now click the other end',
    f'message.{NS}.cable.done': 'Connected',
    f'message.{NS}.cable.cancelled': 'Cancelled',
    f'message.{NS}.cable.already': 'These two are already connected',
    f'message.{NS}.cable.too_far': 'Too far: %s of %s blocks',
    f'message.{NS}.cable.removed': 'Hanging cables taken down: %s',
    f'message.{NS}.power.source': '%s FE/t - stored: %s / %s FE',
    f'message.{NS}.power.battery': '%s / %s FE',
    f'message.{NS}.power.pedal': 'Hold "forward" to pedal',
    f'gui.{NS}.power.rate': '%s FE/t',
    f'gui.{NS}.power.made': 'Made: %s FE/t',
    f'gui.{NS}.power.used': 'Used: %s of %s FE/t',
    f'gui.{NS}.power.charge': 'Batteries: %s%%',
    f'gui.{NS}.power.no_battery': 'No battery',
    f'gui.{NS}.power.switch_on': 'Turn on',
    f'gui.{NS}.power.switch_off': 'Turn off',
    f'gui.{NS}.power.state.0': 'Off',
    f'gui.{NS}.power.state.1': 'On',
    f'gui.{NS}.power.state.2': 'Fuse blown: overload',
    f'jei.{NS}.info.grow_lamp': 'Needs 5 FE per tick. Bright light that speeds up crops up to 5 blocks below (5×5). Counts as ideal light for harvest quality and lights nearby grow tents.',
}

# What the biogas tank eats
FEED = ['#minecraft:leaves', '#minecraft:saplings', '#minecraft:small_flowers', '#minecraft:villager_plantable_seeds', 'minecraft:short_grass', 'minecraft:tall_grass', 'minecraft:fern', 'minecraft:large_fern',
        'minecraft:vine', 'minecraft:seagrass', 'minecraft:kelp', 'minecraft:sugar_cane', 'minecraft:cactus', 'minecraft:wheat', 'minecraft:rotten_flesh', 'minecraft:poisonous_potato',
        *(f'{NS}:{i}' for i in ('cannabis_seeds', 'cannabis_leaf', 'hemp_fiber', 'tobacco_seeds', 'coca_seeds', 'poppy_seeds', 'mushroom_spores'))]


# =====================================================================
# Textures
# =====================================================================
def picture(paint):
    cv = Canvas()
    for y in range(16):
        for x in range(16): cv.set(x, y, hexc(paint(x, y)) if isinstance(paint(x, y), str) else paint(x, y))
    return cv


def casing(base):
    """Sheet metal: light upper edge, dark lower edge."""
    c = hexc(base)
    return picture(lambda x, y: mix(c, hexc('#ffffff'), 0.28) if y == 0 or x == 0 else shade(c, 0.62) if y == 15 or x == 15 else shade(c, 1 + 0.03 * ((x * 5 + y * 3) % 3 - 1)))


def cable():
    """Rubber with a light line along it; the first two columns are also what the hanging cable shows."""
    return picture(lambda x, y: ('#34383f', '#1f2227')[x % 2] if y % 4 else ('#3d424a', '#24272d')[x % 2])


def cells():
    """Two by two solar cells per block with silver lines; it goes on without a seam."""
    def at(x, y):
        a, b = x % 8, y % 8
        if a == 0 or b == 0: return '#0d1730'
        if a == 4: return '#7f95b8'
        return mix(hexc('#1c3a78'), hexc('#2f5fae'), max(0.0, 1 - (a + b) / 9))
    return picture(at)


def small_parts():
    """4x4 patches: lamp off, lamp on, red, green / red cap, black cap, brass, yellow / white, warning sign, dark, lever."""
    colours = ('#23352b', '#43e88d', '#d8322a', '#43e88d', '#c0392b', '#1d2024', '#c79a45', '#e0a92e', '#e8e4d6', '#e0a92e', '#14171b', '#c22b22')
    cv = Canvas()
    for i, c in enumerate(colours):
        x, y = i % 4 * 4, i // 4 * 4
        cv.rect(x, y, x + 3, y + 3, hexc(c))
        if i > 3: cv.rect(x, y, x + 3, y, mix(hexc(c), hexc('#ffffff'), 0.25)); cv.rect(x, y + 3, x + 3, y + 3, shade(hexc(c), 0.7))
    for x, y in ((6, 9), (5, 10), (6, 10), (6, 11)): cv.set(x, y, hexc('#1a1c20'))       # flash on the sign
    return cv


PART = {n: (i % 4 * 4 + 1, i // 4 * 4 + 1, i % 4 * 4 + 3, i // 4 * 4 + 3) for i, n in enumerate(
    ('off', 'on', 'red', 'green', 'red_cap', 'black_cap', 'brass', 'yellow', 'white', 'sign', 'dark', 'lever'))}
PART['sign'] = (4, 8, 8, 12)


def textures():
    return {'power_cable': cable(), 'solar_cells': cells(), 'power_parts': small_parts(), 'power_frame': casing('#a7afb8'), 'battery_case': casing('#4a5058'),
            'car_battery_case': casing('#30343b'), 'fuse_box_case': casing('#c3c9cf')}


# =====================================================================
# Models
# =====================================================================
DIRS = ('down', 'up', 'north', 'south', 'west', 'east')       # as Direction in the game
AXIS = {'down': 1, 'up': 1, 'north': 2, 'south': 2, 'west': 0, 'east': 0}
LOW = ('down', 'north', 'west')


def arms(face): return [d for d in DIRS if AXIS[d] != AXIS[face]]


def strip(face, half, h, along=None, start=0.0, stop=16.0):
    """A box on the face of the block, h thick. along: runs in this direction, from start to stop pixels (counted from the opposite edge)."""
    lo, hi = [8 - half] * 3, [8 + half] * 3
    f = AXIS[face]
    lo[f], hi[f] = (0, h) if face in LOW else (16 - h, 16)
    if along:
        a = AXIS[along]
        lo[a], hi[a] = (16 - stop, 16 - start) if along in LOW else (start, stop)
    return box(lo, hi, 'cable')


def cable_models():
    out, opposite = {}, dict(zip(DIRS, ('up', 'down', 'south', 'north', 'east', 'west')))
    for f in DIRS:
        out[f'{f}'] = [strip(f, 1.5, 2.4)]
        for i, d in enumerate(arms(f)):
            out[f'{f}_{"abcd"[i]}_side'] = [strip(f, 1, 2, d, 9.5)]
            out[f'{f}_{"abcd"[i]}_up'] = [strip(f, 1, 2, d, 9.5, 14), strip(d, 1, 2, opposite[f])]
    return out


def solar():
    return [box((0, 0, 0), (16, 2.6, 16), 'frame'), box((0.0, 2.6, 0.0), (16, 2.8, 16), 'cells', without='nsewd')]


def solar_edge(side):
    x0, z0, x1, z1 = {'north': (0, 0, 16, 0.8), 'south': (0, 15.2, 16, 16), 'west': (0, 0.8, 0.8, 15.2), 'east': (15.2, 0.8, 16, 15.2)}[side]
    return box((x0, 2.6, z0), (x1, 3.1, z1), 'frame', without='d')


def part(frm, to, name, glow=0, **k):
    e = box(frm, to, 'parts', uv=PART[name], **k)
    if glow: e.update(light_emission=glow, shade_direction_override='up')
    return e


def battery(charge):
    els = [box((1, 0, 1.5), (15, 14.5, 15), 'case'), box((1.5, 14.5, 2), (14.5, 15.2, 14.5), 'case'), box((2, 1, 1), (14, 13.5, 1.5), 'case')]
    els += [part((4, 15.2, 7), (6, 16, 9), 'red_cap'), part((10, 15.2, 7), (12, 16, 9), 'black_cap'), part((9.5, 7.5, 0.8), (12.5, 10.5, 1), 'sign'), part((9.5, 3.5, 0.8), (12.5, 4.2, 1), 'yellow')]
    els += [part((4, 2, 0.8), (7, 12.8, 1), 'dark')]
    for i in range(5): els.append(part((4.5, 2.6 + 2 * i, 0.6), (6.5, 4.1 + 2 * i, 0.8), 'on' if i < charge else 'off', 12 if i < charge else 0))
    return els


def car_battery(charge):
    els = [box((3, 0, 4.5), (13, 5.2, 11.5), 'case'), box((2.8, 5.2, 4.3), (13.2, 6.4, 11.7), 'case')]
    els += [part((4, 6.4, 5.2), (6, 7.4, 7.2), 'red_cap'), part((10, 6.4, 5.2), (12, 7.4, 7.2), 'black_cap'), part((4.6, 7.4, 5.8), (5.4, 8, 6.6), 'brass'), part((10.6, 7.4, 5.8), (11.4, 8, 6.6), 'brass')]
    els += [part((5, 6.4, 9.4), (5.6, 7.6, 10), 'black_cap'), part((10.4, 6.4, 9.4), (11, 7.6, 10), 'black_cap'), part((5, 7.6, 9.4), (11, 8.1, 10), 'black_cap')]      # handle
    els += [part((4, 1, 4.3), (12, 4.4, 4.5), 'white'), part((10, 1.6, 4.1), (11.6, 3.2, 4.3), 'sign'), part((4.6, 1.5, 4.2), (9.4, 2.1, 4.3), 'red')]
    for i in range(5): els.append(part((4.6 + i, 2.8, 4.1), (5.3 + i, 3.8, 4.3), 'on' if i < charge else 'off', 12 if i < charge else 0))
    return els


def fuse_box(on):
    els = [box((3, 1.5, 12.5), (13, 14.5, 16), 'case'), box((3.5, 2, 12), (12.5, 14, 12.5), 'case'), part((9.8, 9.6, 11.8), (11.8, 11.6, 12), 'sign')]
    els += [part((4.4, 5, 11.8), (7.4, 12.6, 12), 'dark'), part((4.4, 13, 11.8), (5.4, 13.6, 12), 'green' if on else 'off', 12 if on else 0),
            part((6.4, 13, 11.8), (7.4, 13.6, 12), 'off' if on else 'red', 0 if on else 12)]
    y = 9.6 if on else 5.8
    els += [part((5.2, y, 10.8), (6.6, y + 2.2, 11.8), 'lever')]
    els += [part((9.8 + 0.7 * i, 4, 11.8), (10.2 + 0.7 * i, 7.5, 12), 'dark') for i in range(3)]
    els += [part((12.5, 3, 12.3), (13, 4.5, 12.5), 'brass'), box((7, 0, 13.2), (9, 1.5, 15.2), 'cable', without='u')]
    return els


def model(els, particle):
    tex = {'cable': 'power_cable', 'cells': 'solar_cells', 'parts': 'power_parts', 'frame': 'power_frame', 'case': particle}
    used = {f['texture'][1:] for e in els for f in e['faces'].values()}
    return {'parent': 'minecraft:block/block', 'textures': {'particle': f'{NS}:block/{particle}', **{k: f'{NS}:block/{v}' for k, v in tex.items() if k in used}}, 'elements': els}


def models():
    out = {f'power_cable/{n}': model(els, 'power_cable') for n, els in cable_models().items()}
    out['solar_panel'] = model(solar(), 'power_frame')
    for s in DIRS[2:]: out[f'solar_panel_{s}'] = model([solar_edge(s)], 'power_frame')
    out['solar_panel_item'] = model(solar() + [solar_edge(s) for s in DIRS[2:]], 'power_frame')
    for i in range(6): out[f'battery_{i}'], out[f'car_battery_{i}'] = model(battery(i), 'battery_case'), model(car_battery(i), 'car_battery_case')
    out['fuse_box_on'], out['fuse_box_off'] = model(fuse_box(True), 'fuse_box_case'), model(fuse_box(False), 'fuse_box_case')
    return out


# =====================================================================
# Icons and screens
# =====================================================================
def coil_icon():
    """A coil of black cable, tied together with tape."""
    ic, rubber = Icon(), Mat('#3a3f47', light=0.6)
    for r in (12.5, 9.6, 6.7): ic.shape(lambda x, y, r=r: abs(circle(16, 16, r)(x, y)) - 1.25, rubber, r=1.4, spec=0.45)
    ic.shape(rbox(16, 6.4, 2.2, 4.6, 0.8), Mat('#c0392b'), r=2, spec=0.3)
    ic.shape(capsule(24, 24, 29, 28, 1.3), rubber, r=1.4, spec=0.45)
    ic.shape(rbox(29, 28.5, 1.6, 1.4, 0.4), Mat('#c98a4a'), r=1, spec=0.6)
    return ic


def hanging_icon():
    """A cable that sags between two plugs."""
    ic, rubber = Icon(), Mat('#3a3f47', light=0.6)
    pts = [(6 + 20 * t, 8 + 68 * t * (1 - t)) for t in (i / 12 for i in range(13))]
    for a, b in zip(pts, pts[1:]): ic.shape(capsule(*a, *b, 1.5), rubber, r=1.5, spec=0.45, outline=False)
    ic.outline_all('#14161a')
    for x in (6, 26):
        ic.shape(rbox(x, 7.5, 3.4, 3.2, 1.0), Mat('#e0a92e'), r=2, spec=0.4)
        for dx in (-1.6, 1.6): ic.shape(rbox(x + dx, 2.8, 0.6, 1.8, 0.2), Mat('#c3c9cf'), r=1, spec=0.6)
    return ic


def gui(name):
    cv = gui_panel()
    if name != 'fuse_box':
        slot(cv, 80, 44)
        flame(cv, 81, 26, hexc('#8b8b8b'))
        bar_frame(cv, 8, 17)
        sprites = gui_texture('extractor')
        for y in range(90):
            for x in range(176, 200): cv.set(x, y, tuple(int(v) for v in sprites.a[y][x]))
        if name == 'biogas_tank':                          # gas instead of fire
            for y in range(14):
                for x in range(176, 190):
                    r, g, b, a = (int(v) for v in sprites.a[y][x])
                    cv.set(x, y, (g // 2, r * 3 // 4, b, a))
    for row in range(3):
        for c in range(9): slot(cv, 8 + c * 18, 84 + row * 18)
    for c in range(9): slot(cv, 8 + c * 18, 142)
    return cv


# =====================================================================
# Files
# =====================================================================
RECIPES = {
    'generator': (1, ['IBI', 'CFC', 'IRI'], {'I': 'iron_ingot', 'B': 'bucket', 'C': 'copper_ingot', 'F': 'furnace', 'R': 'redstone'}),
    'biogas_tank': (1, ['IGI', 'ICI', 'IRI'], {'I': 'iron_ingot', 'G': 'glass', 'C': 'composter', 'R': 'redstone'}),
    'solar_panel': (2, ['GGG', 'LLL', 'IRI'], {'G': 'glass', 'L': 'lapis_lazuli', 'I': 'iron_ingot', 'R': 'redstone'}),
    'wind_turbine': (1, ['WIW', ' I ', 'CRC'], {'W': '#minecraft:wool', 'I': 'iron_ingot', 'C': 'copper_ingot', 'R': 'redstone'}),
    'exercise_bike': (1, ['IL ', 'IRI', 'C C'], {'I': 'iron_ingot', 'L': 'leather', 'R': 'redstone', 'C': 'copper_ingot'}),
    'lightning_catcher': (1, [' L ', 'GAG', 'IRI'], {'L': 'lightning_rod', 'G': 'glass', 'A': 'amethyst_shard', 'I': 'iron_ingot', 'R': 'redstone_block'}),
    'car_battery': (1, ['C C', 'IRI', 'III'], {'C': 'copper_ingot', 'I': 'iron_ingot', 'R': 'redstone'}),
    'battery': (1, ['IBI', 'RRR', 'IBI'], {'I': 'iron_ingot', 'B': f'{NS}:car_battery', 'R': 'redstone'}),
    'fuse_box': (1, ['ILI', 'IRI', 'ICI'], {'I': 'iron_ingot', 'L': 'lever', 'R': 'redstone', 'C': 'copper_ingot'}),
    'power_cable': (12, ['HHH', 'CCC', 'HHH'], {'H': f'{NS}:hemp_fiber', 'C': 'copper_ingot'}),
    'hanging_cable': (2, ['PSP'], {'P': f'{NS}:power_cable', 'S': 'string'}),
}


def png(picture):
    data = io.BytesIO()
    picture.image().save(data, 'PNG')
    return data.getvalue()


def merge(out):
    """Adds everything to the converted files; tags and texts exist there already. The files of the GeckoLib models come from fabric_items.py."""
    a, d = f'assets/{NS}', f'data/{NS}'
    for name, cv in textures().items(): out[f'{a}/textures/block/{name}.png'] = png(cv)
    for name, m in models().items(): out[f'{a}/models/block/{name}.json'] = m
    for name in ('generator', 'biogas_tank', 'fuse_box'): out[f'{a}/textures/gui/{name}.png'] = png(gui(name))

    turns = {'north': {}, 'east': {'y': 90}, 'south': {'y': 180}, 'west': {'y': 270}}
    ref = lambda name, f='north': {'model': f'{NS}:block/{name}', **turns[f]}
    states = {n: {'variants': {f'charge={c},facing={f}': ref(f'{n}_{c}', f) for c in range(6) for f in turns}} for n in ('battery', 'car_battery')}
    states['fuse_box'] = {'variants': {f'facing={f},lit={str(on).lower()}': ref(f'fuse_box_{"on" if on else "off"}', f) for f in turns for on in (True, False)}}
    states['solar_panel'] = {'multipart': [{'apply': ref('solar_panel')}] + [{'when': {s: 'false'}, 'apply': ref(f'solar_panel_{s}')} for s in turns]}
    states['power_cable'] = {'multipart': [{'when': {'facing': f}, 'apply': ref(f'power_cable/{f}')} for f in DIRS] + [
        {'when': {'facing': f, f'arm_{i}': k}, 'apply': ref(f'power_cable/{f}_{i}_{k}')} for f in DIRS for i in 'abcd' for k in ('side', 'up')]}
    particles = {'generator': 'minecraft:block/iron_block', 'biogas_tank': 'minecraft:block/green_terracotta', 'wind_turbine': 'minecraft:block/iron_block',
                 'exercise_bike': 'minecraft:block/iron_block', 'lightning_catcher': 'minecraft:block/copper_block'}
    for name in GEO:
        particle = {'textures': {'particle': particles[name]}}
        out[f'{a}/models/block/{name}.json'] = particle
        states[name] = {'variants': {'': ref(name)}}
        out[f'{a}/models/item/{name}.json'] = {**particle, 'display': display(name)}
        out[f'{a}/items/{name}.json'] = {'model': {'type': 'minecraft:special', 'base': f'{NS}:item/{name}', 'model': {'type': 'geckolib:geckolib'}}}
    for name, s in states.items(): out[f'{a}/blockstates/{name}.json'] = s
    for name, m in (('solar_panel', 'solar_panel_item'), ('battery', 'battery_5'), ('car_battery', 'car_battery_5'), ('fuse_box', 'fuse_box_on')):
        out[f'{a}/items/{name}.json'] = {'model': {'type': 'minecraft:model', 'model': f'{NS}:block/{m}'}}
    for name, icon in (('power_cable', coil_icon()), ('hanging_cable', hanging_icon())):
        out[f'{a}/textures/item/{name}.png'] = png(icon)
        out[f'{a}/models/item/{name}.json'] = {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{name}'}}
        out[f'{a}/items/{name}.json'] = {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{name}'}}

    for name in (*GEO, *CASED, 'power_cable'):
        item = {'type': 'minecraft:item', 'name': f'{NS}:{name}'}
        if 'battery' in name: item['modifier'] = {'type': 'minecraft:copy_components', 'include': [f'{NS}:stored_energy'], 'source': 'block_entity'}
        condition = {'type': 'minecraft:survives_explosion'}
        if name in TALL: condition = {'type': 'minecraft:all_of', 'terms': [condition, {'type': 'minecraft:match_block', 'blocks': f'{NS}:{name}', 'state': {'half': 'lower'}}]}
        out[f'{d}/loot_table/blocks/{name}.json'] = {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [item], 'condition': condition}], 'random_sequence': f'{NS}:blocks/{name}'}
    for name, (count, pattern, key) in RECIPES.items():
        out[f'{d}/recipe/{name}.json'] = {'type': 'minecraft:crafting_shaped', 'category': 'building', 'pattern': pattern,
                                          'key': {k: v if ':' in v else f'minecraft:{v}' for k, v in key.items()}, 'result': {'id': f'{NS}:{name}', 'count': count}}
    out[f'{d}/tags/item/biogas_feed.json'] = {'values': FEED}
    out['data/minecraft/tags/block/mineable/pickaxe.json']['values'] += [f'{NS}:{n}' for n in (*GEO, *CASED)]
    out[f'{a}/lang/en_us.json'] = dict(sorted({**out[f'{a}/lang/en_us.json'], **LANG}.items()))


def display(name):
    """Two blocks high: smaller everywhere."""
    if name not in TALL: return BLOCK_DISPLAY
    out = {}
    for k, v in BLOCK_DISPLAY.items():
        t = v.get('translation', [0, 0, 0])
        out[k] = {**v, 'scale': [round(s * 0.52, 3) for s in v.get('scale', [1, 1, 1])], 'translation': [t[0], t[1] - (4 if k == 'gui' else 1), t[2]]}
    return out


def preview(path):
    import numpy as np
    from PIL import Image
    from plants3d import picture as shot
    tex, ms = {k: v.a for k, v in textures().items()}, models()
    c = lambda *names: [(ms[f'power_cable/{n}'], (0, 0, 0)) for n in names]
    at = lambda name, x=0, y=0, z=0: (ms[name], (x, y, z))
    shots = [([at('solar_panel_item')], 1), ([at('battery_3')], 1), ([at('car_battery_4')], 1.3), ([at('fuse_box_on')], 1.2), ([at('fuse_box_off')], 1.2),
             (c('down', 'down_a_side', 'down_d_side', 'down_b_up'), 1), (c('south', 'south_a_side', 'south_b_side', 'south_c_side'), 1), (c('up', 'up_a_side', 'up_b_side'), 1)]
    sheet = Image.new('RGB', (4 * 340, 4 * 340 + 340))
    for i, (group, zoom) in enumerate(shots):
        for k, view in enumerate(((28, 26), (205, 24))): sheet.paste(shot(group, tex, view, 340, zoom), (i % 4 * 340, (i // 4 * 2 + k) * 340))
    for i, p in enumerate((coil_icon(), hanging_icon())): sheet.paste(p.image().resize((192, 192), 0), (20 + i * 210, 1400), p.image().resize((192, 192), 0))
    for i, n in enumerate(('generator', 'biogas_tank', 'fuse_box')): sheet.paste(gui(n).image().resize((340, 340), 0), (440 + i * 306, 1360), gui(n).image().resize((340, 340), 0))
    sheet.save(path)


if __name__ == '__main__':
    if sys.argv[1:2] != ['preview'] or len(sys.argv) != 3: sys.exit(__doc__)
    preview(sys.argv[2])
