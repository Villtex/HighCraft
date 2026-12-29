---
name: server-tests
description: "Test the Fabric version: game tests, client game tests with screenshots, RCON on the dev server, other mods, release jar. Use after every finished change."
---

# Testing the Fabric version

All commands in `fabric/`, always with `CI=true` (quiet output, no needless decompiling). Send output to a file and grep it.

| What | Command | Time |
|---|---|---|
| Compile | `CI=true ./gradlew compileJava -q > build.log 2>&1; grep -n 'error:' build.log` | 5 s |
| Server tests | `CI=true ./gradlew runGameTest` (also part of `build`), one: `-Ptests='highcraft_gametest:server_tests_*'` | 20 s |
| Client tests with pictures | `CI=true LIBGL_ALWAYS_SOFTWARE=1 SDL_VIDEO_FORCE_EGL=1 ./gradlew runClientGameTest`, one scene: `-Pscene=<name>` | 30 s |
| Everything + jar | `CI=true ./gradlew build` | 1 min |

`grep -E 'GAME TESTS|required tests' <log>`; a failed test fails the build and is listed by name. Report:
`build/run/gameTest/report.xml`. Pictures: `build/run/clientGameTest/screenshots/*.png`, look at them with Read.
`runClientGameTest` needs `tools/setup_container.sh --client` once per container and brings its own virtual screen.

## Server tests (`src/gametest/java/de/highcraft/gametest`: `ServerTests` core, `CropTests`, `DrugTests`, `MachineTests`, `WorldTests`)

One method per behaviour with `@GameTest` (`maxTicks`, `setupTicks`, `structure` as options; default structure is empty, 8x8x8),
end with `helper.succeed()` or `helper.succeedWhen(..)`. For HighCraft: growth and harvest per crop, each machine type (input -> time ->
output, fuel and energy), hopper in and out per side, ventilation, quality passes through, addiction/tolerance maths, loot,
grow tent halves. The behaviour checks of the old `DevTest` mode `fixes` are the list to start from.

- Take expected values from the 1.21.1 code, never from what the port happens to do. A failing test usually shows a real
  mistake in the port: check the mod first, never weaken the test.
- `allIdsExist` compares all registries with `src/gametest/resources/ids_1211.txt` (`python3 tools/port/ids_1211.py` writes it from the
  1.21.1 sources).
- `helper.makeMockPlayer(GameType.SURVIVAL)` is enough for items, effects, attributes and attachments. `makeMockServerPlayer` is a real
  `ServerPlayer` but has no connection: adding an effect ends in "this.connection is null".
- Machines: call `be.serverTick()` n times instead of waiting, energy with `energyStorage().setStored(..)`. What depends on the time of the world
  (fumes every 40 ticks, plain cold every 2nd) has to run in real ticks. Progress and burn time: `be.saveCustomOnly(registryAccess).getIntOr("Progress", -1)`.
- For events, commands, respawn, sleep and `DrugHandler.tickPlayer`: `DrugTests.withPlayer(helper, "hc_name", player -> ..)`, a real player with an
  embedded connection who leaves again. Unique name per test (they run at the same time). Without `handleAcceptPlayerLoad` nothing can hurt them
  for 60 ticks. Effects of a connected player only tick in `player.doTick()`.
- Light is worked out in the background, a fixed delay fails now and then: wait for the condition (`CropTests.when`, `field` prepares soil and light). Random growth: call
  `state.randomTick(..)` a few thousand times instead of waiting.
- `helper.onEachTick`/`runAfterDelay` must not be called inside a delayed callback: the whole test server crashes with a NullPointerException in
  `GameTestInfo.tickInternal`. A summary line that is missing in the log means such a crash: `grep -E 'Caused|server crashed'`.
- **A test that fails only sometimes is not repeated until it is green**: run it 5 times (`for i in 1 2 3 4 5; do ./gradlew runGameTest --rerun`,
  16 s each) and find the cause. In part 2 one of three was a real mistake in the mod (order of listeners). Random tests need so many tries that
  a failure by chance is out of the question.
- Finish using an item: `setItemInHand`, `startUsingItem`, `stack.finishUsingItem(level, player)`, `stopUsingItem` (`drink` in `ServerTests`).
- **The clock of a test environment runs on** while the server waits for the chunks of a batch, now and then for thousands of ticks: set it again when the test starts (`PlantationTests.morning`).
  Two growers in one batch try to get to the field of the other: a batch (environment) each.
- Villagers live by the clock and look for job sites, beds and crops in other tests too: `environment = "highcraft_gametest:work_time"` (morning, own batch). A villager
  without `setVillagerXp(1)` changes its profession for the next workstation; `getOffers()` before `setTradingPlayer`, or the trade ends at once.
