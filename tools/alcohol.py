#!/usr/bin/env python3
"""Beer, red wine, vodka and schnapps (Fabric only): icons, bottles, recipes, drops, wild plants, trades, advancements and texts.

The way of each drink, close to how it is really made:
  beer      steep and sprout wheat (vat) > kiln (furnace) > crush (grinder) > mash with water (kettle) > boil with hops (kettle) > ferment (vat) > mature and bottle (cask)
  wine      crush grapes (grinder) > ferment on the skins (vat) > press > mature and bottle (cask)
  vodka     mash potatoes with malt (kettle) > ferment (vat) > distil > distil again over charcoal > dilute and bottle (crafting)
  schnapps  crush apples (grinder) > ferment (vat) > distil > dilute and bottle (crafting)

convert_data.py adds files() to the converted 1.21.1 resources and merges LANG. Machine models: geo_machines.py, plants: plants3d.py, bottles: bottles.py.
Look at the pictures: python3 tools/alcohol.py preview <file.png>
"""
import io
import json
import math
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import bottles
import tex_blocks
from fabric_items import NS, machine_block, png
from hd import Icon, Mat, capsule, circle, ellipse, grain, hx, inter, leaf, poly, rbox, smooth
from px import hexc
from tex_blocks import effect_icon

LANG = {
    'block.highcraft.hop_crop': 'Hops',
    'block.highcraft.hop_trellis': 'Hop Trellis',
    'block.highcraft.grape_vine': 'Grapevine',
    'block.highcraft.wild_hops': 'Wild Hops',
    'block.highcraft.wild_grapevine': 'Wild Grapevine',
    'block.highcraft.brew_kettle': 'Brew Kettle',
    'block.highcraft.fermentation_vat': 'Fermentation Vat',
    'block.highcraft.pot_still': 'Pot Still',
    'block.highcraft.oak_cask': 'Oak Cask',
    'item.highcraft.hop_rhizome': 'Hop Rhizome',
    'item.highcraft.hops': 'Hop Cones',
    'item.highcraft.vine_cutting': 'Vine Cutting',
    'item.highcraft.grapes': 'Grapes',
    'item.highcraft.yeast': 'Yeast',
    'item.highcraft.green_malt': 'Green Malt',
    'item.highcraft.malt': 'Malt',
    'item.highcraft.crushed_malt': 'Crushed Malt',
    'item.highcraft.sweet_wort': 'Sweet Wort',
    'item.highcraft.hopped_wort': 'Hopped Wort',
    'item.highcraft.young_beer': 'Young Beer',
    'item.highcraft.beer': 'Bayreuther Hell',
    'item.highcraft.crushed_grapes': 'Crushed Grapes',
    'item.highcraft.fermented_grapes': 'Fermented Grapes',
    'item.highcraft.young_wine': 'Young Wine',
    'item.highcraft.wine': 'Red Wine',
    'item.highcraft.potato_mash': 'Potato Mash',
    'item.highcraft.fermented_potato_mash': 'Fermented Potato Mash',
    'item.highcraft.raw_spirit': 'Raw Spirit',
    'item.highcraft.pure_spirit': 'Pure Spirit',
    'item.highcraft.vodka': 'Vodka Gorbatschow',
    'item.highcraft.apple_mash': 'Apple Mash',
    'item.highcraft.fermented_apple_mash': 'Fermented Apple Mash',
    'item.highcraft.fruit_spirit': 'Fruit Spirit',
    'item.highcraft.schnapps': 'Apple Schnapps',
    'tooltip.highcraft.hops': 'Boil them with sweet wort in the brew kettle',
    'tooltip.highcraft.hop_trellis': 'Stack it on hops: they climb up to 8 blocks high',
    'tooltip.highcraft.yeast': 'Turns sugar into alcohol in the fermentation vat',
    'tooltip.highcraft.green_malt': 'Sprouted wheat. Dry it in a furnace',
    'tooltip.highcraft.malt': 'Crush it in the herb grinder',
    'tooltip.highcraft.crushed_malt': 'Mash it with water in the brew kettle',
    'tooltip.highcraft.sweet_wort': 'Boil it with hops in the brew kettle',
    'tooltip.highcraft.hopped_wort': 'Ferment it with yeast in the fermentation vat',
    'tooltip.highcraft.young_beer': 'Let it mature in the oak cask, with bottles',
    'tooltip.highcraft.crushed_grapes': 'Ferment them on their skins, with yeast in the vat',
    'tooltip.highcraft.fermented_grapes': 'Squeeze them out in the hydraulic press',
    'tooltip.highcraft.young_wine': 'Let it mature in the oak cask, with bottles',
    'tooltip.highcraft.potato_mash': 'Ferment it with yeast in the fermentation vat',
    'tooltip.highcraft.fermented_potato_mash': 'Distil it in the pot still',
    'tooltip.highcraft.raw_spirit': 'Full of fusel oils. Distil it again over charcoal',
    'tooltip.highcraft.pure_spirit': 'Far too strong: dilute it with water and bottle it',
    'tooltip.highcraft.apple_mash': 'Ferment it with yeast in the fermentation vat',
    'tooltip.highcraft.fermented_apple_mash': 'Distil it in the pot still',
    'tooltip.highcraft.fruit_spirit': 'Far too strong: dilute it with water and bottle it',
    'drug.highcraft.alcohol': 'Alcohol',
    'effect.highcraft.drunk': 'Drunk',
    'effect.highcraft.hangover': 'Hangover',
    'message.highcraft.hangover': 'Oh, your head. Never again.',
    'message.highcraft.symptom.alcohol': 'Your hands are shaking.',
    'gui.highcraft.vat.0': 'Cold: half speed',
    'gui.highcraft.vat.1': 'Just right: +1 star',
    'gui.highcraft.vat.2': 'Too hot: -1 star',
    'gui.highcraft.cask.0': 'Too bright here',
    'gui.highcraft.cask.1': 'Dark: +1 star',
    'jei.highcraft.category.brewing': 'Brew Kettle',
    'jei.highcraft.category.fermenting': 'Fermentation Vat',
    'jei.highcraft.category.distilling': 'Pot Still',
    'jei.highcraft.category.aging': 'Oak Cask',
    'jei.highcraft.info.hops': 'Climbs up its pole on farmland and grows back after every harvest (right-click). With hop trellises stacked above, it climbs up to 8 blocks high; every block of it bears cones, and you can climb it like a ladder. A trellis on farmland also takes a rhizome. Wild hops grow in forests, taigas and swamps. Growers and the wandering trader sell rhizomes.',
    'jei.highcraft.info.grapes': 'Perennial, grows on farmland and plain soil, fastest where it is warm, slowly in the cold. Right-click picks the grapes. Wild vines grow in sunny forests, savannas and on windswept hills. '
                                 'Growers and the wandering trader sell cuttings.',
    'jei.highcraft.info.fermentation_vat': 'Works by itself, without fuel. Yeast wants it neither cold nor hot: in the right climate the drink gets a star more, in the cold (snowy biomes, ice next to the vat) it takes twice as long, '
                                           'in the heat (deserts, savannas, the Nether, magma or a lit campfire next to it) it loses one. Ice cools a vat in the desert, a campfire warms one in the snow.',
    'jei.highcraft.info.oak_cask': 'Young beer and wine mature here by themselves and are drawn off into bottles. In a dark place, like a cellar (light level 7 or less), they get a star more.',
    'jei.highcraft.info.pot_still': 'Alcohol boils before water does: what comes over first is the spirit. Potato spirit has to run twice, the second time over charcoal. Then dilute it with water.',
    'jei.highcraft.info.brew_kettle': 'Mashing: warm water and malt turn starch into sugar. Then the wort is boiled with hops. The empty bucket ends up in the second slot on the right.',
    'jei.highcraft.info.alcohol': 'Every drink makes you more drunk: you see double, sway and hit a little harder, but work more slowly. Whoever was really drunk wakes up with a hangover; detox tea helps, milk does not. '
                                  'Too much is alcohol poisoning.',
    'advancements.highcraft.cheers.title': 'Cheers!',
    'advancements.highcraft.cheers.description': 'Drink something you have not found in a cauldron: beer, wine, vodka or schnapps',
    'advancements.highcraft.full_bar.title': 'Full Bar',
    'advancements.highcraft.full_bar.description': 'Own beer, red wine, vodka and apple schnapps',
}


