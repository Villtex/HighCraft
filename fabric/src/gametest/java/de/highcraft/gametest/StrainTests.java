package de.highcraft.gametest;

import de.highcraft.HighCraft;
import de.highcraft.block.BongBlock;
import de.highcraft.block.CannabisCropBlock;
import de.highcraft.block.MachineType;
import de.highcraft.block.entity.DryingRackBlockEntity;
import de.highcraft.block.entity.GrowTentBlockEntity;
import de.highcraft.block.entity.AbstractMachineBlockEntity;
import de.highcraft.drug.DrugDose;
import de.highcraft.drug.DrugDoses;
import de.highcraft.drug.Quality;
import de.highcraft.drug.Strain;
import de.highcraft.registry.ModBlocks;
import de.highcraft.registry.ModDataComponents;
import de.highcraft.registry.ModEffects;
import de.highcraft.registry.ModItems;
import de.highcraft.villager.QualityOffers;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Cannabis strains: from the wild seed to the joint, and crossing. */
public class StrainTests {
    private static final BlockPos PLANT = new BlockPos(3, 2, 3);

    private static ItemStack of(Item item, int count, Strain strain) { return Strain.set(new ItemStack(item, count), strain); }

    private static BlockState ripe(Strain strain) {
        return ModBlocks.CANNABIS_CROP.get().defaultBlockState().setValue(CannabisCropBlock.AGE, 7).setValue(CannabisCropBlock.STRAIN, strain);
    }

