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
4. Villagers: simulate days at three or four places (below).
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
- **`corner_constraint`** on a pool element (new in 26.x): density functions tested at the corners of the box, `padding` 0 to 8. `level_ground()` asks for solid ground 4 below
  and air 3 above, tall pieces get a narrow range of `overworld/depth`. Without it pieces hung on cliffs and in pits. A start piece that fails means no structure at
  this place: check the distance with `locate` afterwards and adjust `spacing`.
- "Known shape": there are no neighbour updates, fences, vines, panes and stairs need their final state (`connect_fences()`, `vine()`).
- **Trees and bushes come afterwards** and grow on every open grass, dirt, mud or moss block; bushes reach 2 blocks further with their leaves. Open ground: dirt path,
  packed mud, gravel, stone. A dirt path or farmland below a full block turns to dirt.
- **Different look per biome**: one structure per biome (`biomes` takes a single id) with its own start pool, all in one structure set; a structure tag makes
  `/locate structure #..` find any of them. `exclusion_zone` keeps a set away from **one** other set (villages).
- **Farmland needs water within 4 blocks**, dry farmland turns to dirt and our crops drop off (`maintains_farmland` does not hold them). In frozen biomes water
  stays water only below a roof (`well()`, greenhouse). Sand and gravel in y 0 may fall into a cave: sandstone below fences.
- **On a slope** (`tools/gen_terraces.py`): nothing levels the land; ways are `terrain_matching`, everything rigid hangs on them and gets the height of the ground at its entrance, stands on walls (`footing()`)
  and digs into the hill. Several shapes of a piece (up, down, level), each with a `corner_constraint` on `overworld/depth` at the bottom corners: 2 of 4 corners higher or lower than the entrance.
  The odd case goes into the `fallback` pool, it is tried last.
- **Names of the jigsaws**: ways in and ways out need different names. With one name for all (as in the plantation) a path is also hung on by its side, and what belongs beside it has no room.
- A piece inside of the box of another one must fit into it completely, in height as well: no tower on a flat start piece.
- What was really placed: `structures.starts` in the chunk file lists every piece with box and rotation, faster than looking for it.
- **At the water** (`tools/gen_cove.py`): the start piece is turned at random and only tried once, so it has a way out on all four sides and asks for two corners in the sea and two on
  land; the jetty hangs on it and only fits where its corners are in the water. `overworld/depth` x 128 = height of the land above the tested y, `padding` also moves that y down.
  Without `project_start_to_heightmap` the height is absolute (sea: y 62), so piles, hull and deck always fit. `terrain_adaptation` `none`, or `beard_thin` fills up the sea.
- **Below the ground** (`tools/gen_grotto.py`): one template with the entrance on top, `start_height` minus the depth of the ground layer, `terrain_adaptation` `none`. `overworld/depth` at the bottom corners
  keeps the cave below the land. Every open cell gets a shell of two blocks. `liquid_settings` `ignore_waterlogging`, or fences, slabs and roots that replace ground water become springs.
  Springs of water and **lava** are set after the structures, into open stone, granite, diorite, andesite, tuff, deepslate, calcite or dirt: use moss, mud, rooted dirt, cobblestone for what is seen.
  Light at least 1 on every spot to stand on (`light()` works it out and adds glow lichen), or monsters come up. `shell()` twice when something is built into the wall.
- **No rivers**: `level_ground()` only looks at the corners, a river ran right through a camp. `overworld/ridges` at the four corners (`padding` 8) below -0.07: rivers run where it changes its sign.
  Above 0 the same land is `eroded_badlands` instead of `badlands`.
- Several templates in the start pool: count what really stands there at 50 places (`locate` from a grid, `forceload`, `locate poi` or a block); a constraint can sort one biome out unnoticed.
  `execute if biome` fails in chunks that are not loaded, `locate biome` does not.
- A `rigid` element with the processor `minecraft:gravity` (`WORLD_SURFACE_WG`, offset -1 minus the layers below the ground) follows the ground and still keeps an absolute height for its jigsaws.
  Two layers of sand on sandstone below it make a bank where the beach is flooded.
- An unknown block in a template silently becomes air. `convert_data.py --check` compares the names with the block states of the game; newer woods (`pale_oak`, `poplar`) work
  although the templates carry the data version of 1.21.1.
- Fixed seeds (`random.Random(n)`, `nbt.dumps` without a time stamp), so that a file only changes when the design does.

## Villagers in a structure

- In the template: `Xp: 1` keeps the profession until they have found the job site, `Offers` gives them trades of their own (levels above come from the profession).
  Offers must cost more than other villagers pay for the same goods.
- They claim job site, bed and bell on their own. The job site has to be within 1.73 blocks of the centre of the block to their feet: nothing on a table without a step in front.
- Work of their own: a `Behavior` added to the work package (`VillagerGoalPackagesMixin`, `GrowerHarvest`). A running behaviour goes on when the activity changes or a
  player trades, so ask for both in `canStillUse`. Set `WALK_TARGET` again every tick, others overwrite it. Remember all targets without a way
  (`CANT_REACH_WALK_TARGET_SINCE`), not only the last, or they walk to and fro between two.
- What they got stuck on:

