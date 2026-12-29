#!/usr/bin/env python3
"""The Junkie's Handbook (Fabric only): a reference for the whole mod that lies in chests of structures.

SECTIONS is the content. Recipes are taken from the generated recipe files, effects from the items themselves, so only the texts have to be kept
up to date. files() stops with an error when a recipe or an item of the mod is missing in the book. Called by convert_data.py.

Look at the pictures: python3 tools/junkie_book.py preview <file.png>
"""
import math
import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from hd import Icon, Mat, circle, rbox
from px import hexc, mix, shade
from strains import BOOK, NS, open_book, png

# A section is a bookmark, a chapter one topic: title (at most 13 letters), line below it, picture, blocks:
# 'text' | '# heading' | '* fact' | '! what the junkie has to say' (yellow note) | ('item', text): found, not made | ['recipe', ..] | {'item'}: its effects | NEXT: the right page (nothing, if the text got there already)
NEXT = None
SECTIONS = [
    ('basics', 'Basics', '#3f7d4a', 'junkie_handbook', [
        ('start', 'First steps', 'From grass to grass', 'junkie_handbook', [
            "* Break grass for seeds",
            "* Plant them on wet farmland",
            "* Right-click the ripe plant",
            "* Dry it, grind it, roll it",
            "* First high: all recipes are in your recipe book",
            "* No smoke without a lighter or flint and steel",
            "! MY book. If you have it, I'm rich or dead.",
            NEXT,
            "# Using this book",
            "* Bookmarks left: sections",
            "* Bookmarks right: topics",
            "* Click a picture: its page",
            "* Spyglass: search",
            ('junkie_handbook', "You are holding it."),
            ['lighter'],
        ]),
        ('quality', 'Good stuff', 'One to five stars', 'precision_scale', [
            "Everything you harvest has stars. They survive drying, grinding, cooking and rolling.",
            "# How to get stars",
            "* One is free",
            "* +1 for fertilizer",
            "* +1 for lots of light",
            "* +1 for water or climate",
            "* +1 with a bit of luck",
            NEXT,
            "# What they are good for",
            "* A longer high",
            "* 4 stars: half more money",
            "* 5 stars: double money",
            ['precision_scale'],
            "Shows weight and stars. Turns a villager into a dealer.",
            "! Junkies can count, you know. They pay for stars too.",
        ]),
        ('body', 'Your body', 'High, hooked, dead', 'drug_test', [
            "# Intoxication",
            "* Every dose adds up",
            "* Above 100: overdose",
            "* Above 170: dead",
            "# Tolerance",
            "* More often, less fun",
            "# Addiction",
            "* Red dots: how fast it hooks",
            "* Icon left of the hotbar: what you miss",
            NEXT,
            ['detox_tea'],
            "Ends overdose and comedown, eases a withdrawal for 10 min.",
            ['drug_test', 'eye_drops'],
            "* Test: report on your body",
            "* Drops: clear sight, still high",
            "! I lost two teeth here.",
        ]),
    ]),
    ('plants', 'Plants', '#6d9a2f', 'cannabis_leaf', [
        ('cannabis', 'Weed', 'The classic', 'cannabis_bud', [
            ('wild_cannabis', "Forests, plains and more"),
            ('cannabis_seeds', "Grass, growers, wild ones"),
            ('cannabis_bud', "The good part, dry it first"),
            ('cannabis_leaf', "For resin and fiber"),
            "* Two blocks tall in the end",
            "* Right-click: it grows back",
            "* Break it: more seeds",
            NEXT,
            "# Smoke it",
            ['growing/cannabis', 'drying/cannabis_bud', 'grinding/cannabis', 'joint', 'spliff'], {'joint'}, {'spliff'},
            NEXT,
            "# Hash and cookies",
            ['extracting/cannabis_resin', 'extracting/cannabis_resin_leaves', 'pressing/hashish', 'space_cookie'], {'hashish'}, {'space_cookie'},
            NEXT,
            "# Hemp",
            ['hemp_fiber', 'grinding/hemp_fiber', 'string_from_hemp', 'paper_from_hemp', 'pressing/paper'],
            "! Good for string, paper and looking innocent.",
        ]),
        ('strains', 'Strains', 'Weed for collectors', 'strain_handbook', [
            "Six strains grow wild, each in its own climate. 18 more come from crossing.",
            "# Crossing",
            ['breeding_station'],
            "* 2 seeds each of a pair and fertilizer, then luck",
            "* Takes 3x3 blocks, two high",
            "* Shows pairs and chances",
            NEXT,
            "# Selling",
            "* Exotic pays: up to x4",
            "* Mixed in one joint: just hemp",
            ['strain_handbook'],
            "The whole family tree with parents, effects and prices.",
            "! That breeder is a nerd, but he knows his stuff.",
        ]),
        ('rosin', 'Rosin', 'Liquid gold', 'rosin', [
            ['rosin_press', 'rosin_pressing/rosin_from_dried_cannabis_bud', 'rosin_pressing/rosin_from_hashish'],
            "! Go easy. I mean it.",
            NEXT,
            {'rosin'}, ['rosin_joint'], {'rosin_joint'},
            "* Fits both pipes and the bong, stronger each time",
            "* Keeps stars and strain",
        ]),
        ('tobacco', 'Tobacco', 'Legal, sadly', 'cigarette', [
            ('wild_tobacco', "Plains and savannas"),
            ('tobacco_seeds', "Grass, growers, wild ones"),
            ('tobacco_leaf', "Right-click: it grows back"),
            ['growing/tobacco', 'drying/tobacco_leaf', 'grinding/tobacco'],
            NEXT,
            ['cigarette', 'cigar', 'cigarette_pack'], {'cigarette'}, {'cigar'},
            "* A pack holds 20, use it to take one out",
            "! Hooks fast, does little.",
        ]),
        ('pouches', 'Pouches', 'No smoke, no smell', 'snus_can', [
            ['extracting/nicotine_extract', 'nicotine_pouch'], {'nicotine_pouch'},
            ['snus_can', 'shrink_wrap'],
            NEXT,
            ('snus_roll', "Ten cans in foil"),
            "* The can holds 27 pouches",
            "* Take one straight from it",
            "* Right-click in the inventory: fill and empty",
            "* Use the foil: packs ten cans",
            "* Sneak and right-click: put them down",
            "! For people who can't leave the lab to smoke.",
        ]),
        ('coca', 'Coca', 'Jungle express', 'cocaine', [
            ('wild_coca', "Jungles"),
            ('coca_seeds', "Rare in grass, likes it warm"),
            ('coca_leaves', "Right-click: it never dies"),
            ['growing/coca'],
            "! Then comes the crash.",
            NEXT,
            "# Tea",
            ['drying/coca_leaves', 'coca_tea'], {'coca_tea'},
            "# The white one",
            ['extracting/coca_paste', 'lab/cocaine'], {'cocaine'},
        ]),
        ('poppy', 'Poppies', 'Slow and soft', 'poppy_pod', [
            ('wild_poppy', "Meadows, flower forests"),
            ('poppy_pod', "Break the ripe plant"),
            ('raw_opium', "Ripe plant + scoring knife"),
            ['poppy_seeds', 'grinding/poppy_pod', 'growing/poppy'],
            NEXT,
            ['extracting/raw_opium', 'drying/raw_opium', 'lab/morphine', 'morphine_syringe'], {'morphine_syringe'},
            ['empty_syringe', 'scoring_knife'],
        ]),
        ('mushrooms', 'Mushrooms', 'They grow in the dark', 'magic_mushroom', [
            ('magic_mushroom', "Dark forests and swamps"),
            "* Right-click a big cluster",
            "* Solid ground: only in the dark",
            "* Mycelium, podzol: anywhere",
            "* They spread on their own",
            ['mushroom_spores', 'growing/magic_mushroom'],
            NEXT,
            {'magic_mushroom'},
            ['drying/magic_mushroom'], {'dried_magic_mushroom'},
            ['mushroom_tea', 'mushroom_chocolate'], {'mushroom_tea'}, {'mushroom_chocolate'},
        ]),
    ]),
    ('world', 'World', '#8c3f5e', 'coca_leaves', [
        ('people', 'People', 'Friends, more or less', 'joint', [
            "# Dealer",
            "* Works at a precision scale",
            "* Buys finished goods",
            "* Sells gear and rare seeds",
            "# Grower",
            "* Works at a drying rack",
            "* Buys harvests",
            "* Sells seeds, lamps, tents",
            NEXT,
            "# Chemist",
            "* Works at a chemical reactor",
            "* Sells chemicals and lab gear",
            "# Prices",
            "* More for 4 and 5 stars",
            "* More for exotic strains",
            "# Careful",
            "* Some carry a gun",
            "! Don't ask how I know.",
        ]),
        ('places', 'Places', 'Worth a trip', 'hazard_barrel', [
            "# Village labs",
            "* In some villages of plains, desert, savanna, taiga and snow",
            "* Working machines and a hood",
            "* A chest with chemicals",
            "* A chemist to trade with",
            "# Smugglers' cove",
            "* On a beach, behind a lighthouse",
            "* Two dealers in the boathouse",
            "* A chest deep in the cutter",
            NEXT,
            "# Coca plantation",
            "* Deep in the jungle",
            "* Fields and huts on stilts",
            "* Busy growers and a dealer",
            "* A chest up in the big tree",
            "# Lonely growers",
            "* A cosy house with a garden, in every kind of land",
            "! Bring boots. And emeralds.",
        ]),
        ('hideouts', 'Hideouts', 'Hard to find', 'magic_mushroom', [
            "# Mushroom grotto",
            "* Under swamps and dark forests",
            "* The way down is in a huge hollow tree",
            "* A hermit, and an altar behind the pond",
            "# Cartel villa",
            "* White house in the savanna",
            "* Guards who shoot first",
            "* The best is in the vault",
            NEXT,
            "# Lab on wheels",
            "* An old caravan in the desert or in the badlands",
            "* Look for the smoke",
            "* A cook with things to sell, or only what the bang has left",
            "# Poppy terraces",
            "* High up in meadows and among cherry trees",
            "* Growers, a dealer in the tower and opium at its top",
            "! I left a copy of this book in the grotto.",
        ]),
    ]),
    ('lab', 'Laboratory', '#2f7f93', 'lab_station', [
        ('lsd', 'Blotters', 'Ten minutes of colours', 'lsd_blotter', [
            ('ergot', "In ripe wheat now and then. Rarely sold by dealers."),
            ['lab/lsd_solution', 'lsd_blotter'], {'lsd_blotter'},
            NEXT,
            "# What you will see",
            "* Colours, waves, neon edges",
            "* In the dark, too",
            "* Things that are not there",
            "* Hardly hooks you, but the second one is weaker",
            "! Do it at home, sit down, and don't trust the walls.",
        ]),
        ('crack', 'Crack', 'Over before it starts', 'crack', [
            ['lab/crack'],
            ('crack', "For the glass pipe only"),
            "* Hits harder than cocaine",
            "* Lasts forty seconds",
            "* Then a longer crash",
            NEXT,
            "# Glass pipe",
            "* Smokes what is in your other hand first",
            "* See Crystal for the recipe",
            "! You will want the next one before this one is over.",
        ]),
        ('meth', 'Crystal', 'Just don\'t', 'crystal_meth', [
            "* Needs a ventilated reactor, see Lab safety",
            ['lab/precursor', 'reacting/meth_batch', 'crystallizing/crystal_meth'], {'crystal_meth'},
            "! Nothing hooks worse.",
            NEXT,
            ['glass_pipe'],
            "Hits harder than the nose.",
            "# What it does",
            "* You are fast",
            "* You never get hungry",
            "* You can't sleep",
            "* Then a heavy comedown",
        ]),
        ('ecstasy', 'Ecstasy', 'Love and dyes', 'ecstasy_pill_yellow', [
            "* Needs a ventilated reactor, see Lab safety",
            ['extracting/aromatic_oil', 'reacting/mdma_batch', 'crystallizing/mdma_crystals', 'grinding/mdma_powder'],
            "! Don't love creepers.",
            NEXT,
            ['pill_pressing/ecstasy_pill_pink', 'pill_pressing/ecstasy_pill_blue', 'pill_pressing/ecstasy_pill_yellow', 'pill_pressing/ecstasy_pill_purple'], {'ecstasy_pill_pink'},
            "* The dye makes the stamp, all do the same",
            "* Heals slowly, makes hungry",
        ]),
        ('chemicals', 'Chemicals', 'What the lab drinks', 'solvent', [
            ['solvent', 'reagent', 'catalyst'],
            NEXT,
            "# What they are for",
            "* Solvent: gets the good part out of plants",
            "* Reagent: chemistry lab",
            "* Catalyst: chemical reactor",
            "* The chemist sells them all",
            "! Don't drink any of it. Ask my cousin.",
        ]),
        ('machines', 'Machines', 'They do the work', 'chemical_reactor', [
            "* Fuel or power",
            "* Hopper: top in, bottom out",
            "* Crystallizer: ice, snow or power",
            ['grinder', 'extractor'],
            NEXT,
            ['press', 'lab_station', 'chemical_reactor', 'crystallizer'],
            NEXT,
            ['pill_press', 'grinding/bone_meal'],
            NEXT,
            "# Cold is good",
            "* Packed or blue ice next to the crystallizer: runs for free, +1 star",
            "# Bones",
            "* The grinder makes bone meal",
            "! Animal bones. I hope.",
        ]),
        ('safety', 'Lab safety', 'Breathe later', 'gas_mask', [
            "# The reactor makes fumes",
            "* Hood or fan within 4 blocks: safe, +1 star",
            "* Without: poison, -1 star, and it can blow up",
            ['fume_hood', 'exhaust_fan'],
            NEXT,
            "# Dress for it",
            "* Mask: no fumes",
            "* Full set: survives accidents",
            ['gas_mask', 'hazmat_suit', 'hazmat_pants', 'hazmat_boots'],
        ]),
        ('decor', 'Lab design', 'If you live in it', 'hazard_sign', [
            ['lab_tiles', 'lab_tile_slab', 'lab_tile_stairs', 'hazard_stripes', 'lab_counter', 'lab_light', 'lab_tile_slab_stonecutting', 'lab_tile_stairs_stonecutting'],
            NEXT,
            ['chemical_barrel', 'hazard_barrel', 'gas_cylinder', 'glassware_shelf', 'plastic_sheeting', 'hazard_sign'],
            NEXT, NEXT,
            "# Good to know",
            "* Only the hood and the fan clean the air, the rest is for the looks",
            "* Village labs have all of it",
            "! A clean floor is a happy floor.",
        ]),
    ]),
    ('booze', 'Booze', '#b07a1e', 'beer', [
        ('brewing', 'Brewing', 'Four pots, much patience', 'fermentation_vat', [
            ['brew_kettle', 'fermentation_vat', 'pot_still', 'oak_cask'],
            NEXT,
            ['yeast'],
            "* Vat, cask: only need time",
            "* Vat: mild place +1 star, cold is slow, heat -1 star",
            "* Ice cools, a campfire heats",
            "* Cask: +1 star in the dark",
            "* Sneak and right-click: put a bottle down",
            "# Too much of it",
            "* You see double, then comes the hangover",
            "! Never smoke at the still.",
        ]),
        ('beer', 'Beer', 'Liquid bread', 'beer', [
            ('wild_hops', "Forests, taigas, swamps"),
            ('hop_rhizome', "Wild ones, growers"),
            ('hops', "Right-click: it grows back"),
            ['hop_trellis', 'growing/hops'],
            "* Stack trellises on it: up to 8 blocks high",
            NEXT,
            ['fermenting/green_malt', 'malt', 'grinding/crushed_malt', 'brewing/sweet_wort', 'brewing/hopped_wort', 'fermenting/young_beer', 'aging/beer'], {'beer'},
        ]),
        ('wine', 'Wine', 'For fine people', 'wine', [
            ('wild_grapevine', "Sunny forests, savannas, windy hills"),
            ('vine_cutting', "Wild ones, growers"),
            ('grapes', "Right-click: it grows back"),
            ['growing/grapes'],
            "* Likes it warm, grows on plain soil too",
            NEXT,
            ['grinding/crushed_grapes', 'fermenting/fermented_grapes', 'pressing/young_wine', 'aging/wine'], {'wine'},
            "* The skins make it red: press after the vat",
            "! I say I taste cherries. Nobody has ever checked.",
        ]),
        ('spirits', 'Spirits', 'Fire water', 'vodka', [
            ['brewing/potato_mash', 'fermenting/fermented_potato_mash', 'distilling/raw_spirit', 'distilling/pure_spirit', 'vodka'],
            NEXT,
            ['grinding/apple_mash', 'fermenting/fermented_apple_mash', 'distilling/fruit_spirit', 'schnapps'], {'vodka'}, {'schnapps'},
        ]),
    ]),
    ('gear', 'Gear', '#a5662a', 'bong', [
        ('smoking', 'Smoking gear', 'Paper, pipe, bong', 'bong', [
            ['rolling_paper', 'smoking_pipe', 'bong'],
            NEXT,
            "# Pipe",
            "* Takes what you carry: weed, tobacco, opium, rosin",
            "# Bong",
            "* Place it, fill in water",
            "* Put in the ground stuff",
            "* Empty hand, then stay close",
            "* Change the water sometimes",
            "! Without water you cough your lungs out.",
        ]),
        ('growing', 'Growing', 'Like a pro', 'grow_tent', [
            ['drying_rack', 'grow_lamp'],
            "* Rack: likes warmth and sun, stops in the rain",
            "* Hopper below takes it off",
            "* Lamp: 5 FE, up to 5 above",
            NEXT,
            ['fertilizer', 'fertilizer_compost', 'grow_tent'],
            "* Fertilizer: faster, +1 star",
            "* Tent: seeds, water, light",
            "* Light: power, lamp or sky",
        ]),
        ('phone', 'Phone & pack', 'Business on the go', 'dealer_phone', [
            ['dealer_phone', 'fanny_pack'],
            "* Pack: two rows for our goods",
            "* Phone: who buys what, and chats with friends",
            NEXT,
            "# Meetings",
            "* Somebody writes every few minutes",
            "* Say yes: you get a place",
            "* They wait ten minutes and pay well",
            "! Very rarely one of us only wants to rob you. Sorry.",
        ]),
        ('furniture', 'Furniture', 'For long evenings', 'bean_bag', [
            ['sofa', 'bean_bag', 'park_bench', 'pallet_table', 'lab_stool'],
            NEXT,
            "* Right-click: sit down",
            "* Sneak: get up",
            "* You can smoke while sitting",
            "* Sofa and bench join up, the sofa around corners too",
            "* Dye in the hand: new colour",
            "! I lived on that bean bag for a year.",
        ]),
        ('gun', 'Glock', 'The loud part', 'glock', [
            ['glock', 'pistol_ammo', 'glock_switch'],
            NEXT,
            ['glock_with_switch'],
            "* 17 rounds, right-click",
            "* R: reload",
            "* Ctrl+F: look at it",
            "* Sneak: shoots straighter",
            "# With the switch",
            "* Hold the button",
            "* Off: empty cursor, right-click",
            "! You won't hit much, but everybody runs.",
        ]),
    ]),
    ('power', 'Power', '#c79a1f', 'generator', [
        ('cables', 'Cables', 'Get wired', 'power_cable', [
            ['power_cable', 'hanging_cable'],
            "* Power cable: lies on floors, walls and ceilings",
            "* Hanging cable: click one device, then the other. 16 blocks at most",
            NEXT,
            "* Sneak-click with it takes the hanging ones down",
            "* Side by side works too",
            "* A machine uses 20 FE per tick, a tent 15, a lamp 5",
            "! Red to red, black to black. I think.",
        ]),
        ('fuel_power', 'Generators', 'Loud or smelly', 'generator', [
            ['generator'],
            "* 60 FE: three machines",
            "* Burns what a furnace burns",
            "* Rests when nobody needs it",
            NEXT,
            ['biogas_tank'],
            "* 30 FE",
            "* Eats leaves, seeds, plants, rotten flesh",
            "! Don't smoke next to it.",
        ]),
        ('free_power', 'Sun and wind', 'Power for free', 'solar_panel', [
            ['solar_panel'],
            "* 10 FE by day, 4 in the rain",
            "* Needs the open sky",
            NEXT,
            ['wind_turbine'],
            "* 5 to 25 FE: the higher and the stormier the better",
            "* Turns at night as well",
        ]),
        ('odd_power', 'Odd power', 'Sweat and thunder', 'exercise_bike', [
            ['exercise_bike'],
            "* Sit down, hold forward",
            "* 25 FE, makes hungry",
            "* 40 FE on coke or meth",
            NEXT,
            ['lightning_catcher'],
            "* Draws lightning: 200,000 FE a strike",
            "* Highest thing around, open sky",
            "! Do not hug it.",
        ]),
        ('batteries', 'Batteries', 'For the night', 'battery', [
            ['car_battery', 'battery'],
            "* Car battery: 50,000 FE",
            "* Battery: 200,000 FE",
            "* Keep their charge when you carry them",
            NEXT,
            ['fuse_box'],
            "* Switch for everything on the same cable",
            "* Shows what is made and used",
            "* Blows above 320 FE: 16 machines",
        ]),
    ]),
]

