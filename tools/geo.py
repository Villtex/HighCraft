"""GeckoLib model builder: boxes in block space -> geo.json, animation.json and textures.

Coordinates are block pixels like in vanilla block models (0..16, x = east, z = south, the front looks to -z / north).
The builder converts to Bedrock space (mirrored x) itself. Every visible face gets its own patch in the texture atlas and is
painted by a *material* that knows the 3D position of each texel; soft contact shadows (ambient occlusion) are baked in,
because block entities get none from the game.

Three textures per model (all share one UV layout):
  textures/geo/<name>.png        base (cutout)
  textures/geo/<name>_glow.png   full-bright texels (LEDs, screens, fire), added on top of the base while the machine runs
  textures/geo/<name>_glass.png  translucent texels (glass), drawn last

Boxes that own glow or glass texels are moved to a child bone "<bone>_fx", so the renderer can skip everything else in
those two passes. Bones called "lit_*" are only visible while the machine runs, "idle_*" only while it does not.
"""
import hashlib, json, math, os
import numpy as np
from PIL import Image

PX = 2                      # texels per block pixel (32x32 per block, same density as the item icons)
AO_DIST, AO_STRENGTH = 4.5, 0.62
FACES = {                   # outward normal, u axis (texture left -> right), v axis (texture top -> bottom), as GeckoLib maps them
    'north': ((0, 0, -1), (-1, 0, 0), (0, -1, 0)), 'south': ((0, 0, 1), (1, 0, 0), (0, -1, 0)),
    'east': ((1, 0, 0), (0, 0, -1), (0, -1, 0)), 'west': ((-1, 0, 0), (0, 0, 1), (0, -1, 0)),
    'up': ((0, 1, 0), (-1, 0, 0), (0, 0, -1)), 'down': ((0, -1, 0), (-1, 0, 0), (0, 0, 1)),
}


def col(c):
    """'#rrggbb', 'rrggbb' or an (r, g, b) tuple -> float array 0..255."""
    if isinstance(c, str):
        c = c.lstrip('#')
        return np.array([int(c[i:i + 2], 16) for i in (0, 2, 4)], float)
    return np.array(c[:3], float)


def mix(a, b, t): return col(a) + (col(b) - col(a)) * t


def rotation(r):
    """Rotation matrix (degrees, X then Y then Z) in block space."""
    x, y, z = (math.radians(v) for v in r)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    X = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    Y = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Z = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Z @ Y @ X


def _hemisphere(n=28):
    """Cosine-weighted directions around +z (golden spiral), the same for every texel so the shadows stay clean."""
    out = []
    for i in range(n):
        r, phi = math.sqrt((i + 0.5) / n), i * 2.399963
        out.append((r * math.cos(phi), r * math.sin(phi), math.sqrt(max(0.0, 1 - r * r))))
    return np.array(out)


HEMI = _hemisphere()


class Box:
    def __init__(self, bone, frm, to, mat, detail, rot, pivot, solid, skip):
        self.bone, self.a, self.b = bone, np.array(frm, float), np.array(to, float)
        assert (self.b > self.a).all(), f'empty box {frm} {to}'
        self.mat, self.detail, self.solid, self.skip = mat, detail or {}, solid, skip
        self.rot = rot
        self.pivot = np.array(pivot if pivot is not None else (self.a + self.b) / 2, float)
        self.R = rotation(rot) if rot else np.eye(3)
        self.faces = {}

    def to_world(self, p): return (p - self.pivot) @ self.R.T + self.pivot
    def to_local(self, p): return (p - self.pivot) @ self.R + self.pivot


