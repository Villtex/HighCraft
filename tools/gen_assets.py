"""Generates all client assets: textures, block/item models, blockstates, particles, shader JSONs."""
import json, os, shutil
from px import *
import tex_plants as P
import tex_items_hd as I
import tex_blocks as B
import tex_lab as LT

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'highcraft')
NS = 'highcraft'

def wjson(rel, obj):
    path = os.path.join(ROOT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)

def wtex(rel, cv, mcmeta=None):
    path = os.path.join(ROOT, 'textures', rel + '.png')
    cv.save(path)
    if mcmeta:
        with open(path + '.mcmeta', 'w') as f:
            json.dump(mcmeta, f, indent=2)

# =====================================================================
# Model helpers
# =====================================================================
def face(tex, uv=None, rot=0, cull=None, tint=None):
    f = {'texture': '#' + tex}
    if uv: f['uv'] = uv
    if rot: f['rotation'] = rot
    if cull: f['cullface'] = cull
    return f

def box(frm, to, tex, faces=None, rot=None, shade=True, uvs=None):
    """Cuboid; tex = str (all faces) or dict dir->tex."""
    dirs = faces or ['north', 'south', 'east', 'west', 'up', 'down']
    f = {}
    for d in dirs:
        t = tex.get(d) if isinstance(tex, dict) else tex
        if t is None:
            continue
        f[d] = face(t, uv=(uvs or {}).get(d))
    e = {'from': frm, 'to': to, 'faces': f}
    if rot: e['rotation'] = rot
    if not shade: e['shade'] = False
    return e

def cross(tex, h=16, size=16, shade=False):
    """Two diagonal planes like vanilla 'cross'."""
    m = (16 - size) / 2
    lo, hi = 0.8 + m * 0.9, 15.2 - m * 0.9
    r = {'origin': [8, 8, 8], 'axis': 'y', 'angle': 45, 'rescale': True}
    uv = [0, 16 - h, 16, 16]
    e1 = {'from': [lo, 0, 8], 'to': [hi, h, 8], 'rotation': r, 'shade': shade,
          'faces': {'north': face(tex, uv), 'south': face(tex, uv)}}
    e2 = {'from': [8, 0, lo], 'to': [8, h, hi], 'rotation': r, 'shade': shade,
          'faces': {'west': face(tex, uv), 'east': face(tex, uv)}}
    return [e1, e2]

def crop_planes(tex, h=16):
    """Four planes in a # shape like vanilla 'crop'."""
    uv = [0, 16 - h, 16, 16]
    es = []
    for x in (4, 12):
        es.append({'from': [x, -1, 0], 'to': [x, h - 1, 16], 'shade': False,
                   'faces': {'east': face(tex, uv), 'west': face(tex, uv)}})
    for z in (4, 12):
        es.append({'from': [0, -1, z], 'to': [16, h - 1, z], 'shade': False,
                   'faces': {'north': face(tex, uv), 'south': face(tex, uv)}})
    return es

def leaf_plane(tex, direction, h, size, tilt=-22.5, cx=8, cz=8, width=None):
    """Horizontal leaf plane, tip points to 'direction', tilted down/up by tilt."""
    s = size; w = width or size
    if direction == 'north':
        frm, to, axis, ang, rot = [cx - w / 2, h, cz - s], [cx + w / 2, h, cz], 'x', -tilt, 0
    elif direction == 'south':
        frm, to, axis, ang, rot = [cx - w / 2, h, cz], [cx + w / 2, h, cz + s], 'x', tilt, 180
    elif direction == 'east':
        frm, to, axis, ang, rot = [cx, h, cz - w / 2], [cx + s, h, cz + w / 2], 'z', -tilt, 90
    else:
        frm, to, axis, ang, rot = [cx - s, h, cz - w / 2], [cx, h, cz + w / 2], 'z', tilt, 270
    e = {'from': frm, 'to': to,
         'faces': {'up': face(tex, [0, 0, 16, 16], rot), 'down': face(tex, [0, 16, 16, 0], (360 - rot) % 360 if rot in (90, 270) else rot)}}
    if ang:
        e['rotation'] = {'origin': [cx, h, cz], 'axis': axis, 'angle': ang}
    return e

def diag_leaf(tex, h, size, angle=45, cx=8, cz=8):
    """Flat leaf plane rotated ±45° around the Y axis (tip towards NE/SW ...)."""
    e = {'from': [cx - size / 2, h, cz - size], 'to': [cx + size / 2, h, cz],
         'rotation': {'origin': [cx, h, cz], 'axis': 'y', 'angle': angle},
         'faces': {'up': face(tex, [0, 0, 16, 16]), 'down': face(tex, [0, 16, 16, 0])}}
    return e

def model(rel, textures, elements=None, parent=None, render_type=None, ao=None, display=None):
    m = {}
    if parent: m['parent'] = parent
    if render_type: m['render_type'] = render_type
    if ao is not None: m['ambientocclusion'] = ao
    m['textures'] = textures
    if elements is not None: m['elements'] = elements
    if display: m['display'] = display
    wjson(f'models/{rel}.json', m)

def stem(tex, h, w=1.0, cx=8, cz=8):
    return box([cx - w / 2, 0, cz - w / 2], [cx + w / 2, h, cz + w / 2], tex, faces=['north', 'south', 'east', 'west', 'up'])

