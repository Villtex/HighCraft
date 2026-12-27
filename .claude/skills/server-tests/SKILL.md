---
name: server-tests
description: "Test the Fabric version: game tests, client game tests with screenshots, RCON on the dev server, release jar. Use after every finished change."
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

## Server tests (`src/gametest/java/de/highcraft/gametest/ServerTests.java`)

One method per behaviour with `@GameTest` (`maxTicks`, `setupTicks`, `structure` as options; default structure is empty, 8x8x8),
end with `helper.succeed()` or `helper.succeedWhen(..)`. For HighCraft: growth and harvest per crop, each machine type (input -> time ->
output, fuel and energy), hopper in and out per side, ventilation, quality passes through, addiction/tolerance maths, loot,
grow tent halves. The behaviour checks of the old `DevTest` mode `fixes` are the list to start from.

- Take expected values from the 1.21.1 code, never from what the port happens to do. A failing test usually shows a real
  mistake in the port: check the mod first, never weaken the test.
- `allIdsExist` compares all registries with `src/gametest/resources/ids_1211.txt` (`python3 tools/port/ids_1211.py` writes it from the
  1.21.1 sources). It still skips `recipe_serializer`: remove that line in part 3.
- `helper.makeMockPlayer(GameType.SURVIVAL)` is enough for items, effects, attributes and attachments. `makeMockServerPlayer` is a real
  `ServerPlayer` but has no connection: adding an effect ends in "this.connection is null".
- Finish using an item: `setItemInHand`, `startUsingItem`, `stack.finishUsingItem(level, player)`, `stopUsingItem` (`drink` in `ServerTests`).
- Coordinates are relative to the structure. A mock player starts at 0/0/0 outside of it: `setPos(helper.absoluteVec(..))` first.
- No `ItemStack` in static fields of test classes.

## Client tests (`ClientTests.java`)

`scene(context, game, "name", commands...)` runs commands in a flat creative world, waits for the client and takes a picture. One scene per
machine (off/on), crop stages, screens, each drug effect, items in hand. Ground level of the test world: y -60.
`creativeTab` opens the inventory on our tab (`setSelectedTab` of Fabric API) and scrolls through it; `-Pscene=tab`. Afterwards grep the log
for `Rejecting|Missing|Unable`: broken models are only warnings there.
Compare with pictures of the 1.21.1 version (skill `neoforge-1211`).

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

- Without a player nothing ticks: `forceload add 0 0` first. Fast forward: `tick sprint <n>` (returns at once, read results in a second
  call), exact: `tick freeze`, `tick step <n>`.
- `data get block x y z`, `data merge block x y z {Items:[{Slot:0b,id:"..",count:1}]}`, `loot spawn x y z mine bx by bz <tool>`,
  `place feature highcraft:<id> x y z`, `execute as @e[type=item] run data get entity @s Item`.
- Game rules have new names: `advance_time`, `spawn_mobs`, `advance_weather`.
- Never compile while server or client run: classes are loaded late, the game crashes with `ClassNotFoundException`.
- After removing ids from the mod start with a new world (`rm -rf run/server/world`, server stopped), or the log is full of old ones.

## Before a release

`CI=true ./gradlew build`, then start the jar from `build/libs` in a fresh Fabric server and client with only Fabric API and GeckoLib:
`runServer`/`runClient` use class folders and do not notice what is missing in the jar.
