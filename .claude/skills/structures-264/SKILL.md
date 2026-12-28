---
name: structures-264
description: "Design, build and check generated structures (jigsaw, NBT templates from Python) for Fabric 26.4.1: looks, blending into the landscape, villagers who live there, pictures and simulation. Read before making or changing any structure or building."
---

# Structures for 26.4.1

Model: the coca plantation, `tools/gen_plantation.py` (Fabric only). A ruin made from the whole thing (distance to the blast, then drop what hangs in the air): `wreck()` in `tools/gen_caravan.py`. Many small variants from few parts: the homes of growers,
`tools/gen_grower_house.py` (house shape x garden x style of the biome, `mirror`). Village labs: `tools/gen_structures.py` (both versions). No Java is needed for a structure.

## Order of work

1. **Look for references first** (WebSearch: how builders do this in this biome, how the real thing looks) and write down shape, palette, landmark, story. The
   first plantation, one fenced rectangle with two houses and three straight terraces, was thrown out by the user: "sieht scheisse aus".
2. Decide what is one piece and what is not (below), then write the pieces, coarse shapes before details.
3. Pictures: pieces on flat ground **and** at two real places. Look at them, repair, repeat. Show the user a picture as soon as the overall shape stands,
   not after the last test.
4. How it sits in the land: skill `structure-terrain`. Villagers: simulate days at three or four places, skill `villager-paths`.
5. Server test per template, build, README, NOTES.

## What looks good

- **No box.** No edge straight for more than about 7 blocks, no fence around everything, no symmetry. Outlines from `blob()` (uneven ellipse) and `trail()` (winding band).
- **The landscape stays.** Cells that are not set keep the terrain: leave holes in fields and gaps between the pieces, trees grow there by themselves.
- **Several pieces at different heights** instead of one big plate: a yard, paths, plots, houses. Fields that follow the slope look like terraces for free.
- **Ground in patches**: 3 or 4 related blocks chosen by smooth `noise()`. A random block per cell looks like static. Moss carpet towards the edges.
- **Roofs** carry the look. `roof()` takes a height per cell and builds it from half blocks: `swell()` is flat at the eaves and steep at the ridge; `saddle()` swings up
  to the gables, `cone()` for round huts, two shapes joined by `max` give an L. Overhang 1 to 2, darker `trim`, two similar woods, leaves on one corner (`overgrow()`).
- **Every house its own shape**, not one shape in other colours. Then depth: stilts on stone feet, braces, porch, railing, posts at the corners, a course of stone or
  mud below the boards, shutters, flower boxes, chimney with a campfire, a lantern below the tip of the gable.
- One landmark (the giant tree) and one thing to find (chest on its platform). Something of what is done there lies around: racks, hay, baskets, firewood.
- Green comes last: `shrubs()` around the edge, `vines()` on outer leaves. No neon (lime carpet) and no single odd wood (mangrove red) in a brown roof.

## Pieces and worldgen files

`files()` in the generator writes all of them, `convert_data.py` calls it: `structure/<name>/*.nbt`, `worldgen/template_pool`, `worldgen/structure` (`minecraft:jigsaw`),
`worldgen/structure_set`, `tags/worldgen/biome/has_structure`, chest loot. Templates keep block names and data version of 1.21.1 (`Template`), the game converts them.

- Ground block = y 0 of the template, people stand at y 1 (`start_height` 0, `WORLD_SURFACE_WG`).
- `rigid`: stays as built, `beard_thin` levels the land below its whole box. `terrain_matching`: every column goes to the surface, for paths and fields; only for things
  that work column by column (a scarecrow yes, a roof no).
- `single_pool_element` places the air of the template (`clear()` where the land may be higher), `legacy_single_pool_element` leaves air out.
- Connections: jigsaws in the ground at the edge of the box (`connect()`). A child must fit completely outside of all other boxes. Work out the boxes on paper: the
  four paths carry hut left and field right at different distances (pinwheel), so each quarter has room for both. `max_distance_from_center` is at most 80 here.
- "Known shape": there are no neighbour updates, fences, vines, panes and stairs need their final state (`connect_fences()`, `vine()`).
- **Trees and bushes come afterwards** and grow on every open grass, dirt, mud or moss block; bushes reach 2 blocks further with their leaves. Open ground: dirt path,
  packed mud, gravel, stone. A dirt path or farmland below a full block turns to dirt.