class Patch:
    """One face while it is being painted. w/h in texels, X/Y/Z = block position of every texel (h x w arrays)."""
    def __init__(self, box, face, seed):
        self.box, self.face = box, face
        n, u, v = (np.array(t, float) for t in FACES[face])
        size = box.b - box.a
        self.su, self.sv = float(abs(u) @ size), float(abs(v) @ size)
        self.w, self.h = max(1, round(self.su * PX)), max(1, round(self.sv * PX))
        corner = np.where(n + u * -1 + v * -1 > 0, box.b, box.a)   # top left corner of the texture
        fu, fv = (np.arange(self.w) + 0.5) / self.w * self.su, (np.arange(self.h) + 0.5) / self.h * self.sv
        P = corner + fu[None, :, None] * u + fv[:, None, None] * v
        self.P, self.n = P, n
        self.X, self.Y, self.Z = P[..., 0], P[..., 1], P[..., 2]
        self.i, self.j = np.meshgrid(np.arange(self.w), np.arange(self.h))
        self.rng = np.random.default_rng(seed)
        self.rgb = np.zeros((self.h, self.w, 3))
        self.a = np.ones((self.h, self.w))
        self.glow, self.glass = np.zeros((self.h, self.w, 4)), np.zeros((self.h, self.w, 4))
        self.shade = np.ones((self.h, self.w))      # 0 = no baked shadow (self-lit texels)

    # ---- drawing helpers for details (texel rectangles, inclusive, negative = from the right/bottom) ----
    def _r(self, x0, y0, x1, y1):
        f = lambda v, n: v + n if v < 0 else v
        x0, x1, y0, y1 = f(x0, self.w), f(x1, self.w), f(y0, self.h), f(y1, self.h)
        return slice(max(0, y0), max(0, y1 + 1)), slice(max(0, x0), max(0, x1 + 1))

    def rect(self, x0, y0, x1, y1, c):
        s = self._r(x0, y0, x1, y1)
        self.rgb[s], self.a[s] = col(c), 1
        return self

    def px(self, x, y, c): return self.rect(x, y, x, y, c)

    def light(self, x0, y0, x1, y1, on, off=None):
        """Self-lit texels: `off` is the colour while the machine stands still."""
        s = self._r(x0, y0, x1, y1)
        off = col(off) if off is not None else mix(on, '101418', 0.68)
        self.rgb[s], self.a[s] = off, 1
        self.glow[s] = [*np.clip(col(on) - off * 0.6, 0, 255), 255]
        return self

    def frame(self, x0, y0, x1, y1, tl, br=None):
        br = br if br is not None else tl
        self.rect(x0, y0, x1, y0, tl).rect(x0, y0, x0, y1, tl).rect(x0, y1, x1, y1, br).rect(x1, y0, x1, y1, br)
        return self


