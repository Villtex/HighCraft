#!/usr/bin/env python3
"""Solves merge conflicts in which both sides only added something: keeps ours, then theirs (skill merge-prs).

  merge_union.py <file> ..     solves these files, prints what it kept of both sides so that it can be read
"""
import re
import sys

CONFLICT = re.compile(r'<<<<<<< [^\n]*\n(.*?)=======\n(.*?)>>>>>>> [^\n]*\n', re.S)


def main(files):
    for name in files:
        text = open(name, encoding='utf-8').read()

        def union(m):
            ours, theirs = m[1], m[2]
            print(f'== {name}\n-- ours\n{ours[:600]}-- theirs\n{theirs[:600]}')
            gap = '\n' if theirs.lstrip().startswith('#') and not ours.endswith('\n\n') else ''              # an empty line before a heading
            return ours + gap + theirs
        open(name, 'w', encoding='utf-8').write(CONFLICT.sub(union, text))


if __name__ == '__main__':
    main(sys.argv[1:]) if len(sys.argv) > 1 else sys.exit(__doc__)
