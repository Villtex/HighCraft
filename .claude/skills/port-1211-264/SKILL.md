---
name: port-1211-264
description: "Porting HighCraft code from NeoForge 1.21.1 to Fabric 26.4.1: workflow with wip/java, mechanical script, table of vanilla API changes, silent mistakes."
---

# 1.21.1 -> 26.4.1: workflow and API changes

The original is `src/main/java` (NeoForge 1.21.1) and stays as it is. The port grows in `fabric/`. Loader-specific things (events,
registries, capabilities): skill `fabric-api-264`. JSON: `data-264`. Rendering: `client-render-264`, `geckolib-264`.

## Workflow

1. `tools/setup_container.sh` (fresh container), then `cd fabric`.
2. Bring sources over: `python3 ../tools/port/neo_to_fabric.py import [subfolder]` copies to `fabric/wip/java` and applies the
   mechanical rules. A pattern that shows up more than a few times becomes a rule there (check it with javap first).
3. Compile: `CI=true ./gradlew compileJava -Pwip -q > build.log 2>&1; python3 ../tools/port/wip_errors.py build.log` (5 seconds).
   Single messages: `grep -A3 'error:' build.log | head -40`. Never read the whole log.
4. Order: class headers first (`cannot find symbol` in `extends`/`implements`/imports: they cause hundreds of follow-up
   errors), then method signatures (`does not override`), then bodies. Collect a whole package per compile run, not single files.
   The count goes up in between, because javac only checks bodies once the headers are right.
5. A package with 0 errors that needs nothing unported moves to `src/main/java`. A file in `wip/java` replaces the file of the
   same path in `src/main/java` when compiling with `-Pwip`; the normal build ignores `wip/` and stays green.
6. Behaviour stays as in the original: same ids, values, config names. Forced differences go to `docs/NOTES.md`.

## Vanilla changes (all checked against the 26.4.1 jar)

"script" = `neo_to_fabric.py` does it already.