# =====================================================================
# Icons (32x32)
# =====================================================================
def carboy(color, foam=None, bits=None, cork='#b98a58'):
    """Big round bottle for what is still on its way."""
    ic, glass = Icon(), Mat('#cfe6ee', dark=0.45, light=0.9)
    body = smooth(3.0, ellipse(16, 20, 11.4, 10.0), rbox(16, 7.6, 2.8, 4.4, 0.6))
    ic.shape(body, glass, r=3.0, alpha=140, out_alpha=255, amb=0.45)
    inside = lambda x, y: body(x, y) + 1.3
    ic.shape(inter(inside, lambda x, y: 14.2 - y), Mat(color, shift=0.06, light=0.55), r=4.5, alpha=238, outline=False, spec=0.25)
    if foam: ic.shape(inter(inside, lambda x, y: abs(y - 14.0) - 1.6), Mat(foam, dark=0.35), r=1.2, outline=False, tex=grain(5), tex_amt=0.3)
    for x, y in bits or (): ic.shape(ellipse(x, y, 1.5, 1.0, 30), Mat('#86a83c'), r=0.8, outline=False)
    ic.shape(rbox(16, 3.4, 3.3, 1.8, 0.6), Mat(cork), r=1.2)
    ic.line(8.6, 17, 7.6, 21, (255, 255, 255, 210)); ic.line(10.4, 13.6, 9, 16, (255, 255, 255, 170))
    return ic


