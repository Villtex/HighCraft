---
name: client-render-264
description: "Client code for 26.4.1: machine screens and HUD, block entity renderers (submit pipeline), particles, the drug post effect, camera and FOV mixins."
---

# Rendering in 26.4.1

Signatures below were checked with javap against 26.4.1; what is marked "tried" ran in the client. Look at everything in a
screenshot (skill `server-tests`, client tests), compiling proves nothing here.

## Principle

Nothing is drawn directly any more. First *extract*: copy everything needed from world, block entity or player into a render state.
Then *submit*: hand geometry to a collector, using only the state. No `MultiBufferSource`, `Tesselator`, `BufferUploader`, no
`RenderSystem.enableBlend/depthMask`: that state is part of the pipeline.

## Screens and HUD (tried)

- `GuiGraphics` -> `GuiGraphicsExtractor`. Since 26.4 the methods get **only** the extractor: `extractRenderState(g)`,
  `extractBackground(g)`, `extractLabels(g)`; mouse and partial tick come from `g.mouseX()`, `g.mouseY()`, `g.partialTicks()`.
- `AbstractContainerScreen`: size in the constructor `super(menu, inv, title, w, h)`; `renderBg` -> `extractBackground` (call `super`
  first, it darkens the world), then draw with `leftPos`/`topPos`.
- `drawString` -> `text(font, s, x, y, 0xFF404040, false)`, `drawCenteredString` -> `centeredText`, `renderItem` -> `item`,
  `renderTooltip` -> `setComponentTooltipForNextFrame(font, components, x, y)` or `setTooltipForNextFrame(font, lines, Optional.empty(), x, y)` (screen coordinates, one per frame).
  Colours without alpha are not drawn.
- `blit(GuiPipeline.TEXTURED, texture, x, y, u, v, w, h, texW, texH)`; `GuiPipeline` (`net.minecraft.client.gui`) replaced the
  GUI pipelines of `RenderPipelines` in 26.4. Tint is the last argument. `GuiPipeline.VIGNETTE` exists for the coloured vignette.
- `g.pose()` is a 2D `Matrix3x2fStack` (`pushMatrix`, `translate(x, y)`, `popMatrix`). Overlapping things: `g.nextStratum()`.
- HUD: `HudElementRegistry.addFirst(id, g -> ..)` (below everything) or `attachElementAfter(VanillaHudElements.HOTBAR, id, ..)`.
- `mc.screen` -> `mc.gui.screen()`, `mc.setScreen` -> `mc.gui.setScreen(..)`, `options.hideGui` -> `mc.gui.hud.isHidden()`.
- Mouse buttons count from 1 (`InputConstants.MOUSE_BUTTON_LEFT`), key and mouse events are records.

## Particles (tried)

`ParticleProviderRegistry.getInstance().register(type, SomeParticle.Provider::new)` (gets the `SpriteSet`) in `HighCraftClient`, for every registered
type.

## Block entity renderers (tried: `client/render`)

`BlockEntityRenderer<T, S extends BlockEntityRenderState>`: `createRenderState()`, `extractRenderState(be, state, partialTick, cameraPos,
crumbling)` (call `super`/`BlockEntityRenderState.extractBase`, sets the light), `submit(state, pose, collector, cameraState)`.

- Items (drying rack, scale): `ItemStackRenderState` in the state, filled with
  `context.itemModelResolver().updateForTopItem(itemState, stack, ItemDisplayContext.FIXED, level, null, seed)`, drawn with
  `itemState.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0)`.
- Block models (plant in the grow tent): a `BlockModelRenderState` in the state, filled with `context.blockModelResolver().update(model, blockState, BlockDisplayContext.create())`
  (keep the context in a static field), drawn with `model.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0)`; an empty one draws nothing.
- `BlockEntityRenderState.blockState` is private: copy what `submit` needs into fields of an own state class (it has to be public, the registration names it).
- Own quads: `collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(tex), (p, vc) -> ..)`, set every vertex element
  (`setColor`, `setUv`, `setOverlay`, `setLight`, `setNormal`), no `endVertex`.
- `pose.mulPose(Axis.YP.rotationDegrees(a))` -> `pose.rotateDegrees(Axis.YP, a)`.
- `LightTexture` -> `net.minecraft.util.LightCoordsUtil`; `RenderType.x()` -> `RenderTypes.x()`, `entityCutoutNoCull` -> `entityCutout`.
- Bigger than one block (grow tent): `shouldRenderOffScreen()` true. There is no bounding box any more; without it the tent vanishes when the section of its lower half is out of sight.

## Particles (tried: `client/particle`)

`TextureSheetParticle` -> `SingleQuadParticle(level, x, y, z, sprite)` with `getLayer()` (`Layer.TRANSLUCENT`); provider
`createParticle(type, level, x, y, z, xd, yd, zd, random)`; `setSpriteFromAge(sprites)`; constructor argument `sprites.first()`; `getLightColor` -> `public getLightCoords`.

## Drug shader (researched, not tried yet - the riskiest piece)

`PostChain.setUniform` is gone. What 26.4.1 offers:

- `assets/highcraft/post_effect/drugs.json` with `targets`, `passes` (`vertex_shader` `minecraft:core/screentriangle`, `fragment_shader`
  `highcraft:post/drugs`, `inputs` with `sampler_name` "In", `output`, `uniforms`), shader in `assets/highcraft/shaders/post/drugs.fsh`.
  Template: vanilla `post_effect/invert.json` + `shaders/post/invert.fsh`. GLSL 330 with `layout(location = 0)`, sampler `InSampler`,
  block `SamplerInfo { vec2 OutSize; vec2 InSize; }` instead of `oneTexel`, own values in one `layout(std140) uniform DrugsConfig {..}`.
- Requesting it: `GameRenderer.update(DeltaTracker)` clears `requestedPostEffects` and fills it again each frame. A mixin at the end of
  `update` adds `highcraft:drugs` to `getRequestedPostEffects()` while `DrugVisuals.anyActive()`.
- Values per frame: `PostPass.customUniforms` is a private `Map<String, GpuBuffer>`, filled once from the JSON with buffers that are
  created with `USAGE_UNIFORM` only, so they cannot be written. Accessor mixin and replace the map entry `DrugsConfig` with an own
  buffer (`USAGE_UNIFORM | USAGE_MAP_WRITE`, vanilla does the same for its `infoUbo` with `MappableRingBuffer`), written each frame before
  `applyPostEffects`. `PostPass.close()` closes what is in the map. Plan B: a few fixed strengths as separate post effects.
- Every uniform in the block needs an entry of the same order and type in the JSON (std140 alignment: use `float`s in groups of 4).
- Order: HUD drawn afterwards must stay sharp; compare with the pictures of the 1.21.1 version (skill `neoforge-1211`, mode `effects`).
- Iris: `IrisCompat` and the config option stay; test with Iris 1.12.5 (`maven.modrinth:iris:nBF8yX1c`) + Sodium `Q5eO2uNw`.

## Camera sway and FOV

No events. `Camera` has `update(DeltaTracker)`, `getFov()`, `protected setRotation(yRot, xRot)`, `extractRenderState(CameraRenderState, DeltaTracker)`.
Mixin at the end of `update` for the sway, `@ModifyReturnValue` on the FOV calculation for pulsing. Roll has no argument any more:
check with `genSources` where the view rotation is built. Respect `HighCraftConfig.ENABLE_CAMERA_EFFECTS`.

## Sodium and Iris

Stay with vanilla render types and the submit pipeline, no mixins into the chunk renderer, then both work unchanged.