| 1.21.1 | 26.4.1 | |
|---|---|---|
| `ResourceLocation` | `Identifier` | script |
| `level.isClientSide`, `level.random` | `isClientSide()`, `getRandom()` | script |
| `SoundType.METAL`, `.sound(SoundType)` | `BlockSoundSets.METAL` (`net.minecraft.world.level.block.sounds`), `.sound(ResourceKey<BlockSoundSet>)`; block sounds are a data registry | script |
| `Mth.clamp` | `Math.clamp` (for int: `Math.clamp(long, int, int)`) | script |
| `InteractionResultHolder`, `ItemInteractionResult`, `sidedSuccess(..)` | `InteractionResult` constants; `PASS_TO_DEFAULT_BLOCK_INTERACTION` -> `TRY_WITH_EMPTY_HAND` | script |
| `UseAnim`, `ArmorItem.Type` | `ItemUseAnimation`, `ArmorType` (`net.minecraft.world.item.equipment`) | script |
| `MobEffects.MOVEMENT_SPEED/CONFUSION/DAMAGE_RESISTANCE` ... | `SPEED`, `NAUSEA`, `RESISTANCE` ... | script |
| `PushReaction.DESTROY/BLOCK` | `POPPED`/`IMMOVEABLE` | script |
| `player.displayClientMessage(c, true/false)` | `sendOverlayMessage(c)` / `sendSystemMessage(c)` | script |
| `appendHoverText(stack, ctx, List, flag)` | `(stack, ctx, TooltipDisplay, Consumer<Component>, flag)` | script |
| `Block.codec()`, `simpleCodec` | gone | script |
| `updateShape`, `neighborChanged`, `getAnalogOutputSignal(state, level, pos)` | new parameter lists; the last one got a `Direction` | script |
| `ArmorItem` | `Item` with `props.humanoidArmor(material, ArmorType.X)`; `ArmorMaterial` is a record `(durability, defense map, enchantmentValue, Holder<SoundEvent>, toughness, knockback, repair TagKey<Item>, ResourceKey<EquipmentAsset>)`, not a registry entry | |
| `Item.use` | returns `InteractionResult`, the new stack goes into the result or the hand | |
| `inventoryTick(stack, level, entity, slot, selected)` | `(stack, ServerLevel, entity, EquipmentSlot)` | |
| `Item/Block.Properties` | need the id before the object is built: `props.setId(ResourceKey.create(Registries.ITEM, id))`; block items add `useBlockDescriptionPrefix()` | |
| `new Slot(container, i, x, y)` | fifth argument `Slot.Section.INPUT/FUEL/RESULT/CONTAINER/INVENTORY/HOTBAR`; player slots: `addStandardInventorySlots(inv, x, y)` | |
| `saveAdditional(CompoundTag, Provider)`, `loadAdditional` | `(ValueOutput)`, `(ValueInput)`: `o.putInt(k, v)`, `i.getIntOr(k, 0)`, `o.store(k, codec, v)`, `i.read(k, codec)`, `ContainerHelper.saveAllItems(o, list)`, children `o.child(k)`, `i.child(k)` (Optional) | |
| `getUpdateTag(Provider)` | `getUpdateTag(HolderGetter.Provider)`, usually `return saveCustomOnly(p)` | |
| `CompoundTag.getInt(k)` | Optional; `getIntOr(k, 0)`, `getStringOr(k, "")`, `getCompoundOrEmpty(k)`, `getListOrEmpty(k)` | |
| `onRemove(state, level, pos, newState, moved)` | contents drop in `BlockEntity.preRemoveSideEffects(pos, state)`; neighbours in `Block.affectNeighborsAfterRemoval(state, ServerLevel, pos, moved)`, where the block entity is already gone | |
| `BlockEntityType.Builder.of(F, blocks).build(null)` | `new BlockEntityType<>(F, Set.of(blocks))` | script |
| `RenderShape.ENTITYBLOCK_ANIMATED` | gone: `INVISIBLE`, the renderer draws | |
| `FarmBlock`, `BushBlock` (base of plants), `ItemNameBlockItem` | `FarmlandBlock`, `VegetationBlock`, `BlockItem` without `useBlockDescriptionPrefix()` | |
| `entityInside(state, level, pos, entity)` | plus `InsideBlockEffectApplier, boolean` | |
| `MobEffect.applyEffectTick(entity, amp)` | `(ServerLevel, entity, amp)`, server only | |
| `entity.hurt(src, n)` | `hurtServer(serverLevel, src, n)` | |
| `Recipe.assemble(input, registries)`, `getResultItem`, `canCraftInDimensions` | `assemble(input)`; the others are gone; new: `showNotification()`, `group()`, `placementInfo()`, `recipeBookCategory()` | |
| `RecipeSerializer` class | record `new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC)` | |
| recipe result as `ItemStack` | `ItemStackTemplate` (no `ItemStack` while data loads: "Components not bound yet") | |
| `level.getRecipeManager().getAllRecipesFor(T)` | server: `serverLevel.recipeAccess().getAllOfType(T)` (Fabric), `getRecipeFor(T, input, level)`; client: synchronized recipes, see `fabric-api-264` | |
| `RecipeHolder.id()` | a `ResourceKey`: compare `id().identifier()` | |
| `LootItemFunctionType`, `LootItemConditionType` | gone: register the `MapCodec` itself, override `codec()`; a condition also needs `constantValue(..)` and `validate(..)` | |
| `VillagerTrades.ItemListing` | data: `villager_trade` + `trade_set`, see `data-264` | |
| `new VillagerProfession(name, ..)` | takes a `Component` name and `Int2ObjectMap<ResourceKey<TradeSet>>`; villager data holds a `Holder` of it | |
| `source.hasPermission(2)` | `Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)` as `requires` | |
| `StringArgumentType.word()`, `FloatArgumentType.floatArg(..)` | `StringArgument.word()`, `FloatArgument.floatArg(..)` from `net.minecraft.commands.arguments` - see "crash" below | |
| `SharedSuggestionProvider.suggest` | `.suggests(SuggestionProviders.serverOnly((server, ctx, b) -> SuggestionContext.suggest(list, b)))` | |
| `getMinBuildHeight/getMaxBuildHeight` | `getMinY()`, `getMaxY() + 1` | |
| `isValidBonemealTarget`, `isBonemealSuccess`, `performBonemeal` | one more argument: `BonemealSource source` (`world.level.block`) | |
| `public getCloneItemStack(level, pos, state)` | `protected`, plus `boolean includeData` | |
| `CommonHooks.canCropGrow/fireCropGrowPost`, `level.isAreaLoaded(pos, 1)` | plain `if`; `level.hasChunksAt(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))` | |
| `getGrowthSpeed(state, level, pos)` | `getGrowthSpeed(this, level, pos)` | |
| `Block.getDrops(state, level, pos, be)` | plus breaker and tool: `.., null, null, ItemStack.EMPTY` | |
| `state.getOffset(level, pos)`, `biome.coldEnoughToSnow(pos)` | `getOffset(pos)`, `coldEnoughToSnow(pos, level.getSeaLevel())` | |
| `Blocks.WHITE_BED`, `Blocks.WHITE_CONCRETE_POWDER` | colour collections: `Blocks.BED.white()`, `Blocks.CONCRETE_POWDER.white()` | |
| `SoundEvents.FUNGUS_BREAK` (sounds of a block sound set) | `SoundEvents.FUNGUS.breakSound().orElseThrow().value()` | |
| `BlockTags.MUSHROOM_GROW_BLOCK` | `OVERRIDES_MUSHROOM_LIGHT_REQUIREMENT` (same blocks) | script |
| `stack.getBurnTime(RecipeType.SMELTING)` | component `DataComponents.COOKING_FUEL`; the time needs a `LootContext`: `ProcessingMachineBlockEntity.burnTime` | |
| `stack.getCraftingRemainingItem()` | `stack.getCraftingRemainder()` (Fabric), an `ItemStackTemplate` or `null` | |
| `SizedIngredient` (NeoForge) | own record `recipe/SizedIngredient` | |
| `ItemHandlerHelper.calcRedstoneFromInventory` | `AbstractContainerMenu.getRedstoneSignalFromContainer(container)`, same result | |
| `level.updateNeighbourForOutputSignal` in `onRemove` | `Containers.updateNeighboursAfterDestroy(state, level, pos)` in `affectNeighborsAfterRemoval` | |
| subclass of a vanilla recipe (`ShapelessRecipe`) | `getSerializer` is typed with the base class: `RecipeSerializer<ShapelessRecipe>` made with `xmap`; its fields are opened in the class tweaker | |
| `RecipeType<..>` recipes that are not for the recipe book | `isSpecial() true`, `PlacementInfo.NOT_PLACEABLE`, any `RecipeBookCategories.X` | |
| `DeferredRegister`, `DeferredHolder`, `DeferredItem/Block` | own `Registrar`, `Reg` (skill `fabric-api-264`) | |
| `RecipeType.simple(id)` | anonymous `new RecipeType<>() { toString }` | |
| `stack.getFoodProperties(entity) != null` | `stack.has(DataComponents.FOOD)` | |
| `FoodProperties.Builder.fast()` | `props.food(food, Consumables.defaultFood().consumeSeconds(0.8f).build())` | |
| `getFoodData().setExhaustion/getExhaustionLevel` | gone; field opened in `highcraft.classtweaker` | |
| `getInventory().items`, `player.getData(ModAttachments.X)` | `getNonEquipmentItems()`, `getAttachedOrCreate(..)` | script |
| `getCooldowns().addCooldown(item, n)` | takes the `ItemStack` | |
| `stack.hurtAndBreak(1, p, LivingEntity.getSlotForHand(hand))` | `hurtAndBreak(1, p, hand)`; the variant with a `ServerLevel` takes a `ServerPlayer` or `null`: pass `p instanceof ServerPlayer sp ? sp : null`, do not skip other players | script (hand) |
| `BoneMealItem.applyBonemeal(stack, level, pos, player)` | `growCrop(stack, level, pos)` | |
| `new DamageSource(registryOrThrow(DAMAGE_TYPE).getHolderOrThrow(key))` | `level.damageSources().source(key)` | |
| `flag.hasShiftDown()` (NeoForge) | nothing on `TooltipFlag`; client: `Minecraft.hasShiftDown()`, common code: `DrugItem.shiftDown` | |
| `level.isDay()` | `level.isBrightOutside()` | script |
| `SoundEvents.CAT_PURR` and other sounds of animals with variants | `SoundEvents.CAT_SOUNDS.get(CatSoundVariants.SoundSet.CLASSIC).adultSounds().purrSound()` (Optional) | |
| fluids: tags for behaviour | `Fluid.Properties`; no separate flowing/still classes | |

