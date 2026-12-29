---
name: client-render-264
description: "Client code for 26.4.1: machine screens and HUD, block entity renderers (submit pipeline), particles, the drug post effect, camera and FOV mixins, JEI plugin."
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
- Own screen without a menu: `PhoneScreen` (drawn with `fill`/`text`, notes the tappable areas while drawing). Player heads: `PlayerFaceExtractor`. Text field: `setVisible`, the
  field `visible` is protected. Notifications: `SystemToast.addOrUpdate(mc.gui.toastManager(), id, title, text)`, `forceHide`.
- Effect icon: `g.blitSprite(GuiPipeline.TEXTURED, Hud.getMobEffectSprite(effect), x, y, 9, 9)`. Own coordinates: `g.pose()` with translate/scale and the mouse converted the same way,
  tooltips after `popMatrix` in window coordinates (`JunkieHandbookScreen`). Something on top of an item needs `g.nextStratum()`.
- What the player has achieved: `connection.getAdvancements().progress()` with the criteria of an advancement (`StrainHandbookScreen.known`). The server only sends advancements
  that are visible (two steps below a finished one).
- Something at a place in the world, visible through blocks: HUD element with `mc.gameRenderer.projectPointToScreen(pos)` (-1 to 1, y upwards; check with
  `camera.forwardVector()` that it is not behind), see `MeetingMarker`.
- Vanilla recipe book (`MachineRecipeDisplay`, five small mixins): own `RecipeDisplay.Type` and `RecipeBookCategory` in the registries, `Recipe.display()`, tab through the
  constructor argument of `CraftingRecipeBookComponent`, `canDisplay`, tooltip in `RecipeButton`. Recipes that do not belong into a crafting grid stay `isSpecial` with
  `PlacementInfo.NOT_PLACEABLE` (the server then refuses to place them; a real placement info would end in a ClassCastException there), so `awardRecipes` skips them: add the key to the
  book and send `ClientboundRecipeBookAddPacket` (`DrugHandler.unlockRecipes`). Scene: `-Pscene=recipes`.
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
- Item models as things in the world (`SnusCansRenderer`): display context `NONE` gives the bare model without a pose, drawn around its middle (8, 8, 8). A block that is only
  drawn by the renderer has `RenderShape.INVISIBLE` and a model with nothing but the particle texture.
- Block models (plant in the grow tent): a `BlockModelRenderState` in the state, filled with `context.blockModelResolver().update(model, blockState, BlockDisplayContext.create())`
  (keep the context in a static field), drawn with `model.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0)`; an empty one draws nothing.
- `BlockEntityRenderState.blockState` is private: copy what `submit` needs into fields of an own state class (it has to be public, the registration names it).
- Own quads: `collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(tex), (p, vc) -> ..)`, set every vertex element
  (`setColor`, `setUv`, `setOverlay`, `setLight`, `setNormal`), no `endVertex`.
- `pose.mulPose(Axis.YP.rotationDegrees(a))` -> `pose.rotateDegrees(Axis.YP, a)`.
- `LightTexture` -> `net.minecraft.util.LightCoordsUtil`; `RenderType.x()` -> `RenderTypes.x()`, `entityCutoutNoCull` -> `entityCutout`.
- Bigger than one block (grow tent): `shouldRenderOffScreen()` true. There is no bounding box any more; without it the tent vanishes when the section of its lower half is out of sight.

## Items with an own renderer (tried: `client/render/GunRenderer`)

- `SpecialModelRenderer<T>` + `Unbaked` with a `MapCodec`, registered with `Registry.register(BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE, id, codec)`; item definition
  `{"type": "minecraft:special", "base": <model with display>, "model": {"type": "highcraft:gun", ..}}`. A different variant per place: `minecraft:select` on `minecraft:display_context`.
