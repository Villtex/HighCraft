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
| `gen_addon.py` | Create add-on |
| `glock.py` + `mesh.py` | the Glock, Fabric only: `model`, `sounds`, `preview <folder>`; its JSON files are merged by `convert_data.py` |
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

## Detailed meshes (`mesh.py`, used by `glock.py`)

- For models that boxes cannot show. Solids are lofts (rings along an axis), `plate` (side view with rounded edges) and `turned` (lathe parts) in millimetres; they may overlap, no
  boolean operations: cut a hole by splitting the loft (ejection port). Output: `gun/<name>.obj` with one group per moving part, opens in Blender.
- One `paint(material, position, normal, edge, shade)` colours all texels by their place in space (lettering, serrations, grip pattern); wear and shadows come from a voxel picture.
  Minecraft draws dark: colours around 90 look black in the game, below 50 all detail is gone.
- Parts that move apart must not throw shadows on each other (`SHADOWS`).
- `glock.py preview` takes 15 s and is close to the game. The 512x512 copy of the texture is for icons and other players' hands: there are no mipmaps for such textures.
- JSON of Fabric-only content: `files()` in the generator, merged in `convert_data.py` like `trades.files()`. Binary files go to `fabric/src/main/resources`.

## Village labs (`gen_structures.py`)

Pieces are placed with "known shape" (no neighbour updates): every pane, stair and fence state must already be final. `/place template` does
update shapes, so it can look better than a real village.
