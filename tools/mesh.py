"""Mesh builder for detailed item models: solids in millimetres -> .obj with parts, one baked texture, preview pictures.

Every solid is a loft: rings with the same number of points, one after the other along an axis, closed by two caps. The rings are
unrolled into charts, so every texel of the texture knows its place in space: a *paint* function gets position, normal, edge and
shadow of all texels of a material and returns their colours. Edges (wear) and shadows come from a voxel picture of the whole model.
Axes: x = forward, y = up, z = right.
"""
import math
import numpy as np
from PIL import Image, ImageDraw

SMOOTH = math.cos(math.radians(38))     # flatter edges than this are shaded round


# ---------------------------------------------------------------- outlines
def fillet(points, n=4):
    """[(x, y) or (x, y, radius)] -> outline with rounded corners."""
    out, k = [], len(points)
    for i, p in enumerate(points):
        c = np.array(p[:2], float)
        r = p[2] if len(p) > 2 else 0
        if not r:
            out.append(c)
            continue
        a, b = np.array(points[i - 1][:2], float) - c, np.array(points[(i + 1) % k][:2], float) - c
        la, lb = np.linalg.norm(a), np.linalg.norm(b)
        a, b = a / la, b / lb
        half = math.acos(np.clip(a @ b, -1, 1)) / 2
        d = min(r / math.tan(half), la * 0.49, lb * 0.49)
        p0, p1 = c + a * d, c + b * d
        for t in np.linspace(0, 1, n + 1):                              # quadratic curve, close enough to an arc
            out.append((1 - t) ** 2 * p0 + 2 * t * (1 - t) * c + t * t * p1)
    return np.array(out)


def area(p): return 0.5 * np.sum(p[:, 0] * np.roll(p[:, 1], -1) - np.roll(p[:, 0], -1) * p[:, 1])
def ccw(p): return p if area(p) > 0 else p[::-1]


def inset(p, d):
    """Moves every edge of a counter-clockwise outline inwards by d."""
    e = np.roll(p, -1, 0) - p
    e /= np.linalg.norm(e, axis=1)[:, None] + 1e-12
    n = np.stack([-e[:, 1], e[:, 0]], 1)
    m = n + np.roll(n, 1, 0)
    return p + m * (2 * d / np.maximum((m * m).sum(1), 0.6))[:, None]


def circle(r, n=20, cx=0, cy=0):
    a = np.arange(n) * 2 * math.pi / n
    return np.stack([cx + r * np.cos(a), cy + r * np.sin(a)], 1)


def triangulate(p):
    """Ear clipping, counter-clockwise outline -> index triples."""
    def cross(a, b, c): return (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0])
    idx, out = list(range(len(p))), []
    while len(idx) > 3:
        best = None
        for k in range(len(idx)):
            a, b, c = idx[k - 1], idx[k], idx[(k + 1) % len(idx)]
            if cross(p[a], p[b], p[c]) <= 1e-9:
                continue
            if any(cross(p[a], p[b], p[q]) >= 0 and cross(p[b], p[c], p[q]) >= 0 and cross(p[c], p[a], p[q]) >= 0
                   for q in idx if q not in (a, b, c)):
                continue
            s = np.linalg.norm(p[a] - p[c])
            if best is None or s < best[0]:
                best = (s, k)
        if best is None:                                                # only points on a line are left
            best = (0, min(range(len(idx)), key=lambda k: abs(cross(p[idx[k - 1]], p[idx[k]], p[idx[(k + 1) % len(idx)]]))))
        k = best[1]
        out.append((idx[k - 1], idx[k], idx[(k + 1) % len(idx)]))
        idx.pop(k)
    return out + [tuple(idx)]


