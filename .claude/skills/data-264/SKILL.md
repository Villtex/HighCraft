---
name: data-264
description: "JSON data and assets for 26.4.1: convert_data.py, formats of recipes, loot, worldgen, trades, advancements, item models; checking for silently ignored keys."
---

# Data and assets in 26.4.1

`tools/gen_*.py` (skill `asset-generators`) stay the single source for both versions. `python3 tools/port/convert_data.py` turns
their 1.21.1 output into `fabric/src/generated/resources` (wiped every time, never edit it). A wrong format is fixed in the
converter, not in the output. Hand-written files of the Fabric version live in `fabric/src/main/resources`.

`python3 tools/port/convert_data.py --check` lists vanilla ids and tags that 26.4.1 does not know (1 second).

The converter was tried on 2026-12-27 with a placeholder mod that registers every id: the server loads recipes (without the
machine types), loot, advancements, tags and worldgen; loot conditions and wild plants work; all item and block models bake.

## Formats

| | 1.21.1 | 26.4.1 |
|---|---|---|
| Ingredient | `{"item"}`, `{"tag"}` | `"ns:id"`, `"#ns:tag"`, `["a", "b"]` |
| Ingredient with components | `neoforge:components` | `{"fabric:type": "fabric:components", "base": "minecraft:potion", "components": {...}}` |
| Machine recipe input | `{"item", "count"}` (NeoForge `SizedIngredient`) | our own `{"ingredient": "ns:id", "count": n}`; the codec in `MachineRecipe` has to read this |
| Loot condition / function | `"condition"`, `"function"` as type, lists `conditions`, `functions` | `"type"`; one `"condition"` (several: `minecraft:all_of` with `terms`), `"modifier"` |
| Block state condition | `block_state_property` (`block`, `properties`) | `match_block` (`blocks`, `state`) |
| Entity predicate | `{"equipment": ..}` | `{"minecraft:equipment": ..}`; criteria take one condition object instead of a list |
| Advancement background | `minecraft:textures/block/x.png` | `minecraft:block/x` |
| Features | `worldgen/configured_feature` with `config` | `worldgen/feature`, flat |
| `random_patch` | feature type | gone: `count` + `offset` (trapezoid) + filter in the placed feature |
| Block state provider | `simple_state_provider`, `weighted_state_provider` | `{"id", "properties"}`, `minecraft:weighted`. **A plain string is a reference to `worldgen/block_state_provider`, not a block** |
| Block state elsewhere | `{"Name", "Properties"}` | `"ns:id"` or `{"id", "properties"}` |
| Biome modifier | `data/<ns>/neoforge/biome_modifier`, `neoforge:add_features` | `data/<ns>/fabric/biome_modifier`, `fabric:add_features`, same fields |
| Item model | `models/item/x.json` only | also `items/x.json` (without it: purple) |
| 2D icon + 3D in hand | `neoforge:separate_transforms` | `minecraft:select` on `minecraft:display_context` |
| GeckoLib block item | `builtin/entity` | `{"type": "minecraft:special", "base": .., "model": {"type": "geckolib:geckolib"}}` |
| `render_type` | in the model | gone, follows the sprite; translucent: `{"sprite": .., "force_translucent": true}` |
| Item model textures | any atlas | **one atlas per item model**: a 3D item model must not use `block/` textures ("Multiple atlases used"), a block model no `item/` textures ("Rejecting block model"). The converter copies them |
| Armour | `textures/models/armor/x_layer_1.png` | `textures/entity/equipment/humanoid/x.png` + `equipment/x.json` |
| GeckoLib files | `geo/block`, `animations/block` | `geckolib/models/block`, `geckolib/animations/block` |

Pack formats: resources 104, data 129.

One recipe with an unknown type or a broken codec stops the server. `allRecipesAreLoaded` counts them per type: adapt it when a recipe is added.

## Not converted from JSON

- **Trades** (26.x has no event): `tools/port/trades.py` reads `ModTrades.java` of 1.21.1 and is called by `convert_data.py`, so change a trade there. It writes `data/highcraft/villager_trade/<profession>/<level>/<name>.json`
  (`wants`, `gives`, `max_uses`, `xp`, `reputation_discount` 0.05), tag `data/highcraft/tags/villager_trade/<profession>/level_<n>.json`,
  `data/highcraft/trade_set/<profession>/level_<n>.json` (`amount`, `trades: "#.."`). `amount` 2 equals the old "two random
  offers per level". Wandering trader: vanilla tags below `data/minecraft/tags/villager_trade`.
- **Loot modifiers** (seeds from grass, ergot from wheat): `world/LootInjection`, `LootTableEvents.MODIFY_DROPS` rolls the
  `highcraft:inject/*` tables on top. Not `MODIFY`: a pool added to the wheat table would also get its `explosion_decay`.
- **Village labs**: `world/VillageLabs` adds them to the pools in `SERVER_STARTING` (fields opened in the class tweaker). The templates still have
  the data version of 1.21.1, the game converts them on loading (test `labTemplates`).
- **Block sounds** other than vanilla: `data/<ns>/block_sound_set/<name>.json`.

## Own structures (jigsaw), tried with the coca plantation

- `structure/*.nbt`, `worldgen/template_pool`, `worldgen/structure` (`minecraft:jigsaw`), `worldgen/structure_set`, biome tag `tags/worldgen/biome/has_structure`. No Java.
- `single_pool_element` places the air of the template, `legacy_single_pool_element` does not. Positions missing in the template stay as they are.
- Ground block = y 0 of the template (`start_height` 0 with `WORLD_SURFACE_WG`). `beard_thin` levels the ground below `rigid` pieces only; `terrain_matching` puts every
  column on the surface (paths, fields).
- **`corner_constraint`** of a pool element (new, 1 to 10 density functions tested at the corners of the box, `padding` up to 8): keeps pieces off cliffs and water, example
  `level_ground()` in `gen_plantation.py`. A start piece that fails means no structure there.
- Trees and bushes come after the structure and grow on every free dirt, grass, mud or moss block, their leaves also reach over open ground.
- Villagers in a template: `Offers` gives them trades of their own, `Xp: 1` keeps the profession until they have found the job site.

## Unknown keys are ignored silently

An old loot table loads without an error, but its conditions are missing. After every new kind of file check the behaviour:

1. Server (`server-tests`): registry errors stand together after `Registry loading errors`, one error stops the start:
   `awk '/Registry loading errors/,/Failed to load datapacks/' <log> | grep -E '^>|Caused by' | cut -c1-300`.
2. `loot spawn x y z mine bx by bz minecraft:stick` on a ripe and an unripe plant, `place feature highcraft:<name> x y z`.
3. Client: `grep -E 'Missing|Unable to bake|Failed to load' <log>`; item definitions that are missing only show up on display.