STATIONS = {'drying': 'drying_rack', 'grinding': 'grinder', 'extracting': 'extractor', 'lab': 'lab_station', 'pressing': 'press', 'reacting': 'chemical_reactor',
            'rosin_pressing': 'rosin_press', 'crystallizing': 'crystallizer', 'pill_pressing': 'pill_press', 'growing': 'grow_tent',
            'brewing': 'brew_kettle', 'fermenting': 'fermentation_vat', 'distilling': 'pot_still', 'aging': 'oak_cask'}


def ingredient(o):
    """List of ids and #tags that fit."""
    if isinstance(o, dict):
        assert o['components'] == {'minecraft:potion_contents': {'potion': 'minecraft:water'}}, o
        return ['water']
    return o if isinstance(o, list) else [o]


def recipe(j):
    kind = j['type'].split(':')[1]
    out = {'station': 'minecraft:stonecutter' if kind == 'stonecutting' else 'minecraft:crafting_table', 'time': 0, 'width': 3}
    if kind == 'growing':
        main = j['outputs'][0]['item']
        return {'station': f'{NS}:grow_tent', 'time': 0, 'width': 3, 'cells': [{'options': ingredient(j['seed']), 'count': 1}, {'options': ['minecraft:water_bucket'], 'count': 1}],
                'result': main['id'], 'count': main['count']}
    if kind in STATIONS:
        out.update(station=f'{NS}:{STATIONS[kind]}', time=j['processing_time'], cells=[{'options': ingredient(i['ingredient']), 'count': i['count']} for i in j['ingredients']])
    elif kind == 'crafting_shaped':
        width = len(j['pattern'][0])
        out.update(width=width, cells=[{'options': ingredient(j['key'][c]) if c != ' ' else [], 'count': 1} for row in j['pattern'] for c in row])
    elif kind == 'crafting_transmute': out['cells'] = [{'options': ingredient(j[k]), 'count': 1} for k in ('input', 'material')]
    elif kind == 'smelting': out.update(station='minecraft:furnace', time=j['cookingtime'], cells=[{'options': ingredient(j['ingredient']), 'count': 1}])
    elif kind == 'stonecutting': out['cells'] = [{'options': ingredient(j['ingredient']), 'count': 1}]
    else: out['cells'] = [{'options': ingredient(i), 'count': 1} for i in j['ingredients']]
    return {**out, 'result': j['result']['id'], 'count': j['result'].get('count', 1)}


