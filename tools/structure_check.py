#!/usr/bin/env python3
"""Checks a generated structure on the running dev server (skill structures-264, RCON as in server-tests).

  structure_check.py people <x> <z> [seconds=25]    loads the area, lets days pass and shows where every villager spends the working time
  structure_check.py templates <folder> [seconds=45]  places all templates of a folder far apart in a flat world without villages
                                                      (generate-structures=false) and lets days pass: does everybody
                                                      find bed and job, does anybody get stuck, do crops drop off? (villagers of a template: one)
  structure_check.py evening <x> <z>                puts the first villager on spots all over the place in the evening: does he get to bed?
  structure_check.py places <structure> [poi]       50 places of a structure (#tag allowed): biome, pieces from the chunk file, a poi nearby (highcraft:chemist)
  structure_check.py blocks <x> <z> <y0> <y1> [r=5]  the blocks around a spot, one map per layer (rows = z, columns = x)

"people", "evening" and "templates" change the time and the loaded chunks and let days pass: only for a test world.
"""
import argparse
import math
import re
import socket
import struct
import time
import uuid
import zlib
from collections import Counter
from pathlib import Path

import rcon

BLOCKS = (('.', 'air'), ('l', '#leaves'), ('w', '#logs'), ('W', '#planks'), ('/', '#stairs'), ('_', '#slabs'), ('f', '#fences'), ('T', '#trapdoors'),
          ('D', '#doors'), ('b', '#beds'), ('c', '#wool_carpets'), ('c', 'moss_carpet'), ('~', 'water'), ('#', 'grass_block'), ('p', 'dirt_path'),
          ('d', '#dirt'), ('s', '#base_stone_overworld'), ('v', 'vine'), ('*', '#crops'), ('t', '#replaceable'))


def connect():
    sock = socket.create_connection(('localhost', 25575), 30)
    sock.settimeout(30)
    rcon.packet(sock, 1, 3, 'dev')
    return lambda command: rcon.packet(sock, 2, 2, command)[1]


def people(run, x, z, seconds):
    for command in ('forceload remove all', f'forceload add {x - 88} {z - 88} {x + 88} {z + 88}'):
        run(command)
    time.sleep(14)                                                                  # generating the chunks
    run('time set 1500')
    # by UUID: the order in which the game lists entities changes
    listed = run(f'execute positioned {x} 64 {z} as @e[type=villager,distance=..150] run data get entity @s UUID')
    who = {}
    for name, ints in re.findall(r'(\w+) has the following entity data: \[I; ([-\d, ]+)\]', listed):
        who[str(uuid.UUID(''.join(f'{int(i) & 0xffffffff:08x}' for i in ints.split(','))))] = name
    seen, ticks, start = {u: [] for u in who}, 0, time.time()
    while time.time() - start < seconds:
        run('tick sprint 100')
        ticks += 100
        day = int(re.search(r'at (\d+)', run('time query day'))[1])
        for u in who:
            if pos := re.search(r'\[(-?[\d.]+)d, (-?[\d.]+)d, (-?[\d.]+)d\]', run(f'data get entity {u} Pos')):
                seen[u].append((day, *(round(float(v)) for v in pos.groups())))
    print(f'{ticks} ticks asked for, {len(who)} villagers')
    lost = {u: [need for need in ('home', 'job_site') if '[I;' not in run(f'data get entity {u} Brain.memories."minecraft:{need}".value.pos')] for u in who}
    for u, way in seen.items():
        work = [tuple(pos) for day, *pos in way if 2000 < day < 12000]
        gone = '' if run(f'data get entity {u} Pos').startswith(who[u]) else '   <-- DEAD OR GONE'
        if not work:
            print(f'{who[u]}: never seen in working time{gone}')
            continue
        spots = Counter(work)
        spot, n = spots.most_common(1)[0]
        print(f"{who[u]}: {len(spots)} spots, {n / len(work):.0%} of the working time at {spot}{'   <-- STUCK?' if n > len(work) / 2 else ''}{'   <-- no ' + ' and no '.join(lost[u]) if lost[u] else ''}{gone}")


def load(run, x, z, r):
    """loads the square around a place, at most 256 chunks per command, and waits for it"""
    run('tick sprint stop')
    run('forceload remove all')
    for a in range(-r, r, 80):
        for b in range(-r, r, 80):
            run(f'forceload add {x + a} {z + b} {min(x + a + 79, x + r)} {min(z + b + 79, z + r)}')
    corners = [(x + a, z + b) for a in (-r, 0, r) for b in (-r, 0, r)]
    while not all('passed' in run(f'execute if loaded {a} 0 {b}') for a, b in corners):
        time.sleep(0.3)
    time.sleep(1.5)                                                                 # the entities come a little later


def numbers(answer):
    return [float(v) for v in re.findall(r'(-?[\d.]+)d', answer)]


