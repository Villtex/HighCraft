#!/usr/bin/env python3
"""Converts the generated 1.21.1 resources (src/main/resources) to the 26.4.1 formats for the Fabric version.

Usage: python3 tools/port/convert_data.py           writes fabric/src/generated/resources (wiped first, never edit it)
       python3 tools/port/convert_data.py --check   writes nothing, only lists vanilla ids and tags that 26.4.1 does not know

tools/gen_*.py stay the only source of assets and data for both versions; run them first when something changes. Exceptions: the models
and textures of the crops (tools/plants3d.py, 1.21.1 cannot turn model elements freely) items only Fabric has (tools/fabric_items.py)
and cannabis with its strains (tools/strains.py).
Hand-written files of the Fabric version (fabric.mod.json, class tweaker, post effect and its shader) live in
fabric/src/main/resources and are not touched. Villager trades are read from ModTrades.java (trades.py),
the coca plantation and the houses of growers (Fabric version only) come from tools/gen_plantation.py and tools/gen_grower_house.py. Formats were read off the vanilla 26.4.1 files (skill data-264). 26.x ignores
unknown JSON keys silently: after a change check the behaviour, not only that the server starts.

How long machines take, what recipes need and plants give differs from 1.21.1: tools/balance.py.
Content that only the Fabric version has (the Glock) comes from tools/glock.py, the Junkie's Handbook about everything from tools/junkie_book.py.
Content that only the Fabric version has: the Glock from tools/glock.py, the furniture from tools/furniture.py, drinks and the brewery from tools/alcohol.py.
What this does not convert: loot_modifiers -> world/LootInjection.java, shaders/ -> post_effect.
"""
import io
import json
import re
import shutil
import sys
import zipfile
from pathlib import Path

from PIL import Image, ImageDraw

import trades

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import glock  # noqa: E402  (tools/glock.py)
import alcohol
import balance
import junkie_book
import fabric_items
import furniture
import power
import plants3d
import strains
import smokables

ROOT = Path(__file__).resolve().parents[2]
sys.path.append(str(ROOT / 'tools'))
import gen_grotto  # noqa: E402
import gen_grower_house  # noqa: E402
import gen_caravan  # noqa: E402
import gen_villa  # noqa: E402
import gen_cove  # noqa: E402
import gen_plantation  # noqa: E402
import gen_terraces  # noqa: E402
SRC = ROOT / 'src/main/resources'
OUT = ROOT / 'fabric/src/generated/resources'
NS = 'highcraft'

# vanilla ids that were renamed after 1.21.1 (--check finds new ones)
RENAMED = {}

SKIP = ('data/neoforge/', f'data/{NS}/loot_modifiers/', f'assets/{NS}/shaders/')
MOVE = [
    (f'data/{NS}/neoforge/biome_modifier/', f'data/{NS}/fabric/biome_modifier/'),
    (f'data/{NS}/worldgen/configured_feature/', f'data/{NS}/worldgen/feature/'),
    (f'assets/{NS}/geo/block/', f'assets/{NS}/geckolib/models/block/'),
    (f'assets/{NS}/animations/block/', f'assets/{NS}/geckolib/animations/block/'),
]


# textures and models only the 1.21.1 plants use
OLD_PLANTS = re.compile(f'assets/{NS}/textures/block/(' + '|'.join((
    r'(cannabis|cannabis_top|tobacco|poppy|coca)_stage\d', 'cannabis_cola', 'cannabis_cola_dried', 'cannabis_hairs', 'tobacco_bloom', 'coca_foliage')) + r')\.png'
    + f'|assets/{NS}/models/block/cannabis_(top_)?stage\\d\\.json|assets/{NS}/textures/item/3d/cannabis_\\w+\\.png')


def walk(o, fn):
    """apply fn to every value, children first"""
    if isinstance(o, list):
        o = [walk(x, fn) for x in o]
    elif isinstance(o, dict):
        o = {k: walk(v, fn) for k, v in o.items()}
    return fn(o)


# --- worldgen ---------------------------------------------------------------------------------------------------------

def block_state(o):
    """{"Name", "Properties"} -> "id" or {"id", "properties"}"""
    if isinstance(o, dict) and 'Name' in o and set(o) <= {'Name', 'Properties'}:
        return {'id': o['Name'], 'properties': o['Properties']} if o.get('Properties') else o['Name']
    return o


def simple_provider(o):
    """simple_state_provider is gone: the block state itself, always as {"id"} (a plain string would be a reference into
    worldgen/block_state_provider); weighted_state_provider is called weighted"""
    if isinstance(o, dict) and o.get('type') == 'minecraft:simple_state_provider':
        return {'id': o['state']} if isinstance(o['state'], str) else o['state']
    if isinstance(o, dict) and o.get('type') == 'minecraft:weighted_state_provider':
        return {**o, 'type': 'minecraft:weighted'}
    return o


