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
- **Aiming** (user, 2026-12-29: sneak + right-click): component `aiming` on the item, not saved. A mode and not held, so the right button stays free for shooting; whoever still sneaks switches it off instead of
  shooting. `GunRenderer.aim` works out the way to the eye from the display values in `tools/glock.py`: change `HELD` with them.
- **Armed NPCs** (user, 2026-12-27): a quarter of the dealers, growers and chemists carries a Glock and defends himself (`ArmedNpcs`, config `npcGlockChance`); chosen by the
  UUID, nothing is saved. Very few meetings with a junkie are a robbery (`junkieRobberyChance`, 3 %): `Talk.trap`, only known to the server, `MeetingVillager.rob`.
- The ids are listed in `ServerTests.FABRIC_ONLY`, everything else still has to equal 1.21.1.
- **Furniture** (user, 2026-12-28): `tools/furniture.py`, `SeatBlock` (sitting, colour, rows), `Seat` (the entity below the player). One id per piece, the colour is a block state
  that the item keeps in `minecraft:block_state`. Nothing can stand on the pallet table: it is half a block high, things above it would float. Villagers do not sit.
  In the world only two benches in the yard of the plantation and two stools in every village lab (user, 2026-12-28); the labs of 1.21.1 stay without.
- **Everyday helpers** (user, 2026-12-27): fanny pack, dealer phone and eye drops exist only on Fabric. The phone and the reload key need packets, besides them only the craving display and the drug report.
  Messages are not signed and not part of the chat report system; blocked players and accounts without chat are respected on the client.
- **Advancement `first_high`** (user, 2026-12-28): the title "Bist du schon high?" is German because the user gave it word for word, everything else in the lang file stays English.
- **Crack, mushroom chocolate, nicotine pouches and their can** (user, 2026-12-28): `tools/fabric_items.py`, the can `tools/snus.py`, `SnusCanItem`. The can shows the real brand
  Garant Extreme because the user asked for it, drawn by the generator, no picture of the maker is used. Ten cans become a roll by using shrink wrap, because a
  crafting grid has nine slots and cans with contents do not stack (`SnusRollItem`). Villages do not trade these goods, only the strangers on the phone.
- **Pack of cigarettes** (user, 2026-12-28: high detail, Marlboro Red, holds as many as a real one): `tools/cigarette_pack.py`, `CigarettePackItem`, 20 pieces. The real brand because the user
  asked for it, drawn by the generator, no picture of the maker is used. It takes one out instead of smoking from the pack, so the animation is the one of the cigarette. What can and pack share: `CaseContents`.
  Crafted empty; the creative tab has an empty and a full one.
- **BIC lighter** (user, 2026-12-28: a good black BIC): only looks and name of `highcraft:lighter` (`tools/bic_lighter.py`), recipe and use as in 1.21.1, which keeps its red one. Drawn by the generator.
- **Placed cans and rolls** (user, 2026-12-28): one block without an item (`SnusCansBlock`), its block entity holds the stacks with position and angle, the shape is made of them
  (`dynamicShape`). Sneaking is needed, because a normal right-click on the ground has to take a pouch.
- The pipes look into the off hand first (1.21.1 ignores it), because the glass pipe has two fillings now.
- **Beer, wine, vodka, schnapps** (user, 2026-12-28: with realistic steps): `tools/alcohol.py` (everything), `tools/bottles.py` (bottles), plants in `tools/plants3d.py`, machines in
  `geo_machines.FABRIC`, `BreweryTests`. Brewing is everyday kitchen knowledge, so unlike the drug chemistry it uses real ingredients, but amounts and times are those of a game. The malt is wheat malt: vanilla has no barley.
  Vat and cask are `MachineType.isPassive`, what they think of their place is in `lab/Cellar`. A vat without any stars in it starts at 2; only recipes with yeast ask for the temperature.
  Kettle and vat have a second output for the empty bucket, or it would block the slot for the next batch.
- **Bayreuther Hell and Vodka Gorbatschow** (user, 2026-12-28) carry the names and the look of the real brands because the user asked for it; labels are drawn by the generator, no picture of the makers is used.
  Bottles are placed with the block of the snus cans (`SnusCansBlock`, id `snus_cans`), at 0.8 of the size of the item model.
