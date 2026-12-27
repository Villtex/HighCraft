---
name: neoforge-1211
description: "The NeoForge 1.21.1 version in the root folder (src/, Create add-on): layout, build, DevTest screenshots, known pitfalls. Read before changing src/ or for reference pictures."
---

# NeoForge 1.21.1 version (root folder)

Java 21, ModDevGradle, Mojang names. Version: `mod_version` in the root `gradle.properties`. It is the reference for the port and may still get
fixes; the user's target is a large fantasy modpack (about 200 mods: Create 6.0.10, Sodium 0.8, Iris, ModernFix, Sinytra Connector, More
Culling, Sable/Veil, FancyMenu). Test risky changes against such mods.

## Layout of `src/main/java/de/highcraft`

`registry/` (DeferredRegisters), `block/` + `block/entity/` (crops, machines), `recipe/` (`MachineRecipe` with `Kind` enum, `GrowingRecipe`,
`QualityShapelessRecipe`), `drug/` (`DrugType`, `DrugDoses`, `DrugHandler`, `PlayerDrugData` attachment, `Quality` component), `effect/`,
`lab/LabSafety` (ventilation, fumes, coolant, hazmat), `world/VillageLabs` (adds lab houses to vanilla village pools via reflection),
`geo/` + `client/geo/` (GeckoLib machines, glow/glass passes), `client/` (`DrugVisuals` intensities, `DrugPostEffect` shader, HUD, camera, particles),
`compat/jei/`. `src/addon/`: Create add-on (only `SequencedAssemblyItem`s, recipes are data). `src/devtest/`: test mod, never shipped.

## Build and test

- `./gradlew build` -> `build/libs/highcraft-neoforge-1.21.1-<v>.jar` and `highcraft_create-neoforge-1.21.1-<v>.jar`.
- `Xvfb :99 &`, then `DISPLAY=:99 LIBGL_ALWAYS_SOFTWARE=1 ./gradlew runClient -Pdevtest -PdevtestOnly=<mode>`. Modes: `all`, `effects`, `items`, `iris`,
  `create` (needs `-Puse_create_in_dev=true`), `lab`, `tent`, `icons`, `geo` (machine models), `fixes` (behaviour checks of 1.4.0), `structures`
  (lab templates + labs in real villages), `villages` (only the real villages).
- DevTest creates the flat world `run/saves/hctest` itself and skips the first-start screen. Pictures: `run/screenshots/hc_*.png`, results:
  `run/logs/latest.log` (grep `[DevTest]`). `step(delay, action)` runs the action and THEN waits `delay` ticks.
- Optional mods: `use_sodium_in_dev`, `use_iris_in_dev`, `use_create_in_dev` in `gradle.properties`.

## Pitfalls already hit

- A block that gets a block entity later: old chunks do not have it, a purely BER-drawn block stays invisible (`world/OldChunkUpgrade`). The same
  goes for stored light when an opaque block becomes `noOcclusion()`: BERs render black.
- `ModEffects.X.getDelegate()` (not the DeferredHolder) for effect lookups: the hash differs, map lookups fail.
- Block shapes must be valid for EVERY state: More Culling queries all of them while loading; min > max hangs the loading screen.
- New `MachineType` entries go into: `MachineType`, `MachineRecipe.Kind`, `ModRecipes`, `ModBlocks`, `ModBlockEntities` (switch), `MachineBlock`
  (shape, BE, particles), `ModMenus`, `HighCraftClient` screens, `ModCapabilities`, the JEI plugin, `MACHINE_LAYOUT` in `tools/tex_blocks.py`, a model in
  `tools/geo_machines.py` + `GEO_PARTICLES` in `gen_assets.py`.
- Per-tick state (progress, energy, burn time) uses `markUnsaved()` (`level.blockEntityChanged`), not `setChanged()`: that would call all six
  neighbours. Inventory changes keep `setChanged()` (comparators).
- `SlotItemHandler` does not forward `setChanged()` to the handler, shift-click merges are invisible to `onContentsChanged`. `MachineMenu.MachineSlot`
  fixes that, caches in machine BEs rely on it; `craft()` re-validates anyway.
- The grow tent is 2 blocks tall (`half`): only the lower half has the BE; the upper half forwards clicks, comparator and capabilities and must
  `invalidateCapabilities` on place/remove.
