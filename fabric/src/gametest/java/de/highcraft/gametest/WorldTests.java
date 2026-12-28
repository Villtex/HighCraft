package de.highcraft.gametest;

import de.highcraft.HighCraft;
import de.highcraft.config.HighCraftConfig;
import de.highcraft.drug.Quality;
import de.highcraft.block.SeatBlock;
import de.highcraft.registry.ModBlocks;
import de.highcraft.registry.ModItems;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.LootParams;
import de.highcraft.world.LootInjection;
import de.highcraft.registry.ModVillagers;
import de.highcraft.registry.Reg;
import de.highcraft.villager.QualityOffers;
import de.highcraft.world.VillageLabs;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.item.trading.TradeSet;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** Trades, loot from vanilla plants, wild plants in biomes and the village labs. Expected values come from the 1.21.1 sources. */
public class WorldTests {
    // ---------------- Trades ----------------

    /** "3 joint > 3 emerald, 16 uses, 3 xp" */
    private static String describe(MerchantOffer o) {
        ItemStack cost = o.getItemCostA().itemStack(), result = o.getResult();
        return name(cost) + " > " + name(result) + ", " + o.getMaxUses() + " uses, " + o.getXp() + " xp" + (o.getPriceMultiplier() == 0.05f ? "" : " x" + o.getPriceMultiplier());
    }

    private static String name(ItemStack stack) {
        int q = Quality.get(stack);
        return stack.getCount() + " " + stack.typeHolder().unwrapKey().orElseThrow().identifier().getPath() + (q > 0 ? "*" + q : "");
    }

