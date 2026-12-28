# Plan: HighCraft on Fabric, Minecraft 26.4.1

Goal: the same mod as the NeoForge 1.21.1 version (1.4.0) on the newest Minecraft with Fabric. Same ids, content, values and behaviour.

**Status: all parts (0 to 7) finished.** The first Fabric release is 1.5.0. Open points: `docs/TODO.md`.

## Starting point (2026-12-27)

- Newest release is **26.4.1** (2026-12-17). Fabric API 0.170.1, GeckoLib 5.6, JEI 32.5, Sodium 0.9.4 and Iris 1.12.5 exist for it.
- 102 Java files, about 8,000 lines, 39 of them with NeoForge imports. Assets and data come from the Python generators.
- Trial run of the mechanical script: **935 errors in 84 files** after `neo_to_fabric.py import` (350 of them in `registry`).
- Create has no version for 26.x: the add-on `highcraft_create` is not ported.

### Decisions

| Decision | Reason |
|---|---|
| `fabric/` is an own Gradle build with own wrapper | Loom 1.20 needs Gradle 9.9 and JDK 25, NeoForge 1.21.1 runs on Gradle 8.14 and Java 21. The two versions cannot share Java code anyway |
| The 1.21.1 version stays in the root folder, untouched | reference for the port and still used in the modpack |
| Generators stay the only source; `convert_data.py` translates | one place to change textures and recipes for both versions |
| Fabric only, no loader abstraction | NeoForge for 26.4.1 is still beta; a second loader can come later as in SpaceRS |
| Config: Forge Config API Port (MPL-2.0) bundled in the jar (user, 2026-12-27) | `HighCraftConfig`, file names and config screen (with Mod Menu) stay as they are, players install nothing extra |
| First Fabric release is 1.5.0 (user, 2026-12-27; planned was 1.4.0) | it has more than NeoForge 1.4.0: crop models, fanny pack, dealer phone, eye drops |
| Directly to 26.4.1 instead of 26.3 first | all libraries exist; the 26.3 knowledge of the other repositories was checked against 26.4.1 |

## Rules for every part

1. Start: merge `origin/main`, `tools/setup_container.sh`, read the skills named in the part.
2. `python3 tools/port/neo_to_fabric.py import <subfolder>` in `fabric/wip/java`, then workflow of the skill `port-1211-264`.
3. Touch only the packages of the part. Placeholders for what is not ported yet: smallest class with the needed signature,
   comment `// placeholder until part N`.
4. Behaviour as in the original. Forced differences go to `docs/NOTES.md`.
5. A part is finished when its code is in `fabric/src/main/java`, `CI=true ./gradlew build` is green and the checks under "Done" were
   really run. Every part adds its game tests (server) or scenes (client).
6. End: status here (result, numbers, what is open) and in `README.md`, new knowledge into a skill, commit, push, draft pull request.

## Part 0 - Setup (finished, 2026-12-27)

Gradle build with an empty mod, port tools, skills, tests.
- Server starts with Fabric API and GeckoLib 5.6 (RCON answers), client reaches the title screen, both without a display.
- Sample code for registration, block entity with energy/water/items, menu + screen, HUD, renderer registration, particles, attachment, commands, loot
  condition, POI and profession compiled and ran (`.claude/skills/fabric-api-264/references`).
- `convert_data.py`: a server with placeholder ids loads all vanilla-type recipes, loot tables, advancements, tags and worldgen; loot by crop age and
  `place feature` are right; the client bakes all models and GeckoLib loads 11 models and 10 animations.
- Server game tests (20 s) and client game tests with screenshots (30 s) run headless; a failing test fails the build.

## Part 1 - Core and registration (finished, 2026-12-27)

Skills: `port-1211-264`, `fabric-api-264`. Packages: root, `registry`, `config`, `effect`, `drug`, `recipe` (types only), `item`, simple blocks (`LabDecorBlock`,
`ShapedDecorBlock`).
- Own `Registrar`/`Reg` with the method names of `DeferredRegister`, so that the 287 calls `ModX.Y.get()` stay. Order of the classes: components, sounds, effects,
  particles, blocks, items, block entities, menus, recipes, villagers, tab.