def flatten(feature):
    """configured feature {"type", "config": {...}} -> feature {"type", ...}"""
    return walk({'type': feature['type'], **feature.get('config', {})}, lambda o: simple_provider(block_state(o)))


def patch(feature):
    """minecraft:random_patch is gone: (inner feature, placement modifiers that the placed feature gets instead)"""
    c = feature['config']

    def spread(n):  # same distribution as the old nextInt(n+1) - nextInt(n+1)
        return {'type': 'minecraft:trapezoid', 'min': -n, 'max': n, 'plateau': 0}
    xz, y = spread(c.get('xz_spread', 7)), spread(c.get('y_spread', 3))
    inner = walk(c['feature'], lambda o: simple_provider(block_state(o)))
    placement = [{'type': 'minecraft:count', 'count': c.get('tries', 128)},
                 {'type': 'minecraft:offset', 'x': xz, 'y': y, 'z': xz}, *inner.get('placement', [])]
    return flatten(c['feature']['feature']), placement


# --- recipes ----------------------------------------------------------------------------------------------------------

def ingredient(o):
    if isinstance(o, list):
        return [ingredient(x) for x in o]
    if not isinstance(o, dict):
        return o
    if o.get('type') == 'neoforge:components':
        return {'fabric:type': 'fabric:components', 'base': o['items'], 'components': o['components']}
    plain = o['item'] if 'item' in o else '#' + o['tag']
    # machine recipes: {"item"/"tag", "count"} -> the mod's own {"ingredient", "count"} (SizedIngredient was NeoForge)
    return {'ingredient': plain, 'count': o['count']} if 'count' in o else plain


def recipe(j):
    for k in ('ingredient', 'seed'):
        if k in j:
            j[k] = ingredient(j[k])
    if 'key' in j:
        j['key'] = {k: ingredient(v) for k, v in j['key'].items()}
    if 'ingredients' in j:
        j['ingredients'] = [ingredient(x) for x in j['ingredients']]
    return j


# --- loot tables ------------------------------------------------------------------------------------------------------

def condition(c):
    c = dict(c)
    c = {'type': c.pop('condition'), **c}
    if c['type'] == 'minecraft:block_state_property':
        c = {'type': 'minecraft:match_block', 'blocks': c['block'], **({'state': c['properties']} if 'properties' in c else {})}
    if c['type'] == 'minecraft:entity_properties':  # entity sub-predicates are registry keys now
        c['predicate'] = {k if ':' in k else 'minecraft:' + k: v for k, v in c['predicate'].items()}
    if 'terms' in c:
        c['terms'] = [condition(x) for x in c['terms']]
    if 'term' in c:
        c['term'] = condition(c['term'])
    return c


def one_or(items, many):
    return items[0] if len(items) == 1 else many(items)


def loot_node(o):
    """conditions -> condition (one object), functions -> modifier, on tables, pools, entries and functions"""
    o = dict(o)
    if 'function' in o:
        o = {'type': o.pop('function'), **o}
    if 'conditions' in o:
        o['condition'] = one_or([condition(c) for c in o.pop('conditions')], lambda t: {'type': 'minecraft:all_of', 'terms': t})
    if 'functions' in o:
        o['modifier'] = one_or([loot_node(f) for f in o.pop('functions')], list)
    if o.get('bonus_rolls') == 0:
        del o['bonus_rolls']
    for k in ('pools', 'entries', 'children'):
        if k in o:
            o[k] = [loot_node(x) for x in o[k]]
    return o


# --- advancements -----------------------------------------------------------------------------------------------------

def advancement(j):
    bg = j.get('display', {}).get('background')
    if bg:
        j['display']['background'] = bg.replace(':textures/', ':').removesuffix('.png')
    for c in j['criteria'].values():
        for k, v in c.get('conditions', {}).items():  # player, location ...: list of loot conditions -> one
            if isinstance(v, list) and v and 'condition' in v[0]:
                c['conditions'][k] = one_or([condition(x) for x in v], lambda t: {'type': 'minecraft:all_of', 'terms': t})
    return j


# --- assets -----------------------------------------------------------------------------------------------------------

def block_model(j):
    """render_type is gone (the layer follows the sprite); translucent textures say so themselves;
    "shade": false is ignored since 26.4, the light of the top face is the same thing"""
    for e in j.get('elements', []):
        if e.pop('shade', True) is False:
            e['shade_direction_override'] = 'up'
    if j.pop('render_type', None) == 'minecraft:translucent' and 'textures' in j:
        j['textures'] = {k: v if v.startswith('#') or k == 'particle' else {'sprite': v, 'force_translucent': True} for k, v in j['textures'].items()}
    return j