- **Hop trellis** (user, 2026-12-28: hops several blocks high): `HopCropBlock.CLIMBING` = a block further up, its trellis is part of the state and drops with it. Soil, water and light quality count from the
  foot (`HighCropBlock.rootPos`). Hops tick at random even when ripe, to notice a trellis that is added later.
- **Meetings** (user, 2026-12-27): whoever waits at a meeting point is `highcraft:meeting_villager`, a villager of our own that is never saved. The deal is
  saved with the messages and brings him back. A real villager would stay behind as a free one, or lose his village.
- **Recipe book** (user, 2026-12-28): the first dose unlocks all recipes; in 1.21.1 a recipe only gets there once it was crafted, and those of the machines never.
  Machine recipes are only to look at there, a click does nothing. The grow tent shows its main harvest.
- **Cannabis strains** (user, 2026-12-28): `drug/Strain.java` (behaviour), `tools/strains.py` (looks, texts, biomes, advancements), test `StrainTests`. Item component `strain`,
  property `strain` of the plant, block entity of the bong (as a property 4800 block states); nothing or `hemp` = no strain, so old worlds and all recipes and trades work as before. Leaves carry no strain, or they would hardly stack.
  Wild cannabis also grows in the biomes of the strains (jungles, taigas, swamps, mountains, snowy plains).
- **Drugs are more work than in 1.21.1** (user, 2026-12-29: longer to craft, plants slower and less fruitful, more needed per drug): all numbers in `tools/balance.py`, laid over the converted files; what a
  right-click gives is in `getHarvestDrops` of each plant, the growth outdoors in `HighCropBlock.SLOWNESS`. A chain is made dearer in one step only, otherwise it multiplies: a drug now costs a bit more than twice
  as many plants. Seeds, prices and trades are unchanged, so everything also pays less per plant. Twice the time also means twice the fuel or power.
- **Breeding station** (user, 2026-12-29: crossing new and clearer, as a 3x3 multiblock): `BreedingStationBlock` (18 blocks, `part`; the middle of the floor has the block entity), `BreedingStationBlockEntity`,
  `BreedingScreen`. One item places everything, it is not put together from parts. It replaces the crossing of ripe neighbours in the field. Pairs still come from `Strain.cross`;
  the chance per strain (user: rare strains with good effects less often) is `Strain.breedingChance`, by generation and effects; the server sends it to the screen, because its config may differ.
- **Prices of strains** (user, 2026-12-28: the more exotic the cross, the more people pay): `Strain.PRICES` by generation. A trade can only ask for exact components, so
  `QualityOffers.addStrains` adds offers for what the customer carries and removes the unused ones of the last customer. Used ones stay until the villager restocks.
- **Breeder's Handbook** (user, 2026-12-28): `StrainHandbookScreen`; `BookScreen` is what both handbooks share (bookmarks, items, notes, turning pages). What the player knows comes from the criteria of the advancement `strain/all`, no packet of our own.
- **Junkie's Handbook** (user, 2026-12-28: a reference for the whole mod, sometimes found in structures): `tools/junkie_book.py` writes `assets/highcraft/junkie_handbook.json` from its texts
  and our recipe files, `JunkieHandbookScreen` lays it out. The user wants it clear and pretty: one topic = one look at two pages (the client test checks it), no page that
  tells where the book is found. It shows the recipes the mod comes with, not what a data pack makes of them. Chests: `LootInjection.STASHES`.
- **Self-update** (user, 2026-12-28): `update/ModUpdate`, `VersionPayload`, `UpdateClient`, `UpdateScreen`, test `UpdateTests`. The server only names its version, the client loads the
  release `v<version>` from GitHub: a jar sent by the server would let every server run programs on the computers of its players. Only upwards, only numbers in the version, and only if
  the installed Fabric API, GeckoLib and loader are enough for it. The new jar lies next to the old one until the restart, Fabric loads the newer one (tried with loader 0.20.1).
- An automatic harvester that sets a young plant into the upper half gets the harvest, but the plant falls back to stage 3 instead of 5 (it was like that before the strains).
  No mod for 26.4 is known that does this.
