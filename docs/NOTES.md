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

## Content only the Fabric version has

- **Glock, switch, 9mm rounds** (user, 2026-12-27): `tools/glock.py` (mesh, texture, sounds, data), `GunItem`, `GunRenderer`, `GunClient`.
  Ctrl+F for the Glock and all swords (`#minecraft:swords`): `Inspect`. The user asked for a very realistic model,
  so it is a mesh with its own renderer and not a GeckoLib model made of boxes. Shots hit at once on the server without lag compensation.
- **Armed NPCs** (user, 2026-12-27): a quarter of the dealers, growers and chemists carries a Glock and defends himself (`ArmedNpcs`, config `npcGlockChance`); chosen by the
  UUID, nothing is saved. Very few meetings with a junkie are a robbery (`junkieRobberyChance`, 3 %): `Talk.trap`, only known to the server, `MeetingVillager.rob`.
- The ids are listed in `ServerTests.FABRIC_ONLY`, everything else still has to equal 1.21.1.
- **Everyday helpers** (user, 2026-12-27): fanny pack, dealer phone and eye drops exist only on Fabric. The phone and the reload key need packets, the only ones of the mod.
  Messages are not signed and not part of the chat report system; blocked players and accounts without chat are respected on the client.
- **Crack, mushroom chocolate, nicotine pouches and their can** (user, 2026-12-28): `tools/fabric_items.py`, the can `tools/snus.py`, `SnusCanItem`. The can shows the real brand
  Garant Extreme because the user asked for it, drawn by the generator, no picture of the maker is used. Ten cans become a roll by using shrink wrap, because a
  crafting grid has nine slots and cans with contents do not stack (`SnusRollItem`). Villages do not trade these goods, only the strangers on the phone.
- **Placed cans and rolls** (user, 2026-12-28): one block without an item (`SnusCansBlock`), its block entity holds the stacks with position and angle, the shape is made of them
  (`dynamicShape`). Sneaking is needed, because a normal right-click on the ground has to take a pouch.
- The pipes look into the off hand first (1.21.1 ignores it), because the glass pipe has two fillings now.
- **Meetings** (user, 2026-12-27): whoever waits at a meeting point is `highcraft:meeting_villager`, a villager of our own that is never saved. The deal is
  saved with the messages and brings him back. A real villager would stay behind as a free one, or lose his village.
- **Recipe book** (user, 2026-12-28): the first dose unlocks all recipes; in 1.21.1 a recipe only gets there once it was crafted, and those of the machines never.
  Machine recipes are only to look at there, a click does nothing. The grow tent shows its main harvest.
- **Plant models**: Fabric has its own ones (`tools/plants3d.py`, curved leaves, free angles, turned at random per block), 1.21.1 cannot display
  such models and keeps the old ones. Growth, shapes and drops are the same.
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