def tub(color, light, seed, bubbles=False, chunks='#ffffff'):
    """Wooden tub with a mash in it."""
    ic, wood, iron = Icon(), Mat('#8f5f34', dark=0.6), Mat('#5a6169')
    ic.shape(poly([(4, 13), (28, 13), (25.4, 28), (6.6, 28)]), wood, r=2.4)
    for x in (9, 13.2, 17.4, 21.6): ic.line(x, 14, x + (16 - x) * 0.12, 27.5, wood[1])
    for y, w in ((17.5, 11.3), (24.5, 10.0)): ic.shape(rbox(16, y, w, 0.9, 0.3), iron, r=0.8, outline=False)
    ic.shape(ellipse(16, 13, 12.4, 4.6), wood, r=1.4, tone=0.1)
    ic.shape(ellipse(16, 13, 10.8, 3.5), Mat(color, light=0.5), r=1.6, outline=False, tex=grain(seed), tex_amt=0.5)
    rnd = random.Random(seed)
    for _ in range(9):
        a, d = rnd.uniform(0, 6.3), rnd.uniform(0.2, 0.85)
        ic.px(16 + math.cos(a) * d * 10, 13 + math.sin(a) * d * 3, hx(rnd.choice((light, chunks))))
    if bubbles:
        for x, y, r in ((10, 11.6, 1.7), (16.5, 10.2, 2.2), (22, 12, 1.6), (13.4, 13.8, 1.3), (19, 14, 1.2)):
            ic.shape(circle(x, y, r), Mat(light, light=0.8), r=1.4, spec=0.5, outline=False)
        for x, y in ((12, 6), (18, 4.6), (22, 7.4)): ic.shape(circle(x, y, 1.0), Mat(light, light=0.8), r=1, spec=0.4)
    return ic


def flask(color, label):
    """Small square bottle, straight from the still."""
    ic, glass = Icon(), Mat('#d8ecf4', dark=0.45, light=0.95)
    body = smooth(1.6, rbox(16, 19.5, 8.4, 9.4, 2.4), rbox(16, 7.6, 2.6, 4.0, 0.5))
    ic.shape(body, glass, r=2.6, alpha=140, out_alpha=255, amb=0.45)
    ic.shape(inter(lambda x, y: body(x, y) + 1.3, lambda x, y: 12.6 - y), Mat(color, light=0.8, dark=0.4), r=3, alpha=225, outline=False, spec=0.4)
    ic.shape(rbox(16, 20.6, 6.4, 4.0, 0.4), Mat('#efe3c4'), r=1, outline=False)
    for i, row in enumerate(label):
        for j, c in enumerate(row):
            if c == '#': ic.px(16 - len(row) / 2 + j, 18.4 + i, hx('#6a3a2a'))
    ic.shape(rbox(16, 3.2, 3.0, 1.8, 0.5), Mat('#b98a58'), r=1.2)
    ic.line(9.6, 13.6, 9.6, 26, (255, 255, 255, 190))
    return ic


def grains(color, seed, sprout=None, loose=0):
    """A heap of corn; sprouted, roasted or crushed."""
    ic, rnd = Icon(), random.Random(seed)
    spots = [(x, y) for y in range(27, 9, -3) for x in range(3, 30, 4) if abs(x - 16) < (y - 6) * 0.62 + 1]
    if loose:
        ic.shape(smooth(3, ellipse(16, 25, 12.6, 4.4), ellipse(16, 20, 8.4, 5.2), ellipse(16, 15.6, 4, 3.4)), Mat(color), r=5, tex=grain(seed), tex_amt=0.55)
        for _ in range(26):
            x, y = rnd.uniform(5, 27), rnd.uniform(13, 28)
            if ic.get(min(31, x), y)[3]: ic.shape(ellipse(x, y, 1.3, 0.8, rnd.uniform(0, 180)), Mat(rnd.choice(('#f2e2b4', color, '#a5712f'))), r=0.8, outline=False)
        return ic
    for x, y in reversed(spots):
        x, y, a = x + rnd.uniform(-0.7, 0.7), y + rnd.uniform(-0.6, 0.6), rnd.uniform(-60, 60)
        ic.shape(ellipse(x, y, 2.7, 1.7, a), Mat(color, dark=0.55), r=1.8, spec=0.25, tone=rnd.uniform(-0.08, 0.08))
        t = math.radians(a)
        ic.line(x - 1.6 * math.cos(t), y - 1.6 * math.sin(t), x + 1.6 * math.cos(t), y + 1.6 * math.sin(t), Mat(color)[1])
        if sprout and rnd.random() < 0.6:
            ex = x + rnd.uniform(-1.6, 1.6)
            ic.line(x, y - 1, ex, y - 4.5, hx(sprout)); ic.px(ex, y - 5, hx('#d8f0a0'))
    return ic