- `extractArgument(stack)` only gets the stack: animations need a component (here the game time of the last shot). Icons in the GUI are cached by the argument, so nothing animated there.
- Free geometry: `submitCustomGeometry` with quads, a triangle repeats its last corner. `RenderTypes.eyes` is **not** additive, black shows as black: for a flash use
  `entityTranslucentEmissive` and a texture with alpha.
- Villagers draw what they hold with the display context `ground`; `HoldingEntityRenderStateMixin` gives the Glock `head` instead, so that it points forward.
- Animation clock: client ticks + `getDeltaTracker().getGameTimeDeltaPartialTick(true)`, not milliseconds: client tests run faster than real time and the pause would go on.
- Component changes let the hand go down: `allowComponentsUpdateAnimation` false. Every successful `use` does too, even `CONSUME` (`FirstPersonHandsAndItemsMixin`).
- Pistol at the eye (`GunRenderer.aim`): the hand of vanilla is at 0.56, -0.52, -0.72 blocks from the eye, then come the display values. From these the way to the middle can be worked out, no trying; hands have a field of
  view of their own, so the zoom (`AbstractClientPlayerMixin`) does not change it. Look at it with both main hands. `HudElementRegistry.replaceElement`: also pass on `update`, a lambda drops it.
- A mode on the right button: `startUsingItem` for that click too, or a held button switches it on and off every four ticks.
- One key can have several mappings, all of them get the click: take it from vanilla in `START_CLIENT_TICK` with `consumeClick()` (`Inspect.tick`).
- Moving a vanilla item in the first person: `FirstPersonHandsAndItemsRendererMixin`, keyframes with `Inspect.at`. Turn around the handle and keep it at the edge of the screen,
  or the item seems to float (feedback of the user). A flat side towards the camera is dark: lean it back.
- An item while it is used: `FirstPersonHandsAndItemsRendererMixin.highcraft$smoke` before the second `ItemStackRenderState.submit` of `submitArmWithItem`; `SmokingHands` moves it with keyframes
  and draws a second item (the lighter) with an own `ItemStackRenderState` filled by `mc.getItemModelResolver().updateForTopItem`. Variant of a stack for one picture:
  `CUSTOM_MODEL_DATA` flag and the condition `minecraft:custom_model_data`.
- Items are shaded by the nearest axis of each face (`BakedQuad.direction`), `shade_direction_override` only works for blocks and `light_emission` does not remove it: change the normal
  matrix of the pose for something that glows (`SmokingHands.lighter`).
- Holding an item with "use" slows the player: component `USE_EFFECTS`. Pose of the arms: `AvatarRendererMixin`; a `mannequin` with `equipment` shows it from the side in a scene.

## Entity that is only geometry (tried: `HangingCableRenderer`)

`EntityRenderer<E, S extends EntityRenderState>`: read light per piece in `extractRenderState` (`LightCoordsUtil.pack(block, sky)`), draw in `submit` with `submitCustomGeometry`. Bigger than its
hitbox: `getBoundingBoxForCulling`, distance: `shouldRenderAtSqrDistance` of the entity. Client menus registered in a loop: a lambda that captures the loop variable is a new object each time.

## Particles (tried: `client/particle`)

`TextureSheetParticle` -> `SingleQuadParticle(level, x, y, z, sprite)` with `getLayer()` (`Layer.TRANSLUCENT`); provider
`createParticle(type, level, x, y, z, xd, yd, zd, random)`; from the server with an exact speed: `sendParticles(type, x, y, z, 0, xd, yd, zd, 1)` (count 0); `setSpriteFromAge(sprites)`; constructor argument `sprites.first()`; `getLightColor` -> `public getLightCoords`.

## Drug shader (tried: `DrugPostEffect`, `GameRendererMixin`)

A vanilla post effect: `fabric/src/main/resources/assets/highcraft/post_effect/drugs.json` + `shaders/post/drugs.fsh` (written by hand, not generated).

- Frame: `GameRenderer.update` (camera, list `requestedPostEffects`) -> `extract` -> `render`: level, hand, `applyPostEffects`, then the HUD. The mixin adds our id at the end of
  `update` and writes the values at the head of `applyPostEffects`. Works with F1 and with an open screen, as in 1.21.1.