class Model:
    def __init__(self, name):
        self.name, self.bones, self.boxes, self.anims = name, {}, [], {}
        self.bone('base')

    # ---------------------------------------------------------------- building
    def bone(self, name, pivot=(8, 0, 8), parent=None, rot=(0, 0, 0), moving=None):
        """moving: the part is animated - it neither receives nor casts baked shadows from/onto other bones."""
        if moving is None: moving = self.bones[parent]['moving'] if parent else False
        self.bones[name] = {'pivot': pivot, 'parent': parent, 'rot': rot, 'moving': name if moving is True else moving}
        return name

    def box(self, bone, frm, to, mat, detail=None, rot=None, pivot=None, solid=True, skip=()):
        self.boxes.append(Box(bone, frm, to, mat, detail, rot, pivot, solid, skip))
        return self

    def round(self, bone, axis, centre, d, start, end, mat, detail=None, step=1.0, solid=True, skip=()):
        """Cylinder along an axis as a pixel circle of non-overlapping boxes. centre = the other two coordinates (x, y, z order)."""
        n = max(2, round(d / step))
        rows = []
        for k in range(n):                       # width of every row of the circle
            y = (k + 0.5) / n * 2 - 1
            half = math.sqrt(max(0.0, 1 - y * y)) * n / 2
            rows.append(max(1 if n % 2 else 2, 2 * round(half) if n % 2 == 0 else 2 * round(half - 0.5) + 1))
        k = 0
        while k < n:
            e = k
            while e + 1 < n and rows[e + 1] == rows[k]: e += 1
            w = min(n, rows[k]) * step
            c0, c1 = centre
            lo, hi = c1 - d / 2 + k * d / n, c1 - d / 2 + (e + 1) * d / n
            f, t = {'y': ((c0 - w / 2, start, lo), (c0 + w / 2, end, hi)), 'x': ((start, c0 - w / 2, lo), (end, c0 + w / 2, hi)),
                    'z': ((c0 - w / 2, lo, start), (c0 + w / 2, hi, end))}[axis]
            self.box(bone, f, t, mat, detail, solid=solid, skip=skip)
            k = e + 1
        return self

    def anim(self, name, length, bones, n=24):
        """bones: {bone: {'rotation'|'position'|'scale': {time: [x, y, z]} or a function of the time}} in block space."""
        out = {}
        for b, channels in bones.items():
            for ch, keys in channels.items():
                if callable(keys): keys = {length * i / n: keys(length * i / n) for i in range(n + 1)}
                conv = {'rotation': lambda v: [-v[0], -v[1], v[2]], 'position': lambda v: [-v[0], v[1], v[2]], 'scale': list}[ch]
                out.setdefault(b, {})[ch] = {f'{t:.4f}': [round(float(c) + 0.0, 4) for c in conv(v)] for t, v in sorted(keys.items())}
        self.anims[name] = {'loop': True, 'animation_length': length, 'bones': out}
        return self

    # ---------------------------------------------------------------- baking
    def _occluders(self, box):
        group = self.bones[box.bone]['moving']
        return [o for o in self.boxes if o.solid and o is not box and self.bones[o.bone]['moving'] == group
                and not o.bone.startswith(('lit_', 'idle_'))]

    def _hidden(self, pts, occ):
        inside = np.zeros(len(pts), bool)
        for o in occ:
            q = o.to_local(pts)
            inside |= ((q > o.a - 1e-6) & (q < o.b + 1e-6)).all(1)
        return inside

    def _ambient(self, pts, normal, occ):
        """Occlusion 0..1 per point: rays over the hemisphere against all boxes (and the floor)."""
        n = normal / np.linalg.norm(normal)
        t = np.cross(n, (0, 1, 0) if abs(n[1]) < 0.9 else (1, 0, 0)); t /= np.linalg.norm(t)
        D = HEMI @ np.array([t, np.cross(n, t), n])
        best = np.full((len(pts), len(D)), AO_DIST)
        for o in occ:
            p, d = o.to_local(pts), D @ o.R
            if (np.abs(p - (o.a + o.b) / 2) > (o.b - o.a) / 2 + AO_DIST).any(1).all(): continue
            with np.errstate(divide='ignore', invalid='ignore'):
                inv = 1 / np.where(np.abs(d) < 1e-9, 1e-9, d)
                t0, t1 = (o.a - p)[:, None] * inv, (o.b - p)[:, None] * inv
            near, far = np.minimum(t0, t1).max(2), np.maximum(t0, t1).min(2)
            hit = (far > np.maximum(near, 0)) & (far > 1e-3)
            best = np.where(hit, np.minimum(best, np.maximum(near, 0)), best)
        occl = (1 - best / AO_DIST)
        down = D[:, 1] < -1e-3                                          # the floor counts half
        floor = np.where(down, pts[:, 1:2] / np.where(down, -D[:, 1], 1), AO_DIST)
        occl = np.maximum(occl, 0.5 * np.clip(1 - floor / AO_DIST, 0, 1))
        return occl.mean(1)

    def _separate(self):
        """Pushes faces that lie exactly on the face of an earlier box out by a hair, otherwise they flicker (z-fighting)."""
        moved = 0
        for i, b in enumerate(self.boxes):
            if b.rot: continue
            others = [o for o in self.boxes[:i] if not o.rot and self.bones[o.bone]['moving'] == self.bones[b.bone]['moving']]
            for axis in range(3):
                rest = [k for k in range(3) if k != axis]
                for side, step in ((b.a, -0.012), (b.b, 0.012)):
                    for _ in range(8):
                        if not any(abs((o.a if side is b.a else o.b)[axis] - side[axis]) < 0.006
                                   and all(min(o.b[k], b.b[k]) - max(o.a[k], b.a[k]) > 0.05 for k in rest) for o in others): break
                        side[axis] += step
                        moved += 1
        return moved

    def bake(self):
        self.separated = self._separate()
        self.patches = []
        for k, box in enumerate(self.boxes):
            occ = self._occluders(box)
            for f, (face, (n, _, _)) in enumerate(FACES.items()):
                if face in box.skip: continue
                seed = int(hashlib.md5(f'{self.name}/{k}/{face}'.encode()).hexdigest()[:8], 16)
                p = Patch(box, face, seed)
                wn = box.R @ np.array(n, float)
                pts = box.to_world(p.P.reshape(-1, 3)) + wn * 0.02
                cover = occ if box.solid else occ + [o for o in self.boxes if o is not box and o.mat is box.mat and o.bone == box.bone]
                hidden = np.ones(len(pts), bool)                         # a texel is hidden if all four corners are
                for su, sv in ((-1, -1), (-1, 1), (1, -1), (1, 1)):
                    corner = p.P + (su * 0.48 * p.su / p.w) * np.array(FACES[face][1]) + (sv * 0.48 * p.sv / p.h) * np.array(FACES[face][2])
                    hidden &= self._hidden(box.to_world(corner.reshape(-1, 3)) + wn * 0.02, cover)
                if hidden.all(): continue
                mat = box.mat[face] if isinstance(box.mat, dict) and face in box.mat else box.mat['*'] if isinstance(box.mat, dict) else box.mat
                mat(p)
                for key, det in box.detail.items():
                    if face in key.split(): det(p)
                ao = self._ambient(pts, wn, occ).reshape(p.h, p.w)
                ao = np.round(ao * 7) / 7                                # few clean steps instead of a smooth gradient
                p.rgb *= (1 - AO_STRENGTH * ao * p.shade)[..., None]
                if not box.solid:                                        # no inner walls between the parts of one glass body
                    m = hidden.reshape(p.h, p.w)
                    p.a[m], p.glow[m], p.glass[m] = 0, 0, 0
                box.faces[face] = p
                self.patches.append(p)
        # ---- atlas: identical patches share their texels ----
        rects, order = {}, []
        for p in self.patches:
            p.glow[..., :3] *= p.glow[..., 3:] / 255                    # additive blending ignores alpha
            data = [np.clip(np.dstack([p.rgb, p.a * 255]), 0, 255), np.clip(p.glow, 0, 255), np.clip(p.glass, 0, 255)]
            p.layers = [d.round().astype(np.uint8) for d in data]
            p.key = (p.w, p.h, hashlib.md5(b''.join(d.tobytes() for d in p.layers)).digest())
            if p.key not in rects: rects[p.key] = None; order.append(p)
        order.sort(key=lambda p: (-p.h, -p.w))
        area = sum(p.w * p.h for p in order)
        width = 64
        while width * width < area * 1.1: width *= 2
        x = y = row = 0
        for p in order:
            if x + p.w > width: x, y, row = 0, y + row, 0
            rects[p.key] = (x, y)
            x, row = x + p.w, max(row, p.h)
        height = 32
        while height < y + row: height *= 2
        self.tw, self.th = width, height
        self.atlas = [np.zeros((height, width, 4), np.uint8) for _ in range(3)]
        for p in self.patches:
            p.uv = rects[p.key]
            for a, d in zip(self.atlas, p.layers): a[p.uv[1]:p.uv[1] + p.h, p.uv[0]:p.uv[0] + p.w] = d
        return self

    def has(self, layer): return bool(self.atlas[layer][..., 3].any())

    # ---------------------------------------------------------------- export
    def geo(self):
        def cube(b):
            c = {'origin': [8 - b.b[0], b.a[1], b.a[2] - 8], 'size': list(b.b - b.a)}
            if b.rot:
                c['pivot'] = [8 - b.pivot[0], b.pivot[1], b.pivot[2] - 8]
                c['rotation'] = [-b.rot[0], -b.rot[1], b.rot[2]]
            c['uv'] = {f: {'uv': list(p.uv), 'uv_size': [p.w, p.h]} for f, p in b.faces.items()}
            return {k: [round(float(x) + 0.0, 4) for x in v] if isinstance(v, list) else v for k, v in c.items()}

        bones = []
        for name, b in self.bones.items():
            own = [x for x in self.boxes if x.bone == name and x.faces]
            fx = [x for x in own if any(p.glow.any() or p.glass.any() for p in x.faces.values())]
            pivot = [round(8 - b['pivot'][0], 4), b['pivot'][1], round(b['pivot'][2] - 8, 4)]
            d = {'name': name, 'pivot': pivot}
            if b['parent']: d['parent'] = b['parent']
            if any(b['rot']): d['rotation'] = [-b['rot'][0], -b['rot'][1], b['rot'][2]]
            d['cubes'] = [cube(x) for x in own if x not in fx]
            bones.append(d)
            if fx: bones.append({'name': name + '_fx', 'parent': name, 'pivot': pivot, 'cubes': [cube(x) for x in fx]})
        return {'format_version': '1.12.0', 'minecraft:geometry': [{'description': {
            'identifier': f'geometry.{self.name}', 'texture_width': self.tw, 'texture_height': self.th,
            'visible_bounds_width': 3, 'visible_bounds_height': 3, 'visible_bounds_offset': [0, 1, 0]}, 'bones': bones}]}

    def write(self, assets):
        def dump(rel, obj):
            path = os.path.join(assets, rel)
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, 'w', encoding='utf-8') as f: json.dump(obj, f, separators=(',', ':'))
        dump(f'geo/block/{self.name}.geo.json', self.geo())
        if self.anims: dump(f'animations/block/{self.name}.animation.json', {'format_version': '1.8.0', 'animations': self.anims})
        os.makedirs(os.path.join(assets, 'textures', 'geo'), exist_ok=True)
        for i, suffix in enumerate(('', '_glow', '_glass')):
            if i == 0 or self.has(i):
                Image.fromarray(self.atlas[i], 'RGBA').save(os.path.join(assets, 'textures', 'geo', f'{self.name}{suffix}.png'), optimize=True)

    # ---------------------------------------------------------------- preview (without the game)
    def _pose(self, anim, time):
        """World transform per bone for an animation at a point in time."""
        chans = self.anims.get(anim, {}).get('bones', {}) if anim else {}

        def at(b, ch, default):
            keys = sorted((float(t), v) for t, v in chans.get(b, {}).get(ch, {}).items())
            if not keys: return np.array(default, float)
            lo = max((k for k in keys if k[0] <= time), default=keys[0]); hi = min((k for k in keys if k[0] >= time), default=keys[-1])
            f = 0 if hi[0] == lo[0] else (time - lo[0]) / (hi[0] - lo[0])
            return np.array(lo[1], float) * (1 - f) + np.array(hi[1], float) * f

        def transform(name):
            b = self.bones[name]
            r = at(name, 'rotation', (0, 0, 0)) * (-1, -1, 1) + np.array(b['rot'], float)
            R = rotation(r) * at(name, 'scale', (1, 1, 1))
            move, piv = at(name, 'position', (0, 0, 0)) * (-1, 1, 1), np.array(b['pivot'], float)
            parent = transform(b['parent']) if b['parent'] else (lambda p: p)
            return lambda p: parent((p - piv) @ R.T + piv + move)
        return {n: transform(n) for n in self.bones}

    def preview(self, views=((-35, 24), (35, 24), (145, 24), (0, 55)), size=420, lit=True, anim='run', time=0.0, zoom=1.0, focus=(8, 8, 8)):
        """RGB image with one picture per view (yaw, pitch); 0 = from the front. Same light as Minecraft uses for entities."""
        pose = self._pose(anim if lit else None, time)
        quads = []
        for b in self.boxes:
            if b.bone.startswith('lit_') and not lit or b.bone.startswith('idle_') and lit: continue
            for face, p in b.faces.items():
                _, u, v = (np.array(t, float) for t in FACES[face])
                o = p.P[0, 0] - u * p.su / p.w / 2 - v * p.sv / p.h / 2
                c = pose[b.bone](b.to_world(np.array([o, o + u * p.su, o + v * p.sv])))
                quads.append((c, p))
        sheet = Image.new('RGB', (size * len(views), size))
        for k, (yaw, pitch) in enumerate(views):
            R = rotation((-pitch, 0, 0)) @ rotation((0, yaw, 0))
            img = np.empty((size, size, 3)); img[:] = np.linspace((168, 196, 226), (120, 140, 160), size)[:, None]
            zb = np.full((size, size), np.inf)
            scale, todo = size / 24 * zoom, []
            for c, p in quads:
                q = (c - np.array(focus, float)) @ R.T
                s = np.column_stack([size / 2 - q[:, 0] * scale, size / 2 - q[:, 1] * scale, q[:, 2]])
                e1, e2 = s[1] - s[0], s[2] - s[0]
                det = e1[0] * e2[1] - e1[1] * e2[0]
                if abs(det) < 1e-6: continue
                xs, ys = [s[0][0], s[1][0], s[2][0], s[1][0] + e2[0]], [s[0][1], s[1][1], s[2][1], s[1][1] + e2[1]]
                x0, x1, y0, y1 = max(0, int(min(xs))), min(size - 1, int(max(xs)) + 1), max(0, int(min(ys))), min(size - 1, int(max(ys)) + 1)
                if x0 > x1 or y0 > y1: continue
                X, Y = np.meshgrid(np.arange(x0, x1 + 1) + 0.5 - s[0][0], np.arange(y0, y1 + 1) + 0.5 - s[0][1])
                a, b_ = (X * e2[1] - Y * e2[0]) / det, (Y * e1[0] - X * e1[1]) / det
                ok = (a >= 0) & (a < 1) & (b_ >= 0) & (b_ < 1)
                tx, ty = np.clip((a * p.w).astype(int), 0, p.w - 1), np.clip((b_ * p.h).astype(int), 0, p.h - 1)
                z = s[0][2] + a * e1[2] + b_ * e2[2]
                n = np.cross(c[1] - c[0], c[2] - c[0]); n = -n / (np.linalg.norm(n) or 1)
                L0, L1 = np.array([0.2, 1, -0.7]), np.array([-0.2, 1, 0.7])
                n = n if n @ np.array(p.box.R @ p.n) > -0.5 else -n
                light = min(1, 0.4 + 0.6 * (max(0, n @ L0 / np.linalg.norm(L0)) + max(0, n @ L1 / np.linalg.norm(L1))))
                reg = (slice(y0, y1 + 1), slice(x0, x1 + 1))
                base = p.layers[0][ty, tx].astype(float)
                vis = ok & (base[..., 3] > 25) & (z < zb[reg])
                rgb = base[..., :3] * light
                if lit:
                    g = p.layers[1][ty, tx].astype(float)
                    rgb = rgb + g[..., :3]
                img[reg] = np.where(vis[..., None], rgb, img[reg]); zb[reg] = np.where(vis, z, zb[reg])
                if p.glass.any(): todo.append((z.mean(), reg, ok, z, p.layers[2][ty, tx].astype(float), light))
            for _, reg, ok, z, g, light in sorted(todo, key=lambda t: -t[0]):
                al = np.where(ok & (z < zb[reg]), g[..., 3] / 255, 0)[..., None]
                img[reg] = img[reg] * (1 - al) + g[..., :3] * light * al
            sheet.paste(Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)), (k * size, 0))
        return sheet


