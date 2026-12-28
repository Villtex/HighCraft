---
name: asset-generators
description: "Python generators in tools/ for textures, models, GeckoLib machines, sounds, lang, recipes, loot, structures: which file does what, rules, pitfalls."
---

# Generators (`tools/`)

`src/main/resources/assets|data` is **generated**, never edit it by hand (exception: `shaders/program/drugs.fsh`). They need Pillow and
NumPy (`tools/setup_container.sh`).

```bash
python3 tools/gen_assets.py && python3 tools/gen_lang.py && python3 tools/gen_data.py && python3 tools/gen_addon.py
python3 tools/port/convert_data.py          # Fabric version: always run it afterwards and commit fabric/src/generated
```

| File | Makes |
|---|---|
| `gen_assets.py` | textures, models, blockstates; uses `tex_plants.py`, `tex_blocks.py`, `tex_lab.py`, `models3d.py`, `tex_items_hd.py` + `hd.py` (32x32 icons), `geo_machines.py` + `geo.py` |
| `gen_lang.py` | `en_us` |
| `gen_data.py` | recipes, loot, tags, worldgen, advancements; calls `gen_structures.py` (village labs as NBT via `nbt.py`) |
| `gen_plantation.py` | coca plantation (Fabric only, called by `convert_data.py`); alone it lists the sizes of the pieces |
| `gen_addon.py` | Create add-on |
| `gen_sounds.py` | .ogg files and `sounds.json`; needs ffmpeg, only to change a sound |

- `gen_data.py` and `gen_assets.py` wipe their output folders first: regenerate, do not patch.
- `gen_data.py` rewrites the village lab `.nbt` files with a new gzip timestamp: if their content did not change, `git checkout` them.
- Item textures are 32x32, block textures 16x16. Item models come from `gen_items()`; 3D held models use `neoforge:separate_transforms`
  (the converter turns that into the 26.4 form).
- Every uniform used in `drugs.fsh` must be listed in `gen_shaders()` (1.21.1 only).
- New goods that carry quality belong into the item tag `quality_goods` (premium prices).

## GeckoLib machine models (`geo_machines.py`)

- Output: `geo/block/<id>.geo.json`, `animations/block/<id>.animation.json`, `textures/geo/<id>.png` + `_glow` (additive, only while running) +
  `_glass` (translucent). Not in `textures/block`, or they end up in the atlas.
- Coordinates are block pixels as in vanilla models (front = north); `geo.py` mirrors x and flips rotation signs for GeckoLib.
- Bones `lit_*` / `idle_*` are only visible while the machine runs / stands still; `*_fx` bones are created for glow and glass.
- Style: clean plates with light upper edges, round parts as stepped boxes, only LEDs, screens and fire glow. No noise.
- A model with glass must be listed in `GeoLayers.GLASS`. The blockstate model only carries the particle texture.
- The grow tent model is drawn by the lower half; a lower half without an upper one is legal (old worlds) and drawn half as high.
- Look at it without the game: `python3 tools/geo_machines.py preview <folder> [name ..]` (four views per model).

## Coca plantation (`gen_plantation.py`): how to build something that looks good and works

- The first version, one fenced rectangle, was rejected as ugly. What works: several jigsaw pieces, outlines from `blob()` and `trail()`, ground in patches of
  related blocks (`ground()` with `noise()`, not random per block), roofs as height fields of half blocks (`roof()`), leaves and vines over the edges, and
  cells that are not set, so the jungle stays between everything.
- Villagers (all seen in the simulation, skill `server-tests`): 2 blocks of air with a carpet are too low for them; they climb over a fence from anything
  half a block high beside it and get stuck when a beam is above; an opening 2 high counts as a way out, an open trapdoor too; a job site has to be
  within 1.73 blocks of their feet, so no workstation on a table without a step in front.
- Hopper below a drying rack takes only what is dry. The rack needs `Items` with `Slot`, `id`, `count`.

## Village labs (`gen_structures.py`)

Pieces are placed with "known shape" (no neighbour updates): every pane, stair and fence state must already be final. `/place template` does
update shapes, so it can look better than a real village.