def hops():
    ic = Icon()
    cone = Mat('#9cc658', dark=0.6, light=0.6, shift=0.06)
    ic.shape(capsule(16, 2, 15, 9, 0.9), Mat('#5a8a3c'), r=1)
    ic.shape(leaf(17, 9, 62, 13, 9, serr=0.8, teeth=5), Mat('#3d7530', shift=0.06), r=2.5)
    for cx, cy, s in ((21.4, 21, 0.86), (11.4, 18.6, 1.12)):
        ic.shape(smooth(1.5, ellipse(cx, cy, 5.4 * s, 6.6 * s), ellipse(cx, cy + 5.5 * s, 2.6 * s, 3.4 * s)), cone, r=5)
        for row in range(5):                                      # scales
            y = cy - 5 * s + row * 2.7 * s
            w = 5.0 * s * math.sqrt(max(0.1, 1 - ((y - cy) / (8.4 * s)) ** 2))
            for i in range(4):
                x = cx - w + (i + (0.5 if row % 2 else 0)) * w * 2 / 3.6
                if x > cx + w: continue
                ic.line(x - 1, y + 0.4, x, y + 1.5, cone[1]); ic.line(x, y + 1.5, x + 1, y + 0.4, cone[1])
                ic.px(x, y, cone[6])
    return ic


def grapes():
    ic = Icon()
    berry = Mat('#5f3180', dark=0.62, light=0.55, shift=0.05)
    ic.shape(capsule(17, 2, 16, 8, 0.9), Mat('#80634a'), r=1)
    ic.shape(leaf(17, 7.5, 72, 12, 11, serr=1.0, teeth=4), Mat('#467c2a', shift=0.06), r=2.5)
    for y, xs in ((27.4, (15.4,)), (23.4, (13, 18)), (19.2, (10.4, 15.6, 20.6)), (15, (8.4, 13.2, 18.2, 23)), (11.2, (11, 15.8, 20.4))):
        for x in xs:
            ic.shape(circle(x, y, 2.9), berry, r=2.8, spec=0.45, gloss=14)
            ic.px(x - 1.3, y - 1.3, hx('#cdb4e0'))
    return ic


def hop_rhizome():
    ic = Icon()
    root = Mat('#9a6b42', dark=0.6)
    ic.shape(smooth(2, capsule(4, 23, 15, 20, 2.0, 2.9), capsule(15, 20, 28, 24, 2.9, 1.6)), root, r=2.6, tex=grain(4), tex_amt=0.3)
    for a, b in (((8, 24), (6, 29)), ((13, 23), (12.4, 29.4)), ((19, 23.6), (20.4, 29)), ((24, 25), (26.4, 29))): ic.line(*a, *b, root[1])
    for x, y0, y1 in ((11, 19, 9), (16.5, 18, 4.5), (22, 20, 11)):
        ic.shape(capsule(x, y0, x + 0.6, y1, 1.0, 0.8), Mat('#a65a72'), r=1)
        ic.shape(leaf(x + 0.6, y1 + 1.6, 60, 5.6, 3.6), Mat('#52913c'), r=1.4); ic.shape(leaf(x + 0.6, y1 + 1.6, 128, 5.2, 3.4), Mat('#6dae4d'), r=1.4)
    return ic


def vine_cutting():
    ic = Icon()
    wood = Mat('#6e533b', dark=0.6)
    ic.shape(smooth(1, capsule(6, 29, 14, 17, 1.8, 1.7), capsule(14, 17, 24, 5, 1.7, 1.2)), wood, r=1.8, tex=grain(9), tex_amt=0.3)
    for x, y in ((9.4, 24), (14.2, 17), (19.4, 10.6)): ic.shape(circle(x, y, 2.1), wood, r=1.8, tone=0.08)
    ic.shape(leaf(19.6, 10.4, 172, 11, 9.5, serr=1.0, teeth=4), Mat('#5d9838', shift=0.06), r=2.4)
    ic.shape(leaf(14.4, 17, 350, 11.5, 9.5, serr=1.0, teeth=4), Mat('#467c2a', shift=0.06), r=2.4)
    ic.line(9, 23, 6, 21, hx('#8ab85c')); ic.line(6, 21, 5.4, 18.6, hx('#8ab85c')); ic.px(6.6, 17.8, hx('#8ab85c'))
    return ic


def yeast():
    ic, cream = Icon(), Mat('#d9c49a', dark=0.5)
    ic.shape(poly([(5, 12), (20, 8), (28, 13), (28, 22), (13, 28), (5, 21)]), cream, r=2, tex=grain(6), tex_amt=0.35)
    ic.shape(poly([(5, 12), (20, 8), (28, 13), (13, 18)]), cream, r=1.2, tone=0.16, outline=False, tex=grain(8), tex_amt=0.25)
    ic.shape(poly([(13, 18), (28, 13), (28, 22), (13, 28)]), Mat('#c9382f'), r=1, outline=False)            # paper of the cube
    ic.shape(poly([(15.5, 19.6), (25.5, 16.2), (25.5, 20.4), (15.5, 24)]), Mat('#f3e7c8'), r=0.8, outline=False, flat=True)
    for x, y in ((17, 21.4), (19, 20.8), (21, 20), (23, 19.4)): ic.px(x, y, hx('#8a2a20'))
    for x, y, r in ((7, 26.6, 1.5), (10.4, 29, 1.1), (3.6, 24.4, 0.9)): ic.shape(circle(x, y, r), cream, r=1.2)
    return ic


