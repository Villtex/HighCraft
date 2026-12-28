package de.highcraft.gametest;

import de.highcraft.HighCraft;
import de.highcraft.block.CocaBushBlock;
import de.highcraft.block.entity.DryingRackBlockEntity;
import de.highcraft.drug.Quality;
import de.highcraft.block.SeatBlock;
import de.highcraft.block.SeatShape;
import de.highcraft.registry.ModBlocks;
import de.highcraft.registry.ModItems;
import de.highcraft.item.GunItem;
import de.highcraft.registry.ModVillagers;
import de.highcraft.registry.Reg;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.entity.vehicle.minecart.Minecart;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The coca plantation of the jungle, the smugglers' cove, the houses of single growers and how growers work (Fabric version only). */
public class PlantationTests {
    /** What a template must hold. Offers: how many each of its people has, sorted. */
    private record Piece(int racks, int beds, int minCrops, int growers, int dealers, int chests, List<Integer> offers) {}

    private static final Piece FIELD = new Piece(0, 0, 120, 0, 0, 0, List.of()), HUT = new Piece(1, 2, 0, 1, 0, 0, List.of(3)),
            PATH = new Piece(0, 0, 0, 0, 0, 0, List.of());
    private static final Map<String, Piece> PIECES = Map.of("yard", new Piece(2, 0, 0, 2, 1, 1, List.of(3, 3, 4)), "hut_a", HUT, "hut_b", HUT, "hut_c", HUT,
            "field_a", FIELD, "field_b", FIELD, "field_c", FIELD, "path_a", PATH, "path_b", PATH, "path_c", PATH);
    /** Its people have the normal offers of a new grower. */
    private static final Piece HOUSE = new Piece(1, 1, 12, 1, 0, 1, List.of(2));

    /** Every template: nothing was lost in the conversion, its people have their profession and their own offers, the chest has loot. */
    @GameTest(structure = "highcraft_gametest:empty_plantation", maxTicks = 400)
    public void plantationTemplates(GameTestHelper helper) {
        checkTemplates(helper, "coca_plantation", PIECES);
    }

    @GameTest(structure = "highcraft_gametest:empty_plantation", maxTicks = 400)
    public void growerHouseTemplates(GameTestHelper helper) {
        checkTemplates(helper, "grower_house", growerHouses(helper).collect(Collectors.toMap(Function.identity(), biome -> HOUSE)));
    }

    @GameTest(structure = "highcraft_gametest:empty_cove", maxTicks = 400)
    public void smugglersCoveTemplates(GameTestHelper helper) {
        checkTemplates(helper, "smugglers_cove", Map.of("shore", PATH, "sea", new Piece(0, 2, 0, 0, 2, 1, List.of(3, 3))));
    }

