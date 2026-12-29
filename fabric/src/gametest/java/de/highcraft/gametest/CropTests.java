package de.highcraft.gametest;

import de.highcraft.block.BongBlock;
import de.highcraft.block.CannabisCropBlock;
import de.highcraft.block.CropQuality;
import de.highcraft.block.GrowLampBlock;
import de.highcraft.block.HighCropBlock;
import de.highcraft.block.MagicMushroomBlock;
import de.highcraft.drug.DrugType;
import de.highcraft.drug.PlayerDrugData;
import de.highcraft.drug.Quality;
import de.highcraft.registry.ModAttachments;
import de.highcraft.registry.ModBlocks;
import de.highcraft.registry.ModEffects;
import de.highcraft.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/** Plants and what is done with them. Expected values come from the 1.21.1 sources. */
public class CropTests {
    private static final BlockPos SOIL = new BlockPos(3, 1, 3), PLANT = SOIL.above();

    /** Runs the test in the first tick in which the condition holds. The light engine works in the background, a fixed delay is not reliable. */
    static void when(GameTestHelper helper, BooleanSupplier condition, Runnable test) {
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0] || !condition.getAsBoolean()) return;
            done[0] = true;
            test.run();
            helper.succeed();
        });
    }

    /** Moist farmland with bright light next to the plant; the plant follows as soon as the light is there. */
    private static void field(GameTestHelper helper, Block soil, BlockState plant, Runnable test) {
        helper.setBlock(SOIL, soil == Blocks.FARMLAND ? soil.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7) : soil.defaultBlockState());
        helper.setBlock(PLANT.east(2), Blocks.GLOWSTONE);
        when(helper, () -> helper.getLevel().getRawBrightness(helper.absolutePos(PLANT), 0) >= 13, () -> {
            helper.setBlock(PLANT, plant);
            test.run();
        });
    }

    private static int age(GameTestHelper helper) {
        BlockState state = helper.getBlockState(PLANT);
        return state.getBlock() instanceof HighCropBlock crop ? crop.getAge(state) : -1;
    }

    private static BlockState crop(HighCropBlock block, int age) {
        return block.defaultBlockState().setValue(block.ageProperty(), age);
    }

    private static void tick(GameTestHelper helper, int times) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(PLANT);
        for (int i = 0; i < times; i++) level.getBlockState(pos).randomTick(level, pos, level.getRandom());
    }

    /** Counts and removes the items lying around; all of them have to carry a quality if asked. */
    private static int collect(GameTestHelper helper, Item item, boolean withQuality) {
        int n = 0;
        for (ItemEntity entity : helper.getEntities(EntityTypes.ITEM, PLANT, 4)) {
            ItemStack stack = entity.getItem();
            if (!stack.is(item)) continue;
            helper.assertValueEqual(Quality.has(stack), withQuality, "quality on " + stack);
            n += stack.getCount();
            entity.discard();
        }
        return n;
    }

    private static int count(List<ItemStack> drops, Item item) {
        return drops.stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static void between(GameTestHelper helper, int value, int min, int max, String name) {
        helper.assertTrue(value >= min && value <= max, name + " is " + value + ", expected " + min + " to " + max);
    }

    private static Player player(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(Vec3.atCenterOf(PLANT.west())));
        return player;
    }

    private static void use(GameTestHelper helper, Player player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        helper.useBlock(PLANT, player);
    }

    // ---------------- Growing ----------------

    @GameTest(maxTicks = 100)
    public void cannabisGrows(GameTestHelper helper) {
        HighCropBlock block = ModBlocks.CANNABIS_CROP.get();
        field(helper, Blocks.FARMLAND, crop(block, 0), () -> {
            tick(helper, 2000);
            helper.assertValueEqual(age(helper), 7, "age");
            helper.assertBlockProperty(PLANT.above(), CannabisCropBlock.HALF, DoubleBlockHalf.UPPER);
            // without its top the plant shrinks, with a block above it stays small
            helper.setBlock(PLANT.above(), Blocks.STONE);
            helper.assertValueEqual(age(helper), 3, "age without the upper half");
            tick(helper, 500);
            helper.assertValueEqual(age(helper), 3, "age below a block");
        });
    }

    @GameTest(maxTicks = 100)
    public void tobaccoGrows(GameTestHelper helper) {
        field(helper, Blocks.FARMLAND, crop(ModBlocks.TOBACCO_CROP.get(), 0), () -> {
            tick(helper, 2000);
            helper.assertValueEqual(age(helper), 7, "age");
        });
    }

    @GameTest(maxTicks = 100)
    public void poppyGrows(GameTestHelper helper) {
        field(helper, Blocks.FARMLAND, crop(ModBlocks.POPPY_CROP.get(), 0), () -> {
            tick(helper, 2000);
            helper.assertValueEqual(age(helper), 7, "age");
        });
    }

    /** #minecraft:dirt lost most of its blocks after 1.21.1, the soil has to stay the same. */
    @GameTest(maxTicks = 100)
    public void cocaGrowsOnEverySoil(GameTestHelper helper) {
        BlockState bush = ModBlocks.COCA_BUSH.get().defaultBlockState();
        field(helper, Blocks.GRASS_BLOCK, bush, () -> {
            tick(helper, 2000);
            helper.assertValueEqual(age(helper), 4, "age on grass");
            BlockState wild = ModBlocks.WILD_COCA.get().defaultBlockState();
            ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(PLANT);
            helper.setBlock(PLANT, Blocks.AIR);
            for (Block soil : new Block[] {Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.PODZOL, Blocks.COARSE_DIRT, Blocks.MYCELIUM, Blocks.ROOTED_DIRT,
                    Blocks.MOSS_BLOCK, Blocks.MUD, Blocks.MUDDY_MANGROVE_ROOTS, Blocks.FARMLAND, Blocks.SAND, Blocks.STONE}) {
                helper.setBlock(SOIL, soil);
                helper.assertValueEqual(bush.canSurvive(level, pos), soil != Blocks.SAND && soil != Blocks.STONE, "coca on " + soil);
                helper.assertValueEqual(wild.canSurvive(level, pos), soil != Blocks.STONE, "wild plant on " + soil);
            }
        });
    }

    @GameTest(maxTicks = 100)
    public void mushroomGrowsAndNeedsDarkness(GameTestHelper helper) {
        BlockState mushroom = ModBlocks.MAGIC_MUSHROOM.get().defaultBlockState();
        field(helper, Blocks.MYCELIUM, mushroom, () -> {
            tick(helper, 200);
            helper.assertBlockProperty(PLANT, MagicMushroomBlock.AGE, 2);
            helper.setBlock(PLANT, Blocks.AIR);
            helper.setBlock(SOIL, Blocks.STONE);
            helper.assertTrue(!mushroom.canSurvive(helper.getLevel(), helper.absolutePos(PLANT)), "survives in bright light on stone");
        });
    }

    @GameTest(maxTicks = 100)
    public void growLampSpeedsUpCrops(GameTestHelper helper) {
        helper.setBlock(SOIL, Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
        helper.setBlock(PLANT.above(2), ModBlocks.GROW_LAMP.get());
        var lamp = helper.getBlockEntity(PLANT.above(2), GrowLampBlock.GrowLampBlockEntity.class);
        lamp.energyStorage().setStored(1000);
        long phase = lamp.getBlockPos().asLong() & 15;
        // the lamp works in one tick of 20 and picks 4 blocks at random: let it do a lot more in that one
        when(helper, () -> helper.getLevel().getRawBrightness(helper.absolutePos(PLANT), 0) >= 13 && helper.getLevel().getGameTime() % 20 == phase, () -> {
            helper.setBlock(PLANT, crop(ModBlocks.TOBACCO_CROP.get(), 0));
            for (int i = 0; i < 5000; i++) {
                lamp.energyStorage().setStored(1000);
                lamp.serverTick(helper.getLevel());
            }
            helper.assertTrue(age(helper) > 0, "the lamp does not make the tobacco grow");
        });
    }

    // ---------------- Quality ----------------

    @GameTest(maxTicks = 100)
    public void qualityFollowsConditions(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(PLANT.offset(-1, -1, -1), PLANT.offset(1, 1, 1))) helper.setBlock(pos, Blocks.STONE);
        helper.setBlock(PLANT, Blocks.AIR);
        when(helper, () -> helper.getLevel().getBrightness(LightLayer.SKY, helper.absolutePos(PLANT)) == 0, () -> {
            BlockState crop = ModBlocks.TOBACCO_CROP.get().defaultBlockState();
            quality(helper, crop, 1);
            quality(helper, crop.setValue(HighCropBlock.FERTILIZED, true), 2);
            helper.setBlock(PLANT.above(), ModBlocks.GROW_LAMP.get());
            quality(helper, crop.setValue(HighCropBlock.FERTILIZED, true), 2); // without power
            helper.setBlock(PLANT.above(), ModBlocks.GROW_LAMP.get().defaultBlockState().setValue(GrowLampBlock.LIT, true));
            quality(helper, crop.setValue(HighCropBlock.FERTILIZED, true), 3);
            helper.setBlock(SOIL, Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
            quality(helper, crop.setValue(HighCropBlock.FERTILIZED, true), 4);
        });
    }

    /** The base value, and one more in about 30 % of the cases. */
    private static void quality(GameTestHelper helper, BlockState state, int base) {
        int better = 0;
        for (int i = 0; i < 1000; i++) {
            int q = CropQuality.compute(helper.getLevel(), helper.absolutePos(PLANT), state);
            between(helper, q, base, base + 1, "quality");
            better += q - base;
        }
        between(helper, better, 220, 380, "better harvests of 1000");
    }

    // ---------------- Harvest ----------------

    @GameTest(maxTicks = 100)
    public void rightClickHarvest(GameTestHelper helper) {
        HighCropBlock cannabis = ModBlocks.CANNABIS_CROP.get(), tobacco = ModBlocks.TOBACCO_CROP.get(), coca = ModBlocks.COCA_BUSH.get();
        field(helper, Blocks.FARMLAND, Blocks.AIR.defaultBlockState(), () -> {
            Player player = player(helper);
            cannabis.setAge(helper.getLevel(), helper.absolutePos(PLANT), crop(cannabis, 0).setValue(HighCropBlock.FERTILIZED, true), 6);
            use(helper, player, ItemStack.EMPTY);
            helper.assertValueEqual(age(helper), 6, "unripe cannabis after a click");
            cannabis.setAge(helper.getLevel(), helper.absolutePos(PLANT), helper.getBlockState(PLANT), 7);
            use(helper, player, ItemStack.EMPTY);
            helper.assertValueEqual(age(helper), 5, "cannabis after the harvest");
            helper.assertBlockProperty(PLANT, HighCropBlock.FERTILIZED, false);
            between(helper, collect(helper, ModItems.CANNABIS_BUD.get(), true), 1, 2, "buds");
            between(helper, collect(helper, ModItems.CANNABIS_LEAF.get(), true), 1, 1, "cannabis leaves");
            helper.setBlock(PLANT, Blocks.AIR);

            helper.setBlock(PLANT, crop(tobacco, 7));
            use(helper, player, ItemStack.EMPTY);
            helper.assertValueEqual(age(helper), 5, "tobacco after the harvest");
            between(helper, collect(helper, ModItems.TOBACCO_LEAF.get(), true), 1, 2, "tobacco leaves");

            for (int age = 2; age <= 4; age++) {
                helper.setBlock(PLANT, crop(coca, age));
                use(helper, player, ItemStack.EMPTY);
                helper.assertValueEqual(age(helper), 2, "coca after the harvest");
                int leaves = collect(helper, ModItems.COCA_LEAVES.get(), true);
                if (age == 2) helper.assertValueEqual(leaves, 0, "leaves at stage 2");
                else between(helper, leaves, age == 4 ? 2 : 1, age == 4 ? 3 : 1, "leaves at stage " + age);
            }
        });
    }

    @GameTest(maxTicks = 100)
    public void mushroomHarvest(GameTestHelper helper) {
        field(helper, Blocks.PODZOL, ModBlocks.MAGIC_MUSHROOM.get().defaultBlockState().setValue(MagicMushroomBlock.AGE, 2), () -> {
            use(helper, player(helper), ItemStack.EMPTY);
            helper.assertBlockProperty(PLANT, MagicMushroomBlock.AGE, 0);
            between(helper, collect(helper, ModItems.MAGIC_MUSHROOM.get(), true), 1, 2, "mushrooms");
        });
    }

    @GameTest(maxTicks = 100)
    public void scoringKnife(GameTestHelper helper) {
        field(helper, Blocks.FARMLAND, crop(ModBlocks.POPPY_CROP.get(), 6), () -> {
            Player player = player(helper);
            ItemStack knife = new ItemStack(ModItems.SCORING_KNIFE.get());
            use(helper, player, knife);
            helper.assertValueEqual(knife.getDamageValue(), 0, "damage of the knife on an unripe pod");
            helper.setBlock(PLANT, crop(ModBlocks.POPPY_CROP.get(), 7).setValue(HighCropBlock.FERTILIZED, true));
            use(helper, player, knife);
            helper.assertValueEqual(age(helper), 6, "age after scoring");
            helper.assertBlockProperty(PLANT, HighCropBlock.FERTILIZED, false);
            helper.assertValueEqual(knife.getDamageValue(), 1, "damage of the knife");
            between(helper, collect(helper, ModItems.RAW_OPIUM.get(), true), 1, 1, "raw opium");
        });
    }

    /** Loot tables by age. */
    @GameTest(maxTicks = 100)
    public void breakingDrops(GameTestHelper helper) {
        field(helper, Blocks.FARMLAND, Blocks.AIR.defaultBlockState(), () -> {
            drops(helper, crop(ModBlocks.TOBACCO_CROP.get(), 6), ModItems.TOBACCO_LEAF.get(), 0, 0, ModItems.TOBACCO_SEEDS.get());
            drops(helper, crop(ModBlocks.TOBACCO_CROP.get(), 7), ModItems.TOBACCO_LEAF.get(), 2, 3, ModItems.TOBACCO_SEEDS.get());
            drops(helper, crop(ModBlocks.POPPY_CROP.get(), 6), ModItems.POPPY_POD.get(), 0, 0, ModItems.POPPY_SEEDS.get());
            drops(helper, crop(ModBlocks.POPPY_CROP.get(), 7), ModItems.POPPY_POD.get(), 1, 2, ModItems.POPPY_SEEDS.get());
            drops(helper, crop(ModBlocks.COCA_BUSH.get(), 2), ModItems.COCA_LEAVES.get(), 0, 0, ModItems.COCA_SEEDS.get());
            drops(helper, crop(ModBlocks.COCA_BUSH.get(), 3), ModItems.COCA_LEAVES.get(), 1, 1, ModItems.COCA_SEEDS.get());
            drops(helper, crop(ModBlocks.COCA_BUSH.get(), 4), ModItems.COCA_LEAVES.get(), 1, 3, ModItems.COCA_SEEDS.get());
            drops(helper, crop(ModBlocks.CANNABIS_CROP.get(), 6), ModItems.CANNABIS_BUD.get(), 0, 0, ModItems.CANNABIS_SEEDS.get());
            drops(helper, crop(ModBlocks.CANNABIS_CROP.get(), 7), ModItems.CANNABIS_BUD.get(), 1, 3, ModItems.CANNABIS_SEEDS.get());
            drops(helper, ModBlocks.MAGIC_MUSHROOM.get().defaultBlockState(), ModItems.MAGIC_MUSHROOM.get(), 0, 0, ModItems.MUSHROOM_SPORES.get());
            drops(helper, ModBlocks.MAGIC_MUSHROOM.get().defaultBlockState().setValue(MagicMushroomBlock.AGE, 2), ModItems.MAGIC_MUSHROOM.get(), 1, 1,
                    ModItems.MUSHROOM_SPORES.get());
            BlockState upper = crop(ModBlocks.CANNABIS_CROP.get(), 7).setValue(CannabisCropBlock.HALF, DoubleBlockHalf.UPPER);
            helper.assertTrue(Block.getDrops(upper, helper.getLevel(), helper.absolutePos(PLANT), null, null, ItemStack.EMPTY).isEmpty(), "the upper half has drops of its own");
        });
    }

    private static void drops(GameTestHelper helper, BlockState state, Item product, int min, int max, Item seed) {
        for (int i = 0; i < 30; i++) {
            List<ItemStack> drops = Block.getDrops(state, helper.getLevel(), helper.absolutePos(PLANT), null, null, ItemStack.EMPTY);
            between(helper, count(drops, product), min, max, "drops of " + state);
            helper.assertTrue(count(drops, seed) >= 1, "no seed from " + state);
            for (ItemStack stack : drops) helper.assertValueEqual(Quality.has(stack), stack.is(product) || stack.is(ModItems.CANNABIS_LEAF.get()), "quality on " + stack);
        }
    }

    /** Breaking the top harvests the whole plant once. */
    @GameTest(maxTicks = 100)
    public void breakingTheTopOfCannabis(GameTestHelper helper) {
        HighCropBlock block = ModBlocks.CANNABIS_CROP.get();
        field(helper, Blocks.FARMLAND, Blocks.AIR.defaultBlockState(), () -> {
            ServerLevel level = helper.getLevel();
            BlockPos top = helper.absolutePos(PLANT.above());
            block.setAge(level, top.below(), crop(block, 0), 7);
            block.playerWillDestroy(level, top, level.getBlockState(top), player(helper));
            helper.assertBlockPresent(Blocks.AIR, PLANT);
            between(helper, collect(helper, ModItems.CANNABIS_BUD.get(), true), 1, 3, "buds");
        });
    }

    // ---------------- Fertilizer ----------------

    @GameTest(maxTicks = 100)
    public void fertilizer(GameTestHelper helper) {
        HighCropBlock block = ModBlocks.CANNABIS_CROP.get();
        field(helper, Blocks.FARMLAND, crop(block, 3), () -> {
            Player player = player(helper);
            ItemStack stack = new ItemStack(ModItems.FERTILIZER.get(), 10);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            helper.useBlock(PLANT, player);
            helper.assertValueEqual(age(helper), 4, "age after fertilizing");
            helper.assertBlockProperty(PLANT, HighCropBlock.FERTILIZED, true);
            helper.assertBlockProperty(PLANT.above(), HighCropBlock.FERTILIZED, true);
            helper.assertValueEqual(stack.getCount(), 9, "fertilizer left");
            block.setAge(helper.getLevel(), helper.absolutePos(PLANT), helper.getBlockState(PLANT), 7);
            helper.useBlock(PLANT, player);
            helper.assertValueEqual(stack.getCount(), 9, "fertilizer left after using it on a ripe plant");
            // like bone meal on other plants
            helper.setBlock(PLANT, Blocks.AIR);
            helper.setBlock(PLANT, Blocks.WHEAT);
            helper.useBlock(PLANT, player);
            helper.assertTrue(helper.getBlockState(PLANT).getValue(CropBlock.AGE) > 0, "wheat did not grow");
            helper.assertValueEqual(stack.getCount(), 8, "fertilizer left after the wheat");
        });
    }

    // ---------------- Bong ----------------

    @GameTest(maxTicks = 100)
    public void bong(GameTestHelper helper) {
        field(helper, Blocks.STONE, ModBlocks.BONG.get().defaultBlockState(), () -> {
            Player player = player(helper);
            PlayerDrugData data = player.getAttachedOrCreate(ModAttachments.DRUG_DATA);
            ItemStack water = new ItemStack(Items.POTION);
            water.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER));
            use(helper, player, water);
            helper.assertBlockProperty(PLANT, BongBlock.WATER, true);
            helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE), "no empty bottle left");

            ItemStack weed = Quality.set(new ItemStack(ModItems.GROUND_CANNABIS.get(), 2), 5);
            use(helper, player, weed);
            helper.assertBlockProperty(PLANT, BongBlock.LOAD, BongBlock.Load.CANNABIS);
            helper.assertBlockProperty(PLANT, BongBlock.QUALITY, 5);
            helper.assertValueEqual(weed.getCount(), 1, "weed left");

            use(helper, player, ItemStack.EMPTY); // no lighter
            helper.assertBlockProperty(PLANT, BongBlock.LOAD, BongBlock.Load.CANNABIS);
            ItemStack lighter = new ItemStack(ModItems.LIGHTER.get());
            player.getInventory().setItem(8, lighter);
            float health = player.getHealth();
            use(helper, player, ItemStack.EMPTY);
            helper.assertBlockProperty(PLANT, BongBlock.SMOKE, 1);
            use(helper, player, ItemStack.EMPTY); // a second click changes nothing
            for (int i = 1; i < BongBlock.HIT; i++) BongBlock.tickHit(player);
            helper.assertBlockProperty(PLANT, BongBlock.SMOKE, 3);
            helper.assertBlockProperty(PLANT, BongBlock.LOAD, BongBlock.Load.CANNABIS);
            helper.assertTrue(data.intoxication(data.strongest()) == 0, "high before the hit is over");
            BongBlock.tickHit(player);
            helper.assertBlockProperty(PLANT, BongBlock.LOAD, BongBlock.Load.EMPTY);
            helper.assertBlockProperty(PLANT, BongBlock.QUALITY, 0);
            helper.assertTrue(Math.abs(data.intoxication(data.strongest()) - 32 * 1.6f) < 0.001f, "intoxication is " + data.intoxication(data.strongest()));
            helper.assertValueEqual(lighter.getDamageValue(), 1, "damage of the lighter");
            helper.assertValueEqual(player.getHealth(), health, "health after smoking with water");

            // packed again while there still is smoke: ready at once
            use(helper, player, new ItemStack(ModItems.CUT_TOBACCO.get()));
            helper.assertBlockProperty(PLANT, BongBlock.LOAD, BongBlock.Load.TOBACCO);
            helper.assertBlockProperty(PLANT, BongBlock.SMOKE, 0);

            // without water it hurts
            helper.setBlock(PLANT, ModBlocks.BONG.get().defaultBlockState().setValue(BongBlock.LOAD, BongBlock.Load.OPIUM));
            use(helper, player, ItemStack.EMPTY);
            // whoever walks away leaves the bowl for the next one
            player.setPos(player.position().add(0, 9, 0));
            for (int i = 0; i < BongBlock.HIT; i++) BongBlock.tickHit(player);
            helper.assertBlockProperty(PLANT, BongBlock.LOAD, BongBlock.Load.OPIUM);
            helper.assertValueEqual(data.doses(DrugType.OPIATES), 0, "doses of opium from afar");
            player.setPos(player.position().add(0, -9, 0));
            helper.setBlock(PLANT, helper.getBlockState(PLANT).setValue(BongBlock.SMOKE, 0));
            use(helper, player, ItemStack.EMPTY);
            for (int i = 0; i < BongBlock.HIT; i++) BongBlock.tickHit(player);
            helper.assertValueEqual(player.getHealth(), health - 1, "health after smoking without water");
            helper.assertTrue(player.hasEffect(MobEffects.NAUSEA), "no nausea");
            helper.assertValueEqual(data.doses(DrugType.OPIATES), 1, "doses of opium");
        });
    }

    /** Only in the Fabric version: rosin is packed like the rest and hits hardest. */
    @GameTest(maxTicks = 100)
    public void bongWithRosin(GameTestHelper helper) {
        field(helper, Blocks.STONE, ModBlocks.BONG.get().defaultBlockState().setValue(BongBlock.WATER, true), () -> {
            Player player = player(helper);
            player.getInventory().setItem(8, new ItemStack(ModItems.LIGHTER.get()));
            use(helper, player, Quality.set(new ItemStack(ModItems.ROSIN.get()), 5));
            helper.assertBlockProperty(PLANT, BongBlock.LOAD, BongBlock.Load.ROSIN);
            use(helper, player, ItemStack.EMPTY);
            for (int i = 0; i < BongBlock.HIT; i++) BongBlock.tickHit(player);
            PlayerDrugData blood = player.getAttachedOrCreate(ModAttachments.DRUG_DATA);
            float intoxication = blood.intoxication(blood.strongest());
            helper.assertTrue(Math.abs(intoxication - 52 * 1.6f) < 0.001f, "intoxication is " + intoxication);
            helper.assertValueEqual(player.getEffect(ModEffects.STONED.getDelegate()).getAmplifier(), 3, "amplifier of stoned");
        });
    }

    /** The clone of a block gives the seed. */
    @GameTest(maxTicks = 100)
    public void pickBlock(GameTestHelper helper) {
        for (var e : Map.of(ModBlocks.CANNABIS_CROP.get(), ModItems.CANNABIS_SEEDS.get(), ModBlocks.TOBACCO_CROP.get(), ModItems.TOBACCO_SEEDS.get(),
                ModBlocks.POPPY_CROP.get(), ModItems.POPPY_SEEDS.get(), ModBlocks.COCA_BUSH.get(), ModItems.COCA_SEEDS.get(),
                ModBlocks.MAGIC_MUSHROOM.get(), ModItems.MUSHROOM_SPORES.get()).entrySet()) {
            ItemStack stack = e.getKey().defaultBlockState().getCloneItemStack(helper.getLevel(), helper.absolutePos(PLANT), false);
            helper.assertTrue(stack.is(e.getValue()), "pick block on " + e.getKey() + " gives " + stack);
        }
        helper.succeed();
    }
}