# =====================================================================
# Materials: functions painting a Patch
# =====================================================================
def _grain(p, amount):
    p.rgb *= 1 + (p.rng.random((p.h, p.w, 1)) - 0.5) * amount


def plate(base, hi=None, lo=None, rivets=True, grain=0.03):
    """Clean painted or steel plate: light upper edge, dark contour, rivets on big faces, slightly darker towards the bottom."""
    hi = mix(base, 'ffffff', 0.28) if hi is None else col(hi)
    lo = mix(base, '000000', 0.38) if lo is None else col(lo)

    def paint(p):
        side = p.n[1] == 0
        p.rgb[:] = col(base) if side else mix(base, hi, 0.35) if p.n[1] > 0 else lo
        if side and p.h > 6:
            p.rgb *= (1.03 - 0.10 * np.floor(p.j / p.h * 4) / 3)[..., None]
        _grain(p, grain)
        if p.w >= 5 and p.h >= 5:
            p.frame(0, 0, -1, -1, mix(base, hi, 0.75), mix(base, lo, 0.7))
        elif side and p.h >= 2:
            p.rect(0, 0, -1, 0, mix(base, hi, 0.75))
        if rivets and p.w >= 14 and p.h >= 14:
            for x in (3, p.w - 4):
                for y in (3, p.h - 4):
                    p.px(x, y, hi).px(x, y + 1, lo)
    return paint


