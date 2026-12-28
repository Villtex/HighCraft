---
name: geckolib-264
description: "GeckoLib 4 -> 5.6 for HighCraft's machines: asset paths, GeoModel/GeoBlockRenderer with render states, lit_/idle_ bones, glow and glass layers, block items."
---

# GeckoLib 5.6 (Fabric 26.4.1)

Package `com.geckolib` (was `software.bernie.geckolib`), version id `bIvIVKMZ`. With the converted files the client reports "Loaded 11 models and
10 animations", so the generated models are valid. Everything below runs in the client (`client/geo`).

## Files

`assets/highcraft/geckolib/models/block/<id>.geo.json`, `assets/highcraft/geckolib/animations/block/<id>.animation.json` (the converter moves them).
In code the names are bare: `HighCraft.id("block/grinder")`, without folder and ending. Wrong names only show up as
`Superfluous prefix or suffix` / `Unable to find model` in the log and an invisible block. Textures keep the full path
`textures/geo/<id>.png`.

## Class by class

| HighCraft 1.21.1 | GeckoLib 5.6 |
|---|---|
| `GeoMachine` (block entity) | `GeoBlockEntity`; `AnimatableManager` in `animatable.manager`; `new AnimationController<GeoMachine>("main", 4, test -> ..)` without `this`, with the type written out (compiled, `geo/GeoMachine`); the handler gets `AnimationTest` (`setAndContinue`, `setControllerSpeed`), `PlayState` in `animation.object` |
| `HighGeoModel.getModelResource(T)` / `getTextureResource(T)` | argument is the `GeoRenderState`; `getAnimationResource(T)` stays |
| `isRunning` read while drawing | `addAdditionalStateData(T, Object, GeoRenderState)` stores `state.addGeckolibData(RUNNING, value)` with `static final DataTicket<Boolean> RUNNING = DataTicket.create("highcraft_running", Boolean.class)` |
| `getRenderType(T, texture)` | on the renderer: `getRenderType(R state, Identifier texture)` -> `RenderTypes.entityCutout(texture)` |
| `setCustomAnimations` + `bone.setHidden` (`lit_*`, `idle_*`) | renderer `adjustModelBonesForRender(RenderPassInfo<R> info, BoneSnapshots bones)`: `bones.ifPresent(name, b -> b.skipRender(hide).skipChildrenRender(hide))`; collect the names from `info.model()` |
| `FxLayer` (second pass with `_glow`/`_glass`) | `GeoRenderLayer<T, O, R>` with `submitRenderTask(RenderPassInfo<R>, SubmitNodeCollector)`: `tasks.order(1).submitCustomGeometry(..)`, inside it `info.renderPosed(..)` and an own walk over the bones that only draws `_fx` (`FxLayer`). Bone snapshots are only valid inside `renderPosed` |
| `GeoBlockItem` + `GeoBlockItemRenderer` | `GeoItem.createGeoRenderer(consumer)` with `GeoRenderProvider.getGeoItemRenderer()`; the item definition is `minecraft:special` with `geckolib:geckolib` (converter) |

- `GeoBlockRenderer<T, BlockEntityRenderState>` works directly: Loom shows javac that vanilla's state implements `GeoRenderState`. More data: a subclass
  of `BlockEntityRenderState` from `createRenderState()` (`GrowTentRenderer`).
- Two models for one block entity type: a renderer that hands the state to one of two `GeoMachineRenderer`s (`LabDeviceRenderer`).
- Tried in `GeoBlockItemRenderer`: hiding bones in `adjustModelBonesForRender` (all bones: `info.model().boneLookup().get().values()`), and
  `adjustRenderPose`: `super`, then `info.poseStack().translate(0, -0.51f, 0)`, without it the icons sit half a block too high.
- Bones, cubes: `cache.model.GeoBone` (`name()`, `children()`), `cache.model.BakedGeoModel`. Hidden bones are per frame snapshots, nothing
  has to be reset.
- Bigger than one block: `GeoMachineRenderer.bigger` (`shouldRenderOffScreen`). Speed by a value: `test.setControllerSpeed(..)` in an own `registerControllers` (`WeatherBlockEntity`).
- Full brightness for glow: light `LightCoordsUtil.FULL_BRIGHT`, render type `RenderTypes.eyes(texture)` as before.
- The renderer turns the model by the block's `facing` itself (`tryRotateByBlockstate`). Compare the front side with the 1.21.1 pictures.
- `BlockEntity` must hold no client classes; `createGeoRenderer` may name them only inside an anonymous class.

## Checking

Client test with every machine standing still and running (skill `server-tests`), next to the picture of the 1.21.1 version
(`-PdevtestOnly=geo`, skill `neoforge-1211`). Look at the model without the game: `python3 tools/geo_machines.py preview <folder> [name ..]`.
