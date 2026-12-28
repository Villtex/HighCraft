#!/usr/bin/env python3
"""Things that only the Fabric version has: fanny pack, dealer phone, eye drops, the strangers who write, rosin press and rosin.
Icons, item models, recipes and texts.

convert_data.py adds files() to the converted 1.21.1 resources (add: tags are extended) and merges LANG into en_us.json.
Look at the pictures: python3 tools/fabric_items.py preview <file.png>
"""
import io
import json
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import geo_machines
import tex_items_hd
from hd import Icon, Mat, capsule, circle, ellipse, hx, rbox, smooth, stripes, sub
from px import Canvas, hexc
from tex_blocks import box_uv, effect_icon, gui_panel, gui_texture, noisy, slot

NS = 'highcraft'

LANG = {
    'item.highcraft.fanny_pack': 'Fanny Pack',
    'item.highcraft.dealer_phone': 'Dealer Phone',
    'item.highcraft.eye_drops': 'Eye Drops',
    'tooltip.highcraft.fanny_pack': 'Two rows for HighCraft goods. Very fashionable',
    'tooltip.highcraft.dealer_phone': 'Who buys what nearby, and chats with other players',
    'tooltip.highcraft.eye_drops': 'Clears your view for a minute. The high stays',
    'effect.highcraft.clear_eyes': 'Clear Eyes',
    'message.highcraft.eye_drops': "I'm completely sober, officer.",
    'block.highcraft.rosin_press': 'Rosin Press',
    'item.highcraft.rosin': 'Rosin',
    'item.highcraft.rosin_joint': 'Rosin Joint',
    'jei.highcraft.info.addiction': 'Addiction & tolerance: each dose increases tolerance (shorter effects, and up to twice as much until an overdose) and addiction. With high addiction, withdrawal sets in after a while without use. Intoxication above 100 causes an overdose – above 170 is lethal. Detox tea helps.',
    # rosin goes into them as well, 1.21.1 has other texts
    'tooltip.highcraft.pipe': 'Smokes cannabis, tobacco, opium or rosin from your inventory, what is in your other hand first',
    'tooltip.highcraft.glass_pipe': 'Smokes crystal meth or rosin from your inventory, what is in your other hand first (needs a lighter)',
    'message.highcraft.glass_pipe_empty': 'No crystal meth or rosin in your inventory.',
    'jei.highcraft.info.smoking_pipe': 'Automatically smokes cannabis, tobacco, opium or rosin from your inventory, in this order. What you hold in your other hand goes first.',
    'jei.highcraft.info.bong': 'Fill with water, pack with cannabis, tobacco, opium or rosin and take a hit with an empty hand (lighter in inventory). '
                               'The quality of the packed bowl counts.',
    'jei.highcraft.category.rosin_pressing': 'Rosin Press',
    'jei.highcraft.info.rosin_press': 'Squeezes the gold out of dried buds or hashish between two hot plates, on a sheet of rolling paper and without any solvent. '
                                      'Rosin is the strongest thing to smoke that a hemp plant gives; the quality of the buds carries over. It hits harder rolled into a joint, in a wooden or glass pipe, and hardest in a bong.',
    'phone.highcraft.title': 'Dealer Phone',
    'phone.highcraft.tab.market': 'Prices',
    'phone.highcraft.tab.chats': 'Chats',
    'phone.highcraft.tab.add': 'Add',
    'phone.highcraft.no_buyers': 'No signal from any dealer, chemist or grower nearby.',
    'phone.highcraft.sold_out': 'Full',
    'phone.highcraft.no_chats': 'No contacts yet. Tap "Add" to ask someone who is online.',
    'phone.highcraft.nobody': 'Nobody else is online.',
    'phone.highcraft.wants_contact': 'wants your number',
    'phone.highcraft.waiting': 'No answer yet',
    'phone.highcraft.accepted': 'You can write each other now',
    'phone.highcraft.say_hi': 'Say hi!',
    'phone.highcraft.remove': 'Remove contact',
    'phone.highcraft.write': 'Message',
    'phone.highcraft.no_reply': 'Just drop by',
    'phone.highcraft.chat_off': 'Chat is off',
    'phone.highcraft.unread': '%s unread',
    # phone.Stranger, by ordinal
    'phone.highcraft.name.0': 'Unknown Number',
    'phone.highcraft.name.1': 'Junkie Steve',
    'phone.highcraft.name.2': 'Junkie Rita',
    'phone.highcraft.name.3': 'Junkie Tooth',
    'phone.highcraft.name.4': 'Jobless Joe',
    'phone.highcraft.name.5': 'Jobless Berta',
    'phone.highcraft.name.6': 'Jobless Kevin',
    # phone.Deals: the dealer sells ..
    'phone.highcraft.dealer.sell.0': 'fresh delivery: %1$sx %2$s, %3$s emeralds for u. interested?',
    'phone.highcraft.dealer.sell.1': 'psst. %1$sx %2$s, only %3$s emeralds. fell off a minecart',
    'phone.highcraft.dealer.sell.2': 'friend price today: %1$sx %2$s for %3$s emeralds. my friends pay more',
    # .. the others buy
    'phone.highcraft.junkie.0': 'pls bro i need %1$sx %2$s. got %3$s emeralds, dont ask where from',
    'phone.highcraft.junkie.1': 'u the one with the stuff?? %1$sx %2$s, %3$s emeralds, NOW',
    'phone.highcraft.junkie.2': 'last time i swear. %1$sx %2$s for %3$s emeralds',
    'phone.highcraft.jobless.0': 'hi, lost my job at the composter. can i get %1$sx %2$s? i have %3$s emeralds',
    'phone.highcraft.jobless.1': 'got nothing to do until the next raid. %1$sx %2$s for %3$s emeralds?',
    'phone.highcraft.jobless.2': 'job interview tomorrow, need %1$sx %2$s to calm down. %3$s emeralds ok?',
    'phone.highcraft.yes': 'deal. where?',
    'phone.highcraft.no': 'nah',
    'phone.highcraft.call_off': 'cant make it, sorry',
    'phone.highcraft.meet.0': 'ok. %1$s %2$s %3$s. i wait 10 min',
    'phone.highcraft.meet.1': 'meet me at %1$s %2$s %3$s. 10 min. act normal',
    'phone.highcraft.meet.2': '%1$s %2$s %3$s. come alone, i leave in 10 min',
    'phone.highcraft.no_spot': 'no good place near u. ask me again somewhere else',
    'phone.highcraft.missed': 'where were u?? forget it',
    'phone.highcraft.done.0': 'pleasure doing business',
    'phone.highcraft.done.1': 'ur the best. never met u',
    'phone.highcraft.done.2': 'nice. delete this chat',
    'phone.highcraft.button.yes': 'Deal',
    'phone.highcraft.button.no': 'Nah',
    'phone.highcraft.way': '%1$s waits %2$s',
    'message.highcraft.wrong_guy': "I don't know you. Get lost.",
    'command.highcraft.no_text': 'Nobody can write: a dealer phone in the inventory, the overworld and less than two open deals are needed',
    'recipe_book_category.highcraft.machines': 'Machines',
    'recipe_book.highcraft.machine': '%1$s, %2$s s',
    'recipe_book.highcraft.ingredient': '%1$sx %2$s',
    'entity.minecraft.villager.highcraft.junkie': 'Junkie',
    'entity.highcraft.meeting_villager': 'Stranger',
    'phone.highcraft.dealer.0': 'bro u got anything? %1$sx %2$s, i pay %3$s emeralds',
    'phone.highcraft.dealer.1': 'yo. need %1$sx %2$s. %3$s emeralds. come alone',
    'phone.highcraft.dealer.2': 'my cousin asks for %1$sx %2$s. its for a school project. %3$s emeralds',
    'phone.highcraft.dealer.3': '%1$sx %2$s = %3$s emeralds. delete this message',
    'phone.highcraft.dealer.4': 'hey mom i mean bro, %1$sx %2$s for %3$s emeralds?',
    'highcraft.configuration.phone': 'Dealer Phone',
    'highcraft.configuration.phoneMessages': 'Messages between players',
    'highcraft.configuration.dealerMessages': 'Messages from dealers',
    'highcraft.configuration.customerMessages': 'Messages from customers',
}


