package de.highcraft.gametest;

import de.highcraft.HighCraft;
import de.highcraft.block.GrowLampBlock;
import de.highcraft.block.MachineBlock;
import de.highcraft.block.entity.AbstractMachineBlockEntity;
import de.highcraft.power.*;
import de.highcraft.power.PowerCableBlock.Arm;
import de.highcraft.registry.*;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.ai.village.poi.PoiTypeIds;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Sources, cables, batteries and the fuse box (only in the Fabric version). */
public class PowerTests {
    private static final BlockPos A = new BlockPos(1, 2, 1);

    // ---------------- Helpers ----------------
    private static PowerBlockEntity power(GameTestHelper helper, BlockPos pos, Block block) {
        helper.setBlock(pos, block);
        return helper.getBlockEntity(pos, PowerBlockEntity.class);
    }

    private static AbstractMachineBlockEntity machine(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.GRINDER.get());
        return helper.getBlockEntity(pos, AbstractMachineBlockEntity.class);
    }

    private static void floor(GameTestHelper helper) {
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(7, 1, 7))) helper.setBlock(p, Blocks.STONE);
    }

    private static void cable(GameTestHelper helper, BlockPos pos, Direction face) {
        helper.setBlock(pos, ModBlocks.POWER_CABLE.get().defaultBlockState().setValue(PowerCableBlock.FACE, face));
        // as if placed by a player
        BlockPos at = helper.absolutePos(pos);
        helper.getLevel().setBlockAndUpdate(at, Block.updateFromNeighbourShapes(helper.getLevel().getBlockState(at), helper.getLevel(), at));
    }

    private static Arm arm(GameTestHelper helper, BlockPos pos, Direction d) {
        BlockState state = helper.getBlockState(pos);
        for (int i = 0; i < 4; i++) if (PowerCableBlock.arm(state.getValue(PowerCableBlock.FACE), i) == d) return state.getValue(PowerCableBlock.ARMS.get(i));
        throw new AssertionError(d + " is no arm of " + state);
    }

    private static InteractionResult click(GameTestHelper helper, Player player, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        return UseBlockCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
    }

    private static List<HangingCable> hanging(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(HangingCable.class, new AABB(helper.absolutePos(BlockPos.ZERO)).expandTowards(8, 8, 8));
    }

    private static List<ItemStack> dropped(GameTestHelper helper, Item item) {
        return helper.getEntities(EntityTypes.ITEM, new BlockPos(4, 3, 4), 6).stream().map(ItemEntity::getItem).filter(s -> s.is(item)).toList();
    }

    // ---------------- Grid ----------------
    /** Generator - cables with a corner and a wall - machine. What the generator makes arrives. */
    @GameTest(maxTicks = 120)
    public void generatorFeedsMachineOverCables(GameTestHelper helper) {
        floor(helper);
        FuelBlockEntity generator = (FuelBlockEntity) power(helper, A, ModBlocks.GENERATOR.get());
        generator.inventory().setItem(0, new ItemStack(Items.COAL, 2));
        AbstractMachineBlockEntity grinder = machine(helper, new BlockPos(4, 2, 3));
        for (BlockPos p : List.of(new BlockPos(2, 2, 1), new BlockPos(3, 2, 1), new BlockPos(4, 2, 1), new BlockPos(4, 2, 2))) cable(helper, p, Direction.DOWN);
        helper.assertValueEqual(arm(helper, new BlockPos(2, 2, 1), Direction.WEST), Arm.SIDE, "arm to the generator");
        helper.assertValueEqual(arm(helper, new BlockPos(4, 2, 2), Direction.SOUTH), Arm.SIDE, "arm to the grinder");
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(grinder.energyStorage().amount >= 60 * 25, "the grinder only has " + grinder.energyStorage().amount);
            helper.assertTrue(generator.inventory().getItem(0).getCount() == 1, "burnt " + generator.inventory().getItem(0));
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void withoutCableNothingFlows(GameTestHelper helper) {
        floor(helper);
        power(helper, A, ModBlocks.BATTERY.get()).setStored(100_000);
        AbstractMachineBlockEntity far = machine(helper, A.east(3)), next = machine(helper, A.south()), behind = machine(helper, A.south(2));
        cable(helper, A.east(), Direction.DOWN);
        helper.runAfterDelay(40, () -> {
            helper.assertValueEqual(far.energyStorage().amount, 0L, "energy over a gap");
            helper.assertTrue(next.energyStorage().amount > 0, "a machine next to the battery gets nothing");
            helper.assertValueEqual(behind.energyStorage().amount, 0L, "energy through a machine");
            helper.succeed();
        });
    }

    /** Up the wall in the same corner, and around an edge; both sides see it the same way. */
    @GameTest(maxTicks = 60)
    public void cableClimbsAndTurns(GameTestHelper helper) {
        floor(helper);
        for (int y = 2; y < 5; y++) helper.setBlock(new BlockPos(5, y, 1), Blocks.STONE);
        PowerBlockEntity battery = power(helper, A, ModBlocks.BATTERY.get());
        battery.setStored(10_000);
        for (int x = 2; x < 5; x++) cable(helper, new BlockPos(x, 2, 1), Direction.DOWN);
        for (int y = 3; y < 5; y++) cable(helper, new BlockPos(4, y, 1), Direction.EAST);
        cable(helper, new BlockPos(5, 5, 1), Direction.DOWN);       // on top of the wall
        AbstractMachineBlockEntity top = machine(helper, new BlockPos(5, 5, 2));
        helper.assertValueEqual(arm(helper, new BlockPos(4, 2, 1), Direction.EAST), Arm.UP, "floor cable at the wall");
        helper.assertValueEqual(arm(helper, new BlockPos(4, 3, 1), Direction.DOWN), Arm.SIDE, "wall cable to the floor");
        helper.assertValueEqual(arm(helper, new BlockPos(4, 4, 1), Direction.UP), Arm.SIDE, "wall cable around the edge");
        helper.assertValueEqual(arm(helper, new BlockPos(5, 5, 1), Direction.WEST), Arm.SIDE, "cable on top around the edge");
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(top.energyStorage().amount > 0, "no energy on top of the wall");
            helper.setBlock(new BlockPos(5, 4, 1), Blocks.AIR);
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, 4, 1));
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(5, 5, 1));
            helper.assertValueEqual(arm(helper, new BlockPos(4, 3, 1), Direction.UP), Arm.NONE, "arm into the air");
            helper.succeed();
        });
    }

    /** Nothing gets lost or appears out of nowhere: batteries and machines. */
    @GameTest(maxTicks = 80)
    public void energyIsConserved(GameTestHelper helper) {
        floor(helper);
        PowerBlockEntity full = power(helper, A, ModBlocks.BATTERY.get()), car = power(helper, A.east(), ModBlocks.CAR_BATTERY.get());
        PowerBlockEntity catcher = power(helper, A.south(), ModBlocks.LIGHTNING_CATCHER.get());
        full.setStored(1_000);
        catcher.setStored(9_999);
        AbstractMachineBlockEntity a = machine(helper, A.east(2)), b = machine(helper, A.west());
        helper.runAfterDelay(60, () -> {
            long sum = full.stored() + car.stored() + catcher.stored() + a.energyStorage().amount + b.energyStorage().amount;
            helper.assertValueEqual(sum, 10_999L, "energy of all blocks together");
            helper.assertValueEqual(catcher.stored(), 0L, "left in the source, batteries have room");
            helper.assertValueEqual(a.energyStorage().amount, b.energyStorage().amount, "both machines get the same");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 200)
    public void fuseBoxSwitchesAndBlows(GameTestHelper helper) {
        floor(helper);
        PowerBlockEntity battery = power(helper, A, ModBlocks.BATTERY.get());
        battery.setStored(200_000);
        FuseBoxBlockEntity fuse = (FuseBoxBlockEntity) power(helper, A.above(), ModBlocks.FUSE_BOX.get());
        AbstractMachineBlockEntity grinder = machine(helper, A.west());
        fuse.flip();
        helper.assertFalse(fuse.isOn(), "a new one is on");
        helper.runAfterDelay(30, () -> {
            helper.assertValueEqual(grinder.energyStorage().amount, 0L, "energy with the switch off");
            fuse.flip();
            for (int x = 2; x < 8; x++) cable(helper, new BlockPos(x, 2, 1), Direction.DOWN);
            for (int x = 2; x < 8; x++) for (int z : new int[]{0, 2}) machine(helper, new BlockPos(x, 2, z));
            for (int z = 2; z < 5; z++) cable(helper, new BlockPos(1, 2, z), Direction.DOWN);
            for (int z = 3; z < 5; z++) machine(helper, new BlockPos(0, 2, z));
        });
        // 15 machines that charge with 25 each
        helper.runAfterDelay(150, () -> {
            helper.assertTrue(fuse.isBlown() && !fuse.isOn(), "the fuse holds " + fuse.used() + " FE/t");
            helper.assertTrue(grinder.energyStorage().amount > 0, "nothing flowed before");
            fuse.flip();
            helper.assertTrue(fuse.isOn() && !fuse.isBlown(), "cannot be switched on again");
            helper.succeed();
        });
    }

    // ---------------- Hanging cable ----------------
    @GameTest(maxTicks = 80)
    public void hangingCable(GameTestHelper helper) {
        PowerBlockEntity battery = power(helper, A, ModBlocks.BATTERY.get());
        battery.setStored(50_000);
        BlockPos there = new BlockPos(6, 5, 6), third = new BlockPos(6, 2, 1);
        AbstractMachineBlockEntity grinder = machine(helper, there), last = machine(helper, third);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(3, 2, 3)));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HANGING_CABLE.get(), 5));
        helper.assertValueEqual(click(helper, player, new BlockPos(4, 1, 4)), InteractionResult.PASS, "click on nothing");
        for (BlockPos p : List.of(A, there, there, third, third, there)) click(helper, player, p);     // the last pair is there already
        helper.assertValueEqual(hanging(helper).size(), 2, "cables");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 3, "cables left");
        helper.assertFalse(player.getMainHandItem().has(ModDataComponents.CABLE_START.get()), "still holds an end");
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(grinder.energyStorage().amount > 0 && last.energyStorage().amount > 0, "no energy over the hanging cables");
            helper.setBlock(third, Blocks.AIR);
        });
        helper.runAfterDelay(50, () -> {
            helper.assertValueEqual(hanging(helper).size(), 1, "cables after one end was broken");
            helper.assertValueEqual(dropped(helper, ModItems.HANGING_CABLE.get()).size(), 1, "dropped cables");
            player.setShiftKeyDown(true);
            click(helper, player, A);
            helper.assertTrue(hanging(helper).isEmpty(), "sneaking does not take it down");
            helper.succeed();
        });
    }

    // ---------------- Sources ----------------
    @GameTest
    public void biogasEatsPlants(GameTestHelper helper) {
        FuelBlockEntity tank = (FuelBlockEntity) power(helper, A, ModBlocks.BIOGAS_TANK.get());
        for (Item item : List.of(ModItems.CANNABIS_LEAF.get(), ModItems.COCA_SEEDS.get(), Items.OAK_LEAVES, Items.WHEAT_SEEDS, Items.ROTTEN_FLESH)) {
            helper.assertTrue(tank.inventory().canPlaceItem(0, new ItemStack(item)), "does not eat " + item);
        }
        helper.assertFalse(tank.inventory().canPlaceItem(0, new ItemStack(Items.COAL)), "eats coal");
        tank.inventory().setItem(0, new ItemStack(ModItems.CANNABIS_LEAF.get()));
        for (int i = 0; i < 250; i++) tank.serverTick();
        helper.assertValueEqual(tank.stored(), (long) FuelBlockEntity.BIOGAS_RATE * FuelBlockEntity.BIOGAS_TICKS, "FE from one leaf");
        helper.succeed();
    }

    /** Full: rests with the rest of its fuel. A lava bucket leaves the bucket. */
    @GameTest
    public void generatorRests(GameTestHelper helper) {
        FuelBlockEntity generator = (FuelBlockEntity) power(helper, A, ModBlocks.GENERATOR.get());
        generator.inventory().setItem(0, new ItemStack(Items.LAVA_BUCKET));
        for (int i = 0; i < 300; i++) generator.serverTick();
        helper.assertValueEqual(generator.stored(), 6000L, "stored");
        helper.assertTrue(generator.inventory().getItem(0).is(Items.BUCKET), "no bucket: " + generator.inventory().getItem(0));
        helper.assertValueEqual(generator.burnTime(), generator.burnDuration() - 100, "fuel left");
        helper.assertFalse(helper.getBlockState(A).getValue(PowerBlock.LIT), "still runs");
        generator.setStored(4000);
        generator.serverTick();
        helper.assertTrue(helper.getBlockState(A).getValue(PowerBlock.LIT), "does not start again");
        helper.succeed();
    }

    @GameTest
    public void pedalling(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertValueEqual(BikeBlockEntity.pedal(player), BikeBlockEntity.RATE, "sober");
        player.addEffect(new MobEffectInstance(ModEffects.METH_HIGH.getDelegate(), 200));
        helper.assertValueEqual(BikeBlockEntity.pedal(player), BikeBlockEntity.HIGH_RATE, "on meth");
        player.getFoodData().setFoodLevel(6);
        helper.assertValueEqual(BikeBlockEntity.pedal(player), 0, "hungry");
        helper.succeed();
    }

    /** Clear sky as environment: it can rain in the test world, and a shower needs up to 100 ticks to pass. */
    @GameTest(skyAccess = true, maxTicks = 300, environment = "highcraft_gametest:clear_sky")
    public void sunAndWind(GameTestHelper helper) {
        helper.setBlock(A, ModBlocks.SOLAR_PANEL.get());
        BlockPos at = helper.absolutePos(A);
        helper.succeedWhen(() -> {
            int sun = WeatherBlockEntity.sun(helper.getLevel(), at), wind = WeatherBlockEntity.wind(helper.getLevel(), at);
            long time = Math.floorMod(helper.getLevel().getDefaultClockTime(), 24000L);
            helper.assertValueEqual(sun, time > 12500 && time < 23500 ? 0 : WeatherBlockEntity.SUN, "sun at " + time);
            helper.assertValueEqual(wind, WeatherBlockEntity.WIND_MIN + Math.clamp((at.getY() - helper.getLevel().getSeaLevel()) * 10 / 137, 0, 10), "wind");
        });
    }

    @GameTest(skyAccess = true, maxTicks = 100)
    public void lightningCatcher(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos at = helper.absolutePos(A);
        level.setBlockAndUpdate(at, ModBlocks.LIGHTNING_CATCHER.get().defaultBlockState().setValue(TallPowerBlock.HALF, DoubleBlockHalf.LOWER));
        level.setBlock(at.above(), ModBlocks.LIGHTNING_CATCHER.get().defaultBlockState().setValue(TallPowerBlock.HALF, DoubleBlockHalf.UPPER), 3);
        helper.assertTrue(level.getPoiManager().existsAtPosition(PoiTypeIds.LIGHTNING_ROD, at.above()), "the tip is no lightning rod");
        helper.assertFalse(level.getPoiManager().existsAtPosition(PoiTypeIds.LIGHTNING_ROD, at), "the lower half is one");
        var bolt = new LightningBolt(EntityTypes.LIGHTNING_BOLT, level);
        bolt.setVisualOnly(true);
        bolt.snapTo(Vec3.atBottomCenterOf(at.above(2)));
        level.addFreshEntity(bolt);
        LightningCatcherBlockEntity be = helper.getBlockEntity(A, LightningCatcherBlockEntity.class);
        helper.succeedWhen(() -> {
            helper.assertValueEqual(be.stored(), (long) LightningCatcherBlockEntity.STRIKE, "FE of one strike");
            helper.assertTrue(helper.getBlockState(A).getValue(PowerBlock.LIT), "does not glow");
        });
    }

    // ---------------- Items ----------------
    @GameTest(maxTicks = 40)
    public void batteryKeepsItsCharge(GameTestHelper helper) {
        PowerBlockEntity battery = power(helper, A, ModBlocks.CAR_BATTERY.get());
        battery.setStored(30_000);
        helper.getLevel().destroyBlock(helper.absolutePos(A), true);
        helper.runAfterDelay(2, () -> {
            List<ItemStack> drops = dropped(helper, ModItems.CAR_BATTERY.get());
            helper.assertValueEqual(drops.size(), 1, "dropped batteries");
            helper.assertValueEqual(drops.getFirst().get(ModDataComponents.STORED_ENERGY.get()), 30_000, "charge of the item");
            PowerBlockEntity again = power(helper, A, ModBlocks.CAR_BATTERY.get());
            again.applyComponentsFromItemStack(drops.getFirst());
            helper.assertValueEqual(again.stored(), 30_000L, "charge after placing it");
        });
        helper.runAfterDelay(20, () -> {
            helper.assertBlockProperty(A, BatteryBlock.CHARGE, 3);
            helper.succeed();
        });
    }

    /** Breaking one half takes both down and drops one item. */
    @GameTest(maxTicks = 20)
    public void tallBlocksBreakTogether(GameTestHelper helper) {
        for (int i = 0; i < 2; i++) {
            BlockPos pos = new BlockPos(2 + 3 * i, 2, 3);
            helper.setBlock(pos, ModBlocks.WIND_TURBINE.get().defaultBlockState());
            helper.getLevel().setBlock(helper.absolutePos(pos.above()), ModBlocks.WIND_TURBINE.get().defaultBlockState()
                    .setValue(TallPowerBlock.HALF, DoubleBlockHalf.UPPER), 3);
            // the lower one goes when nothing is above it, so set it again now that the upper one stands
            helper.getLevel().setBlock(helper.absolutePos(pos), ModBlocks.WIND_TURBINE.get().defaultBlockState(), 3);
            helper.assertBlockPresent(ModBlocks.WIND_TURBINE.get(), pos.above());
            helper.getLevel().destroyBlock(helper.absolutePos(i == 0 ? pos : pos.above()), true);
            helper.assertBlockPresent(Blocks.AIR, pos);
            helper.assertBlockPresent(Blocks.AIR, pos.above());
        }
        helper.runAfterDelay(2, () -> {
            helper.assertValueEqual(dropped(helper, ModItems.WIND_TURBINE.get()).stream().mapToInt(ItemStack::getCount).sum(), 2, "dropped wind turbines");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void growLampNeedsPower(GameTestHelper helper) {
        helper.setBlock(A, ModBlocks.GROW_LAMP.get());
        PowerBlockEntity battery = power(helper, A.above(), ModBlocks.CAR_BATTERY.get());
        helper.runAfterDelay(10, () -> {
            helper.assertBlockProperty(A, GrowLampBlock.LIT, false);
            battery.setStored(1000);
        });
        helper.runAfterDelay(40, () -> {
            helper.assertBlockProperty(A, GrowLampBlock.LIT, true);
            helper.succeed();
        });
    }

    // ---------------- Structures ----------------
    /** A turned cable block has its arms where the turned neighbours are. */
    @GameTest
    public void cableBlockTurns(GameTestHelper helper) {
        for (Direction face : Direction.values()) {
            for (int i = 0; i < 4; i++) {
                BlockState state = ModBlocks.POWER_CABLE.get().defaultBlockState().setValue(PowerCableBlock.FACE, face).setValue(PowerCableBlock.ARMS.get(i), Arm.UP);
                for (Rotation rotation : Rotation.values()) turned(helper, state.rotate(rotation), rotation.rotate(face), rotation.rotate(PowerCableBlock.arm(face, i)));
                for (Mirror mirror : Mirror.values()) turned(helper, state.mirror(mirror), mirror.mirror(face), mirror.mirror(PowerCableBlock.arm(face, i)));
            }
        }
        helper.succeed();
    }

    private static void turned(GameTestHelper helper, BlockState state, Direction face, Direction arm) {
        helper.assertValueEqual(state.getValue(PowerCableBlock.FACE), face, "face");
        for (int i = 0; i < 4; i++) helper.assertValueEqual(state.getValue(PowerCableBlock.ARMS.get(i)), PowerCableBlock.arm(face, i) == arm ? Arm.UP : Arm.NONE, "arm " + i + " of " + state);
    }

    @GameTest(structure = "highcraft_gametest:empty_16", maxTicks = 100)
    public void hangingCablesInLabs(GameTestHelper helper) {
        for (String type : List.of("plains", "desert", "savanna", "snowy", "taiga")) {
            for (Mirror mirror : Mirror.values()) hangingCables(helper, "village/" + type + "/drug_lab", mirror, 4, new BlockPos(12, 9, 12));
        }
        helper.succeed();
    }

    @GameTest(structure = "highcraft_gametest:empty_plantation", maxTicks = 100)
    public void hangingCablesInGreenhouses(GameTestHelper helper) {
        for (String biome : List.of("forest", "dappled_forest", "dark_forest", "snowy_taiga", "snowy_plains", "grove", "sparse_jungle", "swamp")) hangingCables(helper, "grower_house/" + biome, Mirror.NONE, 1, new BlockPos(31, 20, 31));
        helper.succeed();
    }

    /** They hang where the game would hang them (tools/gen_structures.py hang), however the building is turned. */
    private static void hangingCables(GameTestHelper helper, String building, Mirror mirror, int count, BlockPos size) {
        var level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));
        AABB area = new AABB(origin).expandTowards(size.getX(), size.getY(), size.getZ());
        var template = level.getServer().getStructureTemplateManager().get(HighCraft.id(building)).orElseThrow();
        for (Rotation rotation : Rotation.values()) {
            String name = building + " " + rotation + " " + mirror;
            BlockPos start = template.getZeroPositionWithTransform(origin, mirror, rotation);
            template.placeInWorld(level, start, start, new StructurePlaceSettings().setRotation(rotation).setMirror(mirror).setKnownShape(true), level.getRandom(), 2);
            var cables = level.getEntitiesOfClass(HangingCable.class, area);
            helper.assertValueEqual(cables.size(), count, "hanging cables in " + name);
            for (HangingCable cable : cables) {
                helper.assertTrue(PowerGrid.isPlug(level, cable.from()) && PowerGrid.isPlug(level, cable.to()), "no plug in " + name + " at " + cable.from() + " or " + cable.to());
                Vec3 a = HangingCable.anchor(level, cable.from()), b = HangingCable.anchor(level, cable.to());
                helper.assertTrue(a.distanceTo(cable.position()) < 0.01 && b.distanceTo(cable.position().add(new Vec3(cable.end()))) < 0.01,
                        name + ": hangs from " + cable.position() + " by " + cable.end() + ", should be " + a + " to " + b);
                cable.discard();
            }
            level.getEntitiesOfClass(Villager.class, area).forEach(Villager::discard);
        }
    }

    /** The lamp in a greenhouse lives on the battery, and the panels charge it. */
    @GameTest(structure = "highcraft_gametest:empty_plantation", maxTicks = 300)
    public void greenhouseLampHasPower(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));
        level.getServer().getStructureTemplateManager().get(HighCraft.id("grower_house/forest")).orElseThrow()
                .placeInWorld(level, origin, origin, new StructurePlaceSettings().setKnownShape(true), level.getRandom(), 2);
        helper.runAfterDelay(260, () -> {        // the lamp alone lasts for 200 ticks
            BlockPos lamp = BlockPos.betweenClosedStream(origin, origin.offset(31, 9, 31)).filter(p -> level.getBlockState(p).is(ModBlocks.GROW_LAMP.get())).findFirst().orElseThrow().immutable();
            level.getEntitiesOfClass(Villager.class, new AABB(origin).expandTowards(31, 20, 31)).forEach(Villager::discard);
            helper.assertTrue(level.getBlockState(lamp).getValue(GrowLampBlock.LIT), "the lamp is dark");
            helper.assertValueEqual(PowerGrid.of(level).cablesAt(lamp).size(), 1, "cables at the lamp");
            helper.succeed();
        });
    }

    /** The machines of a village lab have power without anybody doing anything. */
    @GameTest(structure = "highcraft_gametest:empty_16", maxTicks = 100)
    public void labHasPower(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));
        level.getServer().getStructureTemplateManager().get(HighCraft.id("village/plains/drug_lab")).orElseThrow()
                .placeInWorld(level, origin, origin, new StructurePlaceSettings().setKnownShape(true), level.getRandom(), 2);
        helper.runAfterDelay(60, () -> {
            int machines = 0;
            for (BlockPos p : BlockPos.betweenClosed(origin, origin.offset(11, 9, 11))) {
                if (!(level.getBlockState(p).getBlock() instanceof MachineBlock) || !(level.getBlockEntity(p) instanceof AbstractMachineBlockEntity be)) continue;
                machines++;
                helper.assertTrue(be.energyStorage().amount > 0, "no power for " + be.machine() + " at " + p.subtract(origin));
            }
            helper.assertValueEqual(machines, 4, "machines");
            helper.succeed();
        });
    }
}
