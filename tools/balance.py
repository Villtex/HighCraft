"""How much work a drug is in the Fabric version (user, 2026-12-29: machines take longer, plants grow slower and give less, a drug needs more). 1.21.1 keeps its values.

All numbers that differ are in here; convert_data.py lays them over the finished recipes and loot tables. A chain is made dearer in one place only, or it adds up:
the harvest is smaller by a third to a half, and one step of each chain needs about half more, together a drug costs a bit more than twice as many plants as before.
What is picked with a right-click is not in the data but in getHarvestDrops of the plants, how fast they grow outdoors in HighCropBlock.SLOWNESS.
"""
NS = 'highcraft'

# Machines and drying racks take this much longer for everything on the way to a drug ..
TIME = 2
MACHINES = ('drying', 'grinding', 'extracting', 'lab', 'pressing', 'reacting', 'crystallizing', 'pill_pressing', 'rosin_pressing', 'brewing', 'fermenting', 'distilling', 'aging')
# .. but not for these
NO_DRUG = ('grinding/bone_meal', 'grinding/hemp_fiber', 'grinding/poppy_pod', 'pressing/paper')

# recipe: (ingredient, how many instead of how many)
NEEDS = {
    'joint': ('ground_cannabis', 3, 2), 'rosin_joint': ('ground_cannabis', 3, 2), 'spliff': ('ground_cannabis', 2, 1), 'space_cookie': ('ground_cannabis', 2, 1),
    'pressing/hashish': ('cannabis_resin', 3, 2), 'rosin_pressing/rosin_from_dried_cannabis_bud': ('dried_cannabis_bud', 6, 4),
    'cigarette': ('cut_tobacco', 2, 1), 'cigar': ('dried_tobacco', 4, 3), 'extracting/nicotine_extract': ('cut_tobacco', 5, 3),
    'coca_tea': ('dried_coca_leaves', 3, 2), 'extracting/coca_paste': ('dried_coca_leaves', 6, 4),
    'lab/morphine': ('opium', 2, 1),
    'mushroom_tea': ('dried_magic_mushroom', 3, 2), 'mushroom_chocolate': ('dried_magic_mushroom', 3, 2), 'lab/lsd_solution': ('ergot', 3, 2),
    'reacting/meth_batch': ('precursor', 3, 2), 'reacting/mdma_batch': ('aromatic_oil', 3, 2),
    'brewing/sweet_wort': ('crushed_malt', 4, 3), 'brewing/hopped_wort': ('hops', 3, 2), 'brewing/potato_mash': ('minecraft:potato', 7, 5),
    'grinding/apple_mash': ('minecraft:apple', 7, 5), 'grinding/crushed_grapes': ('grapes', 8, 6),
}

# plant that is broken: item, (min, max) of each pool with it, in the order of the loot table
DROPS = {
    'cannabis_crop': {'cannabis_bud': [(1, 3)], 'cannabis_leaf': [(1, 2)]}, 'tobacco_crop': {'tobacco_leaf': [(2, 3)]}, 'poppy_crop': {'poppy_pod': [(1, 2)]},
    'coca_bush': {'coca_leaves': [(1, 3), (1, 1)]}, 'magic_mushroom': {'magic_mushroom': [(1, 1)]}, 'hop_crop': {'hops': [(1, 3)]}, 'grape_vine': {'grapes': [(2, 3)]},
}

# grow tent: this much slower, like outdoors, and how many of the harvest; seeds stay as they are, or nobody could multiply a strain
TENT_TIME = 2
TENT = {'cannabis': {'cannabis_bud': 2, 'cannabis_leaf': 1}, 'tobacco': {'tobacco_leaf': 2}, 'coca': {'coca_leaves': 3}, 'poppy': {'poppy_pod': 1},
        'magic_mushroom': {'magic_mushroom': 2}, 'hops': {'hops': 2}, 'grapes': {'grapes': 3}}


def full(name): return name if ':' in name else f'{NS}:{name}'


def apply(out):
    """Changes the converted files; stops when a recipe is not what the table expects."""
    recipes = f'data/{NS}/recipe/'
    for path, j in out.items():
        name = path[len(recipes):-5]
        if path.startswith(recipes) and name.split('/')[0] in MACHINES and '/' in name and name not in NO_DRUG: j['processing_time'] *= TIME
    for name, (item, new, old) in NEEDS.items():
        ingredients, item = out[f'{recipes}{name}.json']['ingredients'], full(item)
        if '/' in name:
            found = [i for i in ingredients if i['ingredient'] == item]
            assert len(found) == 1 and found[0]['count'] == old, name
            found[0]['count'] = new
        else:
            assert ingredients.count(item) == old and len(ingredients) + new - old <= 9, name
            at = ingredients.index(item)
            ingredients[at:at] = [item] * (new - old)
    for plant, items in DROPS.items():
        pools = out[f'data/{NS}/loot_table/blocks/{plant}.json']['pools']
        for item, counts in items.items():
            found = [f['count'] for p in pools for e in p['entries'] if e['name'] == full(item) for f in e['modifier'] if f['type'] == 'minecraft:set_count']
            assert len(found) == len(counts), plant
            for count, (low, high) in zip(found, counts): count.update(min=low, max=high)
    for name, items in TENT.items():
        j = out[f'{recipes}growing/{name}.json']
        j['growth_time'] *= TENT_TIME
        outputs = {o['item']['id']: o['item'] for o in j['outputs']}
        for item, count in items.items(): outputs[full(item)]['count'] = count
