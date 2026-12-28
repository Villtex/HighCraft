---
name: fabric-api-264
description: "NeoForge -> Fabric 26.4.1 for everything HighCraft uses: registration, events, item/fluid/energy storages, attachments, menus, config, loot, client registries, recipe sync."
---

# NeoForge -> Fabric (26.4.1)

Compiled and tried sample code for all of it: `references/VerifiedApis.java.txt` (server) and
`references/VerifiedClientApis.java.txt`. Read the matching lines there before writing something new. `F.` = `net.fabricmc.fabric.api.`

## Registration

- `Registry.register(BuiltInRegistries.X, id, object)`; for effects `Registry.registerForHolder(..)` (a `Holder` is what
  `MobEffectInstance` wants, no more `getDelegate()`).
- The id has to be in the properties before the object is built (`setId`), so a block registers before its item and its block
  entity type. Fabric sorts nothing: the order is the order in which the classes initialise.
- HighCraft's own `Registrar`/`Reg<T>` (package `registry`) have the method names of `DeferredRegister`/`DeferredHolder`: `X.get()`,
  `X.getDelegate()` (the `Holder`, for effects), `X.getId()`, `BLOCKS.registerBlock(name, factory, props)`, `ITEMS.registerItem(name, p -> ..)`,
  `registerSimpleBlockItem(ModBlocks.X)`. They set the id in the properties. A new `ModXyz` class needs its `init()` line in `HighCraft`.
- **Registration happens at once, not later as with NeoForge.** A static list in an item or block class that names `ModItems.Y` reads `null`
  without an error when `Y` stands further down in `ModItems`: use `() -> ModItems.Y.get()`. The same goes for blocks that name an item in their
  constructor (seeds of the crops): even `ModItems.Y` as a supplier argument would load `ModItems` before the blocks exist.
- `Holder.value()` of an own object throws until the registries freeze (after all mods have loaded); `Reg` therefore keeps the value itself.
- A registered particle type without a client provider stops the client at start ("missing corresponding provider registration").
- Private in vanilla, opened by Fabric API: `PoiTypes.register`, `BlockEntityRenderers.register`, `MenuScreens.register`.
- `SimpleParticleType`: `FabricParticleTypes.simple()`. Creative tab: `FabricCreativeModeTab.builder()`.
- Client registries (`MENU_SCREEN`, ..) refuse the same object twice ("Adding duplicate value"). `MachineScreen::new` in a loop is one object: one line per menu.
- Data registries of our own: `F.event.registry.DynamicRegistries.registerSynced(key, codec)`.

## Events HighCraft uses

