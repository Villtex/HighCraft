package de.highcraft.gametest;

import de.highcraft.block.HighCropBlock;
import de.highcraft.block.HopCropBlock;
import de.highcraft.block.MachineType;
import de.highcraft.block.entity.AbstractMachineBlockEntity;
import de.highcraft.drug.DrugDoses;
import de.highcraft.drug.DrugHandler;
import de.highcraft.drug.DrugType;
import de.highcraft.drug.PlayerDrugData;
import de.highcraft.drug.Quality;
import de.highcraft.event.CommonEvents;
import de.highcraft.lab.Cellar;
import de.highcraft.recipe.MachineRecipe;
import de.highcraft.registry.ModAttachments;
import de.highcraft.registry.ModBlocks;
import de.highcraft.registry.ModEffects;
import de.highcraft.registry.ModItems;
import de.highcraft.registry.ModMenus;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import team.reborn.energy.api.EnergyStorage;

import java.util.ArrayList;
import java.util.List;

/** Hops, vines, beer, wine and spirits, only in the Fabric version. */
public class BreweryTests {
    private static final BlockPos POS = new BlockPos(3, 2, 3), SOIL = new BlockPos(3, 1, 3), FOOT = SOIL.above();

    private static AbstractMachineBlockEntity machine(GameTestHelper helper, MachineType type) {
        helper.setBlock(POS, Blocks.AIR);
        helper.setBlock(POS, ModMenus.blockFor(type));
        AbstractMachineBlockEntity be = helper.getBlockEntity(POS, AbstractMachineBlockEntity.class);
        be.energyStorage().setStored(20000);
        return be;
    }

    /** Puts the things into a new machine, waits for the recipe and returns the first output. */
    private static ItemStack make(GameTestHelper helper, MachineType type, int time, ItemStack... inputs) {
        AbstractMachineBlockEntity be = machine(helper, type);
        for (int i = 0; i < inputs.length; i++) be.inventory().setItem(i, inputs[i]);
        for (int i = 0; i < time; i++) be.serverTick();
        ItemStack out = be.inventory().getItem(type.firstOutputSlot());
        helper.assertTrue(!out.isEmpty(), "nothing came out of the " + type.id + " after " + time + " ticks with " + List.of(inputs));
        for (int i = 0; i < inputs.length; i++) helper.assertTrue(be.inventory().getItem(i).isEmpty(), "left in the " + type.id + ": " + be.inventory().getItem(i));
        return out.copy();
    }