# ---------------------------------------------------------------- solids
class Mesh:
    def __init__(self):
        self.faces = []         # (part, material, chart, corners[(position, normal, (u, v) in mm)])
        self.solids = []        # (part, axis, places, rings) for the voxels
        self.charts = 0

    def loft(self, part, mat, axis, rings, cap=(True, True), max_len=125):
        """rings: [(place on the axis, outline)]; outlines in (x, y) for axis z, (z, y) for axis x, (z, x) for axis y, counter-clockwise."""
        rings = sorted(rings, key=lambda r: r[0]) if rings[0][0] > rings[-1][0] else list(rings)
        if area(rings[0][1]) < 0:
            rings = [(a, p[::-1]) for a, p in rings]
        self.solids.append((part, axis, [r[0] for r in rings], [r[1] for r in rings]))
        def space(at, p):
            h = np.full(len(p), float(at))
            return np.stack({'z': (p[:, 0], p[:, 1], h), 'x': (h, p[:, 1], p[:, 0]), 'y': (p[:, 1], h, p[:, 0])}[axis], 1)
        flip = axis == 'x'                                              # (z, y, x) is left-handed
        P = np.array([space(a, p) for a, p in rings])                   # [ring, point, xyz]
        R, N = P.shape[:2]
        up = P[:, list(range(1, N)) + [0]]                              # next point on the ring
        a, b, c, d = P[:-1], up[:-1], up[1:], P[1:]
        n = np.cross(c - a, d - b)
        size = np.linalg.norm(n, axis=2)
        n = n / (size[..., None] + 1e-12) * (-1 if flip else 1)
        # corner normals: average of the faces around the point that are nearly level with this one
        def corner(r, i, dr, di):
            m = n[r, i]
            acc = np.zeros(3)
            for rr in (r, r + dr):
                for ii in (i, (i + di) % N):
                    if 0 <= rr < R - 1 and size[rr, ii] > 1e-9 and n[rr, ii] @ m > SMOOTH:
                        acc += n[rr, ii] * size[rr, ii]
            return acc / (np.linalg.norm(acc) + 1e-12)
        # charts: cut the ring at its sharp corners, unroll the rest
        mean = (n * size[..., None]).sum(0)
        mean /= np.linalg.norm(mean, axis=1)[:, None] + 1e-12
        edge = np.linalg.norm(up - P, axis=2).max(0)
        start = next((i for i in range(N) if mean[i] @ mean[i - 1] < 0.8), 0)
        order = [(start + k) % N for k in range(N)]
        groups, length = [[order[0]]], edge[order[0]]
        for i in order[1:]:
            if mean[i] @ mean[i - 1] < 0.75 or length + edge[i] > max_len:
                groups.append([])
                length = 0
            groups[-1].append(i)
            length += edge[i]
        v = np.concatenate([[0], np.cumsum(np.linalg.norm(P[1:] - P[:-1], axis=2).max(1))])
        for g in groups:
            u = np.concatenate([[0], np.cumsum(edge[g])])
            for k, i in enumerate(g):
                j = (i + 1) % N
                for r in range(R - 1):
                    if size[r, i] < 1e-7:
                        continue
                    q = [(P[r, i], corner(r, i, -1, -1), (u[k], v[r])), (P[r, j], corner(r, i, -1, 1), (u[k + 1], v[r])),
                         (P[r + 1, j], corner(r, i, 1, 1), (u[k + 1], v[r + 1])), (P[r + 1, i], corner(r, i, 1, -1), (u[k], v[r + 1]))]
                    self.faces.append((part, mat, self.charts, q[::-1] if flip else q))
            self.charts += 1
        for end, on in ((0, cap[0]), (R - 1, cap[1])):
            if not on:
                continue
            p = rings[end][1]
            nrm = np.zeros(3)
            nrm['xyz'.index(axis)] = 1 if end else -1
            for t in triangulate(p):
                q = [(P[end, i], nrm, tuple(p[i])) for i in t]
                self.faces.append((part, mat, self.charts, q[::-1] if flip == bool(end) else q))
            self.charts += 1

    def plate(self, part, mat, outline, z0, z1, bevel=1.0, steps=2):
        """Side view with a thickness, edges rounded."""
        p = ccw(np.asarray(outline, float))
        t = np.linspace(0, math.pi / 2, steps + 1)
        low = [(z0 + bevel * (1 - math.sin(a)), inset(p, bevel * (1 - math.cos(a)))) for a in t[::-1]]
        high = [(z1 - bevel * (1 - math.sin(a)), inset(p, bevel * (1 - math.cos(a)))) for a in t]
        self.loft(part, mat, 'z', low + high)

    def turned(self, part, mat, axis, profile, center, n=20, **kw):
        """Lathe part: profile [(place, radius)] around an axis through center (in the plane of the rings)."""
        self.loft(part, mat, axis, [(a, circle(r, n, *center)) for a, r in profile], **kw)