# =====================================================================
# Plants
# =====================================================================
def gen_cannabis():
    for s in range(8):
        wtex(f'block/cannabis_stage{s}', P.hemp_side(s))
    for s in range(4, 8):
        wtex(f'block/cannabis_top_stage{s}', P.hemp_side(s, True))
    wtex('block/cannabis_fan', P.fan_leaf())
    wtex('block/cannabis_fan_young', P.fan_leaf(P.HEMP_YOUNG))
    wtex('block/cannabis_stem', P.hemp_stem())
    wtex('block/cannabis_cola', P.hemp_cola())

    # Leaf planes per stage: (height, direction|diag, size, tilt)
    lower = {
        0: [(1.5, 'east', 3.5, 22.5), (1.5, 'west', 3.5, 22.5)],
        1: [(2.5, 'north', 4.5, 22.5), (2.5, 'south', 4.5, 22.5), (4, 'east', 3.5, 22.5)],
        2: [(3, 'east', 6, 0), (3, 'west', 6, 0), (6, 'north', 5, 22.5), (6, 'south', 5, 22.5)],
        3: [(3, 'east', 8, -22.5), (3, 'west', 8, -22.5), (7, 'north', 7, 0), (7, 'south', 7, 0), (10.5, 'd45', 5, 0), (10.5, 'd225', 5, 0)],
    }
    full_lower = [(4, 'east', 10, -22.5), (4, 'west', 10, -22.5), (8, 'north', 9, -22.5), (8, 'south', 9, -22.5),
                  (11.5, 'd45', 8, 0), (11.5, 'd225', 8, 0), (15, 'east', 8, 0), (15, 'west', 8, 0)]
    for s in range(4, 8):
        lower[s] = full_lower
    upper = {
        4: [(2, 'north', 7, 22.5), (2, 'south', 7, 22.5), (4, 'd45', 4, 0)],
        5: [(2, 'north', 8, 0), (2, 'south', 8, 0), (6, 'east', 6, 22.5), (6, 'west', 6, 22.5), (8.5, 'd45', 4, 0)],
        6: [(2, 'north', 8, -22.5), (2, 'south', 8, -22.5), (5.5, 'east', 7, 0), (5.5, 'west', 7, 0), (9, 'd45', 5, 22.5), (9, 'd225', 5, 22.5)],
        7: [(2, 'north', 8, -22.5), (2, 'south', 8, -22.5), (5.5, 'east', 7, -22.5), (5.5, 'west', 7, -22.5), (9, 'd45', 5.5, 0), (9, 'd225', 5.5, 0), (12, 'north', 4, 22.5), (12, 'south', 4, 22.5)],
    }
    heights_lower = [2, 4.5, 7, 11, 16, 16, 16, 16]
    heights_upper = {4: 5, 5: 9, 6: 13, 7: 15}

    def leaves(spec, young):
        tex = 'fan_young' if young else 'fan'
        out = []
        for h, d, size, tilt in spec:
            if d.startswith('d'):
                out.append(diag_leaf(tex, h, size, 45 if d == 'd45' else -45))
                out.append(diag_leaf(tex, h, size, 45 if d == 'd45' else -45, cx=8, cz=8) | {'from': [8 - size / 2, h, 8], 'to': [8 + size / 2, h, 8 + size],
                           'faces': {'up': face(tex, [0, 0, 16, 16], 180), 'down': face(tex, [0, 16, 16, 0], 180)}})
            else:
                out.append(leaf_plane(tex, d, h, size, tilt))
        return out

    for s in range(8):
        els = cross('side', 16) + leaves(lower[s], s <= 2)
        if s >= 1:
            els.insert(0, stem('stem', heights_lower[s], 1.0))
        model(f'block/cannabis_stage{s}', {'particle': f'{NS}:block/cannabis_stage{s}', 'side': f'{NS}:block/cannabis_stage{s}',
                                           'stem': f'{NS}:block/cannabis_stem', 'fan': f'{NS}:block/cannabis_fan',
                                           'fan_young': f'{NS}:block/cannabis_fan_young'}, els, render_type='minecraft:cutout', ao=False)
    for s in range(4, 8):
        els = [stem('stem', heights_upper[s], 0.8)] + cross('side', 16) + leaves(upper[s], False)
        if s >= 6:
            # Main cola: tapering, made of two cuboids
            top = heights_upper[s]
            r1 = 1.25 if s == 6 else 1.5
            els.append(box([8 - r1, top - 6, 8 - r1], [8 + r1, top - 1.5, 8 + r1], 'cola'))
            els.append(box([8 - r1 + 0.5, top - 1.5, 8 - r1 + 0.5], [8 + r1 - 0.5, top + 0.5, 8 + r1 - 0.5], 'cola'))
            # Side colas on the branches
            for (dx, dz, hh) in ((-3.5, 0, 5), (3.5, 0.5, 7.5), (0, -3.5, 4), (0.5, 3.5, 6.5)):
                if s == 6 and hh > 6:
                    continue
                els.append(box([8 + dx - 0.75, hh - 2, 8 + dz - 0.75], [8 + dx + 0.75, hh + 0.5, 8 + dz + 0.75], 'cola'))
        model(f'block/cannabis_top_stage{s}', {'particle': f'{NS}:block/cannabis_top_stage{s}', 'side': f'{NS}:block/cannabis_top_stage{s}',
                                               'stem': f'{NS}:block/cannabis_stem', 'fan': f'{NS}:block/cannabis_fan',
                                               'cola': f'{NS}:block/cannabis_cola'}, els, render_type='minecraft:cutout', ao=False)
    variants = {}
    for s in range(8):
        variants[f'age={s},half=lower'] = {'model': f'{NS}:block/cannabis_stage{s}'}
        variants[f'age={s},half=upper'] = {'model': f'{NS}:block/cannabis_top_stage{s}' if s >= 4 else f'{NS}:block/empty'}
    wjson('blockstates/cannabis_crop.json', {'variants': variants})