- **Different trips** (user, 2026-12-28: not every LSD or mushroom trip shall look the same): `TripStyle` (one trip), `HighTint` (colour and mood of the other drugs),
  `DrugVisuals.noticeDose` (a new dose = new, stronger or suddenly longer effect), shader `drugs.fsh`. Rolled on the client only: nothing is saved or sent, whoever joins again gets
  another trip. A dose on top fades the old trip out before the new one is rolled, so no value ever jumps. LSD also gives the mushroom effect, which stays in the background.
  A bad trip is only looks and sounds, the values of the effects are those of 1.21.1. 1.21.1 keeps the old shader.
- **Addiction** (user, 2026-12-28: more realistic, other display): `Withdrawal` (course), `PlayerDrugData`, `DrugHandler`, `CravingHud`, `DrugReportScreen`. Other than in 1.21.1: a dose
  after a break counts half; the first seven doses of a substance count 1/8 to 7/8 (`HABIT`; user, 2026-12-29: no withdrawal after one or two doses); nothing is lost while still using; the withdrawal has a length per substance (`DrugType`) and a curve instead of lasting until the
  addiction is below 25; former addicts gain double; related drugs share half of the tolerance; detox tea eases instead of halving; time counts only in the game
  (`sober`, seconds) and not by the clock of the world; serious withdrawal prevents sleep. Doses and tolerance per dose are unchanged.
- **Smoking** (user, 2026-12-28: nicer and more immersive): models, textures and item definitions in `tools/smokables.py`, the course in `Smokable`, first person in
  `SmokingHands`, smoke in `Breath`. Durations and doses as before, only a hit from the bong takes 42 ticks (`BongBlock.tickHit`) instead of none. Icons in the
  inventory are the old ones. New id: particle `smoke_ring`.
- **Rosin press and rosin** (user, 2026-12-28): `fabric_items.rosin_press`, model in `geo_machines.FABRIC`. Only the paper is an extra ingredient, no temperatures or pressures
  (the 420 on its display is a joke). It uses the slots of the extractor and the sound of the hydraulic press. The Dealer buys rosin at level 3, so that level has one offer more to draw from than in 1.21.1.
  Rosin joint, both pipes and the bong (new value `rosin` of `load`) take it, each step stronger (user, 2026-12-28). So that it can be chosen over weed or meth, the pipes look into the other hand first.
- **Charcoal tablets** (user, 2026-12-29: like detox tea, but easier to craft): `CharcoalTabletsItem`, the pause of 30 seconds keeps three of them from being better than the tea.
- **Overdose by family** (user, 2026-12-29: no death from a mushroom because of opium before it): `PlayerDrugData.intoxication` per `DrugType.Family`, the highest one counts; 1.21.1 has one number for everything.
- **Tolerance and overdose** (user, 2026-12-28): the intoxication of a dose falls with 0.6 x tolerance (as its duration), 0.3 in 1.21.1. Highest tolerance = twice as much until an overdose.
- **Power** (user, 2026-12-28: picked from a list of drafts; stealing power from villages was left out): package `power`, `tools/power.py`, test `PowerTests`, scene `power`.
  `PowerGrid` searches a grid again every second and after every change of a cable, nothing of it is saved. Per tick: sources feed the machines, batteries fill the gap or take the rest.
  Ours get at most a quarter more than they use (25 FE/t), machines of other mods 100. Machines do not pass power on, only cables, sources, batteries and fuse boxes do; hanging cables do at every plug.
  Generators of other mods do not feed our cables (nothing there accepts energy), they need one of our batteries next to them. Unloaded chunks are not part of a grid.
  The fuse box is optional; without one there is no overload. `HangingCable` is an entity in the block of the first plug and turns with a structure.
  Village labs use hanging cables from a fuse box high on the back wall (user, 2026-12-28: no cable blocks there), greenhouses one from the lamp to the battery.
- **Grow lamp** (user, 2026-12-28): needs 5 FE/t, other than in 1.21.1, also where it already stood. Dark lamps count neither for quality nor for tents.
- **Lightning catcher** (user, 2026-12-28: tall and slender): its upper half is registered as `minecraft:lightning_rod` point of interest, vanilla does the rest.
- **Plant models**: Fabric has its own ones (`tools/plants3d.py`, curved leaves, free angles, turned at random per block), 1.21.1 cannot display
  such models and keeps the old ones. Growth, shapes and drops are the same.
- **Coca plantation** (`tools/gen_plantation.py`) and the coca harvest of the Growers (`villager/GrowerHarvest`). No new ids: professions, blocks and items are the
  known ones. Not ported back to 1.21.1.
