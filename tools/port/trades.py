"""Villager trades of the Fabric version: reads villager/ModTrades.java of 1.21.1 and makes the data files 26.x wants instead.

Used by convert_data.py. One line t.get(level).add(buy|sell|sellQuality(...)) becomes one villager_trade file; per level there is a tag
with the offers and a trade_set that picks two of them, as the 1.21.1 villager did. The wandering trader has no sets of ours:
generic -> vanilla tag common, rare -> uncommon.
"""
import re
from pathlib import Path

NS = 'highcraft'
JAVA = Path(__file__).resolve().parents[2] / 'src/main/java/de/highcraft/villager/ModTrades.java'
WANDERER = {'Generic': 'common', 'Rare': 'uncommon'}
CALL = r'(buy|sell|sellQuality)\((?:\(\) -> )?(Mod)?Items\.(\w+), ([^()]*)\)\);'


def files():
    """{path below resources: JSON object}"""
    text = JAVA.read_text(encoding='utf-8')
    constants = {k: int(v) for k, v in re.findall(r'\b([A-Z_]+) = (\d+)', text)}
    out, tags, who, found = {}, {}, None, 0
    for line in text.splitlines():
        if m := re.search(r'ModVillagers\.(\w+)\.get\(\)', line):
            who = m[1].lower()
        if m := re.search(r't\.get\((\d)\)\.add\(' + CALL, line):
            folder, tag = f'{who}/{m[1]}', f'data/{NS}/tags/villager_trade/{who}/level_{m[1]}.json'
        elif m := re.search(r'event\.get(Generic|Rare)Trades\(\)\.add\(' + CALL, line):
            folder, tag = 'wandering_trader', f'data/minecraft/tags/villager_trade/wandering_trader/{WANDERER[m[1]]}.json'
        else:
            continue
        found += 1
        kind, item = m[2], (NS if m[3] else 'minecraft') + ':' + m[4].lower()
        numbers = [constants[n] if n in constants else int(n) for n in m[5].split(', ')]
        quality = numbers.pop(2) if kind == 'sellQuality' else None
        count, emeralds, max_uses, xp = numbers
        goods, money = {'count': count, 'id': item}, {'count': emeralds, 'id': 'minecraft:emerald'}
        if quality:
            goods['components'] = {f'{NS}:quality': quality}
        name = item.split(':')[1]
        trade = f'{folder}/{name}_emerald' if kind == 'buy' else f'{folder}/emerald_{name}'
        path = f'data/{NS}/villager_trade/{trade}.json'
        assert path not in out, f'{trade} twice'
        out[path] = {'wants': goods if kind == 'buy' else money, 'gives': money if kind == 'buy' else goods,
                     'max_uses': max_uses, 'xp': xp, 'reputation_discount': 0.05}
        tags.setdefault(tag, []).append(f'{NS}:{trade}')
    assert found == text.count('.add('), f'{found} of {text.count(".add(")} trades understood'
    for tag, trades in tags.items():
        out[tag] = {'values': trades}
        if tag.startswith(f'data/{NS}/'):
            level = tag.removeprefix(f'data/{NS}/tags/villager_trade/').removesuffix('.json')
            out[f'data/{NS}/trade_set/{level}.json'] = {'amount': 2, 'random_sequence': f'{NS}:trade_set/{level}', 'trades': f'#{NS}:{level}'}
    return out