- `PostPass` fills its uniform buffers once from the JSON and creates them read-only. We replace ours in `customUniforms` (class tweaker) with a buffer with
  `USAGE_UNIFORM | USAGE_COPY_DST` once and call `createCommandEncoder().writeToBuffer(buffer.slice(), std140)` each frame. `PostPass.close()` closes whatever is in the map, so a
  resource reload needs no code.
- A new value: field in `DrugsConfig` of the shader, entry in the JSON (same order and type) and in `DrugPostEffect.request`. Only whole `vec4` (or four floats in a row), then the
  buffer is a plain list of floats. `values` holds one array per uniform block, a block may appear in several passes.
- **Memory of the last frames**: a target with `"persistent": true` keeps its picture (`history`). A pass cannot read and write the same target, so: drugs -> `swap`,
  `trail_keep` (`swap` + `history` -> `mixed`), blit `mixed` -> `history`, `trail_show` -> `minecraft:main`. The part of the old picture is `exp(-seconds / time)`, else it depends on the frame
  rate; 0 after a gap of 0.5 s (the target still holds the last trip). Colours have 8 bits: a mean has to move by at least 1/255 per frame or a ghost stays for good.
  Several inputs: `SamplerInfo` gets one size per input, in their order after `OutSize`.
- A pattern that stays in the world: add yaw and minus pitch, both divided by `camera.getFov()`, to the place on the screen measured in heights (`View`).
- A different look per dose: `TripStyle` (forms as weights, so they blend), `HighTint`. Anything rolled may only change while its strength is 0, or it jumps on the screen.
- `glslangValidator -S frag <file>` (`apt-get install glslang-tools`) checks a shader in a second, before the client starts.
- Tried with Sodium, Iris and a shader pack as well.
- GLSL 330 with `layout(location = 0)`, sampler `InSampler`, block `SamplerInfo { vec2 OutSize; vec2 InSize; }` instead of `oneTexel`. Inputs are not filtered unless
  `"bilinear": true`, as in 1.21.1.
- If it does not load, vanilla logs `Failed to load post effect` once and leaves it out until the next reload.

## Camera sway and FOV (tried: `CameraMixin`, `AbstractClientPlayerMixin`)

- No events. NeoForge's `ComputeCameraAngles` sat on the first `setRotation` of the camera, before it moves back in third person: wrap the `setRotation` calls in
  `Camera.alignWithEntity` (0 minecart, 1 normal, 2 view from the front, 3 in bed). At the end of `update` it would be too late: the frustum is already made and third person would turn
  around the wrong point.
- Roll: `rotation.rotateZ(-degrees)` after `setRotation`, then set `up` and `left` again.
- `ComputeFovModifierEvent`: `@ModifyReturnValue` at `TAIL` of `AbstractClientPlayer.getFieldOfViewModifier` (the spyglass returns earlier).

## Sodium and Iris (tried: Sodium 0.9.4, Iris 1.12.5)

Vanilla render types and the submit pipeline, no mixins into the chunk renderer, then both work unchanged. Post effects run after the shader pack has written its picture. How to
test with a shader pack: skill `server-tests`, "With other mods".

## JEI (tried: `compat/jei`, JEI 32.5)

- Entry point `jei_mod_plugin` in `fabric.mod.json`, no annotation. `RecipeType` of JEI is now `IRecipeType` (`mezz.jei.api.recipe.types`), for recipes
  `IRecipeType.create(ModRecipes.X.get())`; `addRecipeCatalyst` -> `addCraftingStation(type, item)`.
- Recipes from `level.recipeAccess().getSynchronizedRecipes()`: they are there when JEI calls `registerRecipes`.
- Slots take `ItemStackTemplate` and `Ingredient` with `add(..)`; amounts of an ingredient need `ItemStack`s with a count.
