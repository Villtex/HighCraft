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
| `plants3d.py` | crop models except cannabis (also hops with trellis and vines, Fabric only), their textures and blockstates **of the Fabric version** (called by `convert_data.py`, lies over the converted ones) |
| `strains.py` | cannabis of the Fabric version: strains, plants, textures, icons, bud in the hand, tags, advancements, texts (called by `convert_data.py`) |
| `fabric_items.py` | everything of the items only Fabric has: icons, GUI, models, recipes, texts (called by `convert_data.py`; `preview <file.png>`). New ids also go into `FABRIC_ONLY` of `ServerTests`. Tags: only the new values, `add` appends them |
| `balance.py` | how long machines take, what recipes need, what plants and the grow tent give in the Fabric version; changes the converted files and stops when a recipe is not what its table expects |
| `junkie_book.py` | the Junkie's Handbook (Fabric only): chapters and texts, recipes from the recipe files, icon, GUI; runs last in `convert_data.py` |
| `furniture.py` | furniture (Fabric only, called by `convert_data.py`): textures, models, blockstates, recipes, loot, tags, texts; `preview <file.png>`. The model for new blocks of the Fabric version |
| `power.py` | power supply (Fabric only, called by `convert_data.py`): cables, panels, batteries, fuse box, screens, recipes, loot, tags, texts; `preview <file.png>`. The big devices are GeckoLib models in `geo_machines.FABRIC`; two blocks high: list `TALL` |
| `smokables.py` | joints, cigarettes, cigars, pipes, lighter, bong and smoke **of the Fabric version** (called by `convert_data.py`) |
| `snus.py` | the round Garant Extreme can (Fabric only, called by `fabric_items.py`; `preview <file.png>`): how to make round JSON item models |
| `alcohol.py` | beer, wine, spirits (Fabric only, called by `convert_data.py`; `preview <file.png>`): icons, recipes, drops, wild plants, trades, advancements, texts. Drops and worldgen of a new plant are copied from an old one (`renamed`), a short way to a new crop |
| `bottles.py` | the bottles: models, labels, icons (`preview <file.png>`); letters from `lettering.json` |
| `cigarette_pack.py` | the Marlboro Red pack (Fabric only, called by `fabric_items.py`; `preview <file.png>`): print on a folded box, open lid, countable contents |
| `bic_lighter.py` | the black BIC lighter (Fabric only, called by `smokables.py`; `preview <file.png>`): walls around an oval (`wall`, sides of equal length, so the print is not stretched), sheet metal with holes |
| `gen_lang.py` | `en_us` |
| `gen_data.py` | recipes, loot, tags, worldgen, advancements; calls `gen_structures.py` (village labs as NBT via `nbt.py`) |
| `gen_plantation.py` | coca plantation (Fabric only, called by `convert_data.py`): skill `structures-264` |
| `gen_grower_house.py` | homes of single growers, one per biome (Fabric only, called by `convert_data.py`): skill `structures-264` |
| `gen_addon.py` | Create add-on |
| `glock.py` + `mesh.py` | the Glock, Fabric only: `model`, `sounds`, `preview <folder>`; its JSON files are merged by `convert_data.py` |
| `gen_sounds.py` | .ogg files and `sounds.json`; needs ffmpeg, only to change a sound |

- **A new item or recipe also belongs into `SECTIONS` of `junkie_book.py`**, otherwise `convert_data.py` stops with `missing in the junkie handbook`. Changed behaviour: check the texts there.
  Two crafting grids only stand side by side if they have the same number of rows. Every topic has to fit on two pages (`lengths()` is checked in the scene, it lists all that are too long; a recipe that goes from 3 to 4 ingredients takes a second row): short facts (`* `, one line is about 27 letters), jokes only on the yellow notes (`! `). Titles of chapters: at most 13 letters (checked). Look at it: `-Pscene=junkiebook` (pictures of all pages).
- `gen_data.py` and `gen_assets.py` wipe their output folders first: regenerate, do not patch.
- `gen_data.py` rewrites the village lab `.nbt` files with a new gzip timestamp: if their content did not change, `git checkout` them.
- Item textures are 32x32, block textures 16x16. Item models come from `gen_items()`; 3D held models use `neoforge:separate_transforms`
  (the converter turns that into the 26.4 form).
- Every uniform used in `drugs.fsh` must be listed in `gen_shaders()` (1.21.1 only).
- New goods that carry quality belong into the item tag `quality_goods` (premium prices).

## Plant models (`plants3d.py`, Fabric only)

1.21.1 keeps the plants of `gen_assets.py`/`models3d.py`: its model format cannot do this (one axis, steps of 22.5 degrees).

- Look at it without the game (2 s): `python3 tools/plants3d.py preview <folder> [tobacco|poppy|coca|mushroom ..]` writes the
  textures, all stages, a close-up of the last one, and prints the number of faces. In the game: `-Pscene=plants`.