LANG = {f'item.{NS}.junkie_handbook': "Junkie's Handbook", f'tooltip.{NS}.junkie_handbook': 'Smells funny. Knows everything',
        **{f'junkie.{NS}.{k}': v for k, v in {
            'contents': "What's in here", 'index': 'All the stuff', 'search': 'Search ..', 'nothing': 'Never heard of it.', 'addictive': 'Hooks you: %s', 'intoxication': 'Intoxication: +%s',
            'seconds': '%s s', 'by': 'by one who has tried it all'}.items()}}


def book(recipes):
    """recipes: {path without .json: JSON}"""
    left, sections, items = dict(recipes), [], set()
    for section, name, color, picture, chapters in SECTIONS:
        LANG[f'junkie.{NS}.{section}'] = name
        topics = []
        for key, title, line, icon, blocks in chapters:
            assert len(title) <= 13, title
            LANG.update({f'junkie.{NS}.{key}': title, f'junkie.{NS}.{key}.line': line})
            out = []

            def text(s):
                k = f'junkie.{NS}.{key}.{len(out)}'
                LANG[k] = s
                return k
            for b in blocks:
                if b is NEXT: out.append({'next': True})
                elif isinstance(b, tuple):
                    items.add(b[0])
                    out.append({'item': f'{NS}:{b[0]}', 'text': text(b[1])})
                elif isinstance(b, set): out.append({'dose': f'{NS}:{next(iter(b))}'})
                elif isinstance(b, str):
                    kind = {'# ': 'heading', '* ': 'fact', '! ': 'note'}.get(b[:2])
                    out.append({kind: text(b[2:])} if kind else {'text': text(b)})
                else:
                    for path in b:
                        r = recipe(left.pop(path))
                        if r['result'].startswith(NS): items.add(r['result'].split(':')[1])
                        out.append({'recipe': r})
            topics.append({'title': f'junkie.{NS}.{key}', 'line': f'junkie.{NS}.{key}.line', 'icon': f'{NS}:{icon}', 'blocks': out})
        sections.append({'title': f'junkie.{NS}.{section}', 'icon': f'{NS}:{picture}', 'color': int(color[1:], 16), 'chapters': topics})
    assert not left, f'recipes missing in the junkie handbook: {sorted(left)}'
    return {'sections': sections}, items