def gen_tobacco():
    for s in range(8):
        wtex(f'block/tobacco_stage{s}', P.tobacco_side(s))
    wtex('block/tobacco_leaf', P.tobacco_leaf_top())
    wtex('block/tobacco_flower', P.tobacco_flower())
    H = [3, 5, 7, 9, 11, 13, 14, 15]
    spec = {
        0: [(1, 'east', 3, 22.5), (1, 'west', 3, 22.5)],
        1: [(1.5, 'north', 5, 0), (1.5, 'south', 5, 0)],
        2: [(1.5, 'east', 7, -22.5), (1.5, 'west', 7, -22.5), (4, 'north', 5, 22.5)],
        3: [(1.5, 'east', 8, -22.5), (1.5, 'west', 8, -22.5), (4.5, 'north', 7, 0), (4.5, 'south', 7, 0), (7.5, 'east', 5, 22.5)],
    }
    big = [(1.5, 'east', 9, -22.5), (1.5, 'west', 9, -22.5), (5, 'north', 8, -22.5), (5, 'south', 8, -22.5),
           (8.5, 'east', 7, 0), (8.5, 'west', 7, 0), (11.5, 'north', 5, 22.5)]
    for s in range(4, 8):
        spec[s] = big
    for s in range(8):
        els = [stem('stem', H[s], 1.2)] + cross('side', 16)
        for h, d, size, tilt in spec[s]:
            els.append(leaf_plane('leaf', d, h, size, tilt, width=size * 0.75))
        if s >= 6:
            fl = cross('flower', 6)
            for e in fl:
                e['from'][1] += H[s] - 3; e['to'][1] += H[s] - 3
            els += fl
        model(f'block/tobacco_stage{s}', {'particle': f'{NS}:block/tobacco_stage{s}', 'side': f'{NS}:block/tobacco_stage{s}',
                                          'stem': 'minecraft:block/kelp_plant', 'leaf': f'{NS}:block/tobacco_leaf',
                                          'flower': f'{NS}:block/tobacco_flower'}, els, render_type='minecraft:cutout', ao=False)
    wjson('blockstates/tobacco_crop.json', {'variants': {f'age={s}': {'model': f'{NS}:block/tobacco_stage{s}'} for s in range(8)}})