- Config with the bundled Forge Config API Port (skill `fabric-api-264`), attachment for `PlayerDrugData`, data component `Quality`, armour (gas mask, hazmat), creative tab.
- Blocks with behaviour of later parts start as placeholders, so that **all ids exist from here on**.
- Run `convert_data.py` and commit `fabric/src/generated/resources` **without** the machine recipes as long as their types do not load.
- **Done:** all block, item, effect, sound, particle, menu, recipe type and component ids equal the 1.21.1 version (write a small comparison), server starts without
  registry errors, tab and icons visible in a client scene, unit or game tests for the dose/tolerance maths.

Result:
- All 199 ids of the 1.21.1 version exist and no others (test `allIdsExist`); the 10 recipe serializers follow with their codecs in part 3.
- Ported completely: `registry` (except `ModCapabilities`, part 3), `config`, `effect`, `drug` including `DrugHandler`, `item`, `GeoBlockItem`, the two decor blocks.
- Placeholders (`grep -rn "placeholder until" fabric/src/main/java`): crops, mushroom, wild plants, bong, grow lamp, `CropQuality`, `LabSafety` for part 2;
  machines, drying rack, scale, lab devices, block entities, menu, recipe classes for part 3; block item renderer and particle providers for part 5.
- The trade sets the professions point to do not exist until part 4: villagers with our professions have no trades, nothing crashes.
- Machines and lab devices are invisible as placed blocks until part 5 (icons are there).
- 7 server tests, client scenes `tab`, `decor`, `gear` looked at; no model warnings in the client log. Not compared side by side with 1.21.1 pictures.

## Part 2 - Crops, consumption, addiction (finished, 2026-12-27)

Packages: `block` (crops, mushrooms, wild plants, bong, grow lamp, `CropQuality`), `event` (nothing calls `DrugHandler.tickPlayer` yet), `command`, `lab`, `world/OldChunkUpgrade` (not needed, drop it).
- Growth, quality, harvest and regrowth, scoring knife, fertilizer, smoking and eating, addiction, withdrawal, overdose, detox tea, fumes and gas mask.
- **Done:** game test per crop (grow, harvest by age, quality), consumption and overdose, `/highcraft` commands, sleep and respawn rules.

Result:
- Ported: all crops, mushrooms, wild plants, bong, grow lamp, `CropQuality`, `LabSafety` (called by the reactor from part 3 on), `CommonEvents`,
  `HighCraftCommand`, and `GeoMachine`, because the grow lamp needs it. `OldChunkUpgrade` dropped. The trade events follow as data in part 4.
- 24 new server tests (`CropTests`, `DrugTests`), 31 in all (the log counts one more, from Minecraft itself); client scene `crops` looked at.
- Open for part 5: the grow lamp works but is invisible, smoke and sparkles use vanilla movement.

## Part 3 - Machines and recipes (server side) (finished, 2026-12-27)

Packages: `block/entity`, `recipe`, `menu`, `geo` (server part), machine blocks, grow tent, drying rack, scale.
- Storages: items through a vanilla `Container`, water in droplets, energy through Team Reborn Energy; sides as in `AutomationItemHandler`.
- Serializers for all types including `quality_shapeless`; the converter leaves no recipe out any more.
- Recipe codecs read the converted form (`{"ingredient", "count"}`), synchronisation to the client, all machine recipes active.
- **Done:** game test per machine type (fuel, energy, quality, ventilation, cooling), hopper per side, grow tent with water pipe on both halves, inventories survive
  save/load and drop on breaking.

Result:
- All machines, grow tent, drying rack, scale, fan and fume hood work on the server; all 44 recipes of our types load, quality crafting included.
- `AutomationItemHandler` became `MachineInventory`, `SizedIngredient` is our own, `invalidateCapabilities` is not needed on Fabric.
- 17 new server tests (`MachineTests`), 48 in all: every recipe runs through its machine, real hoppers, transactions, both tent halves, saving and
  dropping. By hand on the dev server: `/reload` while a machine runs. The client test checks that the recipes arrive there.
- Open for part 5: menus have no screen yet (the client logs a warning and nothing opens), machines are still invisible as blocks.

