#!/usr/bin/env python3
"""Public/protected API differences between two Minecraft jars (or any two jars), read straight from the class files.

Usage: python3 tools/port/api_diff.py <old.jar> <new.jar> [--only REGEX] [--summary]
       python3 tools/port/api_diff.py --fetch 26.3 <dir>      download a client jar from Mojang (prints its path)
       python3 tools/port/api_diff.py <jar> --names-from <file-or-dir> [...]
           .java: fully qualified net.minecraft/com.mojang class names that the jar does not have
           .md (skills): camelCase and CONSTANT names in `backticks` that occur in no class file of the jar; the 1.21.1
           names in the tables are expected there, everything else may be out of date. Several jars: a.jar:b.jar

The jar of the current target is ~/.gradle/caches/fabric-loom/<version>/minecraft-merged.jar (after the first build of fabric/).
Needs no Java and takes about 15 seconds. Use it for a version bump: first --summary, then --only with the classes
the mod uses. Data formats (JSON) are not covered: compare the data/ folders of the jars for those.
"""
import argparse
import json
import re
import struct
import sys
import urllib.request
import zipfile
from pathlib import Path

ACC_PUBLIC, ACC_PRIVATE, ACC_PROTECTED, ACC_STATIC, ACC_FINAL, ACC_SYNTHETIC, ACC_ABSTRACT = 1, 2, 4, 8, 16, 0x1000, 0x400
BASE = {'V': 'void', 'Z': 'boolean', 'B': 'byte', 'C': 'char', 'S': 'short', 'I': 'int', 'J': 'long', 'F': 'float', 'D': 'double'}


def parse_class(b):
    """(access, name, super, interfaces, {member descriptor lines}) of a class file"""
    n, pos, cp = struct.unpack_from('>H', b, 8)[0], 10, {}
    i = 1
    while i < n:
        t = b[pos]
        if t == 1:
            ln = struct.unpack_from('>H', b, pos + 1)[0]
            cp[i] = b[pos + 3:pos + 3 + ln].decode('utf-8', 'replace')
            pos += 3 + ln
        elif t in (7, 8, 16, 19, 20):
            cp[i] = struct.unpack_from('>H', b, pos + 1)[0]
            pos += 3
        elif t == 15:
            pos += 4
        elif t in (5, 6):
            pos += 9
            i += 1
        else:
            pos += 5
        i += 1
    acc, this, sup, ni = struct.unpack_from('>HHHH', b, pos)
    pos += 8
    ifaces = [cp[cp[x]] for x in struct.unpack_from(f'>{ni}H', b, pos)]
    pos += 2 * ni
    members = set()
    for kind in ('field', 'method'):
        count = struct.unpack_from('>H', b, pos)[0]
        pos += 2
        for _ in range(count):
            a, name, desc, na = struct.unpack_from('>HHHH', b, pos)
            pos += 8
            for _ in range(na):
                pos += 6 + struct.unpack_from('>I', b, pos + 2)[0]
            if a & (ACC_PUBLIC | ACC_PROTECTED) and not a & ACC_SYNTHETIC:
                members.add(pretty(a, cp[name], cp[desc], kind))
    return acc, cp[cp[this]], cp.get(cp.get(sup)) if sup else None, ifaces, members


def types(desc):
    out, i = [], 0
    while i < len(desc):
        dim = 0
        while desc[i] == '[':
            dim, i = dim + 1, i + 1
        if desc[i] == 'L':
            e = desc.index(';', i)
            t, i = desc[i + 1:e].rsplit('/', 1)[-1].replace('$', '.'), e + 1
        else:
            t, i = BASE[desc[i]], i + 1
        out.append(t + '[]' * dim)
    return out


def pretty(a, name, desc, kind):
    mod = ('protected ' if a & ACC_PROTECTED else '') + ('static ' if a & ACC_STATIC else '') + ('abstract ' if a & ACC_ABSTRACT else '')
    if kind == 'field':
        return f'{mod}{types(desc)[0]} {name}'
    args, ret = desc[1:].split(')')
    return f'{mod}{types(ret)[0]} {name}({", ".join(types(args))})'


def read_jar(path, only=None):
    out = {}
    with zipfile.ZipFile(path) as z:
        for n in z.namelist():
            if n.endswith('.class') and (only is None or only.search(n[:-6].replace('/', '.').replace('$', '.'))):
                c = parse_class(z.read(n))
                if c[0] & ACC_PUBLIC or '$' in n:
                    out[c[1].replace('/', '.').replace('$', '.')] = c
    return out