# =====================================================================
# Pictures
# =====================================================================
def icon():
    """A worn book held together with tape."""
    ic = Icon()
    ic.shape(rbox(17.6, 17.4, 10.2, 12.0, 1.2, 3), Mat('#c9b88a', dark=0.45), r=1.4)
    ic.shape(rbox(15, 15.6, 10.6, 12.4, 1.8), Mat('#5a4a58'), r=2.2)
    ic.shape(rbox(6.4, 15.6, 1.8, 12.4, 1.0), Mat('#3e3340'), r=1.4, outline=False)
    ic.shape(rbox(15, 24.0, 10.8, 1.7, 0.4, -6), Mat('#b9bec4'), r=1.0, outline=False)        # tape
    ic.shape(circle(16, 13.4, 5.6), Mat('#e2d24a'), r=2.4)                                     # smiley that has seen better days
    dark = hexc('#2a2020')
    for x, y in ((13, 11), (15, 13), (13, 13), (15, 11), (14, 12), (18, 11), (20, 13), (18, 13), (20, 11), (19, 12)): ic.px(x, y, dark)
    for x, y in ((13, 17), (14, 16), (15, 16), (16, 17), (17, 16), (18, 16), (19, 17)): ic.px(x, y, dark)
    return ic.image()


def gui():
    """A book after some hard years: brown pages, rings of mugs, a burn, tape and a dark cover."""
    w, h = BOOK
    im = open_book()
    a, rnd = np.array(im), random.Random(11)
    rings = [(38, 186, 17), (330, 178, 15), (352, 160, 12)]
    blots = [(rnd.uniform(8, w - 8), rnd.uniform(8, h - 8), rnd.uniform(3, 12)) for _ in range(20)]
    for y in range(h):
        for x in range(w):
            c = tuple(int(v) for v in a[y, x])
            if not c[3]: continue
            edge = min(x, w - 1 - x, y, h - 1 - y)
            if edge < 6:
                g = (c[0] + c[1] + c[2]) // 3
                c = mix((g, g, g, 255), hexc('#4a3a4a'), 0.55)
                if 70 < x < 96 or 282 < x < 302: c = mix(c, hexc('#b4b8bc'), 0.75)               # tape around the edge
            else:
                c = mix(c, hexc('#d8b67c'), 0.22 + 0.25 * max(0, 1 - (edge - 6) / 12))
                for cx, cy, r in rings:
                    d = abs(math.hypot(x - cx, y - cy) - r)
                    if d < 1.4 and (x * 7 + y * 3) % 11 > 1: c = mix(c, hexc('#6a4420'), 0.14 if d < 0.7 else 0.07)
                for cx, cy, r in blots:
                    if math.hypot(x - cx, y - cy) < r: c = shade(c, 0.98)
                burn = math.hypot(x - (w - 8), y - (h - 9))
                if burn < 9: c = mix(c, hexc('#1e120a'), 0.95 if burn < 6 else 0.5)
            a[y, x] = c
    return Image.fromarray(a)