- **Different look per biome**: one structure per biome (`biomes` takes a single id) with its own start pool, all in one structure set; a structure tag makes
  `/locate structure #..` find any of them. `exclusion_zone` keeps a set away from **one** other set (villages).
- **Farmland needs water within 4 blocks**, dry farmland turns to dirt and our crops drop off (`maintains_farmland` does not hold them). In frozen biomes water
  stays water only below a roof (`well()`, greenhouse). Sand and gravel in y 0 may fall into a cave: sandstone below fences.
- **Names of the jigsaws**: ways in and ways out need different names. With one name for all (as in the plantation) a path is also hung on by its side, and what belongs beside it has no room.
- A piece inside of the box of another one must fit into it completely, in height as well: no tower on a flat start piece.
- An unknown block in a template silently becomes air. `convert_data.py --check` compares the names with the block states of the game; newer woods (`pale_oak`, `poplar`) work
  although the templates carry the data version of 1.21.1.
- Fixed seeds (`random.Random(n)`, `nbt.dumps` without a time stamp), so that a file only changes when the design does.
- Where it may stand, slopes, water, caves, rivers: skill `structure-terrain`.

## People

- In the template: `Xp: 1` keeps the profession until they have found the job site, `Offers` gives them trades of their own (levels above come from the profession).
  Offers must cost more than other villagers pay for the same goods.
- Beds, job sites, what they get stuck on, how to check it: skill `villager-paths`. Read it **before** placing beds, doors and furniture, it saves hours.

## Checking

| What | How |
|---|---|
| Sizes of the pieces | `python3 tools/gen_plantation.py` |
| Vanilla ids | `python3 tools/port/convert_data.py --check` |
| Pieces on flat ground | client scenes `plantation_*` in `ClientTests` (`place template`), `-Pscene=plantation`; `-Pscene=grower` or `grower_<biome>` for the homes |
| **At a real place** | `./gradlew runClientGameTest -Pworld="<seed> <x> <z>"` (five views, about a minute); close up `"-Pviews=<x y z of the camera> <x y z it looks at>; .."` |
| Where they are | dev server with the same `level-seed`: `rcon.py 'execute positioned 0 70 0 run locate structure highcraft:<name>'`, from several positions. `[x, ~, z]` is the place |
| All templates of a folder at once | `tools/structure_check.py templates grower_house 55` on a flat dev server (`level-type=minecraft\:flat`, `generate-structures=false`, or villagers and jobs of generated villages get in the way): bed, job, stuck, dropped crops. Before the real places, it finds more |
| Do the people cope, do they get home | skill `villager-paths` |
| Does it fit into the land, how often does it come | skill `structure-terrain` |
| What stands at a spot | `tools/structure_check.py blocks <x> <z> <y0> <y1>` |
| Templates | `PlantationTests.plantationTemplates`: `growerHouseTemplates`: counts racks, beds, people, offers, crops on the right soil, water near farmland, free doors, chest loot. One template per few ticks: the light of the last one is still there in the same tick, and crops in the dark disappear |

- After a change of worldgen the dev server needs a new world, old chunks stay: other `level-name` in `server.properties` (or another `level-seed` for new places). Environment of the client tests and the server: skill `server-tests`.
- Village labs with things only Fabric has: `furniture.labs()` adds them to the template of `gen_structures.py`.
- **Pillagers and other mobs in a template** (`gen_villa.py`): worldgen calls `finalizeSpawn` for them, which overwrites what they hold (`place template` does not, a test needs `setFinalizeEntities(true)`). What must stay goes into `Tags`,
  code reads it at `ENTITY_LOAD` (`ArmedNpcs.GUARD`). `PersistenceRequired`, or they despawn. More of them later: `spawn_overrides` of the structure as in `pillager_outpost.json`.
- **Powered rails** need real power in the template (redstone block in the floor, reaches 8 rails further), or the first change beside them switches them off. End of the line: plain rail, then an unpowered powered rail as a brake with a button
  above it. A test must place with `UPDATE_SKIP_ON_PLACE` like worldgen, or rails lose their power while the template is being placed. A full block behind the brake pushes the cart off by itself (`tunnel()` in `gen_villa.py`).
- Doors: nothing in front and behind, not even a carpet, the template test checks it.
- Entities of our own in a template: positions inside the entity must be relative, turn them in `rotate` and `mirror`. The game mirrors before it turns the blocks, but calls `rotate` first (`HangingCable`).