- Building blocks of `Plant`: `leaf` (bent in parts **or** folded along the midrib, both together gape at the corners), `limb`/`path` (stems),
  `block`, `round` (eight-sided, four boxes with two sides each), `card` (crossed pictures), `sheet` (one flat piece, tip = top of the texture).
- Leaves stand at the golden angle (`GOLDEN`), `Plant(seed)` makes every run the same.
- Stems start at y -1: farmland is one pixel lower than a block. The tall cannabis needs its stem at 8/8 where the halves meet, because each half
  is turned on its own by the blockstate.
- At most about 400 faces per block, a plantation draws hundreds of them (ripe cannabis is above that: up to 520). Few faces: sheets instead of boxes, no hidden sides.
- The wild plants and the grow tent (scaled to 0.66) draw the same models. The item of the wild poppy uses the texture `block/poppy_petal`.

### Cannabis (`strains.py`)

- `python3 tools/strains.py preview <folder> [strain ..]` (5 s): `strains.png` all ripe plants, `strain_textures.png` textures and icons; with up to three names also stages and close-ups.
  In the game: `-Pscene=strains`.
- One set of models per habit (`HABITS`: indica, hybrid, sativa) in `models/block/cannabis/`, the strains are children that only bring textures.
- Handbook (icon, `textures/gui/strain_handbook.png`, recipe, texts) is in there too, and a picture of each plant for its page (`portrait`, `textures/gui/strain/<id>.png`, 7 KB each).
  The screen has room for 8 strains per generation (row of the collection, bookmarks) and for 5 crosses per strain.
- New strain: an entry in `STRAINS` and one with the same id in `Strain.java`; `StrainTests.generatedFilesMatch` compares them. Everything else is generated.
- Flowers (`flower`) are a thin dark core clad in cut-out sheets like the scales of a cone. A thick core shows as boxes; random light pixels all over turn the texture into noise,
  every calyx needs its dark edge.
- Cannabis textures are 32x32 (narrow leaflets), the preview reads any size.

## Furniture (`furniture.py`, Fabric only)

- `box()` works out the uv from the place in the block, so a texture is a plain picture of the block from above, the front or the side. `mirrored()` for right ends, `drum()` for round parts.
- Colours: one model per shape, a child model per colour that only changes the texture. `sofa_<shape>_<colour>` are 96 small files and need no client code.
- Round things of a few flat layers look like a pile. A round bottom (`drum`) and a leaning back that gets narrower in five or more steps looked like a bean bag.

## Round things from JSON (`smokables.py`, Fabric only)

- Look at it without the game (1 s): `python3 tools/smokables.py preview <folder>` (glass is drawn opaque there, judge it in the game: `-Pscene=smoke_bong`).
- `Round.loft` (profile of distance and radius, slanted plates: smooth cones and bulbs, one side only), `drum` (cylinder with lids). Glass: never use the texture with the
  reflections for a lid.
- Things that glow: `light_emission` on the element **and** `shade_direction_override: up`, otherwise the sides are dark brown (blocks; items: see `client-render-264`).
- Burning down: item definition `using_item` -> `range_dispatch` on `use_duration` (counts ticks upwards). A model with another `display` can sit at the mouth
  while it is used. Texts that differ from 1.21.1: `LANG` in `fabric_items.py`.
- Third-person `display` values are worked out, not tried: arm pivot (-5, 2, 0) px and its angles, then X -90, Y 180, translate (1, 2, -10) px, then the display
  (translate, Rx Ry Rz, scale, minus 8). Solve for the point that has to touch the face. The left hand is mirrored by the game.
- `item_frame` (`fixed`): `[90, 45, 0]` lays something that points along z diagonally into the frame.

## GeckoLib machine models (`geo_machines.py`)

- Output: `geo/block/<id>.geo.json`, `animations/block/<id>.animation.json`, `textures/geo/<id>.png` + `_glow` (additive, only while running) +
  `_glass` (translucent). Not in `textures/block`, or they end up in the atlas.
- A machine only Fabric has: function in `geo_machines.FABRIC` instead of `MODELS` (so `gen_assets.py` leaves 1.21.1 alone); everything else (screen, block model, loot, recipes, trade, tags) as in
  `fabric_items.rosin_press`. Java: the `switch`es over `MachineType` and `Kind` show up as compile errors, but `ModBlockEntities.processing` has a `default`, and the lists in `ModCapabilities`,
  `HighCraftClient` (screen, renderer) and `HighCraftJeiPlugin` do not. Tests: `MachineScenes.GEO` and `RUNNING`, recipe counts in `MachineTests` and `JeiScenes`, offers in `WorldTests`.
- `digits` needs a front at least 4 pixels high (8 texels), or the numbers are cut off.
- Coordinates are block pixels as in vanilla models (front = north); `geo.py` mirrors x and flips rotation signs for GeckoLib.
- Several machines: `fabric_items.machine_block(name, layout, pattern, key)` makes screen, block, drop and recipe. A new slot layout goes into `tex_blocks.MACHINE_LAYOUT` from the Fabric generator
  (`passive`: no energy bar), same numbers as in `MachineType`.
