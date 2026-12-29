#!/usr/bin/env python3
"""Things that only the Fabric version has: fanny pack, dealer phone, eye drops, mushroom chocolate, crack, snus (can: snus.py), the pack of cigarettes (cigarette_pack.py), the strangers who write, rosin press and rosin. Icons, item models, recipes and texts.

convert_data.py adds files() to the converted 1.21.1 resources (add: tags are extended) and merges LANG into en_us.json.
Look at the pictures: python3 tools/fabric_items.py preview <file.png>
"""
import io
import json
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import cigarette_pack
import snus
from hd import Icon, Mat, capsule, circle, ellipse, grain, hx, inter, poly, rbox, smooth, stripes, sub
import geo_machines
import tex_blocks
import tex_items_hd
from px import Canvas, hexc
from tex_blocks import box_uv, effect_icon, gui_panel, gui_texture, noisy, slot

NS = 'highcraft'

LANG = {
    'item.highcraft.fanny_pack': 'Fanny Pack',
    'item.highcraft.dealer_phone': 'Dealer Phone',
    'item.highcraft.eye_drops': 'Eye Drops',
    'item.highcraft.charcoal_tablets': 'Charcoal Tablets',
    'tooltip.highcraft.charcoal_tablets': 'A third less in your blood, a shorter crash. Weaker than detox tea',
    'message.highcraft.charcoal_tablets': 'Tastes like a campfire, but it helps a bit.',
    'jei.highcraft.info.charcoal_tablets': 'First aid from charcoal and sugar. Takes a third of every drug out of your blood, halves what is left of a crash, comedown or hangover, and makes a withdrawal easier for 3 minutes. '
                                          'You can take one every 30 seconds. Detox tea does more.',
    'tooltip.highcraft.fanny_pack': 'Two rows for HighCraft goods. Very fashionable',
    'tooltip.highcraft.dealer_phone': 'Who buys what nearby, and chats with other players',
    'tooltip.highcraft.eye_drops': 'Clears your view for a minute. The high stays',
    'effect.highcraft.clear_eyes': 'Clear Eyes',
    'message.highcraft.eye_drops': "I'm completely sober, officer.",
    'item.highcraft.mushroom_chocolate': 'Mushroom Chocolate',
    'item.highcraft.crack': 'Crack',
    'item.highcraft.nicotine_extract': 'Nicotine Extract',
    'item.highcraft.nicotine_pouch': 'Nicotine Pouch',
    'tooltip.highcraft.nicotine_extract': 'Fill it into pouches with hemp fiber and paper',
    'tooltip.highcraft.cut_tobacco': 'For cigarettes, spliffs, pipes and bongs, or the extractor (nicotine extract)',
    'item.highcraft.snus_can': 'Garant Extreme Can',
    'tooltip.highcraft.crack': 'Smoke it in a glass pipe. Short, violent, very addictive',
    'tooltip.highcraft.snus_can.pouches': 'Pouches: %s of %s',
    'tooltip.highcraft.snus_can': 'Right-click in the inventory: put pouches in, take them out',
    'item.highcraft.shrink_wrap': 'Shrink Wrap',
    'item.highcraft.snus_roll': 'Garant Extreme Roll',
    'tooltip.highcraft.shrink_wrap': 'Right-click with 10 snus cans in the inventory: packs them into a roll',
    'tooltip.highcraft.snus_roll.contents': '%s cans with %s pouches',
    'tooltip.highcraft.snus_roll': 'Right-click to tear it open',
    'tooltip.highcraft.snus_place': 'Sneak + right-click to put it down, an empty hand picks it up',
    'block.highcraft.snus_cans': 'Cans and Bottles',
    'item.highcraft.cigarette_pack': 'Marlboro Red',
    'item.highcraft.lighter': 'BIC Lighter',
    'tooltip.highcraft.cigarette_pack.cigarettes': 'Cigarettes: %s of %s',
    'tooltip.highcraft.cigarette_pack.take': 'Right-click: takes one into your other hand, again to smoke it',
    'tooltip.highcraft.cigarette_pack': 'Right-click in the inventory: put cigarettes in, take them out',
    'message.highcraft.cigarette_pack_empty': 'The pack is empty. Put cigarettes in.',
    'message.highcraft.shrink_wrap': 'Only %s of %s cans in your inventory.',
    'message.highcraft.snus_can_empty': 'The can is empty. Put nicotine pouches in.',
    'block.highcraft.rosin_press': 'Rosin Press',
    'item.highcraft.rosin': 'Rosin',
    'item.highcraft.rosin_joint': 'Rosin Joint',
    # rosin goes into them as well, 1.21.1 has other texts
    'tooltip.highcraft.pipe': 'Smokes cannabis, tobacco, opium or rosin from your inventory, what is in your other hand first',
    'tooltip.highcraft.glass_pipe': 'Smokes crystal meth, crack or rosin from your inventory, what is in your other hand first (needs a lighter)',
    'message.highcraft.glass_pipe_empty': 'No crystal meth, crack or rosin in your inventory.',
    'jei.highcraft.info.smoking_pipe': 'Automatically smokes cannabis, tobacco, opium or rosin from your inventory, in this order. What you hold in your other hand goes first.',
    'jei.highcraft.category.rosin_pressing': 'Rosin Press',
    'jei.highcraft.info.rosin_press': 'Squeezes the gold out of dried buds or hashish between two hot plates, on a sheet of rolling paper and without any solvent. '
                                      'Rosin is the strongest thing to smoke that a hemp plant gives; the quality of the buds carries over. It hits harder rolled into a joint, in a wooden or glass pipe, and hardest in a bong.',
    'block.highcraft.breeding_station': 'Breeding Station',
    'message.highcraft.breeding_station.room': 'The breeding station needs 3x3 blocks of room, two high',
    'gui.highcraft.breeding.empty': 'Put in 2 seeds each of two cannabis strains and fertilizer.',
    'gui.highcraft.breeding.partners': 'Goes with %s:',
    'gui.highcraft.breeding.mismatch': 'No match. %s needs:',
    'gui.highcraft.breeding.gives': 'gives %s',
    'gui.highcraft.breeding.hemp': 'Ordinary hemp has no crosses.',
    'gui.highcraft.breeding.none': 'Nothing comes of this one.',
    'gui.highcraft.breeding.line': '%s, %s',
    'gui.highcraft.breeding.chance': '%s %%',
    'gui.highcraft.breeding.failed': 'The last try failed',
    'jei.highcraft.breeding': '%s, chance %s %%',
    'handbook.highcraft.chance': 'Chance',
    'highcraft.configuration.breedingChanceMultiplier': 'Chance of crosses (multiplier)',
    'gui.highcraft.breeding.left': 'Ready in %s',
    'gui.highcraft.breeding.seeds': 'Needs %s seeds of each',
    'gui.highcraft.breeding.fertilizer': 'Fertilizer is missing',
    'gui.highcraft.breeding.full': 'Take out the seeds first',
    'jei.highcraft.info.breeding_station': 'A greenhouse of 3x3 blocks, two high: the block you click becomes the middle of its front. Crosses two cannabis strains: 2 seeds of each and one fertilizer give one seed of the cross, with luck: from 64 % for simple strains down to 9 % for the rarest. A failed try costs one seed of each and the fertilizer. As soon as one strain is in, the station shows '
                                           'which others go with it. A try takes 3 to 7 minutes and needs no power. The grow tent and the field multiply the new strain.',
    # title in German on request of the user
    'advancements.highcraft.first_high.title': 'Bist du schon high?',
    'advancements.highcraft.first_high.description': 'Consume weed for the first time, no matter how',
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
    'jei.highcraft.info.addiction': 'Regular use makes you addicted, a dose now and then far less, and the first few hardly at all. Without the drug a craving comes first, then the withdrawal: it gets worse quickly, reaches its peak and slowly fades, with symptoms of its own for each substance. After that the addiction only fades slowly, and whoever was addicted before relapses twice as fast. Tolerance shortens the effects, lets you take up to twice as much until an overdose and also counts half for related substances; after a break the old dose is stronger again. Intoxication above 100 is an overdose, above 170 it is lethal. Only related substances add up: cocaine, meth and ecstasy, or mushrooms and LSD.',
    'jei.highcraft.info.bong': 'Fill with water, pack with cannabis, tobacco, opium or rosin and take a hit with an empty hand (lighter in inventory). Stay close until the glass is full of smoke, that takes two seconds. The quality of the packed bowl counts.',
    'jei.highcraft.info.lighter': 'Smokables, pipes and bongs need a lighter or flint and steel in your inventory. Sneak while you exhale to blow smoke rings.',
    'highcraft.configuration.cravingDisplay': 'Craving display',
    'report.highcraft.title': 'Drug Test',
    'report.highcraft.blood': 'In the blood',
    # drug.DrugType.Family
    'report.highcraft.family.cannabis': 'Cannabis',
    'report.highcraft.family.nicotine': 'Nicotine',
    'report.highcraft.family.stimulant': 'Stimulants',
    'report.highcraft.family.opiate': 'Opiates',
    'report.highcraft.family.psychedelic': 'Psychedelics',
    'report.highcraft.family.alcohol': 'Alcohol',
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
    'highcraft.configuration.updates': 'Updates',
    'highcraft.configuration.autoUpdate': 'Update by itself when joining a server',
    'gui.highcraft.update.title': 'HighCraft Update',
    'gui.highcraft.update.loading': 'The server has HighCraft %1$s, you have %2$s.\nInstalling the new version: %3$s%%',
    'gui.highcraft.update.done': 'HighCraft %s is installed.\nRestart the game and join again.',
    'gui.highcraft.update.by_hand': 'The server has HighCraft %1$s, you have %2$s.\nThe new version could not be installed: %3$s\n\nPlease install it by hand. Joining again tries it with your version.',
    'gui.highcraft.update.missing': 'there is no release %s',
    'gui.highcraft.update.needs': 'it needs %s',
    'gui.highcraft.update.failed': '%s',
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


def charcoal_tablets():
    """A blister with four black tablets, one of them pressed out."""
    ic = Icon()
    foil, coal = Mat('#c9d2da', light=0.7), Mat('#34343c', dark=0.5, light=0.5)
    ic.shape(rbox(14.5, 14, 8.6, 9.6, 1.8, 14), foil, r=1.6, spec=0.4)
    for x, y in ((11.8, 8.8), (19.6, 10.8), (9.6, 17.2)):
        ic.shape(circle(x, y, 3.1), Mat('#e4ebf0', light=0.8), r=1.6, outline=False, spec=0.5)
        ic.shape(circle(x, y, 2.4), coal, r=2, outline=False, spec=0.4)
    ic.shape(circle(17.4, 19.2, 2.7), Mat('#8a949e', dark=0.6), r=1, outline=False, flat=True)
    ic.shape(ellipse(24.4, 25.2, 4.6, 3.6, -12), coal, r=2.6, spec=0.4)
    ic.line(21.6, 26, 27.0, 24.4, hx('#1c1c22'))
    return ic


def mushroom_chocolate():
    ic = Icon()
    choc, foil, wrap = Mat('#6b3d22', dark=0.6), Mat('#d9b45a', shift=0.05), Mat('#7a3fb0', shift=0.06)
    ic.shape(rbox(18.6, 11.4, 6.6, 9.6, 1.0, 30), choc, r=1.6, spec=0.25)
    ca, sa = 0.866, 0.5
    for i in (-1, 1):
        for j in (-1, 0):                                                                     # pieces
            x, y = i * 3.1, j * 5.4 - 1.4
            ic.shape(rbox(18.6 + x * ca - y * sa, 11.4 + x * sa + y * ca, 2.5, 2.2, 0.5, 30), choc, r=1.4, spec=0.4, tone=0.1, outline=False)
    ic.shape(rbox(14.6, 18.4, 7.4, 2.6, 0.4, 30), foil, r=1.2, spec=0.5, tex=stripes(30, 2.0), tex_amt=0.3)
    ic.shape(rbox(12.2, 22.6, 7.4, 5.0, 0.8, 30), wrap, r=2, spec=0.2)
    ic.shape(rbox(12.2, 23.4, 1.1, 2.2, 0.6, 30), Mat('#f0e6d2'), r=1, outline=False)         # mushroom on the wrapper
    ic.shape(inter(ellipse(12.9, 21.6, 3.5, 2.7, 30), lambda x, y: (y - 22.4) * ca - (x - 12.9) * sa), Mat('#e0903a'), r=1.6, outline=False)
    return ic


def crack():
    ic = Icon()
    rock = Mat('#efe6cc', dark=0.5, light=0.8, shift=0.05)
    for i, pts in enumerate(([(15, 5), (21, 7), (23, 13), (18, 17), (11, 15), (10, 9)], [(5, 17), (11, 15), (16, 19), (15, 26), (8, 27), (4, 23)],
                             [(18, 17), (24, 15), (28, 20), (27, 26), (20, 27), (16, 23)], [(24, 8), (27, 8), (28, 11), (25, 12)], [(4, 10), (7, 9), (8, 12), (5, 13)])):
        ic.shape(poly(pts), rock, r=3, spec=0.35, tex=grain(20 + i), tex_amt=0.22)
    for x0, y0, x1, y1 in ((14, 7, 17, 12), (17, 12, 21, 12), (8, 18, 10, 22), (10, 22, 14, 22), (22, 18, 23, 22), (23, 22, 19, 25)): ic.line(x0, y0, x1, y1, rock[2])
    for x, y in ((14, 8), (8, 19), (22, 18)): ic.px(x, y, '#ffffff')
    return ic


def nicotine_extract():
    ic = Icon()
    glass, leaf = Mat('#cfe6ee', dark=0.45, light=0.9), Mat('#7a9a3c', shift=0.06)
    flask = smooth(1.5, poly([(13, 9), (19, 9), (27, 26), (25, 29), (7, 29), (5, 26)]), rbox(16, 7, 3.0, 4.0, 0.5))
    ic.shape(flask, glass, r=2.5, alpha=140, out_alpha=255, amb=0.45)
    ic.shape(inter(lambda x, y: flask(x, y) + 1.3, lambda x, y: 17.5 - y), Mat('#a8661e', shift=0.07, light=0.6), r=2.5, alpha=235, outline=False, spec=0.3)
    ic.shape(ellipse(16, 23.6, 2.6, 4.6, 40), leaf, r=1.6, outline=False)                      # tobacco leaf
    ic.line(13, 27, 19, 20.5, leaf[5])
    for x, y in ((12, 19), (20, 20), (22, 24), (10, 25)): ic.px(x, y, hx('#e8b45c'))          # bubbles
    ic.shape(rbox(16, 3.4, 3.4, 1.9, 0.6), Mat('#b98a58'), r=1.2)                              # cork
    ic.line(13.5, 10.5, 9, 20, (255, 255, 255, 200))
    return ic


def nicotine_pouch():
    ic = Icon()
    pouch = Mat('#eceff4', dark=0.42, light=0.9)
    for cx, cy, ang, tone in ((19.5, 11, -28, -0.04), (13, 20.5, -28, 0.0)):
        ic.shape(rbox(cx, cy, 10.2, 4.6, 1.2, ang), pouch, r=1, tone=-0.12 + tone)              # welded edge
        ic.shape(rbox(cx, cy, 8.0, 3.8, 2.4, ang), pouch, r=3.4, spec=0.2, tone=tone, tex=grain(8), tex_amt=0.08, outline=False)
        for t in (-9.2, 9.2):
            for s in (-3, -1, 1, 3):
                ic.px(cx + t * 0.883 + s * 0.469, cy - t * 0.469 + s * 0.883, pouch[2])
    return ic


def chocolate_model():
    """the bar standing upright, half unpacked"""
    def box(frm, to, tex): return {'from': frm, 'to': to, 'faces': {d: {'uv': [0, 0, 16, 16], 'texture': '#' + tex} for d in ('north', 'south', 'east', 'west', 'up', 'down')}}
    els = [box([4.6, 1.2, 7.3], [11.4, 14, 8.5], 'choc'), box([4.3, 1, 7], [11.7, 7, 8.8], 'wrap'), box([4.4, 7, 7.1], [11.6, 7.7, 8.7], 'foil')]
    for x in (4.9, 8.2):
        for y in (8.0, 11.1): els += [box([x, y, 6.9], [x + 2.9, y + 2.6, 7.3], 'choc'), box([x, y, 8.5], [x + 2.9, y + 2.6, 8.9], 'choc')]
    third = {'rotation': [0, 0, 0], 'translation': [0, 3, 1], 'scale': [0.55, 0.55, 0.55]}
    first = {'rotation': [0, -20, 10], 'translation': [0, 4.6, 0], 'scale': [0.5, 0.5, 0.5]}
    return {'textures': {k: f'{NS}:item/3d/chocolate_{k}' for k in ('choc', 'wrap', 'foil')} | {'particle': f'{NS}:item/mushroom_chocolate'}, 'elements': els,
            'display': {'thirdperson_righthand': third, 'thirdperson_lefthand': third, 'firstperson_righthand': first, 'firstperson_lefthand': first,
                        'ground': {'translation': [0, 2, 0], 'scale': [0.5, 0.5, 0.5]}, 'fixed': {'rotation': [0, 180, 0], 'scale': [1.1, 1.1, 1.1]}}}


def chocolate_textures():
    choc, foil, wrap = Canvas(), Canvas(), Canvas()
    for y in range(16):
        for x in range(16):
            edge = x in (0, 15) or y in (0, 15)
            choc.set(x, y, hexc('#7d4a2b' if y == 0 or x == 0 else '#4a2814' if edge else '#6b3d22'))
            foil.set(x, y, hexc('#f0d488' if (x + y) % 5 == 0 else '#b8913e' if (x + y) % 5 == 3 else '#d9b45a'))
            wrap.set(x, y, hexc('#5c2c8a' if y in (0, 15) else '#7a3fb0'))
    for y, row in enumerate(('..oooo..', '.owooow.', 'ooooowoo', 'oowooooo', '...cc...', '...cc...', '..cccc..')):
        for x, c in enumerate(row):
            if c != '.': wrap.set(4 + x, 4 + y, hexc({'o': '#e0903a', 'w': '#fff2d8', 'c': '#f0e6d2'}[c]))
    return {'choc': choc, 'foil': foil, 'wrap': wrap}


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
ICONS = {'fanny_pack': fanny_pack, 'dealer_phone': dealer_phone, 'eye_drops': eye_drops, 'charcoal_tablets': charcoal_tablets, 'mushroom_chocolate': mushroom_chocolate, 'crack': crack, 'nicotine_extract': nicotine_extract, 'nicotine_pouch': nicotine_pouch, 'snus_can': snus.icon, 'shrink_wrap': snus.wrap_icon, 'snus_roll': snus.roll_icon, 'cigarette_pack': cigarette_pack.icon, 'rosin': rosin, 'rosin_joint': rosin_joint}


# same numbers as in MachineType
tex_blocks.MACHINE_LAYOUT['breeding_station'] = {'inputs': [(14, 20), (46, 20), (78, 20)], 'fuel': None, 'outputs': [(142, 20)], 'arrow': (104, 20), 'flame': None, 'passive': True}


def machine_block(name, layout, pattern, key):
    """Everything around the block of a machine only Fabric has: screen, block and item model, drop, crafting recipe. The GeckoLib model comes from geo_machines()."""
    ident, out = f'{NS}:{name}', {}
    particle = {'textures': {'particle': 'minecraft:block/iron_block'}}
    out[f'assets/{NS}/textures/gui/{name}.png'] = png(gui_texture(layout))
    out[f'assets/{NS}/models/block/{name}.json'] = particle
    out[f'assets/{NS}/blockstates/{name}.json'] = {'variants': {'': {'model': f'{NS}:block/{name}'}}}
    out[f'assets/{NS}/models/item/{name}.json'] = {**particle, 'display': BLOCK_DISPLAY}
    out[f'assets/{NS}/items/{name}.json'] = {'model': {'type': 'minecraft:special', 'base': f'{NS}:item/{name}', 'model': {'type': 'geckolib:geckolib'}}}
    out[f'data/{NS}/loot_table/blocks/{name}.json'] = {
        'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': ident}], 'condition': {'type': 'minecraft:survives_explosion'}}],
        'random_sequence': f'{NS}:blocks/{name}'}
    out[f'data/{NS}/recipe/{name}.json'] = {'type': 'minecraft:crafting_shaped', 'category': 'building', 'pattern': pattern, 'key': key, 'result': {'id': ident, 'count': 1}}
    return out