- Coordinates are relative to the structure. A mock player starts at 0/0/0 outside of it: `setPos(helper.absoluteVec(..))` first.
- Offers of a villager are rolled, and only for its current level: a summoned dealer of level 3 may buy nothing. Tests that need a price clear `getOffers()` and add their own.
- The config in `build/run/gameTest/config` stays between runs: after changing a default value delete it, or the old one is tested.
- Tests that fail now and then: copy `fabric/` (without `build`, `run`) to the scratchpad, print the state in the message there and loop it in the background while working on.
  Found that way: villagers keep `CANT_REACH_WALK_TARGET_SINCE` of an older target, compare it with the time the target was chosen.
- The biome of the test world is hot (temperature above 1.5). What depends on it: `fillbiome` around the place and back again (`BreweryTests.inPlains`).
- A mock player of `GameType.CREATIVE` still has `getAbilities().instabuild == false`: set it, or blocks drop as in survival.
- A machine holds 20,000 FE, that is 1000 ticks: a longer recipe stops in between, fill it up again (`everyRecipeWorks`).
- `setBlock` with the state that is there already keeps the block entity and its contents: set air first.
- No `ItemStack` in static fields of test classes.
- Bigger room than 8x8x8: `@GameTest(structure = "highcraft_gametest:empty_16")`, files in `data/<ns>/gametest/structure/*.snbt`.
- Villages by hand: `forceload add`, `place structure minecraft:village_<type> x -60 z` in the flat world, then look for
  `@e[type=villager,nbt={VillagerData:{profession:"highcraft:chemist"}}]`. A lab comes about every third village, in deserts far less often.

## Client tests (`ClientTests.java`, `MachineScenes`, `EffectScenes`, `GunScenes`, `JeiScenes`)

`scene(context, game, "name", commands...)` runs commands in a flat creative world, waits for the client and takes a picture. Limit a run while working: `-Pscene=crops`, or a group by its first letters (`geo`, `screen`, `effect`), several with commas (`-Pscene=glock,helper`: one scene can leave something behind for the next). One scene per
machine (off/on), crop stages, screens, each drug effect, items in hand. Ground level of the test world: y -60.
A new area needs a scene that only teleports there first: `setblock` into chunks that are not loaded does nothing (`strains_load`).
Before a screen that depends on the game mode call `game.getConnection().waitForClientboundPackets()`: opened too early the creative inventory crashes (`searchBox is null`).
`creativeTab` opens the inventory on our tab (`setSelectedTab` of Fabric API) and scrolls through it; `-Pscene=tab`. Afterwards grep the log
for `Rejecting|Missing|Unable`: broken models are only warnings there.
`-Pworld="<seed> <x> <z>"` takes pictures of a place in a normal world instead (skill `structures-264`).
A scene at a new place: `tp` first and `waitTicks(40)`, `setblock` does nothing where no chunk is loaded.
A drug effect needs about 3 seconds to build up: `context.waitFor(mc -> DrugVisuals.get(..) > 0.75f, 400)`; `DrugVisuals.reset()` instead of waiting for it to fade.
Trips are rolled: for a picture set one with `DrugVisuals.LSD.set(form, form, palette)` (`-Pscene=effect_form`). Frames of the software renderer are slow in real time, so anything that fades by the
clock (trails) is gone on a picture: set its time to a fixed value to check it, and back.
Compare with pictures of the 1.21.1 version (skill `neoforge-1211`).

`context.getInput().holdMouse(..)`, `pressKey(..)`, `resizeWindow(w, h)` play like a person: `GunScenes` shoots and reloads that way and checks the result.
Server and client tests can run at the same time (two `gradlew` calls, compile first).
Things from outside, close up: `attribute @p minecraft:camera_distance base set 1.6` and `CameraType.THIRD_PERSON_FRONT` (`SmokeScenes`). Chat and toasts out of the picture:
`mc.gui.hud.getChat().clearMessages(false)`, `mc.gui.toastManager().clear()`. `give` fills slot 0, which is the hand: put the item into the hand first.
Addiction at any point of its course: `highcraft addiction @p opiates 90 14` (14 minutes since the last dose).
Real keys and clicks, and a second player who answers: `HelperScenes` (`-Pscene=helper`); GUI coordinates times `window.getGuiScale()` give the cursor position.
The use key acts on whoever stands in the crosshair before the item in the hand: move the player away first.

## By hand on the dev server (RCON)

`fabric/run/server/eula.txt` (`eula=true`) and `server.properties` (not in Git):

```
enable-rcon=true
rcon.password=dev
rcon.port=25575
online-mode=false
white-list=false
pause-when-empty-seconds=-1
level-type=minecraft\:flat
```