- It needs fairly level ground (`corner_constraint`), so on steep land some pieces are missing or the whole plantation is. Distance to the next one in a
  test world: 400 to 1900 blocks.
- **Homes of growers** (user, 2026-12-28; `tools/gen_grower_house.py`): one template and one structure per biome, 34 in all. Not in oceans, rivers, beaches, caves, on the snowy slopes and
  peaks (too steep) and outside of the overworld. Two structure sets, because a set can keep away from only one other: villages, and in the jungle the coca plantation.
  Distance to the next one in two test worlds: 400 to 2000 blocks. No new ids of blocks, items or professions, normal offers of a Grower.
- Their growers were checked for one to two days: all 34 on a flat world, six places in a real one (ice spikes, desert, swamp, mangrove swamp, jungle, snowy taiga).
- Villagers of the plantation walk around freely as in a village. Checked with 25 people at five places (one in bamboo jungle) for 1 to 3 days each: all alive, nobody stuck.
- **Smugglers' cove** (user, 2026-12-28; `tools/gen_cove.py`): very rare as the user wished, 830 to 4700 blocks to the next one from four positions in a test world. Only `minecraft:beach`.
  No Java, no new ids. The jetty finds the sea by corner constraints, all heights are absolute. Checked with the two dealers at four places for 1.5 to 6 days each, and thrown into the water at five spots:
  all alive, with bed and job, back on land after 700 to 2400 ticks. They do go for a swim now and then.
- **Lab in a caravan** (user, 2026-12-28; `tools/gen_caravan.py`): two templates in one structure, 3 : 1, in one test world 39 caravans and 13 wrecks, 10 of the 52 in badlands. 1000 to 6700 blocks to the
  next one from eight positions. Six chemists (three per biome) checked for 1.5 to 3 days each: all alive, with bed and job.
- **Mushroom grotto** (user, 2026-12-28; `tools/gen_grotto.py`): one template with the tree and the cave below it, one structure per biome. 840 to 6250 blocks to the next one from eight positions
  in a test world. Five hermits checked for 1 to 3 days each: all alive, with bed and job; from a remote corner of the cave the way home is sometimes too long for them for one evening.
  The Junkie's Handbook is always in its chest (accepted draft), so the table is not in `LootInjection.STASHES`.
- **Poppy terraces** (user, 2026-12-28; `tools/gen_terraces.py`): 710 to 4800 blocks to the next one from eight positions in a test world; three to four growers and the dealer at each of the eight places.
  18 people at four places checked for 2 to 3 days each: all alive with a bed, one of them without a job at the end.
  Growers cut ripe poppies and sow them again (`GrowerHarvest`, was `CocaHarvest`): pods only, as breaking the plant gives them, no opium, or a field would make emeralds by itself (opium brings 5 each).
- **Cartel villa** (user, 2026-12-28: shape shown first, then helicopter, tunnel, golden hippo and guards with a Glock; `tools/gen_villa.py`): 900 to 3900 blocks to the next one from eight positions in one test world.
  Seven guards in the villa, two in the cellar, three of the nine with a Glock. The template can only carry the tag `highcraft.glock`: `finalizeSpawn` gives every pillager of a new chunk a crossbow, `ArmedNpcs` changes it when he is
  loaded. Those that come up later (`spawn_overrides` like the outpost) have crossbows. They shoot less exactly than the dealers (`GuardGoal.SPREAD`).
  The hippo holds 24 real gold blocks. The tunnel starts behind two barrels in the vault. Its powered rails (user, 2026-12-28) were tried with a cart in both directions; from the ladder the button is not enough, the rider has to press forward.
- **Furniture and machines block the way finding** (`isPathfindable` in `LabDecorBlock`, `ShapedDecorBlock`, `MachineBlock`), other than in 1.21.1: there villagers plan their way through a
  barrel and stand in front of it for days. Drying rack and precision scale are left as they were, nobody got stuck at them.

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
- **New worlds that hang** (found before the release of 1.6.0, 3 of about 20 cold starts of a real server, never on the dev server): our templates carry the data version of 1.21.1, the converter does the work of other threads
  while it waits, and a template inside of `computeIfAbsent` of another one is a "Recursive update". `StructureTemplateManagerMixin`, test `templateLoadsInsideOfAnother`.
- There are no permission rules in `.claude/settings.json`: granting them is the decision of the user.