| NeoForge | Fabric |
|---|---|
| `PlayerTickEvent.Post` (server) | `ServerTickEvents.END_LEVEL_TICK`, loop over `level.players()` |
| `MobEffectEvent.Expired`, `.Remove` | `ServerMobEffectEvents.AFTER_REMOVE` runs for every removal: `effect.getDuration() == 0` means it ran out, otherwise a command, milk or death removed it. **Do not veto with `ALLOW_EARLY_REMOVE`**: with `removeAllEffects` (milk) the kept effect loses its attribute modifiers and the client is told it is gone |
| `EffectCure`, `EffectCures.MILK` | none: own mixin `ClearAllStatusEffectsMixin` adds the hangover effects again (game test `milkDoesNotCureHangover`) |
| `LivingIncomingDamageEvent` | `ServerLivingEntityEvents.ALLOW_DAMAGE` (false = cancel) |
| `CanPlayerSleepEvent` | `EntitySleepEvents.ALLOW_SLEEPING` (null = allow, else `new Player.BedSleepingProblem(message)`, vanilla shows the message). Runs after the vanilla checks, the spawn point is already set |
| `PlayerEvent.PlayerRespawnEvent` | `ServerPlayerEvents.AFTER_RESPAWN` (old, new, alive = came back from the End). **Attachments are copied by a listener of the same event**: register in a phase after `Event.DEFAULT_PHASE` (`CommonEvents`), or changes are overwritten in about every second start |
| `PlayerInteractEvent.EntityInteract` | `UseEntityCallback.EVENT` (runs on both sides, before the villager opens its menu) |
| `ServerAboutToStartEvent` | `ServerLifecycleEvents.SERVER_STARTING` (registries are loaded, levels are not) |
| `ChunkEvent.Load` | `ServerChunkEvents.CHUNK_LOAD` |
| `RegisterCommandsEvent` | `CommandRegistrationCallback.EVENT` |
| `VillagerTradesEvent`, `WandererTradesEvent` | none, trades are data (skill `data-264`) |
| global loot modifiers | `LootTableEvents.MODIFY` (add pools) or `MODIFY_DROPS` (change the result) |
| `ItemTooltipEvent` | `ItemTooltipCallback.EVENT` |
| `ClientTickEvent.Post` | `ClientTickEvents.END_CLIENT_TICK` |
| `ClientPlayerNetworkEvent.LoggingOut` | `ClientPlayConnectionEvents.DISCONNECT` |
| `RegisterGuiLayersEvent` | `HudElementRegistry.addFirst/attachElementAfter(VanillaHudElements.X, id, element)` |
| `RegisterParticleProvidersEvent` | `ParticleProviderRegistry.getInstance().register(type, sprites -> provider)` |
| `RegisterMenuScreensEvent`, `EntityRenderersEvent.RegisterRenderers` | client registries, see `VerifiedClientApis` (since 26.4 with a cast to `WritableRegistry`) |
| `ComputeFovModifierEvent`, `ViewportEvent.ComputeCameraAngles` | no event: mixins (`Camera`), skill `client-render-264` |

`event/CommonEvents` holds the ones from the table that are in use; `DrugTests` covers them.

The order of mods, and with it of listeners in the same phase, changes from start to start. An event callback on both sides (`UseEntityCallback`) needs its own `level.isClientSide()` check.

## Items, fluids, energy

Tried in part 3 (`ModCapabilities`, `block/entity`, tests in `MachineTests`):

- **Vanilla hoppers use `ItemStorage.SIDED`** when the block entity itself is no `Container`: one rule set for hoppers and pipes, also at the upper half
  of the tent. So our block entities do not implement `Container`, they only own one.
- `MachineInventory` = `SimpleContainer` + `WorldlyContainer`: `canPlaceItem` for everybody (the menu asks it as well),
  `canPlaceItemThroughFace`/`canTakeItemThroughFace` for automation. `ContainerStorage.of(inv, null)` ignores the face rules, always pass a side.
- `SimpleContainer.setChanged()` has no slot and is held back by Fabric until a transaction commits: refresh caches and comparators there. It is not
  called when the item list is filled directly while loading.
- One `registerForBlocks` provider with `basePos(state, pos)` serves both halves of the tent.
- Offer: `ItemStorage.SIDED` / `FluidStorage.SIDED` / `EnergyStorage.SIDED` `.registerForBlockEntity((be, side) -> storage, TYPE)`.
  The upper half of the grow tent has no block entity: `registerForBlocks((level, pos, state, be, side) -> .., block)` and forward
  to `pos.below()`. No `invalidateCapabilities` needed, `find` asks every time.
- Item inventory: a vanilla `SimpleContainer` in the block entity, `ContainerStorage.of(container, side)` for pipes; limits per side
  through `WorldlyContainer` (vanilla hoppers obey it too). That replaces `ItemStackHandler`, `AutomationItemHandler`, `SlotItemHandler`.
- Fluids count in droplets: `FluidConstants.BUCKET` = 81000, 1 mB = 81. Water of the grow tent: `SingleFluidStorage.withFixedCapacity`,
  accept only `FluidVariant.of(Fluids.WATER)`; keep mB in the menu, the config and the recipes.