`CI=true ./gradlew runServer > server.log 2>&1` in the background, ready at `Done (` (15 seconds). Then
`python3 ../tools/rcon.py '<command>' ['<command>' ..]`, stop with `python3 ../tools/rcon.py stop`.

- Contents of a machine: `data merge block x y z {Inventory:{Items:[{Slot:0b,id:"minecraft:bone",count:8}]}}`.
- Without a player nothing ticks: `forceload add 0 0` first. Fast forward: `tick sprint <n>` (returns at once, read results in a second
  call), exact: `tick freeze`, `tick step <n>`.
- `data get block x y z`, `data merge block x y z {Items:[{Slot:0b,id:"..",count:1}]}`, `loot spawn x y z mine bx by bz <tool>`,
  `place feature highcraft:<id> x y z`, `execute as @e[type=item] run data get entity @s Item`.
- Structures at real places, days of village life: `tools/structure_check.py`, skill `structures-264`.
- Game rules have new names: `advance_time`, `spawn_mobs`, `advance_weather`.
- Never compile while server or client run: classes are loaded late, the game crashes with `ClassNotFoundException`.
- After removing ids from the mod start with a new world (`rm -rf run/server/world`, server stopped), or the log is full of old ones.

## With other mods (tried: Sodium, Iris, JEI, Mod Menu)

`-Pmods=<folder>` adds the jars in the folder to the client tests and keeps `build/run/clientGameTest` between runs, so settings can be prepared there:

- Shader pack: zip into `shaderpacks/`, `config/iris.properties` with `enableShaders=true` and `shaderPack=<file>.zip`. Then `-Pscene=effect` or `-Pscene=geo`; three minutes, the software
  renderer is slow. Log line `Using shaderpack:`. Delete the folder afterwards.
- JEI and Mod Menu: `-Pscene=mods` (needs JEI `91ezNmj9`, mezz_config `KqcEYBc0`, Mod Menu `YGfRZrvk`, Placeholder API `JQNA7QrS` from Modrinth). Without the mods the scenes are skipped.

## Before a release (tried with 1.4.0)

`runServer`/`runClient` use class folders and do not notice what is missing in the jar. After `CI=true ./gradlew build`:

1. Server: `https://meta.fabricmc.net/v2/versions/loader/<mc>/<loader>/<installer>/server/jar` into an empty folder, `mods/` with Fabric API (the jar from the Gradle cache is the
   complete one), GeckoLib and ours, `server.properties` as above. Behind the proxy of the cloud it needs `-Dhttps.proxyHost/-Dhttps.proxyPort` and the trust store of the system for the first download.
   Start it **with a new world at least 10 times** (`tools/cold_start.sh <folder> 10`, 20 seconds each; copies of the folder with other ports run side by side), some faults only come with a cold start: a hanging world was found that way. No `Done (` after a minute = look for `Exception` in the log. "Requested chunk
   unavailable during world generation" is only a consequence: the real error of the other chunk goes unseen to `BlockableEventLoop.relayDelayCrash`, print it there with a mixin in a copy.
   Compare with the same server without our jar, equally often.
2. Two clients: the same `mods/` in two game folders, one `Xvfb` each, `DISPLAY=:95 python3 tools/fresh_client.py <folder> Tester1 localhost:25565`. Both join in 30 seconds.
3. Teleport them over land and wait before `fill`: chunks that are not loaded refuse it and the players fall.
4. Tick time: `tick sprint 1000` with a field of machines made by `clone` (it copies the contents), compare with 1.21.1 (`docs/NOTES.md`). A 1.21.1 server: `./gradlew runServer` in the
   root folder, game folder `run-server`, not in `.gitignore`: delete it afterwards.
5. Self-update: a second jar with `./gradlew assemble -Pmod_version=<higher>` for the server, put it into `<folder>/v<version>/`, `python3 -m http.server 8099 -d <folder>`, and start the client with the
   old jar and `JAVA_TOOL_OPTIONS="$JAVA_TOOL_OPTIONS -Dhighcraft.releases=http://localhost:8099"`. Without the property it asks GitHub. `fresh_client.py` needs `./gradlew downloadAssets` once.

Publishing: raise `mod_version` (three numbers, `1.6.0`; the client ignores anything else), GitHub release with the tag `v1.6.0` and the unrenamed jar from `build/libs`
(`highcraft-fabric-26.4.1-1.6.0.jar`) as asset, **then** update the server. The other way round players get "there is no release".
A cloud session may not create releases (tried 2026-12-29: `POST releases` gives 403 "not permitted for this session type"): test, build from `main`, send the user the jar, the text and the link
`https://github.com/Villtex/HighCraft/releases/new?tag=v<version>&target=main`, and check the download when it is there. No way around it with a tag or a workflow.
