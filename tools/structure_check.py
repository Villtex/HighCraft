#!/usr/bin/env python3
"""Checks a generated structure on the running dev server (skill structures-264, RCON as in server-tests).

  structure_check.py people <x> <z> [seconds=25]    loads the area, lets days pass and shows where every villager spends the working time
  structure_check.py blocks <x> <z> <y0> <y1> [r=5]  the blocks around a spot, one map per layer (rows = z, columns = x)

"people" changes the time and the loaded chunks and lets days pass: only for a test world.
"""
import argparse
import re
import socket
import time
import uuid
from collections import Counter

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


def blocks(run, x, z, y0, y1, r):
    for y in range(y0, y1 + 1):
        print(f'y {y}, x {x - r}..{x + r}')
        for zz in range(z - r, z + r + 1):
            print(''.join(next((c for c, b in BLOCKS if 'passed' in run(f'execute if block {xx} {y} {zz} minecraft:{b}'.replace('minecraft:#', '#minecraft:'))), '?')
                          for xx in range(x - r, x + r + 1)), zz)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('what', choices=('people', 'blocks'))
    parser.add_argument('numbers', nargs='+', type=int)
    args = parser.parse_args()
    n = args.numbers
    if args.what == 'people':
        people(connect(), n[0], n[1], n[2] if len(n) > 2 else 25)
    else:
        blocks(connect(), *n[:4], n[4] if len(n) > 4 else 5)


if __name__ == '__main__':
    main()
