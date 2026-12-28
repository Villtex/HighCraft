---
name: structure-terrain
description: "Fit generated structures into the real land of 26.4.1: slopes, beaches and sea, caves, rivers, corner_constraint, how often and in which biomes they come. Read before writing the worldgen files of a structure or when one floats, is buried, flooded or missing."
---

# Structures and the land

Tried with six structures (cove, caravan, grotto, terraces, plantation, villa). The code is in `tools/gen_*.py`, each `files()` shows its constraints.

## Where it may stand

- **`corner_constraint`** on a pool element (new in 26.x): density functions tested at the corners of the box, `padding` 0 to 8. `level_ground()` asks for solid ground 4 below
  and air 3 above, tall pieces get a narrow range of `overworld/depth`. Without it pieces hung on cliffs and in pits. A start piece that fails means no structure at
  this place: check the distance with `locate` afterwards and adjust `spacing`.
- **On a slope** (`tools/gen_terraces.py`): nothing levels the land; ways are `terrain_matching`, everything rigid hangs on them and gets the height of the ground at its entrance, stands on walls (`footing()`)
  and digs into the hill. Several shapes of a piece (up, down, level), each with a `corner_constraint` on `overworld/depth` at the bottom corners: 2 of 4 corners higher or lower than the entrance.
  The odd case goes into the `fallback` pool, it is tried last.
- **At the water** (`tools/gen_cove.py`): the start piece is turned at random and only tried once, so it has a way out on all four sides and asks for two corners in the sea and two on
  land; the jetty hangs on it and only fits where its corners are in the water. `overworld/depth` x 128 = height of the land above the tested y, `padding` also moves that y down.
  Without `project_start_to_heightmap` the height is absolute (sea: y 62), so piles, hull and deck always fit. `terrain_adaptation` `none`, or `beard_thin` fills up the sea.
- **A cellar below a house on levelled land** (`tools/gen_villa.py`): a second rigid piece, hung on with vertical jigsaws (`down_south` in the ground layer of the house, `up_south` in the top layer of the cellar,
  `joint` `aligned`, so both are turned the same way). A rigid child takes over the ground level of its parent (`ground_level_delta` 9 in the chunk file), so `beard_thin` levels at the ground of the house and digs nothing around the cellar.
  It also holds everything of the house that lies below its y 0, a deep pool for example. Same x and z in both pieces, the cellar must lie completely below the box of the house.
- **Below the ground** (`tools/gen_grotto.py`): one template with the entrance on top, `start_height` minus the depth of the ground layer, `terrain_adaptation` `none`. `overworld/depth` at the bottom corners
  keeps the cave below the land. Every open cell gets a shell of two blocks. `liquid_settings` `ignore_waterlogging`, or fences, slabs and roots that replace ground water become springs.
  Springs of water and **lava** are set after the structures, into open stone, granite, diorite, andesite, tuff, deepslate, calcite or dirt: use moss, mud, rooted dirt, cobblestone for what is seen.
  Light at least 1 on every spot to stand on (`light()` works it out and adds glow lichen), or monsters come up. `shell()` twice when something is built into the wall.
- **No rivers**: `level_ground()` only looks at the corners, a river ran right through a camp. `overworld/ridges` at the four corners (`padding` 8) below -0.07: rivers run where it changes its sign.
  Above 0 the same land is `eroded_badlands` instead of `badlands`, and the **sparse jungle** only exists there: with this rule 0 of 28 villas stood in it. For both signs use `overworld/ridges_folded` above -0.79
  (rivers at -1, the same distance of 0.07), as in `gen_villa.py`. Such "variant" biomes: `MIDDLE_BIOMES_VARIANT` in `OverworldBiomeBuilder`. Always check with `locate` that every biome of the tag really has the structure.
- A `rigid` element with the processor `minecraft:gravity` (`WORLD_SURFACE_WG`, offset -1 minus the layers below the ground) follows the ground and still keeps an absolute height for its jigsaws.
  Two layers of sand on sandstone below it make a bank where the beach is flooded.
- **Magma in ponds**: after the structures the game puts magma blocks into the beds of all water that lies more than 2 below the land (feature `underwater_magma`), a hermit burned in his own pond.
  Magma needs a full block below it: `no_magma(t)` in `gen_plantation.py` puts half a block under every bed. Call it last.

## Which way for which place

| Place | `terrain_adaptation` | Pieces | Example |
|---|---|---|---|
| fairly flat land | `beard_thin` | one rigid piece, ground at y 0 | caravan, homes of growers |
| hills, a village | `beard_thin` | rigid yard and huts, `terrain_matching` paths and fields | plantation |
| slope | `none` | `terrain_matching` ways, rigid pieces with walls of their own, several shapes | terraces |
| beach and sea | `none` | absolute heights | cove |
| house with a cellar | `beard_thin` | rigid house, rigid cellar below it | villa |
| below the ground | `none` | one template, entrance and cave | grotto |

`beard_thin` and a piece of several levels do not go together: the land is levelled to the lowest ground of the box, behind it a ditch stays.

## Checking (dev server with a normal world, a new `level-name` after every change)

| What | How |
|---|---|
| How far to the next one | `locate` from eight positions with `rcon.py`; very rare structures of this mod: 700 to 6700 blocks |
| Biomes, pieces, share of the variants | `tools/structure_check.py places highcraft:<name> [highcraft:chemist]`, 100 seconds. A constraint can sort out a biome or a piece unnoticed: the tower of the terraces was missing at half of the places, caravans in badlands at all |
| Why a piece is missing | the list of pieces from `places`; the boxes on paper; a jigsaw name used for ways in and out; a piece inside of another box that is too high |
| How it looks | `-Pworld` pictures at **two** places (skill `structures-264`) |
| Water where none belongs | `blocks` on the level of the floor |

- `execute if biome` and `if predicate` with `light` gave wrong answers without an error (chunk not loaded, other format). Always try a command on a case with a known answer first.
