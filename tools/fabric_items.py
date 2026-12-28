#!/usr/bin/env python3
"""Things that only the Fabric version has: fanny pack, dealer phone, eye drops, the strangers who write. Icons, item models, recipes and texts.

convert_data.py adds files() to the converted 1.21.1 resources and merges LANG into en_us.json.
Look at the pictures: python3 tools/fabric_items.py preview <file.png>
"""
import io
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from hd import Icon, Mat, capsule, circle, ellipse, hx, rbox, smooth, stripes, sub
from px import Canvas, hexc
from tex_blocks import box_uv, effect_icon, gui_panel, noisy, slot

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
    # addiction (drug.Withdrawal, client.CravingHud, DrugReportScreen); some replace texts of 1.21.1, where it works differently
    'message.highcraft.craving': 'You could really use some %s now…',
    'message.highcraft.withdrawal_rising': '%s withdrawal sets in. It gets worse before it gets better.',
    'message.highcraft.withdrawal_worst': 'This is the worst of it. Hold on.',
    'message.highcraft.withdrawal_fading': 'The worst is behind you.',
    'message.highcraft.withdrawal_over': 'You got through the %s withdrawal. Stay clean!',
    'message.highcraft.symptom.cannabis': 'You are sweating and restless.',
    'message.highcraft.symptom.nicotine': 'You are on edge, everything annoys you.',
    'message.highcraft.symptom.cocaine': 'So tired. Every step is heavy.',
    'message.highcraft.symptom.meth': 'Something moved in the corner of your eye…',
    'message.highcraft.symptom.opiates': 'Cramps and cold shivers.',
    'message.highcraft.symptom.mdma': 'Nothing is any fun.',
    'message.highcraft.sleepless': 'You toss and turn. No sleep during a withdrawal this bad.',
    'message.highcraft.detox': 'Your head feels clearer. The next minutes will be easier.',
    'tooltip.highcraft.drug_test': 'Report on intoxication, addictions and withdrawals',
    'tooltip.highcraft.detox_tea': 'Ends overdose, crash and comedown. Eases a withdrawal for 10 minutes',
    'jei.highcraft.info.drug_test': 'Opens a report: what is in your blood, and for each substance your addiction, your tolerance and how far a withdrawal has come.',
    'jei.highcraft.info.detox_tea': 'Ends overdose, crash and comedown and halves the intoxication. For 10 minutes a withdrawal is only half as strong and addictions fade twice as fast. It does not cure an addiction. Milk does not help against what follows a high.',
    'jei.highcraft.info.addiction': 'Regular use makes you addicted, a dose now and then far less. Without the drug a craving comes first, then the withdrawal: it gets worse quickly, reaches its peak and slowly fades, with symptoms of its own for each substance. After that the addiction only fades slowly, and whoever was addicted before relapses twice as fast. Tolerance shortens the effects and also counts half for related substances; after a break the old dose is stronger again. Intoxication above 100 is an overdose, above 170 it is lethal.',
    'jei.highcraft.info.bong': 'Fill with water, pack with cannabis, tobacco or opium and take a hit with an empty hand (lighter in inventory). Stay close until the glass is full of smoke, that takes two seconds. The quality of the packed bowl counts.',
    'jei.highcraft.info.lighter': 'Smokables, pipes and bongs need a lighter or flint and steel in your inventory. Sneak while you exhale to blow smoke rings.',
    'highcraft.configuration.cravingDisplay': 'Craving display',
    'report.highcraft.title': 'Drug Test',
    'report.highcraft.blood': 'In the blood',
    'report.highcraft.overdose': 'Overdose',
    'report.highcraft.level.clean': 'Clean',
    'report.highcraft.level.occasional': 'Occasional use',
    'report.highcraft.level.habit': 'Habit',
    'report.highcraft.level.dependent': 'Addicted',
    'report.highcraft.level.heavy': 'Severely addicted',
    'report.highcraft.addiction': 'Addiction',
    'report.highcraft.tolerance': 'Tolerance',
    'report.highcraft.never': 'Never taken',
    'report.highcraft.last': '%1$s doses, the last one %2$s ago',
    'report.highcraft.now': 'Now',
    'report.highcraft.no_withdrawal': 'No withdrawal expected',
    'report.highcraft.harmless': 'Causes no withdrawal',
    'report.highcraft.phase.satisfied': 'Still fine. Without a new dose the withdrawal starts in %s.',
    'report.highcraft.phase.craving': 'Craving. The withdrawal starts in %s.',
    'report.highcraft.phase.rising': 'Withdrawal, getting worse. Over in about %s.',
    'report.highcraft.phase.worst': 'Withdrawal at its worst. Over in about %s.',
    'report.highcraft.phase.fading': 'Withdrawal, fading. Over in about %s.',
    'report.highcraft.phase.rising.relief': 'Withdrawal, getting worse, eased by detox tea. Over in at most %s.',
    'report.highcraft.phase.worst.relief': 'Withdrawal at its worst, eased by detox tea. Over in at most %s.',
    'report.highcraft.phase.fading.relief': 'Withdrawal, fading, eased by detox tea. Over in at most %s.',
    'report.highcraft.phase.over': 'Withdrawal survived. The longing fades slowly, a single dose can start it all over.',
    'report.highcraft.seconds': '%s s',
    'report.highcraft.minutes': '%s min',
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


ICONS = {'fanny_pack': fanny_pack, 'dealer_phone': dealer_phone, 'eye_drops': eye_drops}


def files():
    """{path below resources: JSON object or bytes}"""
    skin = f'assets/{NS}/textures/entity/villager/profession/junkie.png'
    out = {skin: png(junkie()), skin + '.mcmeta': b'{"villager": {"hat": "partial"}}\n',
           f'assets/{NS}/textures/mob_effect/clear_eyes.png': png(clear_eyes()), f'assets/{NS}/textures/gui/fanny_pack.png': png(pack_gui())}
    for name, icon in ICONS.items():
        out[f'assets/{NS}/textures/item/{name}.png'] = png(icon())
        out[f'assets/{NS}/items/{name}.json'] = {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{name}'}}
        out[f'assets/{NS}/models/item/{name}.json'] = {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{name}'}}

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
    sheet = Image.new('RGBA', (4 * 264, 264 + 320), (139, 139, 139, 255))
    for i, im in enumerate([f().image() for f in ICONS.values()] + [clear_eyes().image()]):
        sheet.alpha_composite(im.convert('RGBA').resize((256, 256), Image.NEAREST), (i * 264 + 4, 4))
    sheet.alpha_composite(pack_gui().image().crop((0, 0, 176, 150)).resize((352, 300), Image.NEAREST), (4, 270))
    sheet.save(sys.argv[2])