## Part 4 - Data and world (finished, 2026-12-27)

Skill `data-264`. Packages: `villager`, `world`, loot in `registry`.
- Trades as `villager_trade`/`trade_set` from a generator, `QualityOffers` through `UseEntityCallback`, POI and professions, village labs in the village pools, loot
  modifiers through `LootTableEvents`, biome modifiers, advancements. Complete `fabric/src/generated/resources`.
- **Done:** each villager level offers what 1.21.1 offers, a lab stands in a village of each type, seeds from grass and ergot from wheat, wild plants in the right biomes.

Result:
- All 68 trades are data, read from `ModTrades.java` by `tools/port/trades.py` (part of `convert_data.py`). `QualityOffers`, `VillageLabs` and `LootInjection`
  (the old loot modifiers) are Java.
- 11 new server tests (`WorldTests`), 60 in all: every offer of every level, premium offers, loot rates, biomes of the wild plants, all five lab templates.
- On the dev server labs with a chemist at the reactor stood in real villages of all five types (rare in deserts: one in more than 25 villages).

## Part 5 - Client: screens, renderers, machine models (finished, 2026-12-27)

Skills: `client-render-264`, `geckolib-264`. Packages: `client/screen`, `client/geo`, `client/render`, `client/particle`, `HighCraftClient`.
- Remove what is left of `placeholder until part 5`.
- Machine screens, GeckoLib machines with `lit_`/`idle_` bones, glow and glass, block items, drying rack, scale, plant in the grow tent, particles.
- **Done:** a scene per machine (off and on), per screen and per crop stage, compared with the 1.21.1 pictures (skill `neoforge-1211`).

Result:
- All machines, fan, hood, lamp, grow tent with plant and drying rack are drawn, all eight screens open, smoke and sparkles have their own movement.
  No placeholder is left.
- Client scenes `geo_*`, `screen_*`, `tents`, `tent_close`, `rack`, `particles` (`MachineScenes`), `geo_*` with the cameras of the DevTest mode `geo`. Machines, tent,
  rack and crops looked at next to 1.21.1 pictures; of the screens only chemistry lab and grow tent had one, of the particles none.

## Part 6 - Client: drug effects (finished, 2026-12-27)

Packages: `client` (`DrugPostEffect`, `DrugVisuals`, `DrugHudLayer`, `ClientGameEvents`, `IrisCompat`), sounds of machines.
- Post effect with own uniform buffer (riskiest piece of the port, start with the shader), HUD vignette, camera sway, FOV, hallucination particles.
- **Done:** a scene per effect next to the 1.21.1 picture, all client options switch their effect off, works with Sodium + Iris and a shader pack.

Result:
- The shader is a vanilla post effect (`post_effect/drugs.json`) with the maths of 1.21.1, its values are written into the uniform buffer each frame. Three small client
  mixins (`GameRenderer`, `Camera`, `AbstractClientPlayer`), everything else through Fabric events. The sounds of the machines were already there since part 3.
- Client scenes `effect_*` (`EffectScenes`): twelve drug states, garden and camera of the DevTest mode `effects`; the seven that 1.21.1 has pictures of looked at side by side, and
  every client option alone and all off.
- With Sodium 0.9.4, Iris 1.12.5 and the shader pack MakeUp Ultra Fast 9.6b: effects, `shadersWithShaderpack` off, all machines by day and night.

## Part 7 - Integration and release (finished, 2026-12-27)

- JEI plugin, Mod Menu entry, `README.md` for players, changelog, icon.
- Fresh installation of server and client with the release jar, two players, tick time with many machines (1.21.1 as the measure).
- **Done:** jar tested, `mod_version` set to 1.4.0.

Result:
- JEI: nine categories with the right number of recipes, click on the progress arrow, "+" button (scene `mods_jei`). Config screen through Mod Menu (`mods_modmenu`). Icon from
  `convert_data.py`.
- Release jar on a fresh Fabric server with two fresh clients (only Fabric API and GeckoLib): both use the same grinder, a trip is seen only by the one who took it,
  addiction is saved.
- 1024 running machines cost the same as on 1.21.1 (`docs/NOTES.md`).