def fanny_pack():
    ic = Icon()
    pink, teal, dark = Mat('#ff4fa8', shift=0.05), Mat('#35dcb4', shift=0.05), Mat('#3a3346')
    ic.shape(sub(ellipse(16, 13, 14.2, 9.6), ellipse(16, 12.4, 11.6, 7.2)), dark, r=1.8)     # belt
    ic.shape(rbox(4.6, 11.5, 2.4, 3.0, 0.8), Mat('#d8dde6'), r=1.2)                          # buckle
    body = smooth(2.0, ellipse(16, 21, 11.6, 7.4), rbox(16, 17.6, 9.6, 3.0, 2.0))
    ic.shape(body, pink, r=5, spec=0.25)
    ic.shape(smooth(1.5, ellipse(16, 24, 7.4, 3.6), rbox(16, 22.6, 6.4, 1.6, 1.0)), teal, r=2.4)   # small pocket
    for x in range(7, 26): ic.px(x, 17, hx('#ffe14a') if x % 2 else hx('#c79a1e'))           # zip
    ic.shape(capsule(24.5, 17.5, 25.5, 21, 0.8), Mat('#ffe14a'), r=0.8)
    for x in range(11, 22): ic.px(x, 21.6, hx('#1d8f76'))
    return ic


def dealer_phone():
    ic = Icon()
    ic.shape(rbox(16, 16, 8.2, 13.6, 2.6, 12), Mat('#ff3ea5'), r=1.6)
    ic.shape(rbox(16, 16, 7.0, 12.4, 1.8, 12), Mat('#241d38', light=0.6), r=1.4, outline=False)
    ic.shape(rbox(16, 16, 5.8, 10.4, 0.6, 12), Mat('#171226', light=0.3), r=1, outline=False, flat=True)
    neon, pink, pale = hx('#46f0c0'), hx('#ff5db4'), hx('#cfc6ea')
    for y, x0, n, col in ((9, 14, 5, pale), (10, 14, 5, pale), (12, 16, 6, pink), (13, 16, 6, pink), (16, 12, 6, pale), (17, 12, 6, pale), (19, 13, 7, pink), (20, 13, 7, pink)):
        for x in range(x0, x0 + n): ic.px(x, y, col)
    for i in range(3): ic.px(11 + i * 2, 23 + i // 2, neon)
    ic.shape(circle(24.5, 6.5, 3.4), Mat('#e0245e'), r=2)                                    # unread
    for y in range(5, 9): ic.px(24, y, hx('#ffffff'))
    ic.px(23, 6, hx('#ffffff'))
    return ic


def eye_drops():
    ic = Icon()
    white, blue = Mat('#eef4f8', dark=0.5), Mat('#4aa8e0', shift=0.05)
    ic.shape(rbox(18, 9, 2.0, 4.2, 0.8, 30), blue, r=1.6)                                    # nozzle, tilted
    ic.shape(rbox(13.4, 17.6, 5.2, 7.4, 2.2, 30), white, r=3.4, spec=0.3)
    ic.shape(rbox(13.0, 18.2, 4.8, 3.4, 0.4, 30), blue, r=2.4, outline=False)                # label
    ic.shape(ellipse(13.0, 18.3, 3.0, 1.7, 30), Mat('#ffffff', dark=0.2), r=1, outline=False, flat=True)
    ic.shape(circle(13.0, 18.3, 1.2), Mat('#2a6f3c'), r=0.8, outline=False)
    ic.shape(smooth(0.8, circle(24.5, 11.5, 1.9), capsule(24.5, 11, 23.6, 8, 1.0, 0.3)), Mat('#8fdcff', light=0.9), r=1.4, spec=0.5)
    return ic


def rosin():
    """An open glass jar with a honey-coloured heap and a dab tool stuck in it."""
    ic = Icon()
    gold, glass = Mat('#f0a21a', shift=0.08, light=0.7), Mat('#cfe6ee', light=0.7)
    ic.shape(rbox(16, 22, 10.6, 7.2, 3.0), glass, r=3, spec=0.6, alpha=150)
    ic.shape(rbox(16, 23, 9.0, 5.0, 2.4), gold, r=4, spec=0.5, outline=False)
    ic.shape(smooth(2.5, ellipse(15, 15.5, 8.4, 4.2), circle(12, 12.6, 3.0), circle(18.6, 13.4, 2.6)), gold, r=4, spec=0.3, gloss=14, tone=-0.08)
    ic.shape(capsule(19.5, 13.5, 27, 3.5, 1.0, 1.3), Mat('#aab4be'), r=1, spec=0.5)
    ic.glint(12, 12, '#fff6d8', 2); ic.px(18, 13, '#ffe8b0')
    for y in range(18, 27): ic.px(7, y, hx('#ffffff'))
    return ic


def rosin_joint():
    """The joint with three golden rings of rosin around it."""
    ic = tex_items_hd.joint()
    gold = Mat('#f0a21a', shift=0.08, light=0.7)
    for x, y in ((14.0, 18.0), (17.8, 14.2), (21.6, 10.4)):                                  # three rings, the paper shows in between
        ic.shape(capsule(x - 2.2, y - 2.2, x + 2.2, y + 2.2, 1.3), gold, r=1.4, spec=0.6, gloss=12)
    return ic


def clear_eyes():
    return effect_icon([
        "................", "................", "......ssssss....", "....sswwwwwwss..", "...swwwiiiwwwws.", "..swwwiipiiwwwws",
        "..swwwippkiwwwws", "...swwiipiiwwws.", "....sswiiiwwss..", "......ssssss....", "...d............", "...d............", "..ddd...........",
        "..dhd...........", "...d............", "................"],
        {'s': hexc('#6fa8c8'), 'w': hexc('#ffffff'), 'i': hexc('#4aa860'), 'p': hexc('#1a2a1e'), 'k': hexc('#ffffff'), 'd': hexc('#6fd0ff'), 'h': hexc('#e6f8ff')})


def pack_gui():
    """Two rows of slots under a zip."""
    h = 150
    cv = gui_panel(176, h)
    cv.rect(3, 3, 172, 15, hexc('#f06ab0'))
    cv.rect(3, 3, 172, 4, hexc('#ff9ccf'))
    for x in range(3, 173): cv.set(x, 15, hexc('#ffe14a') if x % 2 else hexc('#b8901c'))
    for row in range(2):
        for i in range(9): slot(cv, 8 + i * 18, 18 + row * 18)
    for row in range(3):
        for i in range(9): slot(cv, 8 + i * 18, 67 + row * 18)
    for i in range(9): slot(cv, 8 + i * 18, 125)
    return cv


def junkie():
    """Clothes over the vanilla villager: tangled hair, dark rings under the eyes, torn hoodie with stains."""
    cv = Canvas(64, 64)
    hair, hoodie = '#5a4a32', '#5d6650'
    box_uv(cv, 32, 0, 8, 10, 8, {'top': noisy(hair, 1, 0.3), 'back': noisy(hair, 4, 0.3)})
    for i, x0 in enumerate((32, 48)):                       # sides of the hair, uneven at the bottom
        for x in range(8):
            for y in range(4 + (x * 5 + i * 3) % 4): cv.set(x0 + x, 8 + y, hexc(hair if (x + y) % 3 else '#463922'))
    for x in range(8):                                      # fringe
        for y in range(1 + (x * 3) % 3): cv.set(40 + x, 8 + y, hexc(hair if x % 2 else '#6b5a40'))
    for x in (9, 10, 13, 14):                               # rings and red eyes on the face
        cv.set(x, 13, hexc('#6a4a58')); cv.set(x, 14, hexc('#8a6470'))
    cv.set(9, 12, hexc('#d8a0a0')); cv.set(14, 12, hexc('#d8a0a0')); cv.set(10, 12, hexc('#5a2020')); cv.set(13, 12, hexc('#5a2020'))
    sides = ['top', 'bottom', 'right', 'front', 'left', 'back']
    box_uv(cv, 16, 20, 8, 12, 6, {k: noisy(hoodie, 10 + i, 0.2) for i, k in enumerate(sides)})
    box_uv(cv, 0, 38, 8, 20, 6, {k: noisy(hoodie, 20 + i, 0.2) for i, k in enumerate(sides) if k != 'bottom'})
    for x in range(28):                                     # torn hem
        for y in range(54 + (x * 7) % 5, 64): cv.a[y, x] = 0
    for x, y in ((8, 47), (9, 47), (9, 48), (11, 51), (12, 51), (3, 49), (24, 50), (22, 27), (23, 28)): cv.set(x, y, hexc('#3c4234'))
    for y in range(44, 50): cv.set(8 if y < 47 else 7, y, hexc('#c9c4b0'))       # cord
    for y in range(44, 48): cv.set(11, y, hexc('#c9c4b0'))
    cv.rect(10, 49, 12, 50, hexc('#8a4a3a'))                # patch
    box_uv(cv, 44, 22, 4, 8, 4, {k: noisy(hoodie, 30 + i, 0.2) for i, k in enumerate(sides)})
    box_uv(cv, 40, 38, 8, 4, 4, {k: noisy(hoodie, 40 + i, 0.2) for i, k in enumerate(sides)})
    return cv


def png(picture):
    out = io.BytesIO()
    picture.image().save(out, 'PNG')
    return out.getvalue()


# same as minecraft:block/block
BLOCK_DISPLAY = json.loads((Path(__file__).resolve().parents[1] / 'src/main/resources/assets/highcraft/models/item/press.json').read_text())['display']
ICONS = {'fanny_pack': fanny_pack, 'dealer_phone': dealer_phone, 'eye_drops': eye_drops, 'rosin': rosin, 'rosin_joint': rosin_joint}


def rosin_press():
    """The machine: model of tools/geo_machines.py, screen, recipes, drop and the tags of machine and product."""
    name, out = f'{NS}:rosin_press', {}
    with tempfile.TemporaryDirectory() as folder:
        geo_machines.build_fabric(folder)
        for p in sorted(q for q in Path(folder).rglob('*') if q.is_file()):
            rel = p.relative_to(folder).as_posix()
            out[f'assets/{NS}/' + (rel if rel.startswith('textures/') else 'geckolib/' + rel.replace('geo/', 'models/', 1))] = \
                json.loads(p.read_text(encoding='utf-8')) if p.suffix == '.json' else p.read_bytes()
    particle = {'textures': {'particle': 'minecraft:block/iron_block'}}
    out[f'assets/{NS}/textures/gui/rosin_press.png'] = png(gui_texture('extractor'))         # same slots
    out[f'assets/{NS}/models/block/rosin_press.json'] = particle
    out[f'assets/{NS}/blockstates/rosin_press.json'] = {'variants': {'': {'model': f'{NS}:block/rosin_press'}}}
    out[f'assets/{NS}/models/item/rosin_press.json'] = {**particle, 'display': BLOCK_DISPLAY}
    out[f'assets/{NS}/items/rosin_press.json'] = {'model': {'type': 'minecraft:special', 'base': f'{NS}:item/rosin_press', 'model': {'type': 'geckolib:geckolib'}}}
    out[f'data/{NS}/loot_table/blocks/rosin_press.json'] = {
        'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': name}], 'condition': {'type': 'minecraft:survives_explosion'}}],
        'random_sequence': f'{NS}:blocks/rosin_press'}
    out[f'data/{NS}/recipe/rosin_press.json'] = {
        'type': 'minecraft:crafting_shaped', 'category': 'building', 'pattern': ['ILI', 'CPC', 'SRS'],
        'key': {'I': 'minecraft:iron_ingot', 'L': 'minecraft:lever', 'C': 'minecraft:copper_ingot', 'P': 'minecraft:piston', 'S': 'minecraft:smooth_stone',
                'R': 'minecraft:redstone'}, 'result': {'id': name, 'count': 1}}
    for source, count in (('dried_cannabis_bud', 4), ('hashish', 2)):
        out[f'data/{NS}/recipe/rosin_pressing/rosin_from_{source}.json'] = {
            'type': f'{NS}:rosin_pressing', 'ingredients': [{'ingredient': f'{NS}:{source}', 'count': count}, {'ingredient': f'{NS}:rolling_paper', 'count': 1}],
            'result': {'id': f'{NS}:rosin', 'count': 1}, 'processing_time': 240}
    out[f'data/{NS}/recipe/rosin_joint.json'] = {
        'type': f'{NS}:quality_shapeless', 'category': 'misc', 'ingredients': [f'{NS}:{i}' for i in ('rolling_paper', 'ground_cannabis', 'ground_cannabis', 'rosin')],
        'result': {'id': f'{NS}:rosin_joint', 'count': 1}}
    out[f'data/{NS}/villager_trade/dealer/3/rosin_emerald.json'] = {
        'wants': {'count': 1, 'id': f'{NS}:rosin'}, 'gives': {'count': 5, 'id': 'minecraft:emerald'}, 'max_uses': 10, 'xp': 12, 'reputation_discount': 0.05}
    out[f'data/{NS}/tags/villager_trade/dealer/level_3.json'] = {'values': [f'{NS}:dealer/3/rosin_emerald']}
    out[f'data/{NS}/tags/item/quality_goods.json'] = {'values': [f'{NS}:rosin', f'{NS}:rosin_joint']}
    out['data/minecraft/tags/block/mineable/pickaxe.json'] = {'values': [name]}
    return out