    private static Villager villager(GameTestHelper helper, Holder<VillagerProfession> profession, int level) {
        Villager villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(3, 2, 3));
        villager.setVillagerData(villager.getVillagerData().withProfession(profession).withLevel(level));
        return villager;
    }

    /** All offers a villager of this level can come up with: asks new ones until nothing new has come for a long time. */
    private static Set<String> offers(GameTestHelper helper, Reg<VillagerProfession> profession, int level) {
        Set<String> found = new TreeSet<>();
        for (int i = 0; i < 150; i++) {
            Villager villager = villager(helper, profession.getDelegate(), level);
            MerchantOffers offers = villager.getOffers();
            helper.assertValueEqual(offers.size(), 2, "offers per level");
            helper.assertTrue(!describe(offers.get(0)).equals(describe(offers.get(1))), "the same offer twice");
            offers.forEach(o -> found.add(describe(o)));
            villager.discard();
        }
        return found;
    }

    private static void trades(GameTestHelper helper, Reg<VillagerProfession> profession, String... levels) {
        for (int level = 1; level <= 5; level++) {
            Set<String> expected = new TreeSet<>();
            for (String s : levels[level - 1].split("\\|")) {                 // goods, emeralds, uses, xp; b = villager buys, s = sells
                String[] p = s.trim().split(" ");
                String goods = p[1], money = p[2] + " emerald";
                goods = goods.substring(0, goods.indexOf('x')) + " " + goods.substring(goods.indexOf('x') + 1);
                expected.add((p[0].equals("b") ? goods + " > " + money : money + " > " + goods) + ", " + p[3] + " uses, " + p[4] + " xp");
            }
            helper.assertValueEqual(offers(helper, profession, level), expected, profession.getId().getPath() + " level " + level);
        }
        helper.succeed();
    }

    @GameTest
    public void dealerTrades(GameTestHelper helper) {
        trades(helper, ModVillagers.DEALER,
                "s 8xrolling_paper 1 16 2 | s 1xlighter 2 8 2 | b 3xjoint 3 16 3 | b 6xcigarette 1 16 2 | b 4xbeer 2 16 3",
                "b 2xhashish 4 12 8 | s 1xsmoking_pipe 4 6 6 | s 1xdrug_test 3 6 5 | s 1xgas_mask 6 4 6 | s 1xglass_pipe 4 6 6 | b 2xwine 4 12 8",
                "b 1xcocaine 7 10 15 | b 1xrosin 5 10 12 | s 2xsolvent 3 12 10 | s 1xcoca_seeds 6 6 10 | b 8xecstasy_pill_pink 5 10 15 | b 8xecstasy_pill_blue 5 10 15 | s 4xcatalyst 5 8 12 | b 1xschnapps 3 10 12",
                "b 1xopium 5 10 18 | s 1xreagent 4 12 15 | s 2xpoppy_seeds 5 6 12 | s 2xergot 5 6 15 | b 1xcrystal_meth 9 10 20 | s 2xprecursor 6 8 15 | b 1xvodka 4 10 18",
                "b 1xmorphine_syringe 10 8 30 | b 2xlsd_blotter 9 8 30 | s 2xmushroom_spores 10 4 30 | s 4xdried_cannabis_bud*5 12 4 30 | s 1xhazmat_suit 14 3 25");
    }

    @GameTest
    public void chemistTrades(GameTestHelper helper) {
        trades(helper, ModVillagers.CHEMIST,
                "b 9xglass_bottle 1 16 2 | b 15xcoal 1 16 2 | s 2xsolvent 2 12 1 | s 8xlab_tiles 1 16 1",
                "s 1xreagent 3 12 5 | s 1xglassware_shelf 2 12 5 | s 2xlab_counter 3 12 5 | b 20xsugar 1 16 5",
                "s 2xcatalyst 4 10 10 | s 1xfume_hood 8 4 10 | s 1xgas_mask 5 6 10 | b 4xmdma_powder 6 10 15",
                "s 2xprecursor 5 8 15 | s 1xexhaust_fan 6 4 15 | s 1xhazmat_boots 6 4 15 | s 1xhazmat_pants 8 4 15 | b 1xcrystal_meth 8 10 20",
                "s 1xhazmat_suit 12 3 30 | s 1xcrystallizer 20 2 30 | s 1xpill_press 18 2 30");
    }

    @GameTest
    public void growerTrades(GameTestHelper helper) {
        trades(helper, ModVillagers.GROWER,
                "b 12xcannabis_leaf 1 16 2 | b 10xtobacco_leaf 1 16 2 | s 3xcannabis_seeds 1 16 1 | s 4xfertilizer 1 16 1",
                "b 6xdried_cannabis_bud 2 12 6 | s 3xtobacco_seeds 1 12 5 | s 1xscoring_knife 3 6 5 | s 2xhop_rhizome 1 12 5",
                "b 6xpoppy_pod 2 12 10 | s 1xgrow_lamp 6 6 10 | s 2xcoca_seeds 4 8 10 | s 2xvine_cutting 2 12 10",
                "b 16xcoca_leaves 2 12 15 | s 1xgrow_tent 18 3 15 | s 2xdetox_tea 3 8 10 | b 12xgrapes 2 12 15",
                "s 2xmushroom_spores 8 6 30 | s 24xfertilizer 4 8 20");
    }

    /** The nine offers of the wandering trader are in the vanilla sets, next to the vanilla offers. */
    @GameTest
    public void wandererTrades(GameTestHelper helper) {
        var sets = helper.getLevel().registryAccess().lookupOrThrow(Registries.TRADE_SET);
        Map<String, Integer> expected = Map.of("common", 5, "uncommon", 4, "buying", 0);
        expected.forEach((name, ours) -> {
            TradeSet set = sets.getValue(Identifier.withDefaultNamespace("wandering_trader/" + name));
            long n = set.trades().stream().filter(t -> t.unwrapKey().orElseThrow().identifier().getNamespace().equals(HighCraft.MODID)).count();
            helper.assertValueEqual((int) n, ours, "our offers in " + name);
            helper.assertTrue(set.trades().size() > n, "vanilla offers are gone from " + name);
        });
        helper.succeed();
    }

    @GameTest
    public void qualityPaysMore(GameTestHelper helper) {
        MerchantOffers offers = new MerchantOffers();
        offers.add(new MerchantOffer(new ItemCost(ModItems.COCAINE.get(), 1), new ItemStack(Items.EMERALD, 7), 10, 15, 0.05f));
        offers.add(new MerchantOffer(new ItemCost(ModItems.CANNABIS_LEAF.get(), 12), new ItemStack(Items.EMERALD, 1), 16, 2, 0.05f));
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 2), new ItemStack(ModItems.LIGHTER.get()), 10, 15, 0.05f));
        QualityOffers.addTo(offers);
        QualityOffers.addTo(offers); // only added once
        helper.assertValueEqual(offers.stream().map(WorldTests::describe).toList(), List.of(
                "1 cocaine*5 > 14 emerald, 10 uses, 16 xp", "1 cocaine*4 > 10 emerald, 10 uses, 16 xp", "1 cocaine > 7 emerald, 10 uses, 15 xp",
                "12 cannabis_leaf*5 > 2 emerald, 16 uses, 3 xp", "12 cannabis_leaf > 1 emerald, 16 uses, 2 xp",   // 4 stars: 1.5 is still 1
                "2 emerald > 1 lighter, 10 uses, 15 xp"), "offers");
        int[] prices = {7, 7, 7, 7, 10, 14};
        for (int q = 0; q <= 5; q++) {
            MerchantOffer offer = offers.getRecipeFor(Quality.set(new ItemStack(ModItems.COCAINE.get()), q), ItemStack.EMPTY, 0);
            helper.assertValueEqual(offer.getResult().getCount(), prices[q], "price for " + q + " stars");
        }
        helper.succeed();
    }

    /** Talking to one of our villagers adds the premium offers, but not to others. */
    @GameTest
    public void talkingAddsPremiumOffers(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Holder<VillagerProfession> farmer = helper.getLevel().registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION).getOrThrow(VillagerProfession.FARMER);
        for (Holder<VillagerProfession> p : List.of(ModVillagers.DEALER.getDelegate(), ModVillagers.CHEMIST.getDelegate(), ModVillagers.GROWER.getDelegate(), farmer)) {
            Villager villager = villager(helper, p, 1);
            MerchantOffers offers = new MerchantOffers();
            offers.add(new MerchantOffer(new ItemCost(ModItems.OPIUM.get(), 1), new ItemStack(Items.EMERALD, 5), 10, 18, 0.05f));
            villager.setOffers(offers);
            UseEntityCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND, villager, null);
            helper.assertValueEqual(villager.getOffers().size(), p == farmer ? 1 : 3, "offers of " + p.getRegisteredName());
            villager.discard();
        }
        helper.succeed();
    }

    // ---------------- Loot ----------------

    private static int[] roll(GameTestHelper helper, BlockState state, ItemStack tool, int times, Item... items) {
        int[] n = new int[items.length + 1]; // last: breaks that gave one of them
        for (int i = 0; i < times; i++) {
            List<ItemStack> drops = Block.getDrops(state, helper.getLevel(), helper.absolutePos(BlockPos.ZERO), null, null, tool);
            boolean any = false;
            for (ItemStack stack : drops) {
                int k = Arrays.asList(items).indexOf(stack.getItem());
                if (k < 0) continue;
                n[k] += stack.getCount();
                any = true;
            }
            if (any) n[items.length]++;
        }
        return n;
    }

    /** Six in a hundred, in the proportion 6:5:3:1; never with shears. */
    @GameTest
    public void grassDropsSeeds(GameTestHelper helper) {
        Item[] seeds = {ModItems.CANNABIS_SEEDS.get(), ModItems.TOBACCO_SEEDS.get(), ModItems.POPPY_SEEDS.get(), ModItems.COCA_SEEDS.get()};
        for (Block grass : List.of(Blocks.SHORT_GRASS, Blocks.TALL_GRASS)) {
            int[] n = roll(helper, grass.defaultBlockState(), ItemStack.EMPTY, 20000, seeds); // expected 1200, deviation 34
            helper.assertTrue(n[4] > 1000 && n[4] < 1400, grass + " gave seeds " + n[4] + " times in 20000");
            helper.assertTrue(n[0] > n[2] && n[1] > n[2] && n[2] > n[3] && n[3] > 0, "proportions " + Arrays.toString(n));
            helper.assertValueEqual(roll(helper, grass.defaultBlockState(), new ItemStack(Items.SHEARS), 2000, seeds)[4], 0, "seeds with shears");
        }
        helper.assertValueEqual(roll(helper, Blocks.FERN.defaultBlockState(), ItemStack.EMPTY, 2000, seeds)[4], 0, "seeds from ferns");
        HighCraftConfig.GRASS_DROPS_SEEDS.set(false);
        try {
            helper.assertValueEqual(roll(helper, Blocks.SHORT_GRASS.defaultBlockState(), ItemStack.EMPTY, 2000, seeds)[4], 0, "seeds although switched off");
        } finally {
            HighCraftConfig.GRASS_DROPS_SEEDS.set(true);
        }
        helper.succeed();
    }

    /** In about every seventh chest of the right kind, never elsewhere, and there is no recipe for it. */
    @GameTest
    public void junkieHandbookInChests(GameTestHelper helper) {
        var elsewhere = ResourceKey.create(Registries.LOOT_TABLE, Identifier.withDefaultNamespace("chests/village/village_plains_house"));
        helper.assertValueEqual(handbooks(helper, elsewhere, 1000), 0, "books in village houses");
        var registries = helper.getLevel().getServer().reloadableRegistries();
        for (ResourceKey<LootTable> table : LootInjection.STASHES) {
            helper.assertTrue(registries.getLootTable(table) != LootTable.EMPTY, "there is no " + table.identifier());
            int n = handbooks(helper, table, 1000); // expected 150, deviation 11
            helper.assertTrue(n > 90 && n < 210, n + " books in 1000 chests of " + table.identifier());
        }
        helper.assertTrue(helper.getLevel().getServer().getRecipeManager().getRecipes().stream().noneMatch(r -> r.id().identifier().getPath().contains("junkie")), "it can be crafted");
        helper.succeed();
    }

    private static int handbooks(GameTestHelper helper, ResourceKey<LootTable> table, int times) {
        LootParams params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, helper.absoluteVec(Vec3.ZERO)).create(LootContextParamSets.CHEST);
        LootTable loot = helper.getLevel().getServer().reloadableRegistries().getLootTable(table);
        int n = 0;
        for (int i = 0; i < times; i++) n += (int) loot.getRandomItems(params).stream().filter(s -> s.is(ModItems.JUNKIE_HANDBOOK.get())).count();
        return n;
    }

    @GameTest
    public void wheatDropsErgot(GameTestHelper helper) {
        BlockState wheat = Blocks.WHEAT.defaultBlockState();
        int[] n = roll(helper, wheat.setValue(CropBlock.AGE, 7), ItemStack.EMPTY, 20000, ModItems.ERGOT.get()); // expected 1000, deviation 31
        helper.assertTrue(n[1] > 800 && n[1] < 1200, "ergot " + n[1] + " times in 20000");
        helper.assertTrue(n[0] > n[1] * 1.3 && n[0] < n[1] * 1.7, "one or two each: " + n[0] + " in " + n[1]);
        helper.assertValueEqual(roll(helper, wheat.setValue(CropBlock.AGE, 6), ItemStack.EMPTY, 2000, ModItems.ERGOT.get())[1], 0, "ergot from unripe wheat");
        helper.succeed();
    }

    // ---------------- World ----------------

    /** The biomes of 1.21.1 (resolved from our tags with those of NeoForge), and the new ones that the common tags bring in. */
    @GameTest
    public void wildPlantsInTheirBiomes(GameTestHelper helper) {
        Map<String, String> expected = Map.of(
                "magic_mushroom_patch", "dark_forest mangrove_swamp mushroom_fields old_growth_birch_forest old_growth_pine_taiga old_growth_spruce_taiga swamp",
                "wild_cannabis_patch", "birch_forest dark_forest flower_forest forest meadow old_growth_birch_forest plains savanna savanna_plateau"
                        + " sunflower_plains windswept_forest windswept_savanna dappled_forest pale_garden"
                        // Fabric only: where the strains grow wild
                        + " bamboo_jungle jungle sparse_jungle taiga snowy_taiga old_growth_pine_taiga old_growth_spruce_taiga snowy_plains swamp mangrove_swamp"
                        + " cherry_grove frozen_peaks jagged_peaks snowy_slopes stony_peaks windswept_hills windswept_gravelly_hills",
                "wild_coca_patch", "bamboo_jungle jungle sparse_jungle",
                "wild_poppy_patch", "cherry_grove flower_forest meadow sunflower_plains windswept_hills",
                "wild_hops_patch", "birch_forest dark_forest forest old_growth_birch_forest swamp taiga",
                "wild_grapevine_patch", "flower_forest savanna savanna_plateau sparse_jungle sunflower_plains windswept_hills",
                "wild_tobacco_patch", "plains savanna savanna_plateau sunflower_plains windswept_savanna wooded_badlands");
        var biomes = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);
        var features = helper.getLevel().registryAccess().lookupOrThrow(Registries.PLACED_FEATURE);
        expected.forEach((name, where) -> {
            PlacedFeature feature = features.getValue(HighCraft.id(name));
            Set<String> found = biomes.listElements().filter((Holder.Reference<Biome> b) -> b.value().getGenerationSettings().hasFeature(feature))
                    .map(b -> b.key().identifier().getPath()).collect(Collectors.toCollection(TreeSet::new));
            helper.assertValueEqual(found, new TreeSet<>(Arrays.asList(where.split(" "))), "biomes of " + name);
        });
        helper.succeed();
    }

    @GameTest
    public void labsAreInTheVillagePools(GameTestHelper helper) {
        var pools = helper.getLevel().registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
        for (String type : VillageLabs.VILLAGE_TYPES) {
            var pool = pools.getValue(Identifier.withDefaultNamespace("village/" + type + "/houses"));
            long n = pool.getShuffledTemplates(helper.getLevel().getRandom()).stream().filter(e -> e.toString().contains("highcraft:village/" + type + "/drug_lab")).count();
            helper.assertValueEqual((int) n, HighCraftConfig.VILLAGE_LAB_WEIGHT.get(), "weight of the lab in " + type);
        }
        helper.succeed();
    }

    /** Every lab template: nothing in it was lost in the conversion, the chemist keeps the profession and the chests have loot. */
    @GameTest(structure = "highcraft_gametest:empty_16", maxTicks = 100)
    public void labTemplates(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));
        for (String type : VillageLabs.VILLAGE_TYPES) {
            StructureTemplate template = level.getServer().getStructureTemplateManager().get(HighCraft.id("village/" + type + "/drug_lab")).orElseThrow();
            BlockPos end = origin.offset(template.getSize()).offset(-1, -1, -1);
            template.placeInWorld(level, origin, origin, new StructurePlaceSettings().setKnownShape(true), level.getRandom(), Block.UPDATE_CLIENTS);
            int reactors = 0, chests = 0, stools = 0;
            for (BlockPos pos : BlockPos.betweenClosed(origin, end)) {
                BlockState state = level.getBlockState(pos);
                if (state.is(ModBlocks.CHEMICAL_REACTOR.get())) reactors++;
                if (state.is(ModBlocks.LAB_STOOL.get())) {      // at the counter, with room to get up
                    stools++;
                    Direction front = state.getValue(SeatBlock.FACING);
                    helper.assertTrue(level.getBlockState(pos.relative(front.getOpposite())).is(ModBlocks.LAB_COUNTER.get()), "stool without counter in " + type);
                    helper.assertTrue(level.getBlockState(pos.relative(front)).isAir() && level.getBlockState(pos.above()).isAir(), "no room at the stool in " + type);
                }
                if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest && chest.getLootTable() != null) {
                    chests++;
                    helper.assertValueEqual(chest.getLootTable(), ResourceKey.create(Registries.LOOT_TABLE, HighCraft.id("chests/village_drug_lab")), "loot table");
                    chest.unpackLootTable(null);
                    helper.assertTrue(!chest.isEmpty(), "empty chest in the lab of " + type);
                }
            }
            helper.assertValueEqual(reactors, 1, "reactors in " + type);
            helper.assertValueEqual(stools, 2, "stools in " + type);
            helper.assertTrue(chests > 0, "no chest in " + type);
            AABB box = AABB.encapsulatingFullBlocks(origin, end);
            List<Villager> villagers = level.getEntitiesOfClass(Villager.class, box);
            helper.assertValueEqual(villagers.size(), 1, "villagers in " + type);
            helper.assertTrue(villagers.getFirst().getVillagerData().profession().is(ModVillagers.CHEMIST.getId()), "no chemist in " + type);
            villagers.getFirst().discard();
            for (BlockPos pos : BlockPos.betweenClosed(origin, end)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
        }
        helper.succeed();
    }
}
