#!/usr/bin/env python3
"""Summary of a javac log: errors per package and the most frequent messages, so one missing class shows up as one line.

Usage: cd fabric && CI=true ./gradlew compileJava -Pwip -q > build.log 2>&1; python3 ../tools/port/wip_errors.py build.log
       [--package client] [--top 25]
"""
import argparse
import re
from collections import Counter, defaultdict

ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
ap.add_argument('log')
ap.add_argument('--package', help='only messages of this package below de.highcraft, e.g. client/geo')
ap.add_argument('--top', type=int, default=25)
args = ap.parse_args()

lines = open(args.log, encoding='utf-8', errors='replace').read().splitlines()
per_pkg, msgs, files = Counter(), Counter(), defaultdict(set)
for i, line in enumerate(lines):
    m = re.match(r'^(/.*?/de/highcraft/(.*?)([^/]*\.java)):\d+: error: (.*)$', line)
    if not m:
        continue
    pkg = m.group(2).rstrip('/') or '(root)'
    per_pkg[pkg] += 1
    files[pkg].add(m.group(1))
    if args.package and pkg != args.package:
        continue
    detail = next((' [' + s.strip()[len('symbol:'):].strip() + ']' for s in lines[i + 1:i + 5] if s.strip().startswith('symbol:')), '')
    msgs[m.group(4) + detail] += 1

print(f'{sum(per_pkg.values())} errors in {sum(len(v) for v in files.values())} files')
for pkg, n in per_pkg.most_common():
    print(f'  {pkg:16} {n:5}  ({len(files[pkg])} files)')
print(f'\nmost frequent{" in " + args.package if args.package else ""}:')
for msg, n in msgs.most_common(args.top):
    print(f'  {n:4}  {msg[:200]}')