- Energy: Team Reborn Energy (`include`d in our jar), `SimpleEnergyStorage(capacity, maxInsert, maxExtract)`, react in
  `onFinalCommit()`. Its unit E counts 1:1 as FE.
- Every change runs in `try (var tx = Transaction.openOuter()) { ..; tx.commit(); }`; without `commit` it is undone (= simulate).
- Other blocks' storage: `BlockApiCache.create(EnergyStorage.SIDED, serverLevel, pos)` instead of `find` every tick.

## Player data, recipes, menus

- `AttachmentRegistry.create(id, b -> b.persistent(codec).initializer(..).copyOnDeath().syncWith(streamCodec, AttachmentSyncPredicate.targetOnly()))`;
  `player.getAttachedOrCreate(TYPE)`, `setAttached`. `setAttached` with the same, changed object does nothing (`equals`): make
  `PlayerDrugData` immutable or `removeAttached` first.
- Recipes on the client: `RecipeSynchronization.synchronizeRecipeSerializer(serializer)` in common code (`ModRecipes`), then anywhere
  `level.recipeAccess().getSynchronizedRecipes().getAllOfType(TYPE)` / `getFirstMatch(..)` (tried in the client test). JEI: `ClientRecipeSynchronizedEvent`.
- Server: `serverLevel.recipeAccess()`; `/reload` creates a new `RecipeManager`, comparing the instance is enough to drop caches (tried).
- Menu with a block position: read data through `ContainerData` where possible and use the plain `MenuType` as in the sample;
  otherwise `ExtendedMenuType` + `ExtendedMenuProvider`. `ContainerData` has 16 bits per value: split energy into two.
- Client events (tried): `ClientTickEvents.END_CLIENT_TICK`, `ItemTooltipCallback` (not called for hidden tooltips, so `lines.add(1, ..)` is safe),
  `ClientPlayConnectionEvents.DISCONNECT`.
- Packets: `PayloadTypeRegistry.clientboundPlay()/serverboundPlay().register(type, codec)`, `ServerPlayNetworking.send(player, payload)`,
  `ServerPlayNetworking.registerGlobalReceiver(type, (payload, ctx) -> ..)`, handlers run on the main thread. Tried in `phone/` (`PhonePayloads`, `Phone`, `ClientPhone`):
  records with `StreamCodec.composite`, lists with `X.apply(ByteBufCodecs.list())`. Ask `canSend` first (players of game tests have no channels), trust nothing the client sends.
- Packets while joining (`VersionPayload`, tried with two games): `PayloadTypeRegistry.clientboundConfiguration()`, a `ConfigurationTask` from `ServerConfigurationConnectionEvents.BEFORE_CONFIGURE`,
  `canSend` already works there, the answer calls `packetListener().completeTask(type)`. Fabric compares the registries in the same event and throws out clients that lack an id:
  whatever has to come before needs its own phase before `Event.DEFAULT_PHASE`. Client handlers run on the network thread there.
- Data of the whole server, also for players who are offline: `SavedDataType<>(id, New::new, CODEC, null)` (Fabric allows the missing data fixer),
  `server.getDataStorage().computeIfAbsent(TYPE)`, `setDirty()` after every change (`PhoneData`, test `phoneDataIsSaved` writes to the disk).
- Teaching a vanilla villager something: a `Goal` without flags added in `ServerEntityEvents.ENTITY_LOAD` (`ArmedNpcs`), the goals run next to the brain. `ShowTradesToPlayer` empties his main
  hand after showing goods. Level 1 without a workstation loses the profession: tests use level 2.
- Own entity (`ModEntities`, `MeetingVillager`): `EntityType.Builder.<T>of(..).noSave().noSummon().build(ResourceKey)`, `FabricDefaultAttributeRegistry.register(type, attributes)`
  (every living entity needs it), on the client `EntityRenderers.register((WritableRegistry<..>) BuiltInClientRegistries.ENTITY_RENDERER, type, X::new)`. A subclass of
  `Villager` can use `VillagerRenderer`; clothes are the texture of the profession. `setVillagerData` with a new profession forgets the offers: set them afterwards.