def variants(out):
    """Rosin on models of 1.21.1: in the bowl of the bong (one more part in its blockstate) and on the head of the joint in the hand."""
    amber, name = Canvas(16, 16), f'{NS}:block/rosin'
    noisy('#f0a21a', 5, 0.25)(amber, 0, 0, 16, 16)
    out[f'assets/{NS}/textures/block/rosin.png'] = png(amber)
    out[f'assets/{NS}/textures/item/3d/rosin.png'] = png(amber)
    joint = out[f'assets/{NS}/models/item/3d/joint.json']
    out[f'assets/{NS}/models/item/3d/rosin_joint.json'] = {**joint, 'textures': {**joint['textures'], 'tip': f'{NS}:item/3d/rosin', 'particle': f'{NS}:item/rosin_joint'}}
    out[f'assets/{NS}/items/rosin_joint.json'] = json.loads(json.dumps(out[f'assets/{NS}/items/joint.json']).replace('/joint"', '/rosin_joint"'))
    path = f'assets/{NS}/models/block/bong_load_%s.json'
    out[path % 'rosin'] = {**out[path % 'opium'], 'textures': {'particle': name, 'fill': name}}
    parts = out[f'assets/{NS}/blockstates/bong.json']['multipart']
    parts += [{'when': {**p['when'], 'load': 'rosin'}, 'apply': {**p['apply'], 'model': f'{NS}:block/bong_load_rosin'}} for p in parts if p['when'].get('load') == 'opium']