# ---------------------------------------------------------------- texture
def _voxels(mesh, parts, res, lo, shape):
    vol = np.zeros(shape, np.float32)
    for part, axis, places, rings in mesh.solids:
        if part not in parts:
            continue
        k = 'xyz'.index(axis)
        i0, i1 = sorted((int(round((places[0] - lo[k]) / res)), int(round((places[-1] - lo[k]) / res))))
        u, v = {'z': (0, 1), 'x': (2, 1), 'y': (2, 0)}[axis]
        rs, S = np.array(rings), 4
        pl = np.array(places)
        for i in range(max(0, i0), min(shape[k], max(i1, i0 + 1))):
            at = lo[k] + (i + 0.5) * res
            j = int(np.clip(np.searchsorted(pl, at) - 1, 0, len(pl) - 2)) if np.all(np.diff(pl) >= 0) else 0
            f = np.clip((at - pl[j]) / (pl[j + 1] - pl[j] + 1e-9), 0, 1)
            p = rs[j] * (1 - f) + rs[j + 1] * f
            im = Image.new('L', (shape[u] * S, shape[v] * S))
            ImageDraw.Draw(im).polygon([((x - lo[u]) / res * S, (y - lo[v]) / res * S) for x, y in p], fill=255)
            s = np.asarray(im.resize((shape[u], shape[v]), Image.BOX), np.float32) / 255
            sl = [slice(None)] * 3
            sl[k] = i
            vol[tuple(sl)] = np.maximum(vol[tuple(sl)], s.T if u < v else s)
    return vol


def _blur(vol, sigma):
    r = int(3 * sigma) + 1
    k = np.exp(-np.arange(-r, r + 1) ** 2 / (2 * sigma ** 2))
    k /= k.sum()
    for ax in range(3):
        n = vol.shape[ax] + 2 * r
        f = np.fft.rfft(vol, n, axis=ax) * np.fft.rfft(k, n).reshape([-1 if a == ax else 1 for a in range(3)])
        vol = np.take(np.fft.irfft(f, n, axis=ax), range(r, r + vol.shape[ax]), axis=ax).astype(np.float32)
    return vol


def _sample(vol, p, lo, res):
    q = (p - lo) / res - 0.5
    i = np.floor(q).astype(int)
    f = q - i
    out = 0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                c = [np.clip(i[:, a] + d, 0, vol.shape[a] - 1) for a, d in enumerate((dx, dy, dz))]
                w = np.prod([f[:, a] if d else 1 - f[:, a] for a, d in enumerate((dx, dy, dz))], 0)
                out = out + vol[tuple(c)] * w
    return out