def solid(c, grain=0.05):
    def paint(p):
        p.rgb[:] = col(c)
        _grain(p, grain)
    return paint


def tube(axis, centre, base, hi=None, lo=None, bands=(), grain=0.02, cap=None):
    """Metal cylinder shaded by the angle of the surface; bands = [(from, to, colour)] along the axis."""
    hi = mix(base, 'ffffff', 0.45) if hi is None else col(hi)
    lo = mix(base, '000000', 0.45) if lo is None else col(lo)
    k = 'xyz'.index(axis)
    o = [i for i in range(3) if i != k]

    def paint(p):
        a, b = p.P[..., o[0]] - centre[0], p.P[..., o[1]] - centre[1]
        r = np.hypot(a, b) + 1e-6
        if abs(p.n[k]) > 0.5:                                    # end caps: faint turned rings
            p.rgb[:] = col(cap) if cap is not None else mix(base, hi, 0.25)
            p.rgb *= (1 + 0.05 * np.where(np.floor(r) % 2 == 0, 1, -1))[..., None]
            return
        light = {'y': (-0.55, -0.83), 'x': (0.8, -0.6), 'z': (-0.55, 0.83)}[axis]
        t = (a * light[0] + b * light[1]) / r                    # -1 .. 1
        t = np.round(t * 3) / 3
        rgb = np.where(t[..., None] > 0, col(base) + (hi - col(base)) * np.clip(t, 0, 1)[..., None] ** 1.4,
                       col(base) + (lo - col(base)) * np.clip(-t, 0, 1)[..., None])
        along = p.P[..., k]
        for f, e, c in bands:
            m = (along >= f) & (along < e)
            rgb = np.where(m[..., None], rgb / (col(base) + 1) * col(c), rgb)
        p.rgb[:] = rgb
        _grain(p, grain)
    return paint


