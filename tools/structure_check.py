#!/usr/bin/env python3
"""Checks a generated structure on the running dev server (skill structures-264, RCON as in server-tests).

  structure_check.py people <x> <z> [seconds=25]    loads the area, lets days pass and shows where every villager spends the working time
  structure_check.py templates <folder> [seconds=45]  places all templates of a folder far apart in a flat world without villages
                                                      (generate-structures=false) and lets days pass: does everybody
                                                      find bed and job, does anybody get stuck, do crops drop off? (villagers of a template: one)
  structure_check.py blocks <x> <z> <y0> <y1> [r=5]  the blocks around a spot, one map per layer (rows = z, columns = x)

"people" and "templates" change the time and the loaded chunks and let days pass: only for a test world.
"""
import argparse
import math
import re
import socket
import time
import uuid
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
    for u, way in seen.items():
        work = [tuple(pos) for day, *pos in way if 2000 < day < 12000]
        gone = '' if run(f'data get entity {u} Pos').startswith(who[u]) else '   <-- DEAD OR GONE'
        if not work:
            print(f'{who[u]}: never seen in working time{gone}')
            continue
        spots = Counter(work)
        spot, n = spots.most_common(1)[0]
        print(f"{who[u]}: {len(spots)} spots, {n / len(work):.0%} of the working time at {spot}{'   <-- STUCK?' if n > len(work) / 2 else ''}{gone}")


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
    parser.add_argument('what', choices=('people', 'templates', 'blocks'))
    parser.add_argument('numbers', nargs='+')
    args = parser.parse_args()
    if args.what == 'templates':
        return templates(connect(), args.numbers[0], int(args.numbers[1]) if len(args.numbers) > 1 else 45)
    n = [int(i) for i in args.numbers]
    if args.what == 'people':
        people(connect(), n[0], n[1], n[2] if len(n) > 2 else 25)
    else:
        blocks(connect(), *n[:4], n[4] if len(n) > 4 else 5)


if __name__ == '__main__':
    main()