def gen_poppy():
    for s in range(8):
        wtex(f'block/poppy_stage{s}', P.poppy_side(s))
    wtex('block/poppy_petal', P.poppy_petal())
    wtex('block/poppy_pod', P.poppy_pod_tex())
    wtex('block/poppy_crown', P.poppy_crown_tex())
    leaf = Canvas(); leaflet(leaf, 8, 15.5, 0, 15, 6, P.POP_LEAF['d'], P.POP_LEAF['l'], P.POP_LEAF['h'], serrate=True, vein=P.POP_LEAF['v'])
    leaf.edge_darken(0.8); wtex('block/poppy_leaf', leaf)
    stem_tex = Canvas()
    for y in range(16):
        for x in range(16):
            stem_tex.set(x, y, P.POP_STEM if x % 3 else P.POP_STEM_D)
    wtex('block/poppy_stem', stem_tex)
    stalks = [(8, 8, 0), (5.5, 6.5, -2), (10.5, 9.5, -3)]   # x, z, height offset
    Hs = [3, 5, 8, 10, 12, 14, 15, 15]
    for s in range(8):
        els = cross('side', 16)
        n_leaf = min(4, 1 + s // 2)
        dirs = ['east', 'west', 'north', 'south']
        for i in range(n_leaf):
            els.append(leaf_plane('leaf', dirs[i], 1 + i * 0.5, 5 + min(s, 4), -22.5, width=4))
        if s >= 4:
            for (x, z, off) in stalks:
                h = Hs[s] + off
                els.append(stem('stem', h, 0.6, x, z))
                if s == 4:
                    els.append(box([x - 0.75, h - 1.5, z - 0.75], [x + 0.75, h, z + 0.75], 'pod'))
                elif s == 5:
                    els.append(box([x - 2, h, z - 2], [x + 2, h + 2, z + 2], {'north': 'petal', 'south': 'petal', 'east': 'petal', 'west': 'petal', 'up': 'petal', 'down': 'pod'},
                                   uvs={d: [4, 0, 12, 4] for d in ('north', 'south', 'east', 'west')}))
                else:
                    r = 1.25 if s == 6 else 1.6
                    els.append(box([x - r, h, z - r], [x + r, h + 2 * r + 0.5, z + r], {'north': 'pod', 'south': 'pod', 'east': 'pod', 'west': 'pod', 'up': 'crown', 'down': 'pod'}))
                    els.append(box([x - r - 0.3, h + 2 * r + 0.5, z - r - 0.3], [x + r + 0.3, h + 2 * r + 0.9, z + r + 0.3], 'crown'))
        model(f'block/poppy_stage{s}', {'particle': f'{NS}:block/poppy_stage{s}', 'side': f'{NS}:block/poppy_stage{s}',
                                        'leaf': f'{NS}:block/poppy_leaf', 'stem': f'{NS}:block/poppy_stem', 'petal': f'{NS}:block/poppy_petal',
                                        'pod': f'{NS}:block/poppy_pod', 'crown': f'{NS}:block/poppy_crown'}, els, render_type='minecraft:cutout', ao=False)
    wjson('blockstates/poppy_crop.json', {'variants': {f'age={s}': {'model': f'{NS}:block/poppy_stage{s}'} for s in range(8)}})

def gen_coca():
    for s in range(5):
        wtex(f'block/coca_stage{s}', P.coca_side(s))
    berry = Canvas()
    berry.rect(0, 0, 15, 15, hexc('#c62828')); berry.rect(0, 0, 7, 7, hexc('#ef5350'))
    wtex('block/coca_berry', berry)
    H = [5, 9, 12, 15, 16]
    for s in range(5):
        els = cross('side', 16)
        if s >= 2:
            els += crop_planes('side', 16)
        els.insert(0, stem('wood', min(5, H[s] - 2), 1.2))
        if s == 4:
            for (x, y, z) in ((4, 9, 6), (11, 11, 5), (6, 13, 11), (10, 7, 11), (12, 14, 9), (5, 12, 4)):
                els.append(box([x, y, z], [x + 1, y + 1, z + 1], 'berry'))
        model(f'block/coca_stage{s}', {'particle': f'{NS}:block/coca_stage{s}', 'side': f'{NS}:block/coca_stage{s}',
                                       'wood': 'minecraft:block/stripped_jungle_log', 'berry': f'{NS}:block/coca_berry'},
              els, render_type='minecraft:cutout', ao=False)
    wjson('blockstates/coca_bush.json', {'variants': {f'age={s}': {'model': f'{NS}:block/coca_stage{s}'} for s in range(5)}})

def mushroom_els(x, z, stem_h, cap_w, cap_h):
    els = [box([x - 0.5, 0, z - 0.5], [x + 0.5, stem_h, z + 0.5], 'stem', faces=['north', 'south', 'east', 'west'])]
    c = cap_w / 2
    els.append(box([x - c, stem_h, z - c], [x + c, stem_h + cap_h, z + c],
                   {'north': 'capside', 'south': 'capside', 'east': 'capside', 'west': 'capside', 'up': 'cap', 'down': 'gills'}))
    if cap_w >= 3:
        els.append(box([x - c + 0.5, stem_h + cap_h, z - c + 0.5], [x + c - 0.5, stem_h + cap_h + 0.75, z + c - 0.5], 'cap'))
    return els

def gen_mushroom():
    wtex('block/magic_mushroom_cap', P.mushroom_cap_tex())
    wtex('block/magic_mushroom_cap_side', P.mushroom_side_tex())
    wtex('block/magic_mushroom_stem', P.mushroom_stem_tex())
    wtex('block/magic_mushroom_gills', P.mushroom_gills_tex())
    stages = {
        0: [(8, 8, 2, 2, 1), (6, 10, 1.5, 1.5, 1)],
        1: [(8, 8, 3.5, 3, 1.5), (5.5, 10, 2.5, 2, 1), (10.5, 6, 2, 2, 1)],
        2: [(8, 8, 5.5, 4, 2), (5, 10.5, 4, 3, 1.5), (11, 6, 3.5, 3, 1.5), (10.5, 11, 2.5, 2, 1), (5, 5, 2.5, 2, 1)],
    }
    tex = {'particle': f'{NS}:block/magic_mushroom_cap', 'cap': f'{NS}:block/magic_mushroom_cap', 'capside': f'{NS}:block/magic_mushroom_cap_side',
           'stem': f'{NS}:block/magic_mushroom_stem', 'gills': f'{NS}:block/magic_mushroom_gills'}
    for s, ms in stages.items():
        els = []
        for m in ms:
            els += mushroom_els(*m)
        model(f'block/magic_mushroom_stage{s}', tex, els, render_type='minecraft:cutout')
    wjson('blockstates/magic_mushroom.json', {'variants': {f'age={s}': {'model': f'{NS}:block/magic_mushroom_stage{s}'} for s in range(3)}})

def gen_wild():
    pairs = {'wild_cannabis': ('cannabis_stage3', 'cannabis_stage3'), 'wild_tobacco': ('tobacco_stage5', 'tobacco_stage5'),
             'wild_coca': ('coca_stage3', 'coca_stage3'), 'wild_poppy': ('poppy_stage5', 'poppy_stage5')}
    for name, (mdl, tex) in pairs.items():
        wjson(f'blockstates/{name}.json', {'variants': {'': [{'model': f'{NS}:block/{mdl}'}, {'model': f'{NS}:block/{mdl}', 'y': 90},
                                                              {'model': f'{NS}:block/{mdl}', 'y': 180}, {'model': f'{NS}:block/{mdl}', 'y': 270}]}})
        item_tex = {'wild_cannabis': 'item/cannabis_leaf', 'wild_tobacco': 'item/tobacco_leaf', 'wild_coca': 'item/coca_leaves',
                    'wild_poppy': 'block/poppy_petal'}[name]
        model(f'item/{name}', {'layer0': f'{NS}:{item_tex}'}, parent='minecraft:item/generated')

# =====================================================================
# Machines & equipment
# =====================================================================
FACING_Y = {'north': 0, 'east': 90, 'south': 180, 'west': 270}

def facing_states(name, models_by_lit=None, model_name=None):
    variants = {}
    for f, y in FACING_Y.items():
        if models_by_lit:
            for lit, m in models_by_lit.items():
                v = {'model': f'{NS}:block/{m}'}
                if y: v['y'] = y
                variants[f'facing={f},lit={lit}'] = v
        else:
            v = {'model': f'{NS}:block/{model_name or name}'}
            if y: v['y'] = y
            variants[f'facing={f}'] = v
    wjson(f'blockstates/{name}.json', {'variants': variants})

def block_item(name, model_name=None):
    model(f'item/{name}', {}, parent=f'{NS}:block/{model_name or name}')

def gen_machines():
    # ---- Textures (the machines themselves are GeckoLib models, see geo_machines.py) ----
    wtex('block/lab_glass', B.glass_tex())   # used by the 3D syringes
    wtex('block/bong_glass', B.bong_glass()); wtex('block/bong_water', B.bong_water()); wtex('block/bong_metal', B.bong_metal())
    wtex('block/scale_top', B.scale_top()); wtex('block/scale_side', B.scale_side()); wtex('block/rope', B.rope())

    # ---- Drying rack ----
    els = [
        box([0, 0, 7], [2, 16, 9], 'post'), box([14, 0, 7], [16, 16, 9], 'post'),
        box([0, 0, 4.5], [2, 1.5, 11.5], 'post'), box([14, 0, 4.5], [16, 1.5, 11.5], 'post'),
        box([0, 13, 7.25], [16, 14.5, 8.75], 'bar'),
    ]
    for off in (-0.29, -0.097, 0.097, 0.29):
        x = 8 + off * 16
        els.append(box([x - 0.3, 11.2, 7.7], [x + 0.3, 13, 8.3], 'rope'))
    model('block/drying_rack', {'particle': 'minecraft:block/stripped_spruce_log', 'post': 'minecraft:block/stripped_spruce_log',
                                'bar': 'minecraft:block/spruce_log', 'rope': f'{NS}:block/rope'}, els, parent='minecraft:block/block')
    facing_states('drying_rack'); block_item('drying_rack')

    # ---- Bong (Multipart) ----
    base = [
        box([4, 0, 4], [12, 5, 12], 'glass'),
        box([6, 5, 6], [10, 14, 10], 'glass', faces=['north', 'south', 'east', 'west']),
        box([5.5, 14, 5.5], [10.5, 15, 10.5], 'glass'),
        box([10, 2.5, 7.5], [14, 3.5, 8.5], 'metal', rot={'origin': [10, 3, 8], 'axis': 'z', 'angle': 45}),
        box([12, 5, 7], [14.5, 6.5, 9], 'metal'),
    ]
    model('block/bong', {'particle': f'{NS}:block/bong_glass', 'glass': f'{NS}:block/bong_glass', 'metal': f'{NS}:block/bong_metal'}, base,
          parent='minecraft:block/block', render_type='minecraft:translucent')
    model('block/bong_water', {'particle': f'{NS}:block/bong_water', 'water': f'{NS}:block/bong_water'},
          [box([4.5, 0.5, 4.5], [11.5, 3.5, 11.5], 'water'), box([6.5, 3.5, 6.5], [9.5, 6, 9.5], 'water', faces=['north', 'south', 'east', 'west', 'up'])],
          render_type='minecraft:translucent')
    for load, tex in (('cannabis', 'item/ground_cannabis'), ('tobacco', 'item/cut_tobacco'), ('opium', 'item/opium')):
        model(f'block/bong_load_{load}', {'particle': f'{NS}:{tex}', 'fill': f'{NS}:{tex}'},
              [box([12.3, 6.5, 7.3], [14.2, 6.9, 8.7], 'fill', faces=['up', 'north', 'south', 'east', 'west'])], render_type='minecraft:cutout')
    mp = []
    for f, y in FACING_Y.items():
        base_part = {'model': f'{NS}:block/bong'}
        if y: base_part['y'] = y
        mp.append({'when': {'facing': f}, 'apply': base_part})
        for load in ('cannabis', 'tobacco', 'opium'):
            p = {'model': f'{NS}:block/bong_load_{load}'}
            if y: p['y'] = y
            mp.append({'when': {'facing': f, 'load': load}, 'apply': p})
    mp.append({'when': {'water': 'true'}, 'apply': {'model': f'{NS}:block/bong_water'}})
    wjson('blockstates/bong.json', {'multipart': mp}); block_item('bong')

    # ---- Precision scale ----
    els = [
        box([3, 0, 3], [13, 1.5, 13], {'up': 'top', 'north': 'side', 'south': 'side', 'east': 'side', 'west': 'side', 'down': 'side'}),
        box([3.5, 1.5, 3.5], [12.5, 1.8, 10], {'up': 'plate', 'north': 'plate', 'south': 'plate', 'east': 'plate', 'west': 'plate'}),
    ]
    model('block/precision_scale', {'particle': f'{NS}:block/scale_side', 'top': f'{NS}:block/scale_top', 'side': f'{NS}:block/scale_side',
                                    'plate': 'minecraft:block/iron_block'}, els, parent='minecraft:block/block')
    facing_states('precision_scale'); block_item('precision_scale')

    # ---- Empty model ----
    model('block/empty', {'particle': f'{NS}:block/cannabis_stem'}, [])

# =====================================================================
# Items, GUI, effects, particles, villagers, shaders
# =====================================================================
def gen_items():
    handheld = {'joint', 'spliff', 'cigarette', 'cigar', 'scoring_knife', 'empty_syringe', 'morphine_syringe', 'smoking_pipe'}
    for name, cv in I.all_items().items():
        wtex(f'item/{name}', cv)
        model(f'item/{name}', {'layer0': f'{NS}:item/{name}'}, parent='minecraft:item/handheld' if name in handheld else 'minecraft:item/generated')
    for name, cv in I.textures_3d().items():
        wtex(f'item/3d/{name}', cv)

def gen_misc():
    for m in B.MACHINE_LAYOUT:
        wtex(f'gui/{m}', B.gui_texture(m))
    for name, cv in B.effect_icons().items():
        wtex(f'mob_effect/{name}', cv)
    for i, cv in enumerate(B.smoke_frames()):
        wtex(f'particle/smoke_puff_{i}', cv)
    for i, cv in enumerate(B.sparkle_frames()):
        wtex(f'particle/trip_sparkle_{i}', cv)
    wjson('particles/smoke_puff.json', {'textures': [f'{NS}:smoke_puff_{i}' for i in range(4)]})
    wjson('particles/trip_sparkle.json', {'textures': [f'{NS}:trip_sparkle_{i}' for i in range(4)]})
    wtex('misc/drug_vignette', B.vignette())
    dealer = B.dealer_villager()
    grower = B.grower_villager()
    wtex('entity/villager/profession/dealer', dealer, {'villager': {'hat': 'partial'}})
    wtex('entity/villager/profession/grower', grower, {'villager': {'hat': 'full'}})
    wtex('entity/zombie_villager/profession/dealer', dealer, {'villager': {'hat': 'partial'}})
    wtex('entity/zombie_villager/profession/grower', grower, {'villager': {'hat': 'full'}})
    chemist = B.chemist_villager()
    wtex('entity/villager/profession/chemist', chemist, {'villager': {'hat': 'partial'}})
    wtex('entity/zombie_villager/profession/chemist', chemist, {'villager': {'hat': 'partial'}})

def gen_shaders():
    wjson('shaders/post/drugs.json', {
        'targets': ['swap'],
        'passes': [
            {'name': f'{NS}:drugs', 'intarget': 'minecraft:main', 'outtarget': 'swap'},
            {'name': 'blit', 'intarget': 'swap', 'outtarget': 'minecraft:main'},
        ]})
    uni = lambda n, v=0.0: {'name': n, 'type': 'float', 'count': 1, 'values': [v]}
    wjson('shaders/program/drugs.json', {
        'blend': {'func': 'add', 'srcrgb': 'one', 'dstrgb': 'zero'},
        'vertex': 'sobel',
        'fragment': f'{NS}:drugs',
        'attributes': ['Position'],
        'samplers': [{'name': 'DiffuseSampler'}],
        'uniforms': [
            {'name': 'ProjMat', 'type': 'matrix4x4', 'count': 16, 'values': [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]},
            {'name': 'InSize', 'type': 'float', 'count': 2, 'values': [1, 1]},
            {'name': 'OutSize', 'type': 'float', 'count': 2, 'values': [1, 1]},
            uni('HcTime'), uni('Stoned'), uni('Trip'), uni('Rush'), uni('Sedated'), uni('Withdrawal'), uni('Overdose'), uni('Acid'),
            uni('Meth'), uni('Ecstasy'),
        ]})

# =====================================================================
# Machines: animated GeckoLib models (geo_machines.py). The block model only carries the particle texture.
# =====================================================================
GEO_PARTICLES = {
    'grinder': 'minecraft:block/smooth_stone', 'extractor': 'minecraft:block/copper_block', 'lab_station': f'{NS}:block/enamel',
    'press': 'minecraft:block/iron_block', 'grow_tent': 'minecraft:block/black_wool', 'grow_lamp': f'{NS}:block/lab_steel',
    'chemical_reactor': f'{NS}:block/lab_steel', 'crystallizer': f'{NS}:block/enamel', 'pill_press': 'minecraft:block/warped_planks',
    'exhaust_fan': f'{NS}:block/lab_steel', 'fume_hood': f'{NS}:block/enamel',
}
BLOCK_DISPLAY = {  # same as minecraft:block/block
    'gui': {'rotation': [30, 225, 0], 'translation': [0, 0, 0], 'scale': [0.625, 0.625, 0.625]},
    'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.25, 0.25, 0.25]},
    'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [0.5, 0.5, 0.5]},
    'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.375, 0.375, 0.375]},
    'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 0, 0], 'scale': [0.40, 0.40, 0.40]},
    'firstperson_lefthand': {'rotation': [0, 225, 0], 'translation': [0, 0, 0], 'scale': [0.40, 0.40, 0.40]},
}

TALL_DISPLAY = {  # two blocks tall: smaller and moved down so the middle stays in the middle
    'gui': {'rotation': [30, 225, 0], 'translation': [0, -2.6, 0], 'scale': [0.38, 0.38, 0.38]},
    'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [0.18, 0.18, 0.18]},
    'fixed': {'rotation': [0, 0, 0], 'translation': [0, -2.6, 0], 'scale': [0.33, 0.33, 0.33]},
    'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 1.5, -1.5], 'scale': [0.26, 0.26, 0.26]},
    'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, -2, 0], 'scale': [0.28, 0.28, 0.28]},
    'firstperson_lefthand': {'rotation': [0, 225, 0], 'translation': [0, -2, 0], 'scale': [0.28, 0.28, 0.28]},
}

def gen_geo():
    import geo_machines
    geo_machines.build(ROOT)
    for name, particle in GEO_PARTICLES.items():
        model(f'block/{name}', {'particle': particle})
        wjson(f'blockstates/{name}.json', {'variants': {'': {'model': f'{NS}:block/{name}'}}})
        model(f'item/{name}', {'particle': particle}, parent='minecraft:builtin/entity', display=TALL_DISPLAY if name == 'grow_tent' else BLOCK_DISPLAY)

# =====================================================================
# Drug lab: furniture, armor
# =====================================================================
def stairs_states(name, base):
    variants = {}
    for facing, y0 in (('east', 0), ('south', 90), ('west', 180), ('north', 270)):
        for half in ('bottom', 'top'):
            for shape in ('straight', 'inner_left', 'inner_right', 'outer_left', 'outer_right'):
                m = {'straight': base, 'inner_left': base + '_inner', 'inner_right': base + '_inner',
                     'outer_left': base + '_outer', 'outer_right': base + '_outer'}[shape]
                y = y0
                if shape in ('inner_left', 'outer_left'): y = (y + 270) % 360
                if half == 'top':
                    if shape in ('inner_left', 'outer_left'): y = (y + 90) % 360
                    elif shape in ('inner_right', 'outer_right'): y = (y + 90) % 360
                v = {'model': f'{NS}:block/{m}'}
                if half == 'top': v['x'] = 180
                if y: v['y'] = y
                if half == 'top' or y: v['uvlock'] = True
                variants[f'facing={facing},half={half},shape={shape}'] = v
    wjson(f'blockstates/{name}.json', {'variants': variants})

def gen_lab():
    T = lambda n: f'{NS}:block/{n}'
    tex = {
        'lab_tiles': LT.lab_tiles(), 'hazard_stripes': LT.hazard_stripes(),
        'lab_steel': LT.steel(30), 'enamel': LT.enamel(),
        'counter_front': LT.counter_front(), 'counter_side': LT.counter_side(), 'counter_top': LT.counter_top(),
        'chemical_barrel_side': LT.barrel_side('#2f68b8', '#f0c020'), 'chemical_barrel_top': LT.barrel_top('#2f68b8'),
        'hazard_barrel_side': LT.barrel_side('#f0c020', '#f0c020', True), 'hazard_barrel_top': LT.barrel_top('#f0c020'),
        'gas_cylinder_side': LT.cylinder_side(), 'gas_cylinder_top': LT.cylinder_top(), 'lab_bottles': LT.bottles(),
        'plastic_sheeting': LT.plastic(), 'plastic_sheeting_top': LT.plastic_top(), 'hazard_sign': LT.hazard_sign(),
        'sign_back': LT.sign_back(), 'lab_light': LT.light_panel(),
    }
    for k, v in tex.items():
        wtex(f'block/{k}', v)
    wtex('models/armor/gas_mask_layer_1', LT.gas_mask_layer())
    wtex('models/armor/hazmat_layer_1', LT.hazmat_layer1())
    wtex('models/armor/hazmat_layer_2', LT.hazmat_layer2())

    # ---- Tiles, slab, stairs, stripes ----
    for name in ('lab_tiles', 'hazard_stripes'):
        model(f'block/{name}', {'all': T(name)}, parent='minecraft:block/cube_all')
        wjson(f'blockstates/{name}.json', {'variants': {'': {'model': f'{NS}:block/{name}'}}}); block_item(name)
    tt = {'bottom': T('lab_tiles'), 'top': T('lab_tiles'), 'side': T('lab_tiles')}
    model('block/lab_tile_slab', tt, parent='minecraft:block/slab')
    model('block/lab_tile_slab_top', tt, parent='minecraft:block/slab_top')
    wjson('blockstates/lab_tile_slab.json', {'variants': {'type=bottom': {'model': f'{NS}:block/lab_tile_slab'},
                                                          'type=top': {'model': f'{NS}:block/lab_tile_slab_top'},
                                                          'type=double': {'model': f'{NS}:block/lab_tiles'}}})
    block_item('lab_tile_slab')
    model('block/lab_tile_stairs', tt, parent='minecraft:block/stairs')
    model('block/lab_tile_stairs_inner', tt, parent='minecraft:block/inner_stairs')
    model('block/lab_tile_stairs_outer', tt, parent='minecraft:block/outer_stairs')
    stairs_states('lab_tile_stairs', 'lab_tile_stairs'); block_item('lab_tile_stairs')

    # ---- Counter ----
    model('block/lab_counter', {'particle': T('counter_side'), 'front': T('counter_front'), 'side': T('counter_side'), 'top': T('counter_top')},
          [box([0, 0, 0], [16, 15, 16], {'north': 'front', 'south': 'side', 'east': 'side', 'west': 'side', 'down': 'side'}),
           box([-0.5, 15, -0.5], [16.5, 16, 16.5], 'top')], parent='minecraft:block/block')
    facing_states('lab_counter'); block_item('lab_counter')

    # ---- Barrels, gas cylinder ----
    for name in ('chemical_barrel', 'hazard_barrel'):
        model(f'block/{name}', {'particle': T(f'{name}_side'), 'side': T(f'{name}_side'), 'top': T(f'{name}_top')},
              [box([1.5, 0, 1.5], [14.5, 16, 14.5], {'north': 'side', 'south': 'side', 'east': 'side', 'west': 'side', 'up': 'top', 'down': 'top'})],
              parent='minecraft:block/block')
        wjson(f'blockstates/{name}.json', {'variants': {'': {'model': f'{NS}:block/{name}'}}}); block_item(name)
    model('block/gas_cylinder', {'particle': T('gas_cylinder_side'), 'side': T('gas_cylinder_side'), 'top': T('gas_cylinder_top'), 'steel': T('lab_steel')},
          [box([4.5, 0, 4.5], [11.5, 14, 11.5], {'north': 'side', 'south': 'side', 'east': 'side', 'west': 'side', 'up': 'top', 'down': 'top'}),
           box([5.25, 14, 5.25], [10.75, 15, 10.75], 'top'), box([6.75, 15, 6.75], [9.25, 16.5, 9.25], 'steel'),
           box([5.5, 16, 7.5], [10.5, 17, 8.5], 'steel')], parent='minecraft:block/block')
    wjson('blockstates/gas_cylinder.json', {'variants': {'': {'model': f'{NS}:block/gas_cylinder'}}}); block_item('gas_cylinder')

    # ---- Glassware shelf (wall) ----
    def bottle(x0, y0, z0, w_, h, col):
        return box([x0, y0, z0], [x0 + w_, y0 + h, z0 + w_], 'b', uvs={d: [col * 4, 16 - h, col * 4 + w_, 16] for d in ('north', 'south', 'east', 'west')}
                   | {'up': [col * 4, 0, col * 4 + w_, w_]})
    els = [box([0, 2, 8], [16, 3, 16], 'wood'), box([0, 9, 8], [16, 10, 16], 'wood'),
           box([0.5, 0, 15], [1.5, 15, 16], 'wood'), box([14.5, 0, 15], [15.5, 15, 16], 'wood'),
           bottle(1.5, 3, 10.5, 2.5, 5, 0), bottle(5, 3, 11, 2, 4, 1), bottle(8.5, 3, 10.5, 3, 3.5, 2), bottle(12.5, 3, 11, 2, 5.5, 0),
           bottle(2, 10, 10.5, 3, 4.5, 1), bottle(6.5, 10, 11, 2, 3, 3), bottle(10.5, 10, 10.5, 3, 4, 2)]
    model('block/glassware_shelf', {'particle': 'minecraft:block/spruce_planks', 'wood': 'minecraft:block/spruce_planks', 'b': T('lab_bottles')},
          els, parent='minecraft:block/block', render_type='minecraft:translucent')
    facing_states('glassware_shelf'); block_item('glassware_shelf')

    # ---- Plastic sheeting (pane) ----
    pt = {'pane': T('plastic_sheeting'), 'edge': T('plastic_sheeting_top')}
    for suffix, parent in (('post', 'template_glass_pane_post'), ('side', 'template_glass_pane_side'), ('side_alt', 'template_glass_pane_side_alt'),
                           ('noside', 'template_glass_pane_noside'), ('noside_alt', 'template_glass_pane_noside_alt')):
        model(f'block/plastic_sheeting_{suffix}', pt, parent=f'minecraft:block/{parent}', render_type='minecraft:translucent')
    P = lambda s_: f'{NS}:block/plastic_sheeting_{s_}'
    wjson('blockstates/plastic_sheeting.json', {'multipart': [
        {'apply': {'model': P('post')}},
        {'when': {'north': 'true'}, 'apply': {'model': P('side')}},
        {'when': {'east': 'true'}, 'apply': {'model': P('side'), 'y': 90}},
        {'when': {'south': 'true'}, 'apply': {'model': P('side_alt')}},
        {'when': {'west': 'true'}, 'apply': {'model': P('side_alt'), 'y': 90}},
        {'when': {'north': 'false'}, 'apply': {'model': P('noside')}},
        {'when': {'east': 'false'}, 'apply': {'model': P('noside_alt')}},
        {'when': {'south': 'false'}, 'apply': {'model': P('noside_alt'), 'y': 90}},
        {'when': {'west': 'false'}, 'apply': {'model': P('noside'), 'y': 270}}]})
    model('item/plastic_sheeting', {'layer0': T('plastic_sheeting')}, parent='minecraft:item/generated')

    # ---- Hazard sign (wall) ----
    model('block/hazard_sign', {'particle': T('hazard_sign'), 'front': T('hazard_sign'), 'back': T('sign_back')},
          [box([1, 1, 15], [15, 15, 16], {'north': 'front', 'south': 'back', 'east': 'back', 'west': 'back', 'up': 'back', 'down': 'back'})],
          parent='minecraft:block/block')
    facing_states('hazard_sign'); model('item/hazard_sign', {'layer0': T('hazard_sign')}, parent='minecraft:item/generated')

    # ---- Ceiling light ----
    model('block/lab_light', {'particle': T('lab_light'), 'light': T('lab_light'), 'steel': T('lab_steel')},
          [{'from': [1, 14, 3], 'to': [15, 16, 13], 'faces': {'down': face('light'), 'north': face('steel'), 'south': face('steel'),
                                                             'east': face('steel'), 'west': face('steel'), 'up': face('steel')},
            'shade': False}], parent='minecraft:block/block')
    wjson('blockstates/lab_light.json', {'variants': {'': {'model': f'{NS}:block/lab_light'}}}); block_item('lab_light')

if __name__ == '__main__':
    tex_dir = os.path.join(ROOT, 'textures')
    for sub in ('models', 'blockstates', 'textures', 'particles', 'geo', 'animations'):
        d = os.path.join(ROOT, sub)
        if os.path.isdir(d):
            shutil.rmtree(d)
    gen_cannabis(); gen_tobacco(); gen_poppy(); gen_coca(); gen_mushroom(); gen_wild()
    gen_machines(); gen_geo(); gen_items(); gen_misc(); gen_shaders(); gen_lab()
    # Volumetric 3D models replace the simple plant models and add 3D held-item models
    import models3d
    models3d.run()
    # Seeds/spores place plants - their item models are normal items (generated in gen_items)
    print('assets ok')