    /** Only on the warm beach, and it is in a structure set. */
    @GameTest
    public void smugglersCoveBiomes(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        Structure structure = access.lookupOrThrow(Registries.STRUCTURE).getValue(HighCraft.id("smugglers_cove"));
        helper.assertValueEqual(structure.biomes().size(), 1, "biomes");
        helper.assertTrue(structure.biomes().contains(access.lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.BEACH)), "not on the beach");
        helper.assertTrue(access.lookupOrThrow(Registries.STRUCTURE_SET).containsKey(HighCraft.id("smugglers_cove")), "no structure set");
        helper.succeed();
    }

    @GameTest(structure = "highcraft_gametest:empty_plantation", maxTicks = 400)
    public void caravanTemplates(GameTestHelper helper) {
        checkTemplates(helper, "caravan_lab", Map.of("caravan", new Piece(0, 1, 0, 0, 0, 1, List.of(3)), "wreck", new Piece(0, 0, 0, 0, 0, 1, List.of())));
    }

    /** Also the guards: some have a Glock, although template and game give them crossbows. */
    @GameTest(structure = "highcraft_gametest:empty_villa", maxTicks = 400)
    public void cartelVillaTemplates(GameTestHelper helper) {
        checkTemplates(helper, "cartel_villa", Map.of("villa", new Piece(0, 2, 0, 0, 0, 0, List.of()), "cellar", new Piece(0, 0, 0, 0, 0, 4, List.of()), "drive", PATH));
    }

    @GameTest(structure = "highcraft_gametest:empty_grotto", maxTicks = 400)
    public void mushroomGrottoTemplates(GameTestHelper helper) {
        Piece grotto = new Piece(1, 1, 0, 1, 0, 1, List.of(4));
        checkTemplates(helper, "mushroom_grotto", Map.of("dark_forest", grotto, "swamp", grotto));
    }

    @GameTest(structure = "highcraft_gametest:empty_plantation", maxTicks = 400)
    public void poppyTerracesTemplates(GameTestHelper helper) {
        Piece path = PATH, field = new Piece(0, 0, 70, 0, 0, 0, List.of());
        checkTemplates(helper, "poppy_terraces", Map.ofEntries(Map.entry("green", path), Map.entry("path_tower_0", path), Map.entry("path_houses_1", path),
                Map.entry("up_a", field), Map.entry("up_b", field), Map.entry("down_a", field), Map.entry("down_b", field), Map.entry("level", field),
                Map.entry("house_a", new Piece(1, 2, 0, 1, 0, 0, List.of(2))), Map.entry("house_b", new Piece(2, 2, 0, 2, 0, 0, List.of(2, 2))),
                Map.entry("tower", new Piece(0, 1, 0, 0, 1, 1, List.of(3))), Map.entry("shelter", new Piece(2, 0, 0, 1, 0, 0, List.of(2))), Map.entry("spring", path)));
    }

    /** Every spot to stand on in the caves has light of its own, or monsters come up there. The ground of the world is 25 above the bottom of the template. */
    @GameTest(structure = "highcraft_gametest:empty_grotto", maxTicks = 400)
    public void mushroomGrottoIsLit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));
        StructureTemplate template = level.getServer().getStructureTemplateManager().get(HighCraft.id("mushroom_grotto/dark_forest")).orElseThrow();
        template.placeInWorld(level, origin, origin, new StructurePlaceSettings().setKnownShape(true), level.getRandom(), Block.UPDATE_CLIENTS);
        helper.runAfterDelay(100, () -> {
            int spots = 0;
            for (var air : template.filterBlocks(origin, new StructurePlaceSettings(), Blocks.AIR)) {
                BlockPos pos = air.pos();
                if (pos.getY() - origin.getY() > 22 || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) continue;
                spots++;
                helper.assertTrue(level.getBrightness(LightLayer.BLOCK, pos) > 0, "dark at " + pos.subtract(origin));
            }
            helper.assertTrue(spots > 400, "only " + spots + " spots");
            var rock = template.filterBlocks(origin, new StructurePlaceSettings(), Blocks.STONE).getFirst().pos();
            helper.assertValueEqual(level.getBrightness(LightLayer.BLOCK, rock), 0, "light inside of the rock");       // the measuring itself
            level.getEntitiesOfClass(Villager.class, AABB.encapsulatingFullBlocks(origin, origin.offset(template.getSize()))).forEach(Villager::discard);
            helper.succeed();
        });
    }

    /**
     * While a template of an older version is converted, the thread may begin with the next chunk, which loads templates too. It must not end in a "Recursive update":
     * new worlds did hang. By chance it only happens with a cold start, so here the second loading is put into the first one.
     */
    @GameTest
    public void templateLoadsInsideOfAnother(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var templates = server.getStructureTemplateManager();
        ResourceManager real = server.getResourceManager();
        Identifier id = HighCraft.id("grower_house/plains");
        int[] nested = {0};
        var nesting = (ResourceManager) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {ResourceManager.class}, (proxy, method, args) -> {
            if (nested[0]++ == 0) helper.assertTrue(templates.get(id).orElseThrow().getSize().getX() > 5, "the inner one is empty");
            return method.invoke(real, args);
        });
        try {
            templates.onResourceManagerReload(nesting);
            helper.assertTrue(templates.get(id).map(t -> t.getSize().getX() > 5).orElse(false), "the outer one is empty");
            helper.assertTrue(nested[0] > 1, "nothing was nested");
        } finally {
            templates.onResourceManagerReload(real);
        }
        helper.succeed();
    }

    /** Villagers must not plan their way through furniture and machines that are smaller than a block; a sign on the wall is no obstacle. */
    @GameTest
    public void furnitureBlocksPaths(GameTestHelper helper) {
        for (var block : List.of(ModBlocks.CHEMICAL_BARREL, ModBlocks.GAS_CYLINDER, ModBlocks.LAB_COUNTER, ModBlocks.CHEMICAL_REACTOR, ModBlocks.CRYSTALLIZER, ModBlocks.LAB_STOOL, ModBlocks.SOFA, ModBlocks.PALLET_TABLE)) {
            helper.assertFalse(block.get().defaultBlockState().isPathfindable(PathComputationType.LAND), "a way through " + block.getId());
        }
        helper.assertTrue(ModBlocks.HAZARD_SIGN.get().defaultBlockState().isPathfindable(PathComputationType.LAND), "no way past a sign");
        helper.succeed();
    }

    /** The biomes that have a house, by the names of the structures. */
    private static Stream<String> growerHouses(GameTestHelper helper) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.STRUCTURE).keySet().stream().map(Identifier::getPath)
                .filter(path -> path.startsWith("grower_house/")).map(path -> path.substring("grower_house/".length()));
    }

    /** One after the other with a pause: in the same tick the light is still that of the last house, and crops in the dark disappear. */
    private static void checkTemplates(GameTestHelper helper, String folder, Map<String, Piece> pieces) {
        int[] delay = {1};
        pieces.forEach((name, expected) -> helper.runAfterDelay(delay[0] += 5, () -> checkTemplate(helper, folder, name, expected)));
        helper.runAfterDelay(delay[0] + 5, helper::succeed);
    }

    private static void checkTemplate(GameTestHelper helper, String folder, String name, Piece expected) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));
        StructureTemplate template = level.getServer().getStructureTemplateManager().get(HighCraft.id(folder + "/" + name)).orElseThrow();
        template.placeInWorld(level, origin, origin, new StructurePlaceSettings().setKnownShape(true).setFinalizeEntities(folder.equals("cartel_villa")), level.getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ON_PLACE);      // as in a new chunk
        BlockPos end = origin.offset(template.getSize()).offset(-1, -1, -1);
        List<Villager> people = level.getEntitiesOfClass(Villager.class, AABB.encapsulatingFullBlocks(origin, end));
        int rails = 0, racks = 0, crops = 0, bedHalves = 0, chests = 0, benches = 0;
        for (BlockPos pos : BlockPos.betweenClosed(origin, end)) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof BedBlock) bedHalves++;
            if (state.getBlock() instanceof DoorBlock) {             // both halves: free in front and behind, or nobody gets to the beds
                for (Direction side : List.of(state.getValue(DoorBlock.FACING), state.getValue(DoorBlock.FACING).getOpposite())) {
                    BlockState beside = level.getBlockState(pos.relative(side));
                    helper.assertTrue(beside.getCollisionShape(level, pos.relative(side)).isEmpty(), beside + " blocks the door of " + name);
                }
            }
            if (state.is(ModBlocks.PARK_BENCH.get())) {              // two halves that fit, in front of them free ground
                benches++;
                Direction front = state.getValue(SeatBlock.FACING);
                boolean left = state.getValue(SeatBlock.Bench.SHAPE) == SeatShape.LEFT;
                BlockState other = level.getBlockState(pos.relative(left ? front.getClockWise() : front.getCounterClockWise()));
                helper.assertValueEqual(other, state.setValue(SeatBlock.Bench.SHAPE, left ? SeatShape.RIGHT : SeatShape.LEFT), "other half of the bench");
                helper.assertTrue(level.getBlockState(pos.relative(front)).getCollisionShape(level, pos.relative(front)).isEmpty(), "no room in front of a bench");
                helper.assertTrue(level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP), "a bench floats");
            }
            if (state.is(Blocks.POWERED_RAIL)) {                     // a change beside it must not take the power away; the two brakes have none
                state.handleNeighborChanged(level, pos, Blocks.STONE, null, false);
                helper.assertValueEqual(level.getBlockState(pos), state, "powered rail at " + pos.subtract(origin) + " in " + name);
                if (state.getValue(PoweredRailBlock.POWERED)) rails++;
            }
            if (state.getBlock() instanceof CropBlock) {
                crops++;
                helper.assertTrue(state.canSurvive(level, pos), state + " cannot stay at " + pos.subtract(origin) + " in " + name);
            }
            if (state.is(Blocks.FARMLAND)) {                         // dry farmland turns to dirt and drops our crops
                helper.assertTrue(BlockPos.betweenClosedStream(pos.offset(-4, 0, -4), pos.offset(4, 1, 4)).anyMatch(p -> level.getFluidState(p).is(FluidTags.WATER)),
                        "no water near the farmland at " + pos.subtract(origin) + " in " + name);
            }
            if (level.getBlockEntity(pos) instanceof DryingRackBlockEntity rack) {
                racks++;
                helper.assertFalse(rack.items().getFirst().isEmpty(), "empty rack in " + name);
                BlockState hopper = level.getBlockState(pos.below());
                helper.assertTrue(hopper.is(Blocks.HOPPER), "rack without hopper in " + name);
                helper.assertTrue(level.getBlockState(pos.below().relative(hopper.getValue(HopperBlock.FACING))).is(Blocks.BARREL), "hopper without barrel in " + name);
            }
            if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
                chests++;
                chest.unpackLootTable(null);
                helper.assertFalse(chest.isEmpty(), "empty chest in " + name);
            }
        }
        Piece found = new Piece(racks, bedHalves / 2, Math.min(crops, expected.minCrops), count(people, ModVillagers.GROWER), count(people, ModVillagers.DEALER),
                chests, people.stream().map(v -> v.getOffers().size()).sorted().toList());
        people.forEach(Villager::discard);
        helper.assertValueEqual(rails, name.equals("cellar") ? 11 : 0, "rails with power in " + name);
        level.getEntitiesOfClass(Minecart.class, AABB.encapsulatingFullBlocks(origin, end)).forEach(Minecart::discard);
        checkGuards(helper, level.getEntitiesOfClass(Pillager.class, AABB.encapsulatingFullBlocks(origin, end)), name);
        for (BlockPos pos : BlockPos.betweenClosed(origin, end)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
        helper.assertValueEqual(found, expected, name);
        helper.assertValueEqual(benches, name.equals("yard") ? 4 : 0, "benches in " + name);
    }

    /** They must not stay behind, or they shoot at the villagers of other tests. */
    private static void checkGuards(GameTestHelper helper, List<Pillager> guards, String name) {
        guards.forEach(Pillager::discard);
        helper.assertValueEqual(guards.size(), name.equals("villa") ? 7 : name.equals("cellar") ? 2 : 0, "guards in " + name);
        helper.assertValueEqual((int) guards.stream().filter(guard -> GunItem.ammo(guard.getMainHandItem()) > 0).count(), name.equals("villa") ? 2 : name.equals("cellar") ? 1 : 0, "loaded Glocks in " + name);
        for (Pillager guard : guards) {
            helper.assertTrue(guard.isPersistenceRequired(), "a guard of " + name + " would despawn");
            helper.assertTrue(guard.getMainHandItem().is(Items.CROSSBOW) || guard.getMainHandItem().getItem() instanceof GunItem, "an unarmed guard in " + name);
        }
    }

    private static int count(List<Villager> people, Reg<VillagerProfession> profession) {
        return (int) people.stream().filter(v -> v.getVillagerData().profession().is(profession.getId())).count();
    }

    /** The structure is registered for the three jungles and nothing else. */
    @GameTest
    public void plantationBiomes(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        Structure structure = access.lookupOrThrow(Registries.STRUCTURE).getValue(HighCraft.id("coca_plantation"));
        helper.assertValueEqual(structure.biomes().size(), 3, "biomes");
        for (var biome : List.of(Biomes.JUNGLE, Biomes.SPARSE_JUNGLE, Biomes.BAMBOO_JUNGLE)) {
            helper.assertTrue(structure.biomes().contains(access.lookupOrThrow(Registries.BIOME).getOrThrow(biome)), "not in " + biome);
        }
        helper.assertTrue(access.lookupOrThrow(Registries.STRUCTURE_SET).containsKey(HighCraft.id("coca_plantation")), "no structure set");
        helper.succeed();
    }

    /** Every house stands only in the biome it is named after, and each of them is in a structure set. */
    @GameTest
    public void growerHouseBiomes(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        var structures = access.lookupOrThrow(Registries.STRUCTURE);
        List<String> biomes = growerHouses(helper).toList();
        helper.assertValueEqual(biomes.size(), 34, "houses");
        for (String biome : biomes) {
            var found = structures.getValue(HighCraft.id("grower_house/" + biome)).biomes();
            helper.assertTrue(found.size() == 1 && found.get(0).is(Identifier.withDefaultNamespace(biome)), "biomes of " + biome + ": " + found);
        }
        var sets = access.lookupOrThrow(Registries.STRUCTURE_SET);
        int inSets = Stream.of("grower_house", "grower_house_jungle").mapToInt(set -> sets.getValue(HighCraft.id(set)).structures().size()).sum();
        helper.assertValueEqual(inSets, 34, "houses in the sets");
        helper.succeed();
    }

    private static BlockState ripe() {
        return ModBlocks.COCA_BUSH.get().defaultBlockState().setValue(CocaBushBlock.AGE, 4);
    }

    private static int ripeBushes(GameTestHelper helper) {
        int n = 0;
        for (int x = 1; x < 6; x++) for (int z = 5; z < 7; z++) if (helper.getBlockState(new BlockPos(x, 2, z)).equals(ripe())) n++;
        return n;
    }

    /**
     * A grower with a rack, a barrel beside it and ten ripe bushes: as a dealer it does not pick (200 ticks), nor while a player trades
     * with it (200 ticks). Then it picks, hangs four leaves on the rack and puts the rest into the barrel, with quality.
     * Its environment is the morning (growers work by the clock) and a batch of its own: growers also find the bushes of other tests nearby.
     */
    @GameTest(maxTicks = 1500, environment = "highcraft_gametest:work_time")
    public void growerPicksCoca(GameTestHelper helper) {
        morning(helper);
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) helper.setBlock(x, 1, z, Blocks.DIRT);
        BlockPos rackPos = new BlockPos(2, 2, 2), barrelPos = new BlockPos(1, 2, 2);
        helper.setBlock(rackPos, ModBlocks.DRYING_RACK.get().defaultBlockState());
        helper.setBlock(barrelPos, Blocks.BARREL);
        for (int x = 1; x < 6; x++) for (int z = 5; z < 7; z++) helper.setBlock(x, 2, z, ripe());
        Villager villager = helper.spawn(EntityTypes.VILLAGER, new BlockPos(3, 2, 3));
        villager.setVillagerXp(1);                              // or the dealer without a scale takes the rack and becomes a grower
        become(helper, villager, ModVillagers.DEALER.getDelegate());
        Player customer = helper.makeMockPlayer(GameType.SURVIVAL);
        boolean[] misled = {false};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            // an old memory of a place it could not get to must not keep it from the rack
            if (!misled[0] && villager.getInventory().countItem(ModItems.COCA_LEAVES.get()) >= 16) {
                misled[0] = true;
                villager.getBrain().setMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE, helper.getLevel().getGameTime() - 1000);
            }
            if (tick == 200) {
                become(helper, villager, ModVillagers.GROWER.getDelegate());
                villager.getOffers();                           // without offers the villager ends the trade at once
                villager.setTradingPlayer(customer);
            }
            if (tick <= 400) helper.assertValueEqual(ripeBushes(helper), 10, "ripe bushes in tick " + tick);
            if (tick == 400) villager.setTradingPlayer(null);
            villager.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(rackPos)));
        });
        helper.succeedWhen(() -> {
            DryingRackBlockEntity rack = helper.getBlockEntity(rackPos, DryingRackBlockEntity.class);
            BarrelBlockEntity barrel = helper.getBlockEntity(barrelPos, BarrelBlockEntity.class);
            helper.assertTrue(rack.items().stream().allMatch(s -> s.is(ModItems.COCA_LEAVES.get()) && Quality.get(s) > 0), "rack: " + rack.items());
            helper.assertTrue(barrel.countItem(ModItems.COCA_LEAVES.get()) >= 8, "leaves in the barrel");
            helper.assertTrue(ripeBushes(helper) < 8, "ripe bushes left: " + ripeBushes(helper));
            for (int x = 1; x < 6; x++) for (int z = 5; z < 7; z++) helper.assertBlockPresent(ModBlocks.COCA_BUSH.get(), new BlockPos(x, 2, z));
            villager.discard();
        });
    }

    /** Ripe poppies are cut and sown again, young ones stay, the pods end up in the barrel and not on the rack. In a batch of its own: the two growers would try to get to the field of the other. */
    @GameTest(maxTicks = 1500, environment = "highcraft_gametest:work_time_poppies")
    public void growerCutsPoppies(GameTestHelper helper) {
        morning(helper);
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) helper.setBlock(x, 1, z, z < 5 ? Blocks.DIRT : Blocks.FARMLAND);
        BlockPos rackPos = new BlockPos(2, 2, 2), barrelPos = new BlockPos(1, 2, 2), young = new BlockPos(6, 2, 5);
        helper.setBlock(rackPos, ModBlocks.DRYING_RACK.get().defaultBlockState());
        helper.setBlock(barrelPos, Blocks.BARREL);
        var poppy = ModBlocks.POPPY_CROP.get();
        for (int x = 1; x < 6; x++) helper.setBlock(x, 2, 5, poppy.getStateForAge(poppy.getMaxAge()));
        helper.setBlock(young, poppy.getStateForAge(4));
        Villager villager = helper.spawn(EntityTypes.VILLAGER, new BlockPos(3, 2, 3));
        villager.setVillagerXp(1);
        become(helper, villager, ModVillagers.GROWER.getDelegate());
        helper.onEachTick(() -> villager.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(rackPos))));
        helper.succeedWhen(() -> {
            for (int x = 1; x < 6; x++) {
                BlockState state = helper.getBlockState(new BlockPos(x, 2, 5));
                helper.assertTrue(state.is(poppy) && poppy.getAge(state) < 4, "not cut and sown again: " + state);
            }
            helper.assertTrue(helper.getBlockState(young).is(poppy) && poppy.getAge(helper.getBlockState(young)) >= 4, "a young poppy was cut");
            BarrelBlockEntity barrel = helper.getBlockEntity(barrelPos, BarrelBlockEntity.class);
            helper.assertTrue(barrel.countItem(ModItems.POPPY_POD.get()) >= 5, "pods in the barrel: " + barrel.countItem(ModItems.POPPY_POD.get()));
            helper.assertTrue(helper.getBlockEntity(rackPos, DryingRackBlockEntity.class).items().stream().allMatch(ItemStack::isEmpty), "pods on the rack");
            villager.discard();
        });
    }

    /** The clock runs on while the server waits for the chunks of a batch, sometimes until the growers have finished work. */
    private static void morning(GameTestHelper helper) {
        var clocks = helper.getLevel().registryAccess().lookupOrThrow(Registries.WORLD_CLOCK);
        helper.getLevel().getServer().clockManager().setTotalTicks(clocks.getOrThrow(WorldClocks.OVERWORLD), 3000);
    }

    private static void become(GameTestHelper helper, Villager villager, Holder<VillagerProfession> profession) {
        villager.setVillagerData(villager.getVillagerData().withProfession(profession));
        villager.refreshBrain(helper.getLevel());
    }
}