def glass(tint='cfe8ee', alpha=46, edge=150, glints=True):
    """Translucent pane: strong rim, soft body and diagonal reflections."""
    def paint(p):
        p.a[:] = 0
        g = p.glass
        g[..., :3], g[..., 3] = col(tint), alpha
        if p.w >= 4 and p.h >= 4 and glints:
            d = (p.i + p.j) % max(9, (p.w + p.h) // 2)
            m = ((d == 3) | (d == 4)) & (p.j > 0) & (p.j < p.h - 1)
            g[m] = [255, 255, 255, alpha + 60]
        for s in ((0, slice(None)), (-1, slice(None)), (slice(None), 0), (slice(None), -1)):
            g[s][..., :3], g[s][..., 3] = mix(tint, 'ffffff', 0.45), edge
    return paint


def liquid(c, glow=False, top=None):
    """Opaque liquid inside glass: light surface line, darker towards the bottom, a few bubbles."""
    def paint(p):
        if p.n[1] > 0:
            p.rgb[:] = col(top) if top is not None else mix(c, 'ffffff', 0.35)
        else:
            t = np.floor(p.j / max(1, p.h) * 4) / 4
            p.rgb[:] = col(c) * (1.08 - 0.34 * t)[..., None]
            p.rect(0, 0, -1, 0, mix(c, 'ffffff', 0.45))
        m = p.rng.random((p.h, p.w)) < 0.05
        p.rgb[m] = mix(c, 'ffffff', 0.5)
        p.shade[:] = 0.35
        if glow:
            p.glow[..., :3], p.glow[..., 3] = p.rgb * 0.75, 255
            p.rgb *= 0.45
    return paint


def stone(base='8c877e', groove=None):
    """Dressed millstone; groove = (cx, cz) paints the radial furrows on horizontal faces."""
    def paint(p):
        n = p.rng.random((p.h, p.w))
        p.rgb[:] = col(base)
        p.rgb *= (0.92 + 0.16 * np.floor(n * 4) / 3)[..., None]
        p.rgb[p.rng.random((p.h, p.w)) < 0.05] = mix(base, '000000', 0.35)
        if groove and p.n[1] != 0:
            a, b = p.X - groove[0], p.Z - groove[1]
            m = np.floor((np.degrees(np.arctan2(b, a)) + np.hypot(a, b) * 6) / 15) % 3 == 0
            p.rgb[m] *= 0.72
        elif groove:
            m = np.floor(np.degrees(np.arctan2(p.Z - groove[1], p.X - groove[0])) / 15) % 3 == 0
            p.rgb[m] *= 0.80
            p.rgb[0] *= 1.12
    return paint


def wood(base='7a5230', axis='x'):
    def paint(p):
        run = {'x': p.Y + p.Z, 'y': p.X + p.Z, 'z': p.X + p.Y}[axis] * PX
        ring = np.floor(run)
        shade = np.array([1.0, 0.92, 1.05, 0.86, 0.98, 1.03, 0.9])[(ring.astype(int) * 3) % 7]
        p.rgb[:] = col(base) * shade[..., None]
        _grain(p, 0.08)
    return paint


def fabric(base='24262b', folds=0.16):
    """Woven cloth with soft vertical folds."""
    def paint(p):
        across = p.X if abs(p.n[2]) > 0.5 else p.Z
        wave = np.sin(across * 1.9 + np.sin(p.Y * 0.35) * 0.8)
        p.rgb[:] = col(base)
        p.rgb *= (1 + folds * np.round(wave * 2) / 2)[..., None]
        p.rgb *= np.where((p.i + p.j) % 2 == 0, 1.05, 0.95)[..., None]
        if p.n[1] == 0 and p.h > 8: p.rgb[-2:] *= 0.8
    return paint


def mylar(base='c3c9d2'):
    """Crinkled reflective foil."""
    def paint(p):
        a = np.where(abs(p.n[0]) > 0.5, p.Z, p.X)
        v = np.sin(a * 3.1 + p.Y * 2.3) + np.sin(a * 1.7 - p.Y * 3.9 + 1.3) + (p.rng.random((p.h, p.w)) - 0.5) * 0.8
        p.rgb[:] = col(base) * (0.9 + 0.055 * np.round(v * 1.5))[..., None]
    return paint


def crystal(base='cfeefa', glow=0.0):
    def paint(p):
        t = (p.i + p.j) / max(1, p.w + p.h - 2)
        p.rgb[:] = col(base)
        p.rgb *= (1.10 - 0.42 * np.round(t * 4) / 4)[..., None]
        if p.n[1] > 0: p.rgb[:] = mix(base, 'ffffff', 0.7)
        p.rgb[:, 0] = mix(base, 'ffffff', 0.6)
        p.shade[:] = 0.4
        if glow:
            p.glow[..., :3], p.glow[..., 3] = p.rgb, 255 * glow
    return paint


def flame(p):
    """Gas flame: blue root, yellow-white tip; self-lit and cut out."""
    y = 1 - (p.j + 0.5) / p.h
    x = np.abs((p.i + 0.5) / p.w * 2 - 1)
    m = x <= np.interp(y, (0, 0.25, 0.6, 1), (0.8, 1.0, 0.7, 0.25)) if p.n[1] == 0 else np.ones_like(x, bool)
    c = np.where((y < 0.3)[..., None], col('4aa8ff'), np.where((y < 0.65)[..., None], col('ff9a2e'), col('ffe27a')))
    c = np.where(((x < 0.4) & (y > 0.25) & (y < 0.8))[..., None], col('fff3c0'), c)
    p.rgb[:], p.a[:], p.shade[:] = c * 0.35, m, 0
    p.glow[..., :3], p.glow[..., 3] = c * 0.8, m * 255


# =====================================================================
# Details: painted on top of a material
# =====================================================================
def at(x0, y0, x1, y1, paint, *a, **k):
    """Paints a detail into a texel rectangle of the face."""
    def draw(p):
        f = lambda v, n: v + n if v < 0 else v
        paint(p, f(x0, p.w), f(y0, p.h), f(x1, p.w), f(y1, p.h), *a, **k)
    return draw


def both(*details):
    def draw(p):
        for d in details: d(p)
    return draw


def screen(p, x0, y0, x1, y1, c='43e88d', seed=0):
    """Display in a bezel with lines of text and a bar."""
    p.frame(x0, y0, x1, y1, '14171b', '6d757f').rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, '0d1613')
    rng = np.random.default_rng(seed)
    for y in range(y0 + 2 if y1 - y0 > 5 else y0 + 1, y1, 2):
        n = int(rng.integers((x1 - x0) // 3, max((x1 - x0) // 3 + 1, x1 - x0 - 2)))
        p.light(x0 + 2, y, min(x1 - 2, x0 + 2 + n), y, c, mix(c, '0d1613', 0.75))


def digits(p, x0, y0, x1, y1, text, c='7bd4ff'):
    """Small seven-segment style readout (3x5 texels per character)."""
    glyph = {'0': ('111', '101', '101', '101', '111'), '1': ('010', '110', '010', '010', '111'), '2': ('111', '001', '111', '100', '111'),
             '3': ('111', '001', '111', '001', '111'), '4': ('101', '101', '111', '001', '001'), '5': ('111', '100', '111', '001', '111'),
             '6': ('111', '100', '111', '101', '111'), '7': ('111', '001', '001', '010', '010'), '8': ('111', '101', '111', '101', '111'),
             '9': ('111', '101', '111', '001', '111'), '-': ('000', '000', '111', '000', '000'), '.': ('0', '0', '0', '0', '1')}
    p.frame(x0, y0, x1, y1, '14171b', '6d757f').rect(x0 + 1, y0 + 1, x1 - 1, y1 - 1, '0b1016')
    x = x0 + 2
    for ch in text:
        g = glyph[ch]
        for j, line in enumerate(g):
            for i, bit in enumerate(line):
                if bit == '1': p.light(x + i, y0 + 2 + j, x + i, y0 + 2 + j, c, mix(c, '0b1016', 0.75))
        x += len(g[0]) + 1


def vents(p, x0, y0, x1, y1, step=3):
    for y in range(y0, y1, step):
        p.rect(x0, y, x1, y, '15181c').rect(x0, y + 1, x1, y + 1, mix('9aa2ac', '4a525c', 0.3))


def grille(p, x0, y0, x1, y1, c='ff7a22'):
    """Burner opening behind bars."""
    p.frame(x0, y0, x1, y1, '14171b', '7a828c')
    for y in range(y0 + 1, y1):
        for x in range(x0 + 1, x1):
            if (x - x0) % 3 == 0: p.px(x, y, '3a4048')
            else: p.light(x, y, x, y, mix(c, 'ffd34d', (y - y0) / max(1, y1 - y0)), '1c1512')


def stripes(p, x0, y0, x1, y1, a='e0a92e', b='1f2226'):
    s = p._r(x0, y0, x1, y1)
    m = ((p.i[s] + p.j[s]) // 3) % 2 == 0
    p.rgb[s] = np.where(m[..., None], col(a), col(b))


def leds(*spots):
    """[(x, y, colour), ...]"""
    def draw(p):
        for x, y, c in spots:
            x, y = x + p.w if x < 0 else x, y + p.h if y < 0 else y
            p.light(x, y, x, y, c)
    return draw


def seam(*lines):
    """Panel gaps: ('h', y) or ('v', x) in texels."""
    def draw(p):
        for kind, v in lines:
            v = v + (p.h if kind == 'h' else p.w) if v < 0 else v
            if kind == 'h': p.rgb[v] *= 0.55; p.rgb[min(p.h - 1, v + 1)] *= 1.12
            else: p.rgb[:, v] *= 0.55; p.rgb[:, min(p.w - 1, v + 1)] *= 1.12
    return draw


# Shared palette
GUN, GUN_HI, GUN_LO = '4a5059', '6d757f', '272b31'
STEEL, CHROME, COPPER, BRASS = '8d959f', 'bcc3ca', 'b9693c', 'c79a45'
ENAMEL, RED, YELLOW, RUBBER = 'eef1f3', 'b83a30', 'dba331', '26292d'
