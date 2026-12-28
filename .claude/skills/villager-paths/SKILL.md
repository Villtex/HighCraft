---
name: villager-paths
description: "Villagers who get stuck, lose bed or job, do not come home or drown: causes in their way finding, how to build beds, doors, stairs and furniture for them, and how to check days of life in minutes. Read before placing a bed or job site in a structure and before making a block smaller than a cube."
---

# Villagers find home

The most expensive part of every structure so far. Nearly always the same cause: **they walk to the reachable spot nearest to the bed, and that is behind the wall, not at the door.**

## Rules

1. The way finding looks at 768 cells (`setRequiredPathLength(48)` x 16), then it takes the nearest spot it has seen. Open land, water or a cave floor use them up. So the way from every spot near the house
   to the door has to be short.
2. Nothing to stand on right behind, beside or below the bed and the job site on the other side of a wall. Fill it, make a door there, or leave the wall away (open shelter).
3. All the way round a house there is room to walk at one height, or no room at all.
4. After 1200 ticks without a way they give up bed and job and wander off for good. One bad corner is enough, it only takes days.
5. A closed fence gate is a wall for them (they open doors, not gates): keeps them in or out.
6. No block smaller than a cube where they walk, unless it returns false in `isPathfindable`.

## The job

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

Dev server (skill `server-tests`), normal world. All with `python3 tools/structure_check.py ..`:

| What | How |
|---|---|
| Days of life | `people <x> <z> 40`: 2 to 3 days. Shows spots, "STUCK?" (more than half of the working time at one spot), **no home, no job_site**, dead |
| Do they get to bed from everywhere | `evening <x> <z>`: puts one of them on spots all over the place at dusk. All but one or two is good. Also finds what kills them |
| What stands there | `blocks <x> <z> <y0> <y1>` around the spot where he stands |
| Single templates | `templates <folder> 55` on a flat world, finds bad furniture faster |

- At least four places, always the one with water or a cliff beside it: three of four look fine, the fourth shows the fault.
- 40 % of the time at the own scale or rack is normal, 40 % *beside the house* is not. Work out where the spot lies in the template before changing anything.
- **Bed and job after some days, not only "STUCK?"**: whoever cannot reach his bed forgets it and then wanders off for good. At the water also `tp` them into it at several
  spots and see whether they come out, in a cave `evening`. Three of four places were fine for a long time, only the one with water all around the house showed the faults.
- Someone who sleeps, waits at the rack or cannot reach the last ripe bush also stays at one place: look at where it is before repairing anything.
- "STUCK?" in a village is often old behaviour (same spots without the change): run the same seed with and without it. The world is made new for that, `gamerule spawn_mobs false`,
  `villageLabWeight = 50` in `run/server/config/highcraft-common.toml` for villages with labs. Then compare how long somebody stays in one cell next to the new blocks.
- A template of a lab alone shows "no home" and a chemist standing far outside, also without any change: put the old template beside it under another name in the same folder and compare.
- One place proves nothing: the first one was fairly flat, the next a slope 38 blocks high, the fault with the doors only showed at the seventh.
- Follow villagers by UUID (the script does). By their place in the list they get mixed up from call to call, and somebody who is stuck disappears in the average.