ICONS = {
    'hop_rhizome': hop_rhizome, 'hops': hops, 'vine_cutting': vine_cutting, 'grapes': grapes, 'yeast': yeast,
    'green_malt': lambda: grains('#c9b45e', 3, sprout='#8fc04a'), 'malt': lambda: grains('#b9793a', 4), 'crushed_malt': lambda: grains('#cfa467', 5, loose=1),
    'sweet_wort': lambda: carboy('#a8662a'), 'hopped_wort': lambda: carboy('#b87a28', bits=((11, 17), (19, 16), (22, 22), (14, 24), (9, 22))),
    'young_beer': lambda: carboy('#d9a02c', foam='#f6ecd0'), 'beer': lambda: bottles.icon('beer'),
    'crushed_grapes': lambda: tub('#7a3a8a', '#b07ac0', 11, chunks='#3a1a4a'), 'fermented_grapes': lambda: tub('#7c1f3c', '#d888a4', 12, bubbles=True, chunks='#3a1020'),
    'young_wine': lambda: carboy('#7a1630', foam='#c0607c'), 'wine': lambda: bottles.icon('wine'),
    'potato_mash': lambda: tub('#dcc684', '#f4e8bc', 13, chunks='#a98a4a'), 'fermented_potato_mash': lambda: tub('#cdb888', '#fbf3d8', 14, bubbles=True, chunks='#a98a4a'),
    'raw_spirit': lambda: flask('#cfd2b0', ('#.#', '.#.', '#.#')), 'pure_spirit': lambda: flask('#d6f0fa', ('#.#.#', '##.##', '#.#.#')), 'vodka': lambda: bottles.icon('vodka'),
    'apple_mash': lambda: tub('#d2a04a', '#f2d894', 15, chunks='#c23a30'), 'fermented_apple_mash': lambda: tub('#b98538', '#f4e0ac', 16, bubbles=True, chunks='#9c2c26'),
    'fruit_spirit': lambda: flask('#f2dca0', ('.#.', '###', '###')), 'schnapps': lambda: bottles.icon('schnapps'),
}


def drunk():
    """A foaming mug."""
    return effect_icon([
        "................", "....ww.ww.......", "...wwwwwwww.....", "..wwwWwwwWww....", "..wwwwwwwwwwhh..", "..byyyyyyyybh.h.", "..bYyyyyyyybh.h.", "..bYyyoyyyybh.h.",
        "..bYyyyyyyybh.h.", "..bYyyyyoyybh.h.", "..bYyyyyyyybhh..", "..bYyoyyyyyb....", "..bYyyyyyyyb....", "..bbbbbbbbbb....", "................", "................"],
        {'w': hexc('#fff6e0'), 'W': hexc('#e8d8b0'), 'b': hexc('#cfe0e8'), 'h': hexc('#cfe0e8'), 'y': hexc('#e8a428'), 'Y': hexc('#ffd060'), 'o': hexc('#fff0b0')})


def hangover():
    """A green face with a cold pack."""
    return effect_icon([
        "................", ".....bbbbbb.....", "....bBBbbbbb....", "...ffffffffff...", "..fFFffffffff...", "..fFfkffffkff...", "..fffkkffkkfff..", "..ffkkffffkkff..",
        "..ffffffffffff..", "..fffffffffsff..", "...ffffkkkkff...", "...fffkffffk....", "....ffffffff....", "......ffff......", "................", "................"],
        {'b': hexc('#5aa0d8'), 'B': hexc('#b8dcf4'), 'f': hexc('#9ab87a'), 'F': hexc('#c4dca0'), 'k': hexc('#2f3a24'), 's': hexc('#8fd0f0')})


# =====================================================================
# Data
# =====================================================================
SEEDS = {'hop_crop': ('hop_rhizome', 'hops', (2, 4)), 'grape_vine': ('vine_cutting', 'grapes', (3, 5))}
# biomes, one patch in .. chunks, tries
WILD = {'wild_hops': ('hop_rhizome', 'hops', ['minecraft:forest', 'minecraft:birch_forest', 'minecraft:old_growth_birch_forest', 'minecraft:dark_forest', 'minecraft:taiga', 'minecraft:swamp'], 18),
        'wild_grapevine': ('vine_cutting', 'grapes', ['minecraft:flower_forest', 'minecraft:sunflower_plains', 'minecraft:savanna', 'minecraft:savanna_plateau', 'minecraft:windswept_hills', 'minecraft:sparse_jungle'], 14)}
