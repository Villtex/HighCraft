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
- HighCraft calls `ModItems.X.get()` in 287 places. Keep them: a small own `Registrar`/`Reg<T>` (`Supplier<T>` with `holder()`
  and `id()`) with the method names of `DeferredRegister` instead of editing every call.
- Private in vanilla, opened by Fabric API: `PoiTypes.register`, `BlockEntityRenderers.register`, `MenuScreens.register`.
- `SimpleParticleType`: `FabricParticleTypes.simple()`. Creative tab: `FabricCreativeModeTab.builder()`.
- Data registries of our own: `F.event.registry.DynamicRegistries.registerSynced(key, codec)`.

## Events HighCraft uses

| NeoForge | Fabric |
|---|---|
| `PlayerTickEvent.Post` (server) | `ServerTickEvents.END_LEVEL_TICK`, loop over `level.players()` |
| `MobEffectEvent.Expired`, `.Remove` | `ServerMobEffectEvents.AFTER_REMOVE` / `ALLOW_EARLY_REMOVE` (milk etc.; replaces `EffectCure`) |
| `LivingIncomingDamageEvent` | `ServerLivingEntityEvents.ALLOW_DAMAGE` (false = cancel) |
| `CanPlayerSleepEvent` | `EntitySleepEvents.ALLOW_SLEEPING` (return a `Player.BedSleepingProblem`, null = allow) |
| `PlayerEvent.PlayerRespawnEvent` | `ServerPlayerEvents.AFTER_RESPAWN` (old, new, alive = came back from the End) |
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

An event callback on both sides (`UseEntityCallback`) needs its own `level.isClientSide()` check.

## Items, fluids, energy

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
- Recipes on the client (JEI, menu): `RecipeSynchronization.synchronizeRecipeSerializer(serializer)` on both sides at start, client
  `ClientRecipeSynchronizedEvent` with `recipes.getAllOfType(TYPE)`. (Signatures checked, not run yet.)
- Menu with a block position: read data through `ContainerData` where possible and use the plain `MenuType` as in the sample;
  otherwise `ExtendedMenuType` + `ExtendedMenuProvider`. `ContainerData` has 16 bits per value: split energy into two.
- Packets: `PayloadTypeRegistry.clientboundPlay()/serverboundPlay().register(type, codec)`, `ServerPlayNetworking.send(player, payload)`,
  `ServerPlayNetworking.registerGlobalReceiver(type, (payload, ctx) -> ..)`. HighCraft needs none so far.

## Config

Forge Config API Port 26.4.4 (`maven.modrinth:forge-config-api-port:m3XFVcWH`, MPL-2.0) brings the original class
`net.neoforged.neoforge.common.ModConfigSpec` and a config screen for Mod Menu; `HighCraftConfig` stays almost as it is and the
file names stay the same. Register with `fuzs.forgeconfigapiport.fabric.api.v6.ConfigRegistry`. Decided by the user:
it is bundled with `include(implementation(..))`, so players install nothing extra. (Classes checked, not run yet.)

## Access

Private members: `fabric/src/main/resources/highcraft.classtweaker`, first line `classTweaker v1 official`, then e.g.
`accessible method <class> <init> (Z)V`; add `"accessWidener": "highcraft.classtweaker"` to `fabric.mod.json` (`build.gradle` picks the
file up by itself). Mixins: `highcraft.mixins.json` with `"client"` for client classes. Order of preference: event, class tweaker,
`@Inject`/`@WrapOperation`; never `@Overwrite`. A server start does not check client mixins, the client test does.