def geo_models():
    """Models, animations and textures of all machines in geo_machines.FABRIC."""
    out = {}
    with tempfile.TemporaryDirectory() as folder:
        geo_machines.build_fabric(folder)
        for p in sorted(q for q in Path(folder).rglob('*') if q.is_file()):
            rel = p.relative_to(folder).as_posix()
            out[f'assets/{NS}/' + (rel if rel.startswith('textures/') else 'geckolib/' + rel.replace('geo/', 'models/', 1))] = \
                json.loads(p.read_text(encoding='utf-8')) if p.suffix == '.json' else p.read_bytes()
    return out


def rosin_press():
    """The machine with its recipes, trade and tags, and what is made of rosin."""
    out = machine_block('rosin_press', 'extractor', ['ILI', 'CPC', 'SRS'],              # same slots as the extractor
                        {'I': 'minecraft:iron_ingot', 'L': 'minecraft:lever', 'C': 'minecraft:copper_ingot', 'P': 'minecraft:piston', 'S': 'minecraft:smooth_stone', 'R': 'minecraft:redstone'})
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
    out['data/minecraft/tags/block/mineable/pickaxe.json'] = {'values': [f'{NS}:rosin_press']}
    return out


def breeding_station():
    """Crosses cannabis strains; the crosses themselves are in drug.Strain. The dark panel is written on by client.screen.BreedingScreen."""
    out = machine_block('breeding_station', 'breeding_station', ['GLG', 'PBP', 'WWW'],
                        {'G': 'minecraft:glass', 'L': f'{NS}:grow_lamp', 'P': 'minecraft:flower_pot', 'B': 'minecraft:brush', 'W': '#minecraft:planks'})
    item = out[f'assets/{NS}/models/item/breeding_station.json']                   # three blocks wide: smaller, and lower because the middle is higher
    item['display'] = {k: {**v, 'scale': [round(s * 0.4, 3) for s in v['scale']], 'translation': [round(a - b, 2) for a, b in zip(v.get('translation', [0, 0, 0]), (0, 1.5, 0))]}
                       for k, v in BLOCK_DISPLAY.items()}
    for k in ('firstperson_righthand', 'firstperson_lefthand'):
        if k in item['display']: item['display'][k].update(scale=[0.11] * 3, translation=[0, 2.5, 0])
    pool = out[f'data/{NS}/loot_table/blocks/breeding_station.json']['pools'][0]     # one of its 18 blocks drops it
    pool['condition'] = {'type': 'minecraft:all_of', 'terms': [pool['condition'], {'type': 'minecraft:match_block', 'blocks': f'{NS}:breeding_station', 'state': {'part': '4'}}]}
    out[f'assets/{NS}/models/block/breeding_station.json'] = {'textures': {'particle': 'minecraft:block/oak_planks'}}
    cv = gui_texture('breeding_station')
    for x in (38, 70):
        cv.rect(x - 3, 27, x + 3, 28, hexc('#5a5a5a')); cv.rect(x, 24, x + 1, 31, hexc('#5a5a5a'))
    cv.rect(7, 44, 168, 81, hexc('#373737')); cv.rect(8, 45, 168, 81, hexc('#ffffff')); cv.rect(8, 45, 167, 80, hexc('#232b20'))
    out[f'assets/{NS}/textures/gui/breeding_station.png'] = png(cv)
    out['data/minecraft/tags/block/mineable/axe.json'] = {'values': [f'{NS}:breeding_station']}
    return out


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

    out.update(snus.files())
    out[f'assets/{NS}/blockstates/snus_cans.json'] = {'variants': {'': {'model': f'{NS}:block/snus_cans'}}}      # drawn by SnusCansRenderer, this is for the particles
    out[f'assets/{NS}/models/block/snus_cans.json'] = {'textures': {'particle': 'minecraft:block/black_concrete'}}
    out[f'assets/{NS}/models/item/3d/mushroom_chocolate.json'] = chocolate_model()
    out.update({f'assets/{NS}/textures/item/3d/chocolate_{k}.png': png(cv) for k, cv in chocolate_textures().items()})
    for name in ('mushroom_chocolate', 'snus_can', 'snus_roll'):                  # 2D icon in the inventory, 3D everywhere else
        model = {'type': 'minecraft:model', 'model': f'{NS}:item/{name}'}
        out[f'assets/{NS}/items/{name}.json'] = {'model': {'type': 'minecraft:select', 'property': 'minecraft:display_context', 'cases': [{'when': ['gui'], 'model': model}],
                                                           'fallback': {'type': 'minecraft:model', 'model': f'{NS}:item/3d/{name}'}}}
    out[f'data/{NS}/advancement/first_high.json'] = {
        'display': {'icon': {'id': f'{NS}:bong'}, 'title': {'translate': f'advancements.{NS}.first_high.title'}, 'description': {'translate': f'advancements.{NS}.first_high.description'},
                    'frame': 'task', 'show_toast': True, 'announce_to_chat': True, 'hidden': False},
        'criteria': {'high': {'trigger': 'minecraft:effects_changed', 'conditions': {'effects': {f'{NS}:stoned': {}}}}},       # everything with cannabis in it does that
        'parent': f'{NS}:root'}
    out.update(geo_models())
    out.update(cigarette_pack.files())
    out.update(rosin_press())
    out.update(breeding_station())

    def shaped(name, pattern, key):
        out[f'data/{NS}/recipe/{name}.json'] = {'type': 'minecraft:crafting_shaped', 'category': 'equipment', 'pattern': pattern, 'key': key,
                                               'result': {'id': f'{NS}:{name}', 'count': 1}}
    shaped('fanny_pack', ['HDH', 'LIL', ' L '], {'H': f'{NS}:hemp_fiber', 'D': 'minecraft:pink_dye', 'L': 'minecraft:leather', 'I': 'minecraft:iron_ingot'})
    shaped('dealer_phone', ['IAI', 'IGI', 'IRI'], {'I': 'minecraft:iron_ingot', 'A': 'minecraft:amethyst_shard', 'G': 'minecraft:glass_pane', 'R': 'minecraft:redstone'})
    out[f'data/{NS}/recipe/eye_drops.json'] = {'type': 'minecraft:crafting_shapeless', 'category': 'equipment',
                                              'ingredients': ['minecraft:glass_bottle', 'minecraft:cornflower', 'minecraft:snowball', 'minecraft:slime_ball'],
                                              'result': {'id': f'{NS}:eye_drops', 'count': 1}}

    out[f'data/{NS}/recipe/charcoal_tablets.json'] = {'type': 'minecraft:crafting_shapeless', 'category': 'misc', 'ingredients': ['minecraft:charcoal', 'minecraft:sugar'],
                                                     'result': {'id': f'{NS}:charcoal_tablets', 'count': 2}}

    def quality(name, ingredients, count=1):
        out[f'data/{NS}/recipe/{name}.json'] = {'type': f'{NS}:quality_shapeless', 'category': 'misc', 'ingredients': ingredients, 'result': {'id': f'{NS}:{name}', 'count': count}}
    quality('mushroom_chocolate', [f'{NS}:dried_magic_mushroom'] * 2 + ['minecraft:cocoa_beans'] * 2 + ['minecraft:sugar'], 3)
    quality('nicotine_pouch', [f'{NS}:nicotine_extract', f'{NS}:hemp_fiber', 'minecraft:paper'], 9)
    shaped('snus_can', ['KGK', ' K '], {'K': 'minecraft:dried_kelp', 'G': 'minecraft:gold_nugget'})
    shaped('cigarette_pack', ['PRP', 'PGP'], {'P': 'minecraft:paper', 'R': 'minecraft:red_dye', 'G': 'minecraft:gold_nugget'})
    out[f'data/{NS}/recipe/shrink_wrap.json'] = {'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': ['PPP'], 'key': {'P': f'{NS}:plastic_sheeting'},
                                                'result': {'id': f'{NS}:shrink_wrap', 'count': 2}}

    def machine(kind, name, time, count, **ingredients):
        out[f'data/{NS}/recipe/{kind}/{name}.json'] = {'type': f'{NS}:{kind}', 'processing_time': time, 'result': {'id': f'{NS}:{name}', 'count': count},
                                                      'ingredients': [{'ingredient': f'{NS}:{item}', 'count': n} for item, n in ingredients.items()]}
    machine('lab', 'crack', 240, 2, cocaine=1, catalyst=1, solvent=1)
    machine('extracting', 'nicotine_extract', 280, 2, cut_tobacco=3, solvent=1)
    return out


QUALITY_GOODS = ['crack', 'mushroom_chocolate', 'nicotine_pouch']     # villagers and customers pay more for four and five stars


if __name__ == '__main__':
    if sys.argv[1:2] != ['preview'] or len(sys.argv) != 3: sys.exit(__doc__)
    from PIL import Image
    sheet = Image.new('RGBA', ((len(ICONS) + 1) * 264, 264 + 320), (139, 139, 139, 255))
    for i, im in enumerate([f().image() for f in ICONS.values()] + [clear_eyes().image()]):
        sheet.alpha_composite(im.convert('RGBA').resize((256, 256), Image.NEAREST), (i * 264 + 4, 4))
    sheet.alpha_composite(pack_gui().image().crop((0, 0, 176, 150)).resize((352, 300), Image.NEAREST), (4, 270))
    sheet.save(sys.argv[2])