def fetch(version, folder):
    man = json.load(urllib.request.urlopen('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json'))
    url = next(v['url'] for v in man['versions'] if v['id'] == version)
    client = json.load(urllib.request.urlopen(url))['downloads']['client']['url']
    target = Path(folder) / f'minecraft-{version}-client.jar'
    target.parent.mkdir(parents=True, exist_ok=True)
    urllib.request.urlretrieve(client, target)
    print(target)


def check_skills(jars, files):
    words = set()
    for jar in jars:
        with zipfile.ZipFile(jar) as z:
            for n in z.namelist():
                if n.endswith('.class'):
                    words.update(re.split(r'[/$]', n[:-6]))
                    words.update(w.decode() for w in re.findall(rb'[A-Za-z_]\w{3,}', z.read(n)))
    for f in files:
        bad = {}
        for i, line in enumerate(f.read_text(encoding='utf-8').splitlines(), 1):
            for code in re.findall(r'`([^`]+)`', line):
                for w in re.findall(r'\b[A-Za-z]\w{3,}\b', code):
                    if (re.search(r'[a-z][A-Z]', w) or w.isupper()) and w not in words:
                        bad.setdefault(w, i)
        if bad:
            print(f'{f}: ' + ' '.join(f'{w}:{i}' for w, i in bad.items()))


def check_names(jar, paths):
    jars = [j for j in jar.split(':') if j]
    skills = [f for p in paths for f in (Path(p).rglob('*.md') if Path(p).is_dir() else [Path(p)]) if f.suffix == '.md']
    if skills:
        check_skills(jars, skills)
    paths = [p for p in paths if not p.endswith('.md')]
    known = set()
    for j in jars:
        with zipfile.ZipFile(j) as z:
            known |= {n[:-6].replace('/', '.').replace('$', '.') for n in z.namelist() if n.endswith('.class')}
    simple = {}
    for k in known:
        simple.setdefault(k.rsplit('.', 1)[-1], []).append(k)
    missing = {}
    for p in paths:
        files = Path(p).rglob('*.java') if Path(p).is_dir() else [Path(p)]
        for f in files:
            text = f.read_text(encoding='utf-8')
            for m in re.finditer(r'\b(?:net\.minecraft|com\.mojang)(?:\.[a-z_0-9]+)*(?:\.[A-Z]\w*)+', text):
                name = m.group(0)
                while name not in known and re.search(r'\.[A-Z]\w*\.[A-Z]\w*$', name):
                    name = name.rsplit('.', 1)[0]  # constant or method behind the class name
                if name not in known and not name.startswith(('com.mojang.serialization', 'com.mojang.datafixers', 'com.mojang.brigadier', 'com.mojang.authlib', 'com.mojang.logging')):
                    missing.setdefault(name, set()).add(f.name)
    for name in sorted(missing):
        cand = simple.get(name.rsplit('.', 1)[-1], [])
        print(f'{name}  ({len(missing[name])} files)' + (f'  -> {", ".join(cand[:3])}' if cand else '  -> gone'))
    if paths:
        print(f'{len(missing)} class names in .java files not found')


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('args', nargs='+')
    ap.add_argument('--only')
    ap.add_argument('--summary', action='store_true')
    ap.add_argument('--fetch', action='store_true')
    ap.add_argument('--names-from', action='store_true')
    o = ap.parse_intermixed_args()
    if o.fetch:
        return fetch(o.args[0], o.args[1])
    if o.names_from:
        return check_names(o.args[0], o.args[1:])
    only = re.compile(o.only) if o.only else None
    old, new = read_jar(o.args[0], only), read_jar(o.args[1], only)
    gone, added = sorted(set(old) - set(new)), sorted(set(new) - set(old))
    by_simple = {}
    for a in added:
        by_simple.setdefault(a.rsplit('.', 1)[-1], a)
    print(f'classes: {len(gone)} gone, {len(added)} new')
    for g in gone:
        moved = by_simple.get(g.rsplit('.', 1)[-1])
        print(f'- {g}' + (f'  -> {moved}' if moved else ''))
    if not o.summary:
        for a in added:
            print(f'+ {a}')
    changed = 0
    for k in sorted(set(old) & set(new)):
        rm, ad = old[k][4] - new[k][4], new[k][4] - old[k][4]
        sup = old[k][2] != new[k][2]
        if rm or sup:  # additions alone break nothing
            changed += 1
            if not o.summary:
                print(f'~ {k}' + (f'  extends {old[k][2]} -> {new[k][2]}' if sup else ''))
                for x in sorted(rm):
                    print(f'    - {x}')
                for x in sorted(ad):
                    print(f'    + {x}')
    print(f'{changed} classes with removed or changed members')


if __name__ == '__main__':
    sys.exit(main())