- `tube(bands=..)` tints the shaded base colour: a band much brighter than the base turns green or grey. Brass on copper is a `round` of its own.
- Bones `lit_*` / `idle_*` are only visible while the machine runs / stands still; `*_fx` bones are created for glow and glass.
- Style: clean plates with light upper edges, round parts as stepped boxes, only LEDs, screens and fire glow. No noise.
- A model with glass must be listed in `GeoLayers.GLASS`. The blockstate model only carries the particle texture.
- Bigger than one block: use coordinates outside of 0..16 (`breeding_station`: -16..32, the block entity is in the middle), add the name to `bigger` in `GeoMachineRenderer`, scale `display` of the item down, own
  camera in `_preview`. Java: `BreedingStationBlock` (a `part` property, `updateShape` lets all parts follow each other, only the middle drops the item, all others forward to it). Up to 1400 quads are fine.
- The grow tent model is drawn by the lower half; a lower half without an upper one is legal (old worlds) and drawn half as high.
- Look at it without the game: `python3 tools/geo_machines.py preview <folder> [name ..]` (four views per model).

## Round item models from JSON (`snus.py`)

- Side: 32 flat panels turned around y (`rotation` with `axis`/`angle`), each shows its strip of one picture. Rounded edges: panels tilted with `x` and turned with `y` together.
- Lid and bottom: one square face with a round, cut-out picture; two on different heights make a sunken label. Item pictures up to 1024 wide work and get mipmaps.
- The game has no gloss: paint sheen, rim shadow and seam into the picture, and black not below about 36.
- Pose in the item frame for something lying flat (top = lid): `fixed` rotation `[-90, 180, 0]`, translation z about -8 times the scale; without it the thing hides in the wall.

## Bottles with labels (`bottles.py`)

- `Round.loft` on an outline of (height, radius), the label is a second loft 0.03 px in front with a picture that goes once around (transparent at the back, front at the middle = north). Plates gape where the
  radius changes a lot: small steps (`fine`) and plates 0.02 wider. `v=(16, 0)`, or the picture stands on its head.
- Text: `Print.text` with the outlines in `lettering.json` (Lobster, Liberation Serif, both OFL), because fonts differ between containers. More letters: flatten them with fontTools the same way.
- `plants3d.picture` reads square textures only: stretch others for the preview.
- Upright in the hand: third person `rotation [78, 0, 0]`, first person y about 6.

## Boxes with print and countable contents (`cigarette_pack.py`)

- One picture per side in a fixed number of pixels per block pixel (`PX`), so the print lines up around the edges. Oblique cuts: the side as one flat face with a transparent part, plus a thin
  tilted box as the cut edge.
- A part that is folded open: turn the middle of each box around the hinge, then the box around its own middle (`Parts.put(lid=True)`); an element has only one rotation.
- Contents that can be counted: item definition `composite` with one `range_dispatch` per row on a property of our own (`client.CigaretteCount`, registered in
  `BuiltInClientRegistries.RANGE_SELECT_ITEM_MODEL_PROPERTY_TYPE`), `minecraft:empty` as fallback.
- Third person, upright with the front (south) away from the player: rotation `[72, 180, 0]`; positive z of the translation is up there.
- `plants3d.picture` only reads square pictures: resize others for the preview.
- Lettering: own polygons for wordmarks, `ImageFont.load_default(size)` for small print (comes with Pillow, no font file needed).

## Detailed meshes (`mesh.py`, used by `glock.py`)

- For models that boxes cannot show. Solids are lofts (rings along an axis), `plate` (side view with rounded edges) and `turned` (lathe parts) in millimetres; they may overlap, no
  boolean operations: cut a hole by splitting the loft (ejection port). Output: `gun/<name>.obj` with one group per moving part, opens in Blender.
- One `paint(material, position, normal, edge, shade)` colours all texels by their place in space (lettering, serrations, grip pattern); wear and shadows come from a voxel picture.
  Minecraft draws dark: colours around 90 look black in the game, below 50 all detail is gone.
- Parts that move apart must not throw shadows on each other (`SHADOWS`).
- `glock.py preview` takes 15 s and is close to the game. The 512x512 copy of the texture is for icons and other players' hands: there are no mipmaps for such textures.
- JSON of Fabric-only content: `files()` in the generator, merged in `convert_data.py` like `trades.files()`. Binary files go to `fabric/src/main/resources`.

## Village labs (`gen_structures.py`)

`generator()` puts one with coal,
`hang(t, a, b)` a hanging cable as an entity (heights of the plugs: `PLUGS`, tests `hangingCablesIn..`; it sags, so look at a picture for what it goes through). All only for Fabric templates.

Pieces are placed with "known shape" (no neighbour updates): every pane, stair and fence state must already be final. `/place template` does
update shapes, so it can look better than a real village.