def item_model(name, j):
    """(item definition items/<name>.json, model models/item/<name>.json)"""
    ref = f'{NS}:item/{name}'
    model = {'type': 'minecraft:model', 'model': ref}
    if j.get('loader') == 'neoforge:separate_transforms':  # 2D icon in the inventory, 3D model everywhere else
        model = {'type': 'minecraft:select', 'property': 'minecraft:display_context', 'cases': [{'when': ['gui'], 'model': model}],
                 'fallback': {'type': 'minecraft:model', 'model': j['base']['parent']}}
        j = j['perspectives']['gui']
    elif j.get('parent') == 'minecraft:builtin/entity':  # GeckoLib block items
        model = {'type': 'minecraft:special', 'base': ref, 'model': {'type': 'geckolib:geckolib'}}
        del j['parent']
    return {'model': model}, block_model(j)


def one_atlas(j, extra, wrong, right):
    """a model may use only one atlas: block textures of 3D item models are copied to textures/item/3d, item textures of
    block models to textures/block/from_item"""
    for k, v in j.get('textures', {}).items():
        sprite = v['sprite'] if isinstance(v, dict) else v
        if sprite.startswith(f'{NS}:{wrong}/'):
            name = sprite.split('/')[-1]
            extra[f'assets/{NS}/textures/{right}/{name}.png'] = (SRC / f'assets/{NS}/textures/{wrong}/{name}.png').read_bytes()
            j['textures'][k] = {**v, 'sprite': f'{NS}:{right}/{name}'} if isinstance(v, dict) else f'{NS}:{right}/{name}'
    return j


def convert():
    files = {}  # output path -> bytes or JSON object
    for p in sorted(SRC.rglob('*')):
        rel = p.relative_to(SRC).as_posix()
        if not p.is_file() or rel.startswith(SKIP):
            continue
        for a, b in MOVE:
            if rel.startswith(a):
                rel = b + rel[len(a):]
        files[rel] = json.loads(p.read_text(encoding='utf-8')) if p.suffix == '.json' else p.read_bytes()

    out, patches = {}, {}
    for rel, j in files.items():
        parts = rel.split('/')
        if not isinstance(j, dict):
            if parts[2:5] == ['textures', 'models', 'armor']:
                name, layer = Path(rel).stem.rsplit('_layer_', 1)
                kind = 'humanoid' if layer == '1' else 'humanoid_leggings'
                rel = f'assets/{NS}/textures/entity/equipment/{kind}/{name}.png'
                eq = out.setdefault(f'assets/{NS}/equipment/{name}.json', {'layers': {}})
                eq['layers'][kind] = [{'texture': f'{NS}:{name}'}]
            out[rel] = j
            continue
        if rel.startswith(f'data/{NS}/worldgen/feature/'):
            if j['type'] == 'minecraft:random_patch':
                j, patches[f'{NS}:{Path(rel).stem}'] = patch(j)
            else:
                j = flatten(j)
        elif '/worldgen/placed_feature/' in rel:
            j = walk(j, block_state)
        elif '/biome_modifier/' in rel:
            j['type'] = j['type'].replace('neoforge:', 'fabric:')
        elif parts[2] == 'recipe':
            j = recipe(j)
        elif parts[2] == 'loot_table':
            j = loot_node(j)
        elif parts[2] == 'advancement':
            j = advancement(j)
        elif parts[2:4] == ['models', 'item'] and len(parts) == 5:
            definition, j = item_model(Path(rel).stem, j)
            out[f'assets/{NS}/items/{Path(rel).stem}.json'] = definition
        elif parts[2] == 'models':
            j = block_model(j)
            if parts[3:5] == ['item', '3d']:
                j = one_atlas(j, out, 'block', 'item/3d')
            elif parts[3] == 'block':
                j = one_atlas(j, out, 'item', 'block/from_item')
        out[rel] = j
    for rel, j in out.items():
        if '/worldgen/placed_feature/' in rel and j['feature'] in patches:
            j['placement'] = j['placement'] + patches[j['feature']]
    out.update(trades.files())
    out = {rel: j for rel, j in out.items() if not OLD_PLANTS.fullmatch(rel)}
    out.update(plants3d.files())
    fabric_items.add(out, fabric_items.files())
    out.update(smokables.files())
    out.update(strains.files(out))
    fabric_items.add(out, alcohol.files(out))
    out[f'data/{NS}/tags/item/quality_goods.json']['values'] += [f'{NS}:{name}' for name in fabric_items.QUALITY_GOODS]
    lang = out[f'assets/{NS}/lang/en_us.json']
    lang.update(fabric_items.LANG)
    lang.update(alcohol.LANG)
    lang.update(strains.lang())
    glock.merge(out)
    furniture.merge(out)
    power.merge(out)
    out.update(gen_plantation.files())
    out.update(gen_cove.files())
    out.update(gen_caravan.files())
    out.update(gen_villa.files())
    out.update(gen_grotto.files())
    out.update(gen_terraces.files())
    balance.apply(out)
    out.update(junkie_book.files(out))      # last: it knows all recipes and items
    lang = out[f'assets/{NS}/lang/en_us.json']
    lang.update(junkie_book.LANG)
    out[f'assets/{NS}/lang/en_us.json'] = dict(sorted(lang.items()))
    out.update(gen_grower_house.files())
    return {rel: walk(j, lambda o: RENAMED.get(o, o) if isinstance(o, str) else o) if isinstance(j, dict) else j for rel, j in out.items()}


