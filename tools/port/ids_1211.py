#!/usr/bin/env python3
"""Writes the registry ids of the 1.21.1 version, read from src/main/java/de/highcraft/registry, for the server test allIdsExist.

Usage: python3 tools/port/ids_1211.py      writes fabric/src/gametest/resources/ids_1211.txt ("<registry> <id>" per line)
"""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
REG = ROOT / 'src/main/java/de/highcraft/registry'
OUT = ROOT / 'fabric/src/gametest/resources/ids_1211.txt'
# DeferredRegister field -> registry
REGISTRIES = {'BLOCKS': 'block', 'ITEMS': 'item', 'COMPONENTS': 'data_component_type', 'BLOCK_ENTITIES': 'block_entity_type', 'MENUS': 'menu',
              'RECIPE_TYPES': 'recipe_type', 'RECIPE_SERIALIZERS': 'recipe_serializer', 'EFFECTS': 'mob_effect', 'PARTICLES': 'particle_type',
              'SOUNDS': 'sound_event', 'POI_TYPES': 'point_of_interest_type', 'PROFESSIONS': 'villager_profession', 'TABS': 'creative_mode_tab',
              'FUNCTIONS': 'loot_function_type', 'CONDITIONS': 'loot_condition_type'}

ids = set()
machine_ids = re.findall(r'^    [A-Z_]+\("(\w+)", ', (REG.parent / 'block/MachineType.java').read_text(encoding='utf-8'), re.M)
blocks = dict(re.findall(r'(\w+)\s*=\s*BLOCKS\.register\("(\w+)"', (REG / 'ModBlocks.java').read_text(encoding='utf-8')))
for f in sorted(REG.glob('*.java')):
    text = f.read_text(encoding='utf-8')
    for field, name in re.findall(r'\b(\w+)\s*\.register\("([\w.]+)"', text):
        if field in REGISTRIES:
            ids.add((REGISTRIES[field], name))
    # helper methods "x(String name, ..) { .. FIELD.register(name, .."
    for helper, body in re.findall(r'private static [^=;{]*?\b(\w+)\(String name[^{]*\{(.*?)\n    \}', text, re.S):
        field = re.search(r'\b(\w+)\.register\(name', body)
        ids |= {(REGISTRIES[field[1]], n) for n in re.findall(r'= ' + helper + r'\("([\w.]+)"', text)}
    if f.name == 'ModItems.java':
        ids |= {('item', blocks[b]) for b in re.findall(r'(?:geo|registerSimpleBlockItem)\(ModBlocks\.(\w+)\)', text)}
    if f.name == 'ModMenus.java':
        ids |= {('menu', m) for m in machine_ids}
OUT.write_text(''.join(f'{r} highcraft:{n}\n' for r, n in sorted(ids)), encoding='utf-8')
print(f'{len(ids)} ids in {OUT.relative_to(ROOT)}')