def files(converted):
    """{path below resources: JSON object or bytes}; converted: everything else, with all recipes and items"""
    folder = f'data/{NS}/recipe/'
    data, items = book({p[len(folder):-5]: j for p, j in converted.items() if p.startswith(folder)})
    every = {Path(p).stem for p in converted if p.startswith(f'assets/{NS}/items/')} | {'junkie_handbook'}
    assert every == items, f'items missing in the junkie handbook: {sorted(every - items)}, unknown: {sorted(items - every)}'
    name = 'junkie_handbook'
    return {f'assets/{NS}/{name}.json': data, f'assets/{NS}/textures/item/{name}.png': png(icon()), f'assets/{NS}/textures/gui/{name}.png': png(gui()),
            f'assets/{NS}/items/{name}.json': {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{name}'}},
            f'assets/{NS}/models/item/{name}.json': {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{name}'}}}


if __name__ == '__main__':
    if sys.argv[1:2] != ['preview'] or len(sys.argv) != 3: sys.exit(__doc__)
    sheet = Image.new('RGBA', (1020, 440), (90, 90, 100, 255))
    sheet.alpha_composite(gui().crop((0, 0, 376, 220)).resize((752, 440), Image.NEAREST)); sheet.alpha_composite(icon().resize((256, 256), Image.NEAREST), (760, 20))
    sheet.save(sys.argv[2])
