---
name: api-lookup
description: "Look up Minecraft 26.4.1, Fabric API and GeckoLib signatures and vanilla data instead of guessing (javap, decompiled sources, API diff), and how to bump the version."
---

# Look it up instead of guessing

Between 1.21.1 and 26.4.1 nearly every class changed, and 26.4 itself changed over 1000 classes since 26.3. Tutorials, other mods and
memory are usually wrong. Everything below works offline after the first build in `fabric/`.

## Signatures

```bash
export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=                               # silences the proxy lines
JP=$(ls -d ~/.gradle/jdks/*25*/bin/javap | head -1)
MC=~/.gradle/caches/fabric-loom/26.4.1/minecraft-merged.jar
CP=$MC:$(find ~/.gradle/caches/modules-2/files-2.1 -name '*.jar' | grep -E 'net.fabricmc|teamreborn|maven.modrinth/geckolib' | grep -v sources | tr '\n' ':')
$JP -cp $CP net.minecraft.world.item.Item | grep use                   # vanilla
$JP -cp $CP net.fabricmc.fabric.api.loot.v3.LootTableEvents            # Fabric API
$JP -cp $CP com.geckolib.renderer.GeoBlockRenderer                     # GeckoLib 5
unzip -Z1 $MC | grep '/FarmlandBlock.class'                            # package of a class
$JP -c -p -cp $CP <class> | grep -E 'ldc|invoke'                       # field names of a codec, what a method calls
```

`-p` also shows private members. Methods that Fabric API opens (e.g. `BlockEntityRenderers.register`, `MenuScreens.register`,
`PoiTypes.register`) are private in this jar but public for the compiler (`fabric-transitive-access-wideners`).

## Reading vanilla code

`cd fabric && CI=true ./gradlew genSources` (about 90 seconds, once per container, never together with other tasks: it fails then) writes
`fabric/.gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-merged-*/26.4.1/*-sources.jar`; then
`unzip -p <jar> net/minecraft/world/level/block/CropBlock.java`.

## Vanilla data and assets

`mkdir -p <scratchpad>/v && cd <scratchpad>/v && unzip -qo $MC 'data/minecraft/*' 'assets/minecraft/*.json'`. Read a vanilla file of the
same kind before writing JSON (skill `data-264`).

## Is it in another version different? Version bump

```bash
python3 tools/port/api_diff.py --fetch 26.3 <scratchpad>/jars                       # client jar of another version (26.1 and newer)
python3 tools/port/api_diff.py <old.jar> $MC --only 'world\.item\.Item$'             # what changed in a class
python3 tools/port/api_diff.py <old.jar> $MC --summary                               # classes gone / moved
python3 tools/port/api_diff.py $MC --names-from fabric/src/main/java .claude/skills  # stale class names in code and skills
```

Bump steps: versions in `fabric/gradle.properties` (Fabric API and Loom from https://fabricmc.net/develop, GeckoLib and JEI ids from
Modrinth), read the "Fabric for Minecraft x" post on https://fabricmc.net/blog, compile
`fabric-api-264/references/*.java.txt` as described there, then the mod, then `convert_data.py --check`, then all tests. Never
bump and port something else in the same commit.

Mods for a version: `curl -s -G https://api.modrinth.com/v2/project/<slug>/version --data-urlencode 'loaders=["fabric"]'
--data-urlencode 'game_versions=["26.4.1"]'` (`id` is what goes into `maven.modrinth:<slug>:<id>`).