PASSIVE = {'inputs': [(38, 35), (62, 35)], 'fuel': None, 'arrow': (82, 34), 'flame': None, 'passive': True}
tex_blocks.MACHINE_LAYOUT.update({      # same numbers as in MachineType
    'brew_kettle': {**tex_blocks.MACHINE_LAYOUT['lab_station'], 'outputs': [(124, 26), (124, 44)]},
    'fermentation_vat': {**PASSIVE, 'outputs': [(116, 26), (116, 44)]}, 'oak_cask': {**PASSIVE, 'outputs': [(116, 35)]}})

QUALITY_GOODS = ['hops', 'grapes', 'beer', 'wine', 'vodka', 'schnapps']
DRINKS = ('beer', 'wine', 'vodka', 'schnapps')
WATER = {'fabric:type': 'fabric:components', 'base': 'minecraft:potion', 'components': {'minecraft:potion_contents': {'potion': 'minecraft:water'}}}


def renamed(j, names):
    text = json.dumps(j)
    for old, new in names: text = text.replace(old, new)
    return json.loads(text)


def recipes():
    out = {}

    def machine(kind, name, time, count, *ingredients):
        full = lambda i: i if ':' in i else f'{NS}:{i}'
        out[f'data/{NS}/recipe/{kind}/{name}.json'] = {'type': f'{NS}:{kind}', 'processing_time': time, 'result': {'id': f'{NS}:{name}', 'count': count},
                                                      'ingredients': [{'ingredient': full(i), 'count': n} for i, n in ingredients]}
    water, bottle_ = ('minecraft:water_bucket', 1), 'minecraft:glass_bottle'
    # beer
    machine('fermenting', 'green_malt', 600, 4, ('minecraft:wheat', 4), water)
    out[f'data/{NS}/recipe/malt.json'] = {'type': 'minecraft:smelting', 'category': 'misc', 'cookingtime': 200, 'experience': 0.1, 'ingredient': f'{NS}:green_malt', 'result': {'id': f'{NS}:malt'}}
    machine('grinding', 'crushed_malt', 120, 1, ('malt', 1))
    machine('brewing', 'sweet_wort', 400, 1, ('crushed_malt', 3), water)
    machine('brewing', 'hopped_wort', 400, 1, ('sweet_wort', 1), ('hops', 2))
    machine('fermenting', 'young_beer', 2400, 1, ('hopped_wort', 1), ('yeast', 1))
    machine('aging', 'beer', 2400, 4, ('young_beer', 1), (bottle_, 4))
    # wine
    machine('grinding', 'crushed_grapes', 160, 1, ('grapes', 6))
    machine('fermenting', 'fermented_grapes', 2400, 1, ('crushed_grapes', 1), ('yeast', 1))
    machine('pressing', 'young_wine', 200, 1, ('fermented_grapes', 1))
    machine('aging', 'wine', 4800, 3, ('young_wine', 1), (bottle_, 3))
    # vodka
    machine('brewing', 'potato_mash', 400, 1, ('minecraft:potato', 5), ('crushed_malt', 1), water)
    machine('fermenting', 'fermented_potato_mash', 2400, 1, ('potato_mash', 1), ('yeast', 1))
    machine('distilling', 'raw_spirit', 400, 1, ('fermented_potato_mash', 1))
    machine('distilling', 'pure_spirit', 400, 1, ('raw_spirit', 1), ('minecraft:charcoal', 1))
    # schnapps
    machine('grinding', 'apple_mash', 160, 1, ('minecraft:apple', 5))
    machine('fermenting', 'fermented_apple_mash', 2400, 1, ('apple_mash', 1), ('yeast', 1))
    machine('distilling', 'fruit_spirit', 400, 1, ('fermented_apple_mash', 1))
    for spirit, drink in (('pure_spirit', 'vodka'), ('fruit_spirit', 'schnapps')):
        out[f'data/{NS}/recipe/{drink}.json'] = {'type': f'{NS}:quality_shapeless', 'category': 'misc', 'ingredients': [f'{NS}:{spirit}', 'minecraft:water_bucket'] + [bottle_] * 3,
                                                 'result': {'id': f'{NS}:{drink}', 'count': 3}}
    out[f'data/{NS}/recipe/yeast.json'] = {'type': 'minecraft:crafting_shapeless', 'category': 'misc', 'ingredients': ['minecraft:wheat', 'minecraft:sugar', WATER], 'result': {'id': f'{NS}:yeast', 'count': 4}}
    for plant, (seed, fruit, _) in SEEDS.items():
        o = lambda item, count, chance: {'item': {'id': f'{NS}:{item}', 'count': count}, 'chance': chance}
        out[f'data/{NS}/recipe/growing/{fruit}.json'] = {
            'type': f'{NS}:growing', 'seed': f'{NS}:{seed}', 'outputs': [o(fruit, 4 if fruit == 'hops' else 5, 1.0), o(seed, 1, 1.0), o(seed, 1, 0.3)], 'display_block': f'{NS}:{plant}',
            'growth_time': 3000, 'water': 300}
    return out