- An entity between two blocks (`HangingCable`): saved positions, the other end synced as `VECTOR3`; an index by position is kept with `ServerEntityEvents.ENTITY_LOAD`/`ENTITY_UNLOAD` (`PowerGrid`).
- Click with an item on a block that has a screen: `UseBlockCallback` (both sides, check spectator, `mayBuild` and `mayInteract` yourself), `useOn` comes too late.
- More block states for a vanilla point of interest: `PoiTypes.registerBlockStates(PoiTypes.LIGHTNING_ROD, states)` through the class tweaker, once, in `onInitialize` (`LightningCatcherBlockEntity`).
- Block entity data in the item: `collectImplicitComponents`/`applyImplicitComponents`/`removeComponentsFromTag` and `copy_components` in the loot table. Leave the component out when it is empty, or items do not stack.
- Redstone-like block that joins diagonally: neighbours of neighbours get no `updateShape`, tell them in `onPlace` and `affectNeighborsAfterRemoval` (`PowerCableBlock.tellDiagonal`).
- Something to sit on (`SeatBlock`, `Seat`): an entity without a renderer of its own (`NoopRenderer`), `passengerAttachments(0f)`, discards itself without a passenger. Not `noSave()`: the player
  saves what he rides, so he sits again after logging in. `startRiding(seat, true, true)` skips the 60 ticks vanilla blocks after getting up; `forceSetRotation` turns the player on both sides.
  Our own `tick()` without `super.tick()` must not use `getInBlockState()`, it is only refreshed there. Vanilla example: `Cushion`.
- An item that keeps a block state: `copy_state` in the loot table, `DataComponents.BLOCK_STATE`, item model `select` on `minecraft:block_state`. Give the item the default value as component, or
  collected and crafted ones do not stack. A dye in the hand: `stack.get(DataComponents.DYE)`.
- Inventory in an item (`FannyPackMenu`): component `minecraft:container`, written at every `setChanged`; block all clicks on the held slot **and** `SWAP` with its number, and let
  `stillValid` compare the stack in the hand by identity. Otherwise it can be duplicated.

## Config

Forge Config API Port 26.4.4 (`maven.modrinth:forge-config-api-port:m3XFVcWH`, MPL-2.0) brings the original class
`net.neoforged.neoforge.common.ModConfigSpec` and a config screen for Mod Menu; `HighCraftConfig` stays almost as it is and the
file names stay the same. Decided by the user: bundled with `include(implementation(..))`, players install nothing extra. Tried on 26.4.1:

- `ConfigRegistry.INSTANCE.register(modid, type, spec[, fileName])` (`fuzs.forgeconfigapiport.fabric.api.v6`), `ModConfig` is in
  `fuzs.forgeconfigapiport.fabric.fml.config`. **v6 renamed the types**: `COMMON` -> `LOCAL`, `SERVER` -> `SYNCED`, and the default file names with
  them (`-local.toml`). So pass `"highcraft-common.toml"` explicitly.
- `CLIENT` is registered in `HighCraftClient`: otherwise a dedicated server writes `highcraft-client.toml`. So common code may read client
  options only where it runs on the client.
- Config screen: `ConfigScreenFactoryRegistry.INSTANCE.register(modid)` (`fabric.api.v6.client`) in `HighCraftClient` is all Mod Menu needs (tried, scene `mods_modmenu`).

## Access

Private members: `fabric/src/main/resources/highcraft.classtweaker`, first line `classTweaker v1 official`, then e.g.
`accessible method <class> <init> (Z)V`; add `"accessWidener": "highcraft.classtweaker"` to `fabric.mod.json` (`build.gradle` picks the
file up by itself). Mixins: `highcraft.mixins.json` with `"client"` for client classes. Order of preference: event, class tweaker,
`@Inject`/`@WrapOperation`; never `@Overwrite`. A server start does not check client mixins, the client test does.