## Compiles, but wrong

- **Brigadier's own argument types and plain predicates in `requires` still compile and crash the game when a world is
  loaded** (26.4). Always use the types from `net.minecraft.commands.arguments` and `Commands.hasPermission`.
- **`#minecraft:dirt` / `BlockTags.DIRT` shrank to dirt, coarse and rooted dirt.** Grass, podzol, mycelium, moss and mud are in
  `SUBSTRATE_OVERWORLD` (the script replaces it; adds pale moss). Same name does not mean same content: for every vanilla tag compare the JSON in the
  26.4.1 jar (`data/minecraft/tags/block`) with what 1.21.1 had. JSON of our own is affected too, `--check` does not notice it.
- `tag.getString(k).equals("x")` is always false (Optional). Same with `map.get(holder.id())` and `Identifier` keys.
- NeoForge extension methods without `@Override` (e.g. `getLightEmission(state, level, pos)`, `getRenderBoundingBox`, `onLoad`)
  compile on Fabric and are never called.
- `ItemStack.useOn` returns a new `Success`: ask `consumesAction()`, never `== SUCCESS`.
- Static lists that name registry entries can hold `null`, see "Registration" in `fabric-api-264`.
- A static field with an `ItemStack` in a class that is loaded early: "Components not bound yet". Use a supplier.
- `Player.drop`, `placeItemBackInInventory` take `Prediction.SERVER_ONLY` on the server side.
- GUI text colours without alpha (`0x404040`) are not drawn: `0xFF404040`.
- Never call `move()` on an entity on the client.

## When a part is finished

Update the status in `docs/PLAN.md`, put new knowledge into the matching skill, update this table if a row was missing.