| Seen | Why | Instead |
|---|---|---|
| under a deck 2 blocks high | carpet on the ground, 1.94 left, they are 1.95 | no carpet there |
| on the porch, nobody has a bed | flower box right in front of the door; three huts had it and the pictures did not show it | test: both sides of every door are free |
| on the bed, at the wall | window 2 high with an open trapdoor counts as a way out | opening 1 high |
| on the desk, at the railing | from something half a block high they want to climb the fence, a beam is above | wall instead of a fence, or nothing to stand on beside it |
| at a window, pushing | two glass panes on top of each other count as a way out | whole `glass` for windows 2 high, panes only 1 high |
| on a shelf at the wall | wants to the job site behind that wall | something on top of it (pot) |
| beside the house, no job | a post in front of the rack | rack: one side free at the height of the floor |
| on the rack below low eaves | on the rack the head is half a block higher | eaves at least 5 above the ground of the piece |
| beside a stool or barrel, for hours | blocks that are not full count as free: the way leads through them | `isPathfindable` returns false (`LabDecorBlock`, `ShapedDecorBlock`, `MachineBlock`); every new block smaller than a cube needs it |
| in the sea below a jetty, for good | a board of half a block (top slab) leaves a gap, swimming pushes them up into it | whole blocks for decks over water |
| in the sea beside the jetty | from the water they climb only onto a block level with the surface; a slab on the surface counts as two blocks | steps `stage()`: block at the surface, stair one higher, deck |
| in the water below their house, or behind its back wall | right below the bed is the nearest spot, and the way round is too long to be found | no water below the floor (quay of stone), a door on every side they come from |
| in a cave below his house | the way finding gives up after 768 cells, a cave or open land uses them up | short stairs near the house, no corner behind or below the bed, a fence gate (they cannot open it) where he must not go |
| at the wall of a house | window sill of a closed trapdoor counts as a way | none |
| at an azalea | smaller than a block, same as the barrels | none where they walk |
| in a pit with water | they jump down 3 blocks but climb only 1 | `corner_constraint` |

- A fence does not hold them: leaves that grow over it are a staircase. Let them walk like in a village.

## Checking

| What | How |
|---|---|
| Sizes of the pieces | `python3 tools/gen_plantation.py` |
| Vanilla ids | `python3 tools/port/convert_data.py --check` |
| Pieces on flat ground | client scenes `plantation_*` in `ClientTests` (`place template`), `-Pscene=plantation`; `-Pscene=grower` or `grower_<biome>` for the homes |
| **At a real place** | `./gradlew runClientGameTest -Pworld="<seed> <x> <z>"` (five views, about a minute); close up `"-Pviews=<x y z of the camera> <x y z it looks at>; .."` |
| Where they are | dev server with the same `level-seed`: `rcon.py 'execute positioned 0 70 0 run locate structure highcraft:<name>'`, from several positions. `[x, ~, z]` is the place |
| All templates of a folder at once | `tools/structure_check.py templates grower_house 55` on a flat dev server (`level-type=minecraft\:flat`, `generate-structures=false`, or villagers and jobs of generated villages get in the way): bed, job, stuck, dropped crops. Before the real places, it finds more |
| Do the people cope | `tools/structure_check.py people <x> <z>`: 20 seconds are 1 to 3 days; "STUCK?" from half of the working time at one spot. Then who has a bed: `execute as @e[type=villager] run data get entity @s Brain.memories."minecraft:home".value.pos` |
| What stands in their way | `tools/structure_check.py blocks <x> <z> <y0> <y1>` |
| Templates | `PlantationTests.plantationTemplates`: `growerHouseTemplates`: counts racks, beds, people, offers, crops on the right soil, water near farmland, free doors, chest loot. One template per few ticks: the light of the last one is still there in the same tick, and crops in the dark disappear |

- After a change of worldgen the dev server needs a new world, old chunks stay: other `level-name` in `server.properties` (or another `level-seed` for new places). Environment of the client tests and the server: skill `server-tests`.
- **Bed and job after some days, not only "STUCK?"**: whoever cannot reach his bed forgets it and then wanders off for good; `people` does not show that. At the water also `tp` them into it at several
  spots and see whether they come out, in a cave to spots all over the floor in the evening: do they get to bed? (`x + 0.5`, not `{x}.5`: below 0 that is the next block, he suffocates.) Three of four places were fine for a long time, only the one with water all around the house showed the faults.
- Someone who sleeps, waits at the rack or cannot reach the last ripe bush also stays at one place: look at where it is before repairing anything.
- "STUCK?" in a village is often old behaviour (same spots without the change): run the same seed with and without it. The world is made new for that, `gamerule spawn_mobs false`,
  `villageLabWeight = 50` in `run/server/config/highcraft-common.toml` for villages with labs. Then compare how long somebody stays in one cell next to the new blocks.
- Village labs with things only Fabric has: `furniture.labs()` adds them to the template of `gen_structures.py`.
- A template of a lab alone shows "no home" and a chemist standing far outside, also without any change: put the old template beside it under another name in the same folder and compare.
- Entities of our own in a template: positions inside the entity must be relative, turn them in `rotate` and `mirror`. The game mirrors before it turns the blocks, but calls `rotate` first (`HangingCable`).
- One place proves nothing: the first one was fairly flat, the next a slope 38 blocks high, the fault with the doors only showed at the seventh.
- Follow villagers by UUID (the script does). By their place in the list they get mixed up from call to call, and somebody who is stuck disappears in the average.