def trades():
    out = {}

    def trade(who, name, wants, gives, uses, xp, level=None):
        folder = f'{who}/{level}' if level else who
        stack = lambda s: {'count': s[0], 'id': s[1] if ':' in s[1] else f'{NS}:{s[1]}'}
        out[f'data/{NS}/villager_trade/{folder}/{name}.json'] = {'wants': stack(wants), 'gives': stack(gives), 'max_uses': uses, 'xp': xp, 'reputation_discount': 0.05}
        tag = f'data/{NS}/tags/villager_trade/{who}/level_{level}.json' if level else 'data/minecraft/tags/villager_trade/wandering_trader/common.json'
        out.setdefault(tag, {'values': []})['values'].append(f'{NS}:{folder}/{name}')
    money = lambda n: (n, 'minecraft:emerald')
    trade('grower', 'emerald_hop_rhizome', money(1), (2, 'hop_rhizome'), 12, 5, 2)
    trade('grower', 'emerald_vine_cutting', money(2), (2, 'vine_cutting'), 12, 10, 3)
    trade('grower', 'grapes_emerald', (12, 'grapes'), money(2), 12, 15, 4)
    trade('dealer', 'beer_emerald', (4, 'beer'), money(2), 16, 3, 1)
    trade('dealer', 'wine_emerald', (2, 'wine'), money(4), 12, 8, 2)
    trade('dealer', 'schnapps_emerald', (1, 'schnapps'), money(3), 10, 12, 3)
    trade('dealer', 'vodka_emerald', (1, 'vodka'), money(4), 10, 18, 4)
    trade('wandering_trader', 'emerald_hop_rhizome', money(2), (2, 'hop_rhizome'), 4, 1)
    trade('wandering_trader', 'emerald_vine_cutting', money(3), (2, 'vine_cutting'), 4, 1)
    return out


def advancements():
    def adv(name, icon, parent, frame, criteria, **more):
        return {'display': {'icon': {'id': f'{NS}:{icon}'}, 'title': {'translate': f'advancements.{NS}.{name}.title'}, 'description': {'translate': f'advancements.{NS}.{name}.description'},
                            'frame': frame, 'show_toast': True, 'announce_to_chat': True, 'hidden': False}, 'criteria': criteria, 'parent': f'{NS}:{parent}', **more}
    folder = f'data/{NS}/advancement/'
    return {folder + 'cheers.json': adv('cheers', 'beer', 'root', 'task', {d: {'trigger': 'minecraft:consume_item', 'conditions': {'item': {'items': f'{NS}:{d}'}}} for d in DRINKS}, requirements=[list(DRINKS)]),
            folder + 'full_bar.json': adv('full_bar', 'wine', 'cheers', 'goal', {d: {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'items': f'{NS}:{d}'}]}} for d in DRINKS})}