    private static ItemStack craft(GameTestHelper helper, ItemStack... stacks) {
        List<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);
        for (int i = 0; i < stacks.length; i++) items.set(i, stacks[i]);
        CraftingInput input = CraftingInput.of(3, 3, items);
        return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElseThrow().value().assemble(input);
    }

    /** Changes the biome around the machine, returns the one before: that of the test world is a hot one. */
    private static String biome(GameTestHelper helper, String biome) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(POS);
        String before = level.getBiome(at).unwrapKey().orElseThrow().identifier().toString();
        String area = " %d %d %d %d %d %d ".formatted(at.getX() - 1, at.getY() - 1, at.getZ() - 1, at.getX() + 1, at.getY() + 1, at.getZ() + 1);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput(), "fillbiome" + area + biome);
        return before;
    }

    private static void inPlains(GameTestHelper helper, Runnable test) {
        String before = biome(helper, "minecraft:plains");
        try {
            test.run();
        } finally {
            biome(helper, before);
        }
        helper.succeed();
    }

    private static ItemStack of(Item item, int n) { return new ItemStack(item, n); }

    private static void is(GameTestHelper helper, ItemStack stack, Item item, int count, int quality) {
        helper.assertTrue(stack.is(item) && stack.getCount() == count && Quality.get(stack) == quality, "got " + stack + " with " + Quality.get(stack) + " stars, expected " + count + " " + item + " with " + quality);
    }

    /** From wheat to the bottle. The vat stands in a mild climate: a star more. */
    @GameTest
    public void beer(GameTestHelper helper) {
        inPlains(helper, () -> {
            ItemStack greenMalt = make(helper, MachineType.VAT, 1200, of(Items.WHEAT, 4), of(Items.WATER_BUCKET, 1));
            is(helper, greenMalt, ModItems.GREEN_MALT.get(), 4, 0);
            SingleRecipeInput kiln = new SingleRecipeInput(greenMalt);
            ItemStack malt = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.SMELTING, kiln, helper.getLevel()).orElseThrow().value().assemble(kiln);
            is(helper, malt, ModItems.MALT.get(), 1, 0);
            is(helper, make(helper, MachineType.GRINDER, 240, malt), ModItems.CRUSHED_MALT.get(), 1, 0);
            ItemStack wort = make(helper, MachineType.BREW_KETTLE, 800, of(ModItems.CRUSHED_MALT.get(), 4), of(Items.WATER_BUCKET, 1));
            is(helper, wort, ModItems.SWEET_WORT.get(), 1, 0);
            ItemStack hopped = make(helper, MachineType.BREW_KETTLE, 800, wort, Quality.set(of(ModItems.HOPS.get(), 3), 3));
            is(helper, hopped, ModItems.HOPPED_WORT.get(), 1, 3);
            ItemStack young = make(helper, MachineType.VAT, 4800, hopped, of(ModItems.YEAST.get(), 1));
            is(helper, young, ModItems.YOUNG_BEER.get(), 1, 4);
            ItemStack beer = make(helper, MachineType.CASK, 4800, young, of(Items.GLASS_BOTTLE, 4));
            helper.assertTrue(beer.is(ModItems.BEER.get()) && beer.getCount() == 4 && Quality.get(beer) >= 4, "got " + beer);
        });
    }

    @GameTest
    public void wine(GameTestHelper helper) {
        inPlains(helper, () -> {
            ItemStack crushed = make(helper, MachineType.GRINDER, 320, Quality.set(of(ModItems.GRAPES.get(), 8), 2));
            is(helper, crushed, ModItems.CRUSHED_GRAPES.get(), 1, 2);
            ItemStack fermented = make(helper, MachineType.VAT, 4800, crushed, of(ModItems.YEAST.get(), 1));
            is(helper, fermented, ModItems.FERMENTED_GRAPES.get(), 1, 3);
            ItemStack young = make(helper, MachineType.PRESS, 400, fermented);
            is(helper, young, ModItems.YOUNG_WINE.get(), 1, 3);
            helper.assertTrue(make(helper, MachineType.CASK, 9600, young, of(Items.GLASS_BOTTLE, 3)).is(ModItems.WINE.get()), "no wine");
        });
    }

    /** Vodka runs twice through the still, schnapps once; both are diluted in the crafting grid. */
    @GameTest
    public void spirits(GameTestHelper helper) {
        inPlains(helper, () -> {
            ItemStack mash = make(helper, MachineType.BREW_KETTLE, 800, of(Items.POTATO, 7), of(ModItems.CRUSHED_MALT.get(), 1), of(Items.WATER_BUCKET, 1));
            ItemStack fermented = make(helper, MachineType.VAT, 4800, mash, of(ModItems.YEAST.get(), 1));
            is(helper, fermented, ModItems.FERMENTED_POTATO_MASH.get(), 1, 3);
            ItemStack raw = make(helper, MachineType.STILL, 800, fermented);
            is(helper, raw, ModItems.RAW_SPIRIT.get(), 1, 3);
            ItemStack pure = make(helper, MachineType.STILL, 800, raw, of(Items.CHARCOAL, 1));
            ItemStack[] bottles = {of(Items.GLASS_BOTTLE, 1), of(Items.GLASS_BOTTLE, 1), of(Items.GLASS_BOTTLE, 1)};
            is(helper, craft(helper, pure, of(Items.WATER_BUCKET, 1), bottles[0], bottles[1], bottles[2]), ModItems.VODKA.get(), 3, 3);

            ItemStack apples = make(helper, MachineType.VAT, 4800, make(helper, MachineType.GRINDER, 320, of(Items.APPLE, 7)), of(ModItems.YEAST.get(), 1));
            ItemStack spirit = make(helper, MachineType.STILL, 800, apples);
            is(helper, craft(helper, spirit, of(Items.WATER_BUCKET, 1), bottles[0], bottles[1], bottles[2]), ModItems.SCHNAPPS.get(), 3, 3);
        });
    }

    /** Vat and cask run without fuel and take no power, and every recipe of theirs takes exactly its time. */
    @GameTest
    public void passiveMachines(GameTestHelper helper) {
        for (MachineType type : List.of(MachineType.VAT, MachineType.CASK)) {
            for (var holder : helper.getLevel().recipeAccess().getAllOfType(type.kind.type())) {
                MachineRecipe recipe = holder.value();
                AbstractMachineBlockEntity be = machine(helper, type);
                helper.assertTrue(EnergyStorage.SIDED.find(helper.getLevel(), helper.absolutePos(POS), Direction.UP) == null, type.id + " can be connected to a cable");
                for (int i = 0; i < recipe.sizedIngredients().size(); i++) {
                    var ingredient = recipe.sizedIngredients().get(i);
                    be.inventory().setItem(i, of(ingredient.ingredient().items().findFirst().orElseThrow().value(), ingredient.count()));
                }
                for (int i = 1; i < recipe.processingTime(); i++) be.serverTick();
                int out = type.firstOutputSlot();
                helper.assertTrue(be.inventory().getItem(out).isEmpty(), holder.id().identifier() + " is too fast");
                be.serverTick();
                helper.assertTrue(be.inventory().getItem(out).is(recipe.result().item().value()), holder.id().identifier() + " is not finished");
                helper.assertValueEqual(be.energyStorage().getAmount(), 20000L, "energy");
            }
        }
        helper.succeed();
    }

    /** The bucket does not block the next batch. */
    @GameTest
    public void bucketGoesToTheOutputs(GameTestHelper helper) {
        AbstractMachineBlockEntity be = machine(helper, MachineType.BREW_KETTLE);
        int out = MachineType.BREW_KETTLE.firstOutputSlot();
        be.inventory().setItem(0, of(ModItems.CRUSHED_MALT.get(), 8));
        for (int batch = 1; batch <= 2; batch++) {
            be.inventory().setItem(1, of(Items.WATER_BUCKET, 1));
            be.energyStorage().setStored(20000);
            for (int i = 0; i < 800; i++) be.serverTick();
            helper.assertValueEqual(be.inventory().getItem(out).getCount(), batch, "wort");
            ItemStack buckets = be.inventory().getItem(out + 1);
            helper.assertTrue(buckets.is(Items.BUCKET) && buckets.getCount() == batch, "buckets: " + buckets);
            helper.assertTrue(be.inventory().getItem(1).isEmpty(), "the slot for the water is not free");
        }
        helper.succeed();
    }

    /** Ice cools, magma heats, both together are right; in the cold it takes twice as long, in the heat it costs a star. */
    @GameTest(maxTicks = 100)
    public void temperatureOfTheVat(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(POS);
        String before = biome(helper, "minecraft:desert");
        helper.assertValueEqual(Cellar.temperature(helper.getLevel(), at), Cellar.HOT, "temperature in the desert");
        biome(helper, "minecraft:plains");
        helper.assertValueEqual(Cellar.temperature(helper.getLevel(), at), Cellar.RIGHT, "temperature in plains");
        helper.setBlock(POS.below(), Blocks.MAGMA_BLOCK);
        helper.assertValueEqual(Cellar.temperature(helper.getLevel(), at), Cellar.HOT, "temperature on magma");
        is(helper, make(helper, MachineType.VAT, 4800, Quality.set(of(ModItems.HOPPED_WORT.get(), 1), 3), of(ModItems.YEAST.get(), 1)), ModItems.YOUNG_BEER.get(), 1, 2);
        helper.setBlock(POS.north(), Blocks.ICE);
        helper.assertValueEqual(Cellar.temperature(helper.getLevel(), at), Cellar.RIGHT, "temperature between ice and magma");
        helper.setBlock(POS.below(), Blocks.STONE);
        helper.assertValueEqual(Cellar.temperature(helper.getLevel(), at), Cellar.COLD, "temperature beside ice");

        AbstractMachineBlockEntity be = machine(helper, MachineType.VAT);
        be.inventory().setItem(0, of(ModItems.HOPPED_WORT.get(), 1));
        be.inventory().setItem(1, of(ModItems.YEAST.get(), 1));
        helper.runAfterDelay(60, () -> {
            int progress = be.saveCustomOnly(helper.getLevel().registryAccess()).getIntOr("Progress", -1);
            biome(helper, before);
            helper.assertTrue(progress >= 28 && progress <= 32, "progress after 60 cold ticks: " + progress);
            helper.succeed();
        });
    }

    /** In a box without light the wine gets a star more. */
    @GameTest(maxTicks = 100)
    public void darkCask(GameTestHelper helper) {
        for (BlockPos p : BlockPos.betweenClosed(POS.offset(-1, -1, -1), POS.offset(1, 1, 1))) helper.setBlock(p.immutable(), Blocks.STONE);
        machine(helper, MachineType.CASK);
        CropTests.when(helper, () -> Cellar.isDark(helper.getLevel(), helper.absolutePos(POS)), () -> {
            AbstractMachineBlockEntity be = machine(helper, MachineType.CASK);
            be.inventory().setItem(0, Quality.set(of(ModItems.YOUNG_WINE.get(), 1), 3));
            be.inventory().setItem(1, of(Items.GLASS_BOTTLE, 3));
            for (int i = 0; i < 9600; i++) be.serverTick();
            is(helper, be.inventory().getItem(MachineType.CASK.firstOutputSlot()), ModItems.WINE.get(), 3, 4);
        });
    }

    // ---------------- Plants ----------------

    private static void tick(GameTestHelper helper, BlockPos pos, int times) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(pos);
        for (int i = 0; i < times; i++) level.getBlockState(at).randomTick(level, at, level.getRandom());
    }

    private static void field(GameTestHelper helper, Runnable test) {
        helper.setBlock(SOIL, Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
        for (int y = 0; y < 6; y += 2) helper.setBlock(FOOT.offset(2, y, 0), Blocks.GLOWSTONE);
        CropTests.when(helper, () -> helper.getLevel().getRawBrightness(helper.absolutePos(FOOT), 0) >= 13 && helper.getLevel().getRawBrightness(helper.absolutePos(FOOT.above(4)), 0) >= 12, test);
    }

    private static boolean use(GameTestHelper helper, Player player, ItemStack stack, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos at = helper.absolutePos(pos);
        BlockState state = helper.getLevel().getBlockState(at);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false);
        return state.useItemOn(stack, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit).consumesAction();
    }

    /** Trellises on top, the plant climbs them one by one, every block bears cones, and all of it hangs on the foot. */
    @GameTest(maxTicks = 100)
    public void hopsClimbTheTrellis(GameTestHelper helper) {
        field(helper, () -> {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            helper.setBlock(FOOT, ModBlocks.HOP_CROP.get());
            ItemStack trellises = of(ModItems.HOP_TRELLIS.get(), 5);
            for (int i = 1; i <= 4; i++) {
                helper.assertTrue(use(helper, player, trellises, FOOT), "trellis " + i + " could not be placed");
                helper.assertBlockPresent(ModBlocks.HOP_TRELLIS.get(), FOOT.above(i));
            }
            helper.assertValueEqual(trellises.getCount(), 1, "trellises left");
            tick(helper, FOOT.above(), 1);
            helper.assertBlockPresent(ModBlocks.HOP_TRELLIS.get(), FOOT.above());      // a young plant does not climb yet
            for (int i = 0; i <= 4; i++) {
                tick(helper, FOOT.above(i), 3000);
                helper.assertBlockProperty(FOOT.above(i), HighCropBlock.AGE, 7);
                helper.assertBlockProperty(FOOT.above(i), HopCropBlock.CLIMBING, i > 0);
            }

            // picking one block leaves the others alone
            ServerLevel level = helper.getLevel();
            BlockPos third = helper.absolutePos(FOOT.above(2));
            List<ItemStack> harvest = ModBlocks.HOP_CROP.get().harvest(level, third, level.getBlockState(third));
            helper.assertTrue(harvest.size() == 1 && harvest.getFirst().is(ModItems.HOPS.get()) && Quality.get(harvest.getFirst()) >= 2, "harvest " + harvest); // moist soil below the foot
            helper.assertBlockProperty(FOOT.above(2), HighCropBlock.AGE, 4);
            helper.assertBlockProperty(FOOT.above(3), HighCropBlock.AGE, 7);

            // drops: the root only from the foot, the trellis only from above
            List<ItemStack> foot = Block.getDrops(level.getBlockState(helper.absolutePos(FOOT)), level, helper.absolutePos(FOOT), null, null, ItemStack.EMPTY);
            helper.assertTrue(foot.stream().anyMatch(s -> s.is(ModItems.HOP_RHIZOME.get())) && foot.stream().noneMatch(s -> s.is(ModItems.HOP_TRELLIS.get())), "drops of the foot: " + foot);
            List<ItemStack> above = Block.getDrops(level.getBlockState(third), level, third, null, null, ItemStack.EMPTY);
            helper.assertTrue(above.size() == 1 && above.getFirst().is(ModItems.HOP_TRELLIS.get()), "drops from above: " + above);

            helper.destroyBlock(FOOT);
            for (int i = 1; i <= 4; i++) helper.assertBlockPresent(Blocks.AIR, FOOT.above(i));
        });
    }

    /** First the trellis, then the plant: it takes the place of the lowest one, which comes back. */
    @GameTest
    public void rhizomeOnTrellis(GameTestHelper helper) {
        helper.setBlock(SOIL, Blocks.FARMLAND);
        helper.setBlock(FOOT.east(2), Blocks.GLOWSTONE);
        helper.setBlock(FOOT, ModBlocks.HOP_TRELLIS.get());
        helper.setBlock(FOOT.above(), ModBlocks.HOP_TRELLIS.get());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack rhizomes = of(ModItems.HOP_RHIZOME.get(), 2);
        CropTests.when(helper, () -> helper.getLevel().getRawBrightness(helper.absolutePos(FOOT), 0) >= 9, () -> {
            helper.assertTrue(use(helper, player, rhizomes, FOOT), "not planted");
            helper.assertBlockPresent(ModBlocks.HOP_CROP.get(), FOOT);
            helper.assertBlockPresent(ModBlocks.HOP_TRELLIS.get(), FOOT.above());
            helper.assertValueEqual(rhizomes.getCount(), 1, "rhizomes left");
            helper.assertValueEqual(player.getInventory().countItem(ModItems.HOP_TRELLIS.get()), 1, "trellises back");
            helper.assertTrue(!use(helper, player, rhizomes, FOOT.above()), "planted in the air");
        });
    }

    /** Eight blocks and no further. */
    @GameTest(maxTicks = 100)
    public void hopsHaveALimit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(SOIL, Blocks.FARMLAND);
        BlockState ripe = ModBlocks.HOP_CROP.get().defaultBlockState().setValue(HighCropBlock.AGE, 7);
        helper.setBlock(FOOT.east(2), Blocks.GLOWSTONE);
        CropTests.when(helper, () -> level.getRawBrightness(helper.absolutePos(FOOT), 0) >= 9, () -> {
            helper.setBlock(FOOT, ripe);
            for (int i = 1; i <= HopCropBlock.MAX_HEIGHT; i++) helper.setBlock(FOOT.above(i), ModBlocks.HOP_TRELLIS.get());
            for (int i = 0; i < HopCropBlock.MAX_HEIGHT; i++) {
                helper.assertBlockPresent(ModBlocks.HOP_CROP.get(), FOOT.above(i));
                level.setBlock(helper.absolutePos(FOOT.above(i)), ripe.setValue(HopCropBlock.CLIMBING, i > 0), 2);
                tick(helper, FOOT.above(i), 200);
            }
            helper.assertBlockPresent(ModBlocks.HOP_TRELLIS.get(), FOOT.above(HopCropBlock.MAX_HEIGHT));
            for (int i = HopCropBlock.MAX_HEIGHT; i >= 0; i--) helper.setBlock(FOOT.above(i), Blocks.AIR);
        });
    }

    @GameTest(maxTicks = 100)
    public void vineGrowsOnPlainSoil(GameTestHelper helper) {
        field(helper, () -> {
            helper.setBlock(SOIL, Blocks.GRASS_BLOCK);
            helper.setBlock(FOOT, ModBlocks.GRAPE_VINE.get());
            tick(helper, FOOT, 3000);
            helper.assertBlockProperty(FOOT, HighCropBlock.AGE, 7);
            BlockPos at = helper.absolutePos(FOOT);
            List<ItemStack> harvest = ModBlocks.GRAPE_VINE.get().harvest(helper.getLevel(), at, helper.getLevel().getBlockState(at));
            helper.assertTrue(harvest.size() == 1 && harvest.getFirst().is(ModItems.GRAPES.get()) && harvest.getFirst().getCount() >= 2, "harvest " + harvest);
            helper.assertBlockProperty(FOOT, HighCropBlock.AGE, 5);
        });
    }

    // ---------------- Drinking ----------------

    /** One beer has no consequences, more than that has: hangover, against which milk does not help, but detox tea does. */
    @GameTest
    public void hangover(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        PlayerDrugData data = player.getAttachedOrCreate(ModAttachments.DRUG_DATA);
        ServerTests.drink(player, of(ModItems.BEER.get(), 1));
        helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE), "no empty bottle left");
        helper.assertValueEqual(data.doses(DrugType.ALCOHOL), 1, "doses");
        MobEffectInstance drunk = player.getEffect(ModEffects.DRUNK.getDelegate());
        helper.assertTrue(drunk != null && drunk.getAmplifier() == 0, "after one beer: " + drunk);
        CommonEvents.queueHangover(player, drunk);
        helper.assertValueEqual(data.pendingHangover(), 0, "hangover after one beer");
        ServerTests.drink(player, of(ModItems.BEER.get(), 1));
        CommonEvents.queueHangover(player, player.getEffect(ModEffects.DRUNK.getDelegate()));
        helper.assertValueEqual(data.pendingHangover(), 1, "hangover after two beers");

        player.addEffect(new MobEffectInstance(ModEffects.HANGOVER.getDelegate(), 1000));
        ServerTests.drink(player, of(Items.MILK_BUCKET, 1));
        helper.assertTrue(player.hasEffect(ModEffects.HANGOVER.getDelegate()), "milk cured the hangover");
        ServerTests.drink(player, of(ModItems.DETOX_TEA.get(), 1));
        helper.assertTrue(!player.hasEffect(ModEffects.HANGOVER.getDelegate()) && data.pendingHangover() == 0, "detox tea did not help");
        helper.succeed();
    }

    /** The queued hangover comes with the next second; half a bottle of vodka too many is an overdose. */
    @GameTest
    public void tooMuchVodka(GameTestHelper helper) {
        DrugTests.withPlayer(helper, "hc_vodka", player -> {
            PlayerDrugData data = player.getAttachedOrCreate(ModAttachments.DRUG_DATA);
            data.setPendingHangover(1);
            DrugHandler.tickPlayer(player);
            helper.assertTrue(player.hasEffect(ModEffects.HANGOVER.getDelegate()) && data.pendingHangover() == 0, "no hangover");
            List<Float> levels = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                DrugHandler.consume(player, DrugDoses.VODKA.get(), 1f);
                levels.add(data.intoxication(data.strongest()));
            }
            helper.assertTrue(levels.get(2) < 100 && levels.get(3) > 100, "intoxication " + levels);
            DrugHandler.tickPlayer(player);
            helper.assertTrue(player.hasEffect(ModEffects.OVERDOSE.getDelegate()), "no overdose");
        });
    }
}