def evening(run, x, z):
    load(run, x, z, 56)
    him = f'execute positioned {x} 64 {z} as @e[type=villager,distance=..120,sort=nearest,limit=1] run '
    him_id = re.search(r'\[I; ([-\d, ]+)\]', run(him + 'data get entity @s UUID'))
    if not him_id:
        raise SystemExit('nobody lives here')
    u = str(uuid.UUID(''.join(f'{int(i) & 0xffffffff:08x}' for i in him_id[1].split(','))))
    run('time set 1500')
    for _ in range(20):
        run('tick sprint 150')
        time.sleep(0.08)
    bed = re.search(r'\[I; (-?\d+), (-?\d+), (-?\d+)\]', run(f'data get entity {u} Brain.memories."minecraft:home".value.pos'))
    if not bed:
        raise SystemExit('he has no bed')
    bx, by, bz = map(int, bed.groups())
    spots, bad, start = [], [], time.time()
    for dx in range(-28, 29, 7):
        for dz in range(-28, 29, 7):
            for y in range(by - 6, by + 4):                                         # room for him with something below his feet
                free = all('passed' in run(f'execute if block {bx + dx} {y + k} {bz + dz} air') for k in (0, 1))
                if free and 'passed' in run(f'execute unless block {bx + dx} {y - 1} {bz + dz} air'):
                    spots.append((bx + dx, y, bz + dz))
                    break
    for n, (a, y, c) in enumerate(spots):
        if time.time() - start > 90:
            spots = spots[:n]
            break
        run('time set 10000')
        run(f'tp {u} {a + 0.5} {y} {c + 0.5}')                                      # + 0.5 and not ".5" behind the number: wrong below 0
        for _ in range(16):
            run('tick sprint 250')
            time.sleep(0.09)
            at = numbers(run(f'data get entity {u} Pos'))
            if len(at) < 3:
                raise SystemExit(f'he died after {(a, y, c)}')
            if abs(at[0] - bx) < 2 and abs(at[2] - bz) < 2 and abs(at[1] - by) < 1.5:
                break
        else:
            bad.append(f'from {(a - bx, y - by, c - bz)} he only got to {tuple(round(v, 1) for v in (at[0] - bx, at[1] - by, at[2] - bz))}')
    print(f'bed at {(bx, by, bz)}, in bed from {len(spots) - len(bad)} of {len(spots)} spots', *bad, sep='\n  ')


def read_nbt(b):
    """a chunk as plain Python values; long arrays (block data) only by their length"""
    at = 0

    def take(fmt):
        nonlocal at
        size = struct.calcsize('>' + fmt)
        value = struct.unpack('>' + fmt, b[at:at + size])[0]
        at += size
        return value

    def text():
        nonlocal at
        n = take('H')
        at += n
        return b[at - n:at].decode('utf8', 'replace')

    def value(kind):
        nonlocal at
        if kind in (1, 2, 3, 4, 5, 6):
            return take('bhiqfd'[kind - 1])
        if kind == 7 or kind == 12:
            n = take('i')
            at += n * (8 if kind == 12 else 1)
            return n
        if kind == 8:
            return text()
        if kind == 9:
            inner, n = take('b'), take('i')
            return [value(inner) for _ in range(n)]
        if kind == 11:
            return [take('i') for _ in range(take('i'))]
        out = {}
        while (inner := take('b')) != 0:
            name = text()
            out[name] = value(inner)
        return out

    take('b')
    text()
    return value(10)


def pieces(x, z, structure):
    """names of the pieces of the structure that starts in this chunk, from the region file (after save-all flush)"""
    server = Path(__file__).resolve().parent.parent / 'fabric/run/server'
    level = re.search(r'level-name=(.*)', (server / 'server.properties').read_text())[1].strip()
    cx, cz = x >> 4, z >> 4
    data = (server / level / f'dimensions/minecraft/overworld/region/r.{cx >> 5}.{cz >> 5}.mca').read_bytes()
    i = 4 * ((cx & 31) + (cz & 31) * 32)
    off = int.from_bytes(data[i:i + 3], 'big') * 4096
    size = int.from_bytes(data[off:off + 4], 'big')
    start = read_nbt(zlib.decompress(data[off + 5:off + 4 + size]))['structures']['starts'].get(structure)
    return [str(c.get('pool_element', {}).get('location')).split('/')[-1] for c in start['Children']] if start else []


def places(run, structure, poi):
    found, start = {}, time.time()
    for x in range(-16000, 16001, 4000):
        for z in range(-16000, 16001, 4000):
            answer = run(f'execute positioned {x} 70 {z} run locate structure {structure}')
            if m := re.search(r'(?:\((\S+)\) )?is at \[(-?\d+), ~, (-?\d+)\] \((\d+) blocks', answer):
                found.setdefault((int(m[2]), int(m[3])), (m[1] or structure, []))[1].append(int(m[4]))
    print(f'{len(found)} places')
    kinds = Counter()
    for (x, z), (name, _) in sorted(found.items()):
        if time.time() - start > 100:
            print('time over, the rest is left out')
            break
        load(run, x + 8, z + 8, 8)
        run('save-all flush')
        biome = re.search(r'\((\S+:\S+)\)|nearest (\S+) is at', run(f'execute positioned {x + 8} 70 {z + 8} run locate biome #minecraft:is_overworld'))
        near = re.search(r'\((\d+) blocks away', run(f'execute positioned {x + 8} 70 {z + 8} run locate poi {poi}')) if poi else None
        row = (biome and (biome[1] or biome[2]), '+'.join(f'{n}x{p}' if n > 1 else p for p, n in sorted(Counter(pieces(x, z, name)).items())), poi and bool(near and int(near[1]) < 60))
        kinds[row] += 1
        print((x, z), *row)
    print(*(f'{n:3} x {row}' for row, n in kinds.most_common()), sep='\n')