def files(converted):
    """{path below resources: JSON object or bytes}; converted: the files so far, the drops and the worldgen of the older plants are the pattern for the new ones"""
    a, d = f'assets/{NS}', f'data/{NS}'
    out = {**recipes(), **trades(), **advancements()}
    iron, copper, planks = 'minecraft:iron_ingot', 'minecraft:copper_ingot', 'minecraft:oak_planks'
    out.update(machine_block('brew_kettle', 'brew_kettle', ['C C', 'C C', 'IFI'], {'C': copper, 'I': iron, 'F': 'minecraft:furnace'}))
    out.update(machine_block('fermentation_vat', 'fermentation_vat', ['IGI', 'I I', 'ICI'], {'I': iron, 'G': 'minecraft:glass', 'C': copper}))
    out.update(machine_block('pot_still', 'extractor', ['CC ', 'CCB', 'FIB'], {'C': copper, 'B': 'minecraft:glass_bottle', 'I': iron, 'F': 'minecraft:furnace'}))
    out.update(machine_block('oak_cask', 'oak_cask', ['PNP', 'PBP', 'PNP'], {'P': planks, 'N': 'minecraft:iron_nugget', 'B': 'minecraft:barrel'}))
    out[f'{a}/models/block/oak_cask.json'] = {'textures': {'particle': 'minecraft:block/oak_planks'}}
    out[f'{a}/models/block/brew_kettle.json'] = out[f'{a}/models/block/pot_still.json'] = {'textures': {'particle': 'minecraft:block/copper_block'}}

    for name, icon in ICONS.items():
        out[f'{a}/textures/item/{name}.png'] = png(icon())
        out[f'{a}/items/{name}.json'] = {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{name}'}}
        out[f'{a}/models/item/{name}.json'] = {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{name}'}}
    for name in DRINKS:                                           # icon in the inventory, model everywhere else
        for texture, im in bottles.textures(name).items():
            b = io.BytesIO(); im.save(b, 'PNG')
            out[f'{a}/textures/item/3d/{texture}.png'] = b.getvalue()
        out[f'{a}/models/item/3d/{name}.json'] = bottles.model(name)
        flat = {'type': 'minecraft:model', 'model': f'{NS}:item/{name}'}
        out[f'{a}/items/{name}.json'] = {'model': {'type': 'minecraft:select', 'property': 'minecraft:display_context', 'cases': [{'when': ['gui'], 'model': flat}],
                                                   'fallback': {'type': 'minecraft:model', 'model': f'{NS}:item/3d/{name}'}}}
    out[f'{a}/textures/mob_effect/drunk.png'], out[f'{a}/textures/mob_effect/hangover.png'] = png(drunk()), png(hangover())

    for block, (seed, fruit, (low, high)) in SEEDS.items():
        table = renamed(converted[f'{d}/loot_table/blocks/tobacco_crop.json'], (('tobacco_crop', block), ('tobacco_seeds', seed), ('tobacco_leaf', fruit)))
        table['pools'][1]['entries'][0]['modifier'][0]['count'].update(min=low, max=high)
        if block == 'hop_crop':                                   # only the foot has a root, further up it is the trellis that drops
            foot = {'type': 'minecraft:match_block', 'blocks': f'{NS}:{block}', 'state': {'climbing': 'false'}}
            table['pools'][0]['condition'] = foot
            table['pools'][2]['condition']['state']['climbing'] = 'false'
            table['pools'].append({'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'{NS}:hop_trellis'}], 'condition': {**foot, 'state': {'climbing': 'true'}}})
        out[f'{d}/loot_table/blocks/{block}.json'] = table
    for name, (seed, fruit, biomes, rarity) in WILD.items():
        swap = (('spawns_wild_poppy', f'spawns_{name}'), ('wild_poppy', name), ('poppy_seeds', seed), ('poppy_pod', fruit))
        for path in (f'{d}/loot_table/blocks/wild_poppy.json', f'{d}/worldgen/feature/wild_poppy_patch.json', f'{d}/worldgen/placed_feature/wild_poppy_patch.json', f'{d}/fabric/biome_modifier/wild_poppy.json'):
            out[path.replace('wild_poppy', name)] = renamed(converted[path], swap)
        placed = out[f'{d}/worldgen/placed_feature/{name}_patch.json']['placement']
        next(p for p in placed if p['type'] == 'minecraft:rarity_filter')['chance'] = rarity
        next(p for p in placed if p['type'] == 'minecraft:count')['count'] = 14          # they are bigger than poppies
        out[f'{d}/tags/worldgen/biome/spawns_{name}.json'] = {'values': biomes}
        plant = {'wild_hops': 'hop_leaf', 'wild_grapevine': 'vine_leaf'}[name]
        out[f'{a}/items/{name}.json'] = {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{name}'}}
        out[f'{a}/models/item/{name}.json'] = {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:block/{plant}'}}

    # the trellis; model and states: plants3d.py
    out[f'{d}/recipe/hop_trellis.json'] = {'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': ['STS', ' S ', 'STS'], 'key': {'S': 'minecraft:stick', 'T': 'minecraft:string'},
                                          'result': {'id': f'{NS}:hop_trellis', 'count': 4}}
    out[f'{d}/loot_table/blocks/hop_trellis.json'] = renamed(out[f'{d}/loot_table/blocks/oak_cask.json'], (('oak_cask', 'hop_trellis'),))
    out[f'{a}/items/hop_trellis.json'] = {'model': {'type': 'minecraft:model', 'model': f'{NS}:block/hop_trellis'}}

    crops, wild, ids = list(SEEDS), list(WILD), lambda *names: {'values': [f'{NS}:{n}' for n in names]}
    tags = 'data/minecraft/tags/block'
    out.update({f'{tags}/mineable/pickaxe.json': ids('brew_kettle', 'fermentation_vat', 'pot_still'), f'{tags}/mineable/axe.json': ids('oak_cask', 'hop_trellis'), f'{tags}/climbable.json': ids('hop_trellis', 'hop_crop'),
                f'{tags}/sword_efficient.json': ids(*crops, *wild), f'{tags}/replaceable_by_trees.json': ids(*wild),
                **{f'{tags}/{t}.json': ids(*crops) for t in ('crops', 'bee_growables', 'maintains_farmland')},
                'data/c/tags/item/seeds.json': ids('hop_rhizome', 'vine_cutting'), 'data/c/tags/item/crops.json': ids('hops', 'grapes'), f'{d}/tags/item/quality_goods.json': ids(*QUALITY_GOODS)})
    return out


def preview(path):
    from PIL import Image
    sheet = Image.new('RGBA', (9 * 136, 3 * 136), (139, 139, 139, 255))
    for i, im in enumerate([f().image() for f in ICONS.values()] + [drunk().image(), hangover().image()]):
        sheet.alpha_composite(im.convert('RGBA').resize((128, 128), Image.NEAREST), (i % 9 * 136 + 4, i // 9 * 136 + 4))
    sheet.save(path)


if __name__ == '__main__':
    if sys.argv[1:2] != ['preview'] or len(sys.argv) != 3: sys.exit(__doc__)
    preview(sys.argv[2])
