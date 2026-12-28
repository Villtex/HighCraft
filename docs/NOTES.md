# Notes: limits, decisions, measurements

Tasks belong into `docs/TODO.md`.

## Differences to 1.21.1 that the new version forces

- **Trades are data** (26.x has no event for them). Offers can be changed by data packs.
- **Wandering trader**: 26.x draws two rare offers instead of one, so ours come up a little more often.
- **Wild cannabis** also grows in the new biomes dappled forest and pale garden, they are in the common tag `is_tree/deciduous`.
- **Old worlds**: `OldChunkUpgrade` and the price correction for villagers from before 1.4.0 are left out, there are no such worlds.
- **Create add-on**: no Create for 26.x, not ported.
- **Worlds from the NeoForge version** are not a goal: loader data (player attachments, mod registry data) does not carry over. Ids and
  names of saved values stay the same anyway, where it costs nothing.
- **Sleeping on meth**: by day the vanilla message ("only at night") comes first, 1.21.1 always showed ours. Sleeping is refused either way.
- **Soil**: coca and wild plants also accept pale moss, which 1.21.1 did not have.
- **Fuel**: burn times come from the item component `cooking_fuel` instead of a list, values as in the furnace of 26.4.
- **Water of the grow tent** counts in droplets inside, fractions of a mB are lost when the world is saved.
- **Hangover and milk**: 1.21.1 excluded the effects from the milk cure, here they are put back right after drinking (same result, the
  icon is sent again).
- **Purring during a trip**: 26.4 has several cat voices, ours is the classic one.
- Machine recipes in data packs use `{"ingredient": "ns:id", "count": n}` instead of NeoForge's `{"item": .., "count": n}`.

## Content that only the Fabric version has (wish of the user, 2026-12-27)

- **Coca plantation** (`tools/gen_plantation.py`) and the coca harvest of the Growers (`villager/CocaHarvest`). No new ids: professions, blocks and items are the
  known ones. Not ported back to 1.21.1.
- It needs fairly level ground (`corner_constraint`), so on steep land some pieces are missing or the whole plantation is. Distance to the next one in a
  test world: 400 to 1900 blocks.
- Villagers walk around freely as in a village. Checked with 25 people at five places (one in bamboo jungle) for 1 to 3 days each: all alive, nobody stuck.

## Measurements

| What | Value (2026-12-27, cloud container, 4 cores) |
|---|---|
| Errors after the mechanical script | 935 in 84 files |
| `compileJava -Pwip` | 5 s |
| `runGameTest` / `runClientGameTest` | 20 s / 30 s |
| Dev server until `Done` | 15 s |
| `genSources` | 90 s |
| 1024 running machines (128 of each kind), `tick sprint` | 1.21.1: 0.21 to 0.37 ms per tick, Fabric: 0.20 to 0.33 ms (empty world 0.02 ms on both) |

## Observations

- 26.4 changed or removed members in 1063 classes since 26.3, among them block sounds (data registry), GUI method signatures, client registries,
  command argument types. The skills of the 26.3 repositories were checked against that.
- `Requested post effect does not exist: minecraft:end_of_frame` in the client log is vanilla (a hook for resource packs), harmless.
- The Loom task `runClientGameTest` brings its own virtual display when `CI` is set; `runClient` must be started without `CI`.
- There are no permission rules in `.claude/settings.json`: granting them is the decision of the user.