def unique_id(run, where):
    ints = re.search(r'\[I; ([-\d, ]+)\]', run(f'execute {where} as @e[type=villager,distance=..30,limit=1] run data get entity @s UUID'))
    return ints and str(uuid.UUID(''.join(f'{int(i) & 0xffffffff:08x}' for i in ints[1].split(','))))


def templates(run, folder, seconds):
    data = Path(__file__).resolve().parent.parent / 'fabric/src/generated/resources/data/highcraft/structure' / folder
    names = sorted(f.stem for f in data.glob('*.nbt') if not f.stem.startswith('path'))
    for command in ('gamerule spawn_mobs false', 'gamerule advance_weather false', 'kill @e[type=villager]', 'forceload remove all'):
        run(command)
    run('forceload add 0 0')
    time.sleep(1)
    if 'passed' not in run('execute if block 0 -61 0 grass_block if block 0 -60 0 air'):
        raise SystemExit('this is no flat world (level-type=minecraft\\:flat): the houses would stand below the ground')
    # growers look for a job within 48 blocks: far enough apart that nobody takes the one of a neighbour
    place = {name: (4000 + i % 6 * 160, 4000 + i // 6 * 160) for i, name in enumerate(names)}
    for x, z in place.values():
        run(f'forceload add {x - 16} {z - 16} {x + 47} {z + 47}')
    for name, (x, z) in place.items():
        while not all('passed' in run(f'execute if loaded {x + dx} 0 {z + dz}') for dx in (-16, 47) for dz in (-16, 47)):
            time.sleep(0.2)
        run(f'place template highcraft:{folder}/{name} {x} -61 {z}')
    run('time set 1500')
    who = {name: unique_id(run, f'positioned {x + 15} -60 {z + 11}') for name, (x, z) in place.items()}
    seen, start = {name: [] for name in names}, time.time()
    while time.time() - start < seconds:
        run('tick sprint 150')
        day = int(re.search(r'at (\d+)', run('time query day'))[1])
        for name, u in who.items():
            if u and (pos := re.search(r'\[(-?[\d.]+)d, (-?[\d.]+)d, (-?[\d.]+)d\]', run(f'data get entity {u} Pos'))):
                x, y, z = map(float, pos.groups())
                seen[name].append((day, (math.floor(x) - place[name][0], round(y + 61, 1), math.floor(z) - place[name][1])))
    for name, (x, z) in place.items():
        work, faults = Counter(pos for day, pos in seen[name] if 2000 < day < 12000), []
        spot, n = work.most_common(1)[0] if work else (None, 0)
        for memory in ('home', 'job_site'):
            if not re.search(r'\[I;', run(f'data get entity {who[name]} Brain.memories."minecraft:{memory}".value.pos')):
                faults.append(f'no {memory}')
        # with one rack half of the time beside it is normal; whoever walks out of the loaded chunks stops there
        if n > work.total() * 2 / 3 and all(-16 < spot[i] < 47 for i in (0, 2)):
            faults.append('STUCK?')
        if dropped := set(re.findall(r'"(\w+:\w+)"', run(f'execute positioned {x} -61 {z} as @e[type=item,dx=40,dy=20,dz=30] run data get entity @s Item.id'))):
            faults.append(f'on the ground: {sorted(dropped)}')
        print(f"{name:26} {len(work):3} spots, {n / max(1, work.total()):4.0%} of the working time at {spot} {'  <-- ' + ', '.join(faults) if faults else ''}")


def blocks(run, x, z, y0, y1, r):
    for y in range(y0, y1 + 1):
        print(f'y {y}, x {x - r}..{x + r}')
        for zz in range(z - r, z + r + 1):
            print(''.join(next((c for c, b in BLOCKS if 'passed' in run(f'execute if block {xx} {y} {zz} minecraft:{b}'.replace('minecraft:#', '#minecraft:'))), '?')
                          for xx in range(x - r, x + r + 1)), zz)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('what', choices=('people', 'evening', 'places', 'templates', 'blocks'))
    parser.add_argument('numbers', nargs='+')
    args = parser.parse_args()
    if args.what == 'templates':
        return templates(connect(), args.numbers[0], int(args.numbers[1]) if len(args.numbers) > 1 else 45)
    if args.what == 'places':
        return places(connect(), args.numbers[0], args.numbers[1] if len(args.numbers) > 1 else None)
    n = [int(i) for i in args.numbers]
    if args.what == 'people':
        people(connect(), n[0], n[1], n[2] if len(n) > 2 else 25)
    elif args.what == 'evening':
        evening(connect(), n[0], n[1])
    else:
        blocks(connect(), *n[:4], n[4] if len(n) > 4 else 5)


if __name__ == '__main__':
    main()