def bake(mesh, paint, size=1024, together=(), res=0.6):
    """Packs the charts, paints them. together: groups of parts that throw shadows on each other. Returns (image, uv per face)."""
    boxes = {}
    for part, mat, ch, cs in mesh.faces:
        uv = np.array([c[2] for c in cs])
        b = boxes.setdefault(ch, [uv.min(0), uv.max(0)])
        b[0], b[1] = np.minimum(b[0], uv.min(0)), np.maximum(b[1], uv.max(0))
    dims = {c: b[1] - b[0] for c, b in boxes.items()}
    PAD = 2

    def pack(scale):
        items = []
        for c, d in dims.items():
            w, h = (int(math.ceil(x * scale)) + 2 * PAD + 1 for x in d)
            items.append((min(w, h), max(w, h), c, h > w))
        items.sort(key=lambda i: (-i[0], -i[1]))
        where, x, y, row, shelves = {}, 0, 0, 0, []
        for h, w, c, turn in items:                                     # shelves, first one with room
            if w > size:
                return None
            for s in shelves:
                if s[1] + w <= size and h <= s[2]:
                    where[c] = (s[1], s[0], turn)
                    s[1] += w
                    break
            else:
                if y + h > size:
                    return None
                shelves.append([y, w, h])
                where[c] = (0, y, turn)
                y += h
        return where
    lo_s, hi_s = 0.5, 40
    for _ in range(18):
        mid = (lo_s + hi_s) / 2
        lo_s, hi_s = (mid, hi_s) if pack(mid) else (lo_s, mid)
    scale, where = lo_s, pack(lo_s)

    pos, nrm = np.zeros((size, size, 3), np.float32), np.zeros((size, size, 3), np.float32)
    mats, parts = sorted({f[1] for f in mesh.faces}), sorted({f[0] for f in mesh.faces})
    mat, own = np.full((size, size), -1, int), np.full((size, size), -1, int)
    best = np.full((size, size), -9.0, np.float32)
    uvs = []
    for part, m, ch, cs in mesh.faces:
        x0, y0, turn = where[ch]
        t = (np.array([c[2] for c in cs]) - boxes[ch][0]) * scale
        t = (t[:, ::-1] if turn else t) + (x0 + PAD, y0 + PAD)
        uvs.append(t / size)
        w, h = (int(math.ceil(d * scale)) + 2 * PAD + 1 for d in (dims[ch][::-1] if turn else dims[ch]))
        for tri in ((0, 1, 2), (0, 2, 3))[:len(cs) - 2]:
            q = t[list(tri)]
            den = (q[1, 0] - q[0, 0]) * (q[2, 1] - q[0, 1]) - (q[2, 0] - q[0, 0]) * (q[1, 1] - q[0, 1])
            if abs(den) < 1e-9:
                continue
            ax0, ay0 = np.maximum(np.floor(q.min(0) - PAD).astype(int), (x0, y0))
            ax1, ay1 = np.minimum(np.ceil(q.max(0) + PAD).astype(int), (x0 + w, y0 + h))
            X, Y = np.meshgrid(np.arange(ax0, ax1) + 0.5, np.arange(ay0, ay1) + 0.5)
            b1 = ((X - q[0, 0]) * (q[2, 1] - q[0, 1]) - (q[2, 0] - q[0, 0]) * (Y - q[0, 1])) / den
            b2 = ((q[1, 0] - q[0, 0]) * (Y - q[0, 1]) - (X - q[0, 0]) * (q[1, 1] - q[0, 1])) / den
            bc = np.stack([1 - b1 - b2, b1, b2], -1)
            inside = np.minimum(bc.min(-1), 0) * math.sqrt(abs(den))    # 0 inside, roughly the distance in texels outside
            sl = (slice(ay0, ay1), slice(ax0, ax1))
            take = inside > best[sl]
            bc = np.clip(bc, -0.5, 1.5)
            for target, k in ((pos, 0), (nrm, 1)):
                target[sl][take] = (bc @ np.array([cs[i][k] for i in tri]))[take]
            best[sl][take] = inside[take]
            mat[sl][take], own[sl][take] = mats.index(m), parts.index(part)
    used = mat >= 0
    p, n = pos[used].astype(float), nrm[used].astype(float)
    n /= np.linalg.norm(n, axis=1)[:, None] + 1e-9
    own, mat = own[used], mat[used]
    edge, shade = np.zeros(len(p)), np.ones(len(p))
    rest = [q for q in parts if not any(q in g for g in together)]
    for group in [*together, *[(q,) for q in rest]]:
        pts = np.concatenate([np.array([c[0] for c in f[3]]) for f in mesh.faces if f[0] in group])
        lo = pts.min(0) - 12
        vol = _voxels(mesh, group, res, lo, tuple(np.ceil((pts.max(0) + 12 - lo) / res).astype(int)))
        fine, wide = _blur(vol, 0.9 / res), _blur(vol, 3.2 / res)
        s = np.isin(own, [parts.index(q) for q in group])
        edge[s] = np.clip((0.5 - _sample(fine, p[s], lo, res)) * 2.6, -1, 1)
        shade[s] = 1 - np.clip((_sample(wide, p[s] + n[s] * 3.0, lo, res) - 0.17) * 1.5, 0, 0.72)
    rgb = np.zeros((len(p), 3))
    for i, m in enumerate(mats):
        s = mat == i
        rgb[s] = paint(m, p[s], n[s], edge[s], shade[s])
    img = np.zeros((size, size, 3))
    img[used] = np.clip(rgb, 0, 255)
    grown = used.copy()
    for _ in range(6):                                                  # no dark seams when the picture is made smaller
        for d, ax in ((1, 0), (-1, 0), (1, 1), (-1, 1)):
            near, colour = np.roll(grown, d, ax), np.roll(img, d, ax)
            new = near & ~grown
            img[new], grown = colour[new], grown | new
    print({q: sum(f[0] == q for f in mesh.faces) for q in parts})
    print(f'{len(mesh.faces)} faces, {mesh.charts} charts, {scale:.2f} texels per mm, {used.mean():.0%} of the texture used')
    return Image.fromarray(img.round().astype(np.uint8), 'RGB'), uvs