def check(files):
    """vanilla ids and tags that do not exist any more"""
    version = next(l.split('=')[1].strip() for l in open(ROOT / 'fabric/gradle.properties') if l.startswith('minecraft_version='))
    jar = Path.home() / f'.gradle/caches/fabric-loom/{version}/minecraft-merged.jar'
    if not jar.exists():
        sys.exit(f'{jar} is missing: run "./gradlew compileJava" in fabric/ once')
    code = ('net/minecraft/world/level/', 'net/minecraft/core/', 'net/minecraft/advancements/', 'net/minecraft/world/item/',
            'net/minecraft/client/renderer/item/', 'net/minecraft/util/valueproviders/')
    with zipfile.ZipFile(jar) as z:
        names = set(z.namelist())
        types = b''.join(z.read(n) for n in names if n.endswith('.class') and n.startswith(code))
    ids = {n.split('/')[-1].rsplit('.', 1)[0] for n in names if n.startswith(('data/minecraft/', 'assets/minecraft/'))}
    missing = {}
    renamed = {'chain': 'iron_chain'}                                               # the game converts the old templates; an unknown block silently becomes air
    for piece, t in {**gen_plantation.pieces(), **gen_cove.pieces(), **gen_caravan.pieces(), **gen_villa.pieces(), **{f'terraces {k}': t for k, t in gen_terraces.pieces().items()}, **{f'grotto {k}': t for k, t in gen_grotto.pieces().items()}, **gen_grower_house.pieces()}.items():
        for name in {state.split('[')[0] for state, _ in t.blocks.values()}:
            space, block = name.split(':')
            if space == 'minecraft' and f'assets/minecraft/blockstates/{renamed.get(block, block)}.json' not in names:
                missing.setdefault(f'block {name}', set()).add(f'template {piece}')
    for rel, j in files.items():
        if rel.startswith('data/minecraft/tags/') and rel not in names:
            print(f'vanilla has no such tag any more: {rel}')
        if isinstance(j, dict):
            def look(o):
                for s in ([o] if isinstance(o, str) else list(o) if isinstance(o, dict) else []):
                    if s.lstrip('#').startswith('minecraft:'):
                        path = s.split(':', 1)[1].split('/')[-1]
                        if path not in ids and path.encode() not in types:
                            missing.setdefault(s, set()).add(rel)
                return o
            walk(j, look)
    for s, where in sorted(missing.items()):
        print(f'{s}  in {len(where)} files, e.g. {sorted(where)[0]}')
    print(f'{len(missing)} vanilla ids not found in {version}')


def mod_icon():
    """icon of the mod in the list of Mod Menu and on download pages: the cannabis leaf, enlarged, on a dark tile"""
    leaf = Image.open(SRC / f'assets/{NS}/textures/item/cannabis_leaf.png').convert('RGBA').resize((224, 224), Image.NEAREST)
    icon = Image.new('RGBA', (256, 256))
    ImageDraw.Draw(icon).rounded_rectangle((0, 0, 255, 255), 40, '#1d2a22', '#4f8f4a', 8)
    icon.alpha_composite(leaf, (16, 16))
    out = io.BytesIO()
    icon.save(out, 'PNG')
    return out.getvalue()


def main(argv):
    files = convert()
    if argv == ['--check']:
        return check(files)
    if argv:
        sys.exit(__doc__)
    if OUT.exists():
        shutil.rmtree(OUT)
    files[f'assets/{NS}/icon.png'] = mod_icon()
    for rel, j in files.items():
        t = OUT / rel
        t.parent.mkdir(parents=True, exist_ok=True)
        if isinstance(j, dict):
            t.write_text(json.dumps(j, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
        else:
            t.write_bytes(j)
    print(f'{len(files)} files in {OUT.relative_to(ROOT)}')


if __name__ == '__main__':
    main(sys.argv[1:])