def add(out, new):
    """Adds new files to the converted ones; the values of a tag that is there already are appended."""
    for path, j in new.items():
        if '/tags/' in path and path in out:
            j = {**out[path], 'values': out[path]['values'] + j['values']}
        assert path not in out or '/tags/' in path, path
        out[path] = j


def files():
    """{path below resources: JSON object or bytes}"""
    skin = f'assets/{NS}/textures/entity/villager/profession/junkie.png'
    out = {skin: png(junkie()), skin + '.mcmeta': b'{"villager": {"hat": "partial"}}\n',
           f'assets/{NS}/textures/mob_effect/clear_eyes.png': png(clear_eyes()), f'assets/{NS}/textures/gui/fanny_pack.png': png(pack_gui())}
    for name, icon in ICONS.items():
        out[f'assets/{NS}/textures/item/{name}.png'] = png(icon())
        out[f'assets/{NS}/items/{name}.json'] = {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{name}'}}
        out[f'assets/{NS}/models/item/{name}.json'] = {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{name}'}}

    out.update(rosin_press())

    def shaped(name, pattern, key):
        out[f'data/{NS}/recipe/{name}.json'] = {'type': 'minecraft:crafting_shaped', 'category': 'equipment', 'pattern': pattern, 'key': key,
                                               'result': {'id': f'{NS}:{name}', 'count': 1}}
    shaped('fanny_pack', ['HDH', 'LIL', ' L '], {'H': f'{NS}:hemp_fiber', 'D': 'minecraft:pink_dye', 'L': 'minecraft:leather', 'I': 'minecraft:iron_ingot'})
    shaped('dealer_phone', ['IAI', 'IGI', 'IRI'], {'I': 'minecraft:iron_ingot', 'A': 'minecraft:amethyst_shard', 'G': 'minecraft:glass_pane', 'R': 'minecraft:redstone'})
    out[f'data/{NS}/recipe/eye_drops.json'] = {'type': 'minecraft:crafting_shapeless', 'category': 'equipment',
                                              'ingredients': ['minecraft:glass_bottle', 'minecraft:cornflower', 'minecraft:snowball', 'minecraft:slime_ball'],
                                              'result': {'id': f'{NS}:eye_drops', 'count': 1}}
    return out


if __name__ == '__main__':
    if sys.argv[1:2] != ['preview'] or len(sys.argv) != 3: sys.exit(__doc__)
    from PIL import Image
    sheet = Image.new('RGBA', (6 * 264, 264 + 320), (139, 139, 139, 255))
    for i, im in enumerate([f().image() for f in ICONS.values()] + [clear_eyes().image()]):
        sheet.alpha_composite(im.convert('RGBA').resize((256, 256), Image.NEAREST), (i * 264 + 4, 4))
    sheet.alpha_composite(pack_gui().image().crop((0, 0, 176, 150)).resize((352, 300), Image.NEAREST), (4, 270))
    sheet.save(sys.argv[2])