    /** A ripe plant with both halves on farmland. */
    private static void plant(GameTestHelper helper, BlockPos pos, Strain strain) {
        helper.setBlock(pos.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
        ModBlocks.CANNABIS_CROP.get().setAge(helper.getLevel(), helper.absolutePos(pos), ripe(strain), 7);
    }

    private static int[] seeds(List<ItemStack> drops, Strain a, Strain b) {
        int[] n = new int[3];
        for (ItemStack s : drops) if (s.is(ModItems.CANNABIS_SEEDS.get())) n[Strain.get(s) == a ? 0 : Strain.get(s) == b ? 1 : 2] += s.getCount();
        return n;
    }

    private static List<ItemStack> breakPlant(GameTestHelper helper, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        return Block.getDrops(helper.getLevel().getBlockState(at), helper.getLevel(), at, null, null, ItemStack.EMPTY);
    }

    /** Planted from the hand, both halves, the clone and everything that is harvested. */
    @GameTest(maxTicks = 100)
    public void strainStaysInTheField(GameTestHelper helper) {
        helper.setBlock(PLANT.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
        helper.setBlock(PLANT.above(3), Blocks.GLOWSTONE);
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(PLANT);
        CropTests.when(helper, () -> level.getRawBrightness(pos, 0) >= 9, () -> {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, of(ModItems.CANNABIS_SEEDS.get(), 1, Strain.HAZE));
            var hit = new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0, 0.5, 0), Direction.UP, pos.below(), false);
            player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
            helper.assertBlockProperty(PLANT, CannabisCropBlock.STRAIN, Strain.HAZE);
            ModBlocks.CANNABIS_CROP.get().setAge(level, pos, level.getBlockState(pos), 7);
            helper.assertBlockProperty(PLANT.above(), CannabisCropBlock.STRAIN, Strain.HAZE);
            helper.assertTrue(Strain.get(level.getBlockState(pos).getCloneItemStack(level, pos, true)) == Strain.HAZE, "clone without its strain");
            for (int i = 0; i < 40; i++) {
                for (List<ItemStack> drops : List.of(breakPlant(helper, PLANT), ModBlocks.CANNABIS_CROP.get().harvest(level, pos, ripe(Strain.HAZE)))) {
                    helper.assertTrue(drops.stream().anyMatch(s -> s.is(ModItems.CANNABIS_BUD.get()) && Quality.has(s)), "no buds in " + drops);
                    for (ItemStack s : drops) helper.assertValueEqual(Strain.get(s), s.is(ModItems.CANNABIS_LEAF.get()) ? Strain.HEMP : Strain.HAZE, "strain of " + s);
                }
                ModBlocks.CANNABIS_CROP.get().setAge(level, pos, ripe(Strain.HAZE), 7);
            }
        });
    }

    /** Super Skunk gives two buds more: 3 to 5 by hand, 4 to 6 when broken. */
    @GameTest
    public void richStrains(GameTestHelper helper) {
        plant(helper, PLANT, Strain.SUPER_SKUNK);
        for (int i = 0; i < 100; i++) {
            int picked = buds(ModBlocks.CANNABIS_CROP.get().harvest(helper.getLevel(), helper.absolutePos(PLANT), ripe(Strain.SUPER_SKUNK)));
            helper.assertTrue(picked >= 3 && picked <= 5, "picked " + picked);
            plant(helper, PLANT, Strain.SUPER_SKUNK);
            int broken = buds(breakPlant(helper, PLANT));
            helper.assertTrue(broken >= 4 && broken <= 6, "broken " + broken);
        }
        helper.succeed();
    }

    private static int buds(List<ItemStack> drops) {
        return drops.stream().filter(s -> s.is(ModItems.CANNABIS_BUD.get())).mapToInt(ItemStack::getCount).sum();
    }

    @GameTest
    public void crossing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(PLANT);
        plant(helper, PLANT, Strain.BLUEBERRY);
        helper.assertValueEqual(pick(helper, Strain.BLUEBERRY, 1000)[1], 0, "crosses of a plant on its own");
        plant(helper, PLANT.east().north(), Strain.HAZE);
        int[] n = pick(helper, Strain.BLUEBERRY, 4000);                        // 1000 seeds expected, 15 % of them crosses
        helper.assertTrue(n[0] > 700 && n[1] > 95 && n[1] < 215 && n[2] == 0, "seeds " + n[0] + " own, " + n[1] + " Blue Dream, " + n[2] + " others");

        // broken: one seed always is the plant's own
        plant(helper, PLANT, Strain.BLUEBERRY);
        int crosses = 0;
        for (int i = 0; i < 500; i++) {
            int[] b = seeds(breakPlant(helper, PLANT), Strain.BLUEBERRY, Strain.BLUE_DREAM);
            helper.assertTrue(b[0] >= 1 && b[2] == 0, "no seed of its own");
            crosses += b[1];
        }
        helper.assertTrue(crosses > 100 && crosses < 225, crosses + " crosses from 500 broken plants");   // 2.14 seeds more each, 15 %: 161

        // unripe neighbours and pairs that nothing comes of
        level.setBlock(pos.east().north(), ripe(Strain.HAZE).setValue(CannabisCropBlock.AGE, 6), 2);
        helper.assertValueEqual(pick(helper, Strain.BLUEBERRY, 1000)[1], 0, "crosses with an unripe plant");
        plant(helper, PLANT.east().north(), Strain.DURBAN_POISON);
        int[] none = pick(helper, Strain.BLUEBERRY, 1000);
        helper.assertTrue(none[1] + none[2] == 0, "a cross of Blueberry and Durban Poison");
        helper.succeed();
    }

    private static int[] pick(GameTestHelper helper, Strain strain, int times) {
        int[] sum = new int[3];
        for (int i = 0; i < times; i++) {
            int[] n = seeds(ModBlocks.CANNABIS_CROP.get().harvest(helper.getLevel(), helper.absolutePos(PLANT), ripe(strain)), strain, Strain.BLUE_DREAM);
            for (int k = 0; k < 3; k++) sum[k] += n[k];
        }
        return sum;
    }

    /** The automatic harvest (a young plant set into the upper half) keeps the strain as well. */
    @GameTest(maxTicks = 100)
    public void automaticHarvest(GameTestHelper helper) {
        helper.setBlock(PLANT.above(3), Blocks.GLOWSTONE);
        CropTests.when(helper, () -> helper.getLevel().getRawBrightness(helper.absolutePos(PLANT), 0) >= 9, () -> harvestByMachine(helper));
    }

    private static void harvestByMachine(GameTestHelper helper) {
        plant(helper, PLANT, Strain.SKUNK);
        helper.setBlock(PLANT.above(), ModBlocks.CANNABIS_CROP.get().defaultBlockState());
        helper.assertBlockProperty(PLANT, CannabisCropBlock.STRAIN, Strain.SKUNK);
        int buds = 0;
        for (var e : helper.getEntities(net.minecraft.world.entity.EntityTypes.ITEM, PLANT, 4)) {
            if (!e.getItem().is(ModItems.CANNABIS_BUD.get())) continue;
            helper.assertTrue(Strain.get(e.getItem()) == Strain.SKUNK && Quality.has(e.getItem()), "harvested " + e.getItem());
            buds += e.getItem().getCount();
        }
        helper.assertTrue(buds >= 2 && buds <= 4, "buds " + buds);
    }

    /** Biomes of the landraces, and seeds from wild plants and grass there. */
    @GameTest
    public void wildStrains(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
        Map.of("windswept_hills", Strain.AFGHAN_KUSH, "meadow", Strain.AFGHAN_KUSH, "jungle", Strain.HAZE, "savanna", Strain.DURBAN_POISON, "snowy_taiga", Strain.NORTHERN_LIGHTS,
                "flower_forest", Strain.BLUEBERRY, "swamp", Strain.SKUNK, "plains", Strain.HEMP, "desert", Strain.HEMP).forEach((name, strain) -> {
            Holder<Biome> biome = biomes.getOrThrow(ResourceKey.create(Registries.BIOME, Identifier.withDefaultNamespace(name)));
            helper.assertValueEqual(Strain.wildIn(biome), strain, "strain in " + name);
        });
        BlockPos pos = helper.absolutePos(PLANT);
        String area = " %d %d %d %d %d %d ".formatted(pos.getX(), pos.getY(), pos.getZ(), pos.getX(), pos.getY(), pos.getZ());
        var server = level.getServer();
        String before = level.getBiome(pos).unwrapKey().orElseThrow().identifier().toString();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(level).withSuppressedOutput(), "fillbiome" + area + "minecraft:jungle");
        try {
            for (Block block : List.of(ModBlocks.WILD_CANNABIS.get(), Blocks.SHORT_GRASS)) {
                int haze = 0, hemp = 0;
                for (int i = 0; i < (block == Blocks.SHORT_GRASS ? 20000 : 1000); i++) {
                    for (ItemStack s : Block.getDrops(block.defaultBlockState(), level, pos, null, null, ItemStack.EMPTY)) {
                        if (!s.is(ModItems.CANNABIS_SEEDS.get())) {
                            helper.assertTrue(!s.has(ModDataComponents.STRAIN.get()), "strain on " + s);
                        } else if (Strain.get(s) == Strain.HAZE) haze++;
                        else if (Strain.get(s) == Strain.HEMP) hemp++;
                        else helper.fail("found " + s);
                    }
                }
                helper.assertTrue(haze > 150 && hemp > 150 && haze < hemp * 1.4 && hemp < haze * 1.4, block + ": haze " + haze + ", hemp " + hemp);
            }
        } finally {
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(level).withSuppressedOutput(), "fillbiome" + area + before);
        }
        helper.succeed();
    }

    /** Drying rack, grinder, press and crafting; a mix is ordinary hemp, fibres and leaves have no strain. */
    @GameTest(maxTicks = 40)
    public void strainThroughTheMachines(GameTestHelper helper) {
        helper.setBlock(PLANT, ModBlocks.GRINDER.get());
        grind(helper, PLANT, of(ModItems.DRIED_CANNABIS_BUD.get(), 2, Strain.COOKIES), ModItems.GROUND_CANNABIS.get(), Strain.COOKIES);
        grind(helper, PLANT, new ItemStack(ModItems.CANNABIS_LEAF.get(), 4), ModItems.HEMP_FIBER.get(), Strain.HEMP);
        BlockPos press = PLANT.east(2);
        helper.setBlock(press, ModBlocks.PRESS.get());
        grind(helper, press, of(ModItems.CANNABIS_RESIN.get(), 2, Strain.AFGHAN_KUSH), ModItems.HASHISH.get(), Strain.AFGHAN_KUSH);

        BlockPos rosinPress = PLANT.south(2);
        helper.setBlock(rosinPress, ModBlocks.ROSIN_PRESS.get());
        helper.getBlockEntity(rosinPress, AbstractMachineBlockEntity.class).inventory().setItem(1, new ItemStack(ModItems.ROLLING_PAPER.get()));
        grind(helper, rosinPress, of(ModItems.DRIED_CANNABIS_BUD.get(), 4, Strain.GELATO), ModItems.ROSIN.get(), Strain.GELATO);

        craft(helper, Strain.HAZE, Strain.HAZE, Strain.HAZE);
        craft(helper, Strain.HAZE, Strain.SKUNK, Strain.HEMP);
        craft(helper, Strain.HAZE, Strain.HEMP, Strain.HEMP);

        BlockPos rackPos = PLANT.west(2);
        helper.setBlock(rackPos, ModBlocks.DRYING_RACK.get());
        DryingRackBlockEntity rack = helper.getBlockEntity(rackPos, DryingRackBlockEntity.class);
        ItemStack bud = Quality.set(of(ModItems.CANNABIS_BUD.get(), 1, Strain.BLUEBERRY), 4);
        helper.assertTrue(rack.addItem(bud), "the rack does not take the bud");
        helper.succeedWhen(() -> {
            for (int i = 0; i < 1300; i++) rack.serverTick();
            ItemStack dry = rack.items().get(0);
            helper.assertTrue(dry.is(ModItems.DRIED_CANNABIS_BUD.get()), "still " + dry);
            helper.assertTrue(Strain.get(dry) == Strain.BLUEBERRY && Quality.get(dry) == 4, "dried " + dry);
        });
    }

    private static void grind(GameTestHelper helper, BlockPos pos, ItemStack input, Item result, Strain strain) {
        AbstractMachineBlockEntity be = helper.getBlockEntity(pos, AbstractMachineBlockEntity.class);
        be.inventory().setItem(0, input);
        MachineType type = result == ModItems.ROSIN.get() ? MachineType.ROSIN_PRESS : pos.equals(PLANT) ? MachineType.GRINDER : MachineType.PRESS;
        be.inventory().setItem(type.firstOutputSlot(), ItemStack.EMPTY);
        for (int i = 0; i < 1000 && be.inventory().getItem(type.firstOutputSlot()).isEmpty(); i++) {
            be.energyStorage().setStored(20000);
            be.serverTick();
        }
        ItemStack out = be.inventory().getItem(type.firstOutputSlot());
        helper.assertTrue(out.is(result), "made " + out + " instead of " + result);
        helper.assertValueEqual(Strain.get(out), strain, "strain of " + out);
    }

    private static void craft(GameTestHelper helper, Strain a, Strain b, Strain expected) {
        List<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);
        items.set(0, new ItemStack(ModItems.ROLLING_PAPER.get()));
        items.set(1, of(ModItems.GROUND_CANNABIS.get(), 1, a));
        items.set(2, of(ModItems.GROUND_CANNABIS.get(), 1, b));
        CraftingInput input = CraftingInput.of(3, 3, items);
        ItemStack out = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElseThrow().value().assemble(input);
        helper.assertTrue(out.is(ModItems.JOINT.get()) && Strain.get(out) == expected, "joint of " + a + " and " + b + ": " + Strain.get(out));
        // dealers buy it like any other
        helper.assertTrue(new ItemCost(ModItems.JOINT.get(), 1).test(out), "nobody buys " + out);
    }

    /** Growth, yield and seeds in the tent; seeds of another strain start from zero, their strain is what the tent shows. */
    @GameTest
    public void growTent(GameTestHelper helper) {
        helper.setBlock(PLANT, ModBlocks.GROW_TENT.get());
        GrowTentBlockEntity be = helper.getBlockEntity(PLANT, GrowTentBlockEntity.class);
        Container inv = be.inventory();
        inv.setItem(0, of(ModItems.CANNABIS_SEEDS.get(), 3, Strain.HAZE));
        inv.setItem(2, new ItemStack(Items.WATER_BUCKET));
        be.energyStorage().setStored(20000);
        for (int i = 0; i < 100; i++) be.serverTick();
        helper.assertValueEqual(progress(helper, be), 200, "progress");
        helper.assertValueEqual(be.renderState().getValue(CannabisCropBlock.STRAIN), Strain.HAZE, "shown strain");

        inv.setItem(0, of(ModItems.CANNABIS_SEEDS.get(), 3, Strain.SUPER_SKUNK));
        be.serverTick();
        helper.assertValueEqual(progress(helper, be), 2, "progress after changing the strain");
        helper.assertValueEqual(be.renderState().getValue(CannabisCropBlock.STRAIN), Strain.SUPER_SKUNK, "shown strain after the change");
        int ticks = 1;
        while (inv.getItem(3).isEmpty() && ticks < 10000) {
            be.energyStorage().setStored(20000);
            be.serverTick();
            ticks++;
        }
        helper.assertValueEqual(ticks, Math.round(3600 / 1.1f), "ticks until the harvest");
        helper.assertValueEqual(inv.getItem(3).getCount(), 5, "buds");
        for (int s = 0; s < MachineType.GROW_TENT.slotCount(); s++) {
            ItemStack stack = inv.getItem(s);
            if (stack.is(Strain.GOODS)) helper.assertValueEqual(Strain.get(stack), Strain.SUPER_SKUNK, "strain in slot " + s);
        }
        helper.succeed();
    }

    private static int progress(GameTestHelper helper, GrowTentBlockEntity be) {
        return be.saveCustomOnly(helper.getLevel().registryAccess()).getIntOr("Progress", -1);
    }

    @GameTest
    public void effects(GameTestHelper helper) {
        DrugDose joint = DrugDoses.JOINT.get(), dream = Strain.BLUE_DREAM.apply(joint);
        helper.assertTrue(Strain.HEMP.apply(joint) == joint, "hemp changes the dose");
        helper.assertTrue(Strain.HAZE.apply(DrugDoses.CIGARETTE.get()) == DrugDoses.CIGARETTE.get(), "a strain changes tobacco");
        helper.assertValueEqual(duration(dream, ModEffects.STONED.getDelegate()), 150 * 20 * 6 / 5, "stoned");
        helper.assertValueEqual(duration(dream, ModEffects.MUNCHIES.getDelegate()), 120 * 20 * 4 / 5, "munchies");
        helper.assertValueEqual(duration(dream, MobEffects.SPEED), 150 * 20 * 6 / 5 * 3 / 5, "speed");
        helper.assertValueEqual(duration(dream, MobEffects.SLOW_FALLING), 150 * 20 * 6 / 5 * 3 / 5, "slow falling");

        // smoked: from the hand and from the bong
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack stack = of(ModItems.JOINT.get(), 1, Strain.HAZE);
        stack.finishUsingItem(helper.getLevel(), player);
        helper.assertTrue(player.hasEffect(MobEffects.SPEED) && player.hasEffect(ModEffects.STONED.getDelegate()), "no effect of Haze");
        helper.setBlock(PLANT, ModBlocks.BONG.get().defaultBlockState().setValue(BongBlock.WATER, true));
        player.setPos(helper.absoluteVec(Vec3.atCenterOf(PLANT.west())));
        player.setItemInHand(InteractionHand.MAIN_HAND, of(ModItems.GROUND_CANNABIS.get(), 1, Strain.DURBAN_POISON));
        helper.useBlock(PLANT, player);
        helper.assertValueEqual(helper.getBlockEntity(PLANT, BongBlock.BongBlockEntity.class).strain(), Strain.DURBAN_POISON, "strain in the bong");
        player.getInventory().setItem(8, new ItemStack(ModItems.LIGHTER.get()));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.useBlock(PLANT, player);
        for (int i = 0; i < BongBlock.HIT; i++) BongBlock.tickHit(player);
        helper.assertTrue(player.hasEffect(MobEffects.HASTE), "no effect of Durban Poison");
        // the next bowl is ordinary hemp again
        player.removeAllEffects();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.GROUND_CANNABIS.get()));
        helper.useBlock(PLANT, player);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.useBlock(PLANT, player);
        for (int i = 0; i < BongBlock.HIT; i++) BongBlock.tickHit(player);
        helper.assertTrue(player.hasEffect(ModEffects.STONED.getDelegate()) && !player.hasEffect(MobEffects.HASTE), "the last strain is still in the bong");
        // and from the pipe
        player.removeAllEffects();
        player.getInventory().setItem(7, of(ModItems.GROUND_CANNABIS.get(), 1, Strain.NORTHERN_LIGHTS));
        ItemStack pipe = new ItemStack(ModItems.SMOKING_PIPE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, pipe);
        pipe.finishUsingItem(helper.getLevel(), player);
        helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION), "no effect of Northern Lights");
        helper.succeed();
    }

    private static int duration(DrugDose dose, Holder<net.minecraft.world.effect.MobEffect> effect) {
        return dose.effects().stream().filter(e -> e.effect().is(effect)).mapToInt(DrugDose.Entry::duration).sum();
    }

    /** Strain.java and tools/strains.py know the same strains: advancements, biomes and family tree. */
    @GameTest
    public void generatedFilesMatch(GameTestHelper helper) {
        var advancements = helper.getLevel().getServer().getAdvancements();
        for (String id : List.of("first", "landraces", "all")) helper.assertTrue(advancements.get(HighCraft.id("strain/" + id)) != null, "no advancement " + id);
        var all = advancements.get(HighCraft.id("strain/all")).value().criteria().keySet();
        var wild = new ArrayList<>(advancements.get(HighCraft.id("strain/landraces")).value().criteria().keySet());
        for (Strain s : Strain.values()) {
            if (s == Strain.HEMP) continue;
            helper.assertTrue(all.contains(s.getSerializedName()), "strain missing in the files: " + s);
            helper.assertTrue((advancements.get(HighCraft.id("strain/" + s.getSerializedName())) != null) == s.isCross(), "advancement of " + s);
            helper.assertValueEqual(wild.contains(s.getSerializedName()), !s.isCross(), "grows wild: " + s);
        }
        helper.assertValueEqual(all.size(), Strain.values().length - 1, "strains in the files");
        helper.succeed();
    }

    /** Every pair gives one cross at most, and every cross can be reached from the wild strains. */
    @GameTest
    public void familyTree(GameTestHelper helper) {
        int crosses = 0;
        for (Strain a : Strain.values()) for (Strain b : Strain.values()) {
            long n = java.util.Arrays.stream(Strain.values()).filter(s -> s.isCross() && (s.mother() == a && s.father() == b || s.mother() == b && s.father() == a)).count();
            helper.assertTrue(n <= 1, a + " and " + b + " have " + n + " crosses");
            if (a.ordinal() < b.ordinal()) crosses += (int) n;
            helper.assertTrue(Strain.cross(a, b) == Strain.cross(b, a), "the order of " + a + " and " + b + " matters");
        }
        helper.assertValueEqual(crosses, 18, "crosses");
        helper.assertValueEqual(Strain.HAZE.generation(), 0, "generation of Haze");
        helper.assertValueEqual(Strain.SUPER_SILVER_HAZE.generation(), 2, "generation of Super Silver Haze");
        helper.assertValueEqual(Strain.ICE_CREAM_CAKE.generation(), 5, "generation of Ice Cream Cake");
        for (Strain s : Strain.values()) {
            if (s.isCross()) helper.assertTrue(s.price() > s.mother().price() && s.price() > s.father().price(), s + " is not worth more than its parents");
        }
        helper.succeed();
    }

    /** The more exotic, the more emeralds; on top of the stars, only for what the customer carries, and never without end. */
    @GameTest
    public void exoticStrainsPayMore(GameTestHelper helper) {
        MerchantOffers offers = new MerchantOffers();
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 2), new ItemStack(ModItems.LIGHTER.get()), 10, 15, 0.05f));
        offers.add(new MerchantOffer(new ItemCost(ModItems.HASHISH.get(), 2), new ItemStack(Items.EMERALD, 4), 12, 5, 0.05f));
        List<ItemStack> goods = List.of(of(ModItems.HASHISH.get(), 8, Strain.HAZE), of(ModItems.HASHISH.get(), 8, Strain.COOKIES), of(ModItems.HASHISH.get(), 8, Strain.BLUE_COOKIES),
                of(ModItems.HASHISH.get(), 8, Strain.GELATO), of(ModItems.HASHISH.get(), 8, Strain.WEDDING_CAKE), of(ModItems.HASHISH.get(), 8, Strain.ICE_CREAM_CAKE),
                Quality.set(of(ModItems.HASHISH.get(), 8, Strain.ICE_CREAM_CAKE), 5), Quality.set(of(ModItems.HASHISH.get(), 8, Strain.HAZE), 4),
                Quality.set(new ItemStack(ModItems.HASHISH.get(), 8), 5), new ItemStack(ModItems.HASHISH.get(), 8), Quality.set(of(ModItems.HASHISH.get(), 8, Strain.HAZE), 3));
        int[] expected = {5, 6, 8, 10, 12, 16, 32, 8, 8, 4, 5};
        for (int round = 0; round < 2; round++) {
            QualityOffers.addTo(offers);
            QualityOffers.addStrains(offers, goods);
            helper.assertValueEqual(offers.size(), 2 + 2 + 8, "offers"); // both normal ones, 4 and 5 stars, the eight strains
            for (int i = 0; i < goods.size(); i++) {
                MerchantOffer offer = offers.getRecipeFor(goods.get(i), ItemStack.EMPTY, 0);
                helper.assertValueEqual(offer.getResult().getCount(), expected[i], "price for " + Strain.get(goods.get(i)) + " with " + Quality.get(goods.get(i)) + " stars");
            }
        }
        // another customer: the unused prices go, a used one stays with its uses
        offers.getRecipeFor(goods.get(5), ItemStack.EMPTY, 0).increaseUses();
        QualityOffers.addStrains(offers, List.of());
        helper.assertValueEqual(offers.size(), 2 + 2 + 1, "offers for somebody without strains");
        QualityOffers.addStrains(offers, goods);
        helper.assertValueEqual(offers.getRecipeFor(goods.get(5), ItemStack.EMPTY, 0).getUses(), 1, "uses of the old offer");
        helper.assertValueEqual(offers.size(), 2 + 2 + 8, "offers after coming back");
        helper.succeed();
    }

    /** Warm strains take twice as long in the cold. */
    @GameTest
    public void climate(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);
        Biome taiga = biomes.getValue(Identifier.withDefaultNamespace("snowy_taiga")), savanna = biomes.getValue(Identifier.withDefaultNamespace("savanna"));
        helper.assertValueEqual(Strain.HAZE.growthIn(savanna), 0.75f, "Haze in the savanna");
        helper.assertValueEqual(Strain.HAZE.growthIn(taiga), 0.375f, "Haze in the snow");
        helper.assertValueEqual(Strain.NORTHERN_LIGHTS.growthIn(taiga), 1.2f, "Northern Lights in the snow");
        helper.assertValueEqual(Strain.HEMP.growthIn(taiga), 1f, "hemp in the snow");
        helper.succeed();
    }
}