def obj(mesh, uvs, comment):
    """Wavefront .obj, one group per part, millimetres."""
    out, index = [f'# {comment}'], {'v': {}, 'vt': {}, 'vn': {}}
    lines = {}

    def ref(kind, values):
        known = index[kind]
        if values not in known:
            known[values] = len(known) + 1
            out.append(f'{kind} ' + ' '.join(f'{x:g}' for x in values))
        return known[values]
    for (part, _, _, cs), uv in zip(mesh.faces, uvs):
        ids = [(ref('v', tuple(np.round(c[0], 2) + 0.0)), ref('vt', (round(float(t[0]), 5), round(1 - float(t[1]), 5))),
                ref('vn', tuple(np.round(c[1], 2) + 0.0))) for c, t in zip(cs, uv)]
        lines.setdefault(part, []).append('f ' + ' '.join('%d/%d/%d' % i for i in ids))
    for part, f in lines.items():
        out += [f'g {part}', *f]
    return '\n'.join(out) + '\n'


# ---------------------------------------------------------------- preview without the game
def render(mesh, uvs, tex, view, parts=None, w=1400, h=900, bg=(96, 104, 112), move=None, ss=2):
    """view: (yaw, pitch) in degrees, 0/0 looks at the left side. Light as the game shades items."""
    w, h = w * ss, h * ss
    tex = np.asarray(tex, float)
    ya, pi = map(math.radians, view)
    Ry = np.array([[math.cos(ya), 0, math.sin(ya)], [0, 1, 0], [-math.sin(ya), 0, math.cos(ya)]])
    Rx = np.array([[1, 0, 0], [0, math.cos(pi), -math.sin(pi)], [0, math.sin(pi), math.cos(pi)]])
    M = Rx @ Ry @ np.diag([-1, 1, -1])                                  # camera looks along -z of this frame
    fs = [(f, uv) for f, uv in zip(mesh.faces, uvs) if parts is None or f[0] in parts]
    at = lambda part, p: p + np.array((move or {}).get(part, (0, 0, 0)))
    pts = np.concatenate([np.array([at(f[0], c[0]) for c in f[3]]) for f, _ in fs]) @ M.T
    lo, hi = pts.min(0), pts.max(0)
    s = min(w * 0.94 / (hi[0] - lo[0]), h * 0.94 / (hi[1] - lo[1]))
    mid = (lo + hi) / 2
    img, zb = np.full((h, w, 3), bg, float), np.full((h, w), -1e9)
    L = [np.array(v) / np.linalg.norm(v) for v in ((0.2, 1, 0.7), (-0.2, 1, -0.7))]
    for (part, _, _, cs), uv in fs:
        p = np.array([at(part, c[0]) for c in cs]) @ M.T
        nn = np.array([c[1] for c in cs]) @ M.T
        x, y = (p[:, 0] - mid[0]) * s + w / 2, h / 2 - (p[:, 1] - mid[1]) * s
        for tri in ((0, 1, 2), (0, 2, 3))[:len(cs) - 2]:
            t = list(tri)
            X, Y = x[t], y[t]
            den = (X[1] - X[0]) * (Y[2] - Y[0]) - (X[2] - X[0]) * (Y[1] - Y[0])
            if den >= -1e-9:                                            # seen from behind
                continue
            x0, x1, y0, y1 = max(0, int(X.min())), min(w, int(X.max()) + 2), max(0, int(Y.min())), min(h, int(Y.max()) + 2)
            gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
            b1 = ((gx - X[0]) * (Y[2] - Y[0]) - (X[2] - X[0]) * (gy - Y[0])) / den
            b2 = ((X[1] - X[0]) * (gy - Y[0]) - (gx - X[0]) * (Y[1] - Y[0])) / den
            b = np.stack([1 - b1 - b2, b1, b2], -1)
            z = b @ p[t, 2]
            sl = (slice(y0, y1), slice(x0, x1))
            ok = (b.min(-1) >= -1e-6) & (z > zb[sl])
            if not ok.any():
                continue
            c = (b[ok] @ uv[t]) * tex.shape[0]
            col = tex[np.clip(c[:, 1].astype(int), 0, tex.shape[0] - 1), np.clip(c[:, 0].astype(int), 0, tex.shape[1] - 1)]
            m = b[ok] @ nn[t]
            m /= np.linalg.norm(m, axis=1)[:, None] + 1e-9
            light = np.minimum(1, 0.4 + 0.6 * sum(np.maximum(0, m @ v) for v in L))
            img[sl][ok] = col * light[:, None]
            zb[sl][ok] = z[ok]
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).resize((w // ss, h // ss), Image.LANCZOS)
