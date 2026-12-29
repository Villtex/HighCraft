package de.highcraft.gametest;

import de.highcraft.block.GrowTentBlock;
import de.highcraft.block.MachineBlock;
import de.highcraft.block.MachineType;
import de.highcraft.block.entity.AbstractMachineBlockEntity;
import de.highcraft.block.entity.DryingRackBlockEntity;
import de.highcraft.block.entity.GrowTentBlockEntity;
import de.highcraft.drug.Quality;
import de.highcraft.menu.MachineMenu;
import de.highcraft.recipe.MachineRecipe;
import de.highcraft.villager.QualityOffers;
import de.highcraft.registry.ModBlocks;
import de.highcraft.registry.ModEffects;
import de.highcraft.registry.ModItems;
import de.highcraft.registry.ModMenus;
import de.highcraft.registry.ModRecipes;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import team.reborn.energy.api.EnergyStorage;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Machines, storages, menus and recipes. Expected values come from the 1.21.1 sources and its DevTest. */
public class MachineTests {
    private static final BlockPos POS = new BlockPos(3, 2, 3);
    private static final int ENERGY = 20; // machineEnergyPerTick

    // ---------------- Helpers ----------------

    private static AbstractMachineBlockEntity machine(GameTestHelper helper, MachineType type) {
        helper.setBlock(POS, ModMenus.blockFor(type));
        return helper.getBlockEntity(POS, AbstractMachineBlockEntity.class);
    }

    private static CompoundTag save(GameTestHelper helper, BlockEntity be) { return be.saveCustomOnly(helper.getLevel().registryAccess()); }

    private static int progress(GameTestHelper helper, BlockEntity be) { return save(helper, be).getIntOr("Progress", -1); }

    private static void tick(AbstractMachineBlockEntity be, int times) {
        for (int i = 0; i < times; i++) be.serverTick();
    }

    private static boolean lit(GameTestHelper helper) { return helper.getBlockState(POS).getValue(MachineBlock.LIT); }

    private static ItemStack stack(Item item, int count, int quality) { return Quality.set(new ItemStack(item, count), quality); }

    private static void slot(GameTestHelper helper, Container inventory, int slot, Item item, int count) {
        ItemStack stack = inventory.getItem(slot);
        helper.assertTrue(count == 0 ? stack.isEmpty() : stack.is(item) && stack.getCount() == count, "slot " + slot + " holds " + stack + ", expected " + count + " " + item);
    }

    static long insert(GameTestHelper helper, BlockPos pos, Direction side, ItemStack stack) {
        var storage = ItemStorage.SIDED.find(helper.getLevel(), helper.absolutePos(pos), side);
        helper.assertTrue(storage != null, "no item storage at " + pos + " " + side);
        try (Transaction tx = Transaction.openOuter()) {
            long n = storage.insert(ItemVariant.of(stack), stack.getCount(), tx);
            tx.commit();
            return n;
        }
    }

    private static long extract(GameTestHelper helper, BlockPos pos, Direction side, ItemStack stack) {
        try (Transaction tx = Transaction.openOuter()) {
            long n = ItemStorage.SIDED.find(helper.getLevel(), helper.absolutePos(pos), side).extract(ItemVariant.of(stack), stack.getCount(), tx);
            tx.commit();
            return n;
        }
    }

    private static int lying(GameTestHelper helper, Item item) {
        return helper.getEntities(EntityTypes.ITEM, POS, 4).stream().map(ItemEntity::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    // ---------------- Recipes ----------------

    @GameTest
    public void allRecipesAreLoaded(GameTestHelper helper) {
        var recipes = helper.getLevel().recipeAccess();
        Map<RecipeType<MachineRecipe>, Integer> expected = new HashMap<>(Map.of(ModRecipes.CRYSTALLIZING.get(), 2, ModRecipes.DRYING.get(), 5, ModRecipes.EXTRACTING.get(), 6,
                ModRecipes.GRINDING.get(), 9, ModRecipes.LAB.get(), 5, ModRecipes.PILL_PRESSING.get(), 4, ModRecipes.PRESSING.get(), 3, ModRecipes.REACTING.get(), 2,
                ModRecipes.ROSIN_PRESSING.get(), 2));
        expected.putAll(Map.of(ModRecipes.BREWING.get(), 3, ModRecipes.FERMENTING.get(), 5, ModRecipes.DISTILLING.get(), 3, ModRecipes.AGING.get(), 2));
        expected.forEach((type, n) -> helper.assertValueEqual(recipes.getAllOfType(type).size(), n, "recipes of " + type));
        helper.assertValueEqual(recipes.getAllOfType(ModRecipes.GROWING.get()).size(), 7, "growing recipes");
        long shapeless = recipes.getRecipes().stream().filter(r -> r.value().getSerializer() == ModRecipes.QUALITY_SHAPELESS.get()).count();
        helper.assertValueEqual(shapeless, 14L, "recipes that carry the quality over");
        helper.succeed();
    }

    /** Every recipe of every machine: time, energy, amounts and quality. */
    @GameTest
    public void everyRecipeWorks(GameTestHelper helper) {
        helper.setBlock(POS.north(2), ModBlocks.EXHAUST_FAN.get());
        for (MachineType type : MachineType.values()) {
            if (type == MachineType.GROW_TENT || type.isPassive()) continue; // BreweryTests
            for (RecipeHolder<MachineRecipe> holder : helper.getLevel().recipeAccess().getAllOfType(type.kind.type())) {
                MachineRecipe recipe = holder.value();
                String name = holder.id().identifier().toString();
                helper.setBlock(POS, Blocks.AIR);
                AbstractMachineBlockEntity be = machine(helper, type);
                var ingredients = recipe.sizedIngredients();
                for (int i = 0; i < ingredients.size(); i++) {
                    // from the last slot on: the order must not matter
                    Item item = ingredients.get(i).ingredient().items().findFirst().orElseThrow().value();
                    be.inventory().setItem(ingredients.size() - 1 - i, stack(item, ingredients.get(i).count() + 1, 3));
                }
                be.energyStorage().setStored(20000);
                int half = recipe.processingTime() / 2;      // some need more than one full storage
                tick(be, half);
                helper.assertValueEqual(be.energyStorage().getAmount(), 20000L - half * ENERGY, name + ": energy after half of the time");
                be.energyStorage().setStored(20000);
                tick(be, recipe.processingTime() - half - 1);
                slot(helper, be.inventory(), type.firstOutputSlot(), Items.AIR, 0);
                helper.assertTrue(lit(helper), name + ": the machine is not lit");
                tick(be, 1);
                ItemStack out = be.inventory().getItem(type.firstOutputSlot());
                slot(helper, be.inventory(), type.firstOutputSlot(), recipe.result().item().value(), recipe.result().count());
                int q = Quality.get(out);
                // reactor: ventilated +1, and another one in a quarter of the cases
                helper.assertTrue(type == MachineType.REACTOR ? q == 4 || q == 5 : q == 3, name + ": quality " + q);
                for (int i = 0; i < ingredients.size(); i++) { // there is only one water bucket, the empty one goes to the outputs
                    boolean bucket = ingredients.get(ingredients.size() - 1 - i).ingredient().test(new ItemStack(Items.WATER_BUCKET));
                    helper.assertValueEqual(be.inventory().getItem(i).getCount(), bucket ? 0 : 1, name + ": left in slot " + i);
                    if (bucket) slot(helper, be.inventory(), type.firstOutputSlot() + 1, Items.BUCKET, 1);
                }
                helper.assertValueEqual(be.energyStorage().getAmount(), 20000L - (recipe.processingTime() - half) * ENERGY, name + ": energy left");
            }
        }
        helper.succeed();
    }

    /** Only in the Fabric version. The paper has no stars and does not count, the press drops itself. */
    @GameTest
    public void rosinPress(GameTestHelper helper) {
        AbstractMachineBlockEntity be = machine(helper, MachineType.ROSIN_PRESS);
        be.energyStorage().setStored(20000);
        be.inventory().setItem(0, stack(ModItems.DRIED_CANNABIS_BUD.get(), 6, 5));
        tick(be, 20);
        helper.assertValueEqual(progress(helper, be), 0, "progress without paper");
        be.inventory().setItem(1, new ItemStack(ModItems.ROLLING_PAPER.get()));
        tick(be, 480);
        ItemStack out = be.inventory().getItem(be.machine().firstOutputSlot());
        helper.assertTrue(out.is(ModItems.ROSIN.get()) && Quality.get(out) == 5, "made " + out + " with quality " + Quality.get(out));
        helper.assertTrue(out.is(QualityOffers.QUALITY_GOODS), "no premium prices for rosin");
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        helper.assertTrue(pickaxe.isCorrectToolForDrops(helper.getBlockState(POS)), "a pickaxe is the wrong tool");
        var drops = Block.getDrops(helper.getBlockState(POS), helper.getLevel(), helper.absolutePos(POS), be, null, pickaxe);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().is(ModItems.ROSIN_PRESS.get()), "drops " + drops);
        helper.succeed();
    }

    /** Joints and the like take the average quality of their ingredients. */
    @GameTest
    public void craftingKeepsQuality(GameTestHelper helper) {
        List<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);
        items.set(0, new ItemStack(ModItems.ROLLING_PAPER.get()));
        items.set(4, stack(ModItems.GROUND_CANNABIS.get(), 1, 5));
        items.set(7, stack(ModItems.GROUND_CANNABIS.get(), 1, 4));
        items.set(8, stack(ModItems.GROUND_CANNABIS.get(), 1, 2));
        CraftingInput input = CraftingInput.of(3, 3, items);
        ItemStack out = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElseThrow().value().assemble(input);
        helper.assertTrue(out.is(ModItems.JOINT.get()), "crafted " + out);
        helper.assertValueEqual(Quality.get(out), 4, "quality of the joint"); // 3.67 rounded
        helper.succeed();
    }

    /** Only in the Fabric version: the joint with rosin is another recipe than the one without. */
    @GameTest
    public void rosinJoint(GameTestHelper helper) {
        List<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);
        items.set(0, new ItemStack(ModItems.ROLLING_PAPER.get()));
        items.set(1, stack(ModItems.GROUND_CANNABIS.get(), 1, 5));
        items.set(2, stack(ModItems.GROUND_CANNABIS.get(), 1, 5));
        items.set(4, stack(ModItems.GROUND_CANNABIS.get(), 1, 5));
        items.set(3, stack(ModItems.ROSIN.get(), 1, 5));
        CraftingInput input = CraftingInput.of(3, 3, items);
        ItemStack out = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElseThrow().value().assemble(input);
        helper.assertTrue(out.is(ModItems.ROSIN_JOINT.get()) && Quality.get(out) == 5, "crafted " + out);
        helper.succeed();
    }

    // ---------------- Fuel, energy, conditions ----------------

    @GameTest
    public void fuel(GameTestHelper helper) {
        AbstractMachineBlockEntity be = machine(helper, MachineType.GRINDER);
        Container inv = be.inventory();
        inv.setItem(0, new ItemStack(Items.BONE, 64));
        tick(be, 100);
        helper.assertValueEqual(progress(helper, be), 0, "progress without fuel");
        helper.assertTrue(!lit(helper), "lit without fuel");
        inv.setItem(1, new ItemStack(Items.COAL, 2));
        tick(be, 80);
        slot(helper, inv, 2, Items.BONE_MEAL, 5);
        slot(helper, inv, 1, Items.COAL, 1);
        helper.assertValueEqual(save(helper, be).getIntOr("BurnTime", 0), 1600 - 80, "burn time left of a coal");
        tick(be, 1520);
        slot(helper, inv, 2, Items.BONE_MEAL, 60);
        slot(helper, inv, 1, Items.COAL, 1); // full: no new fuel is lit
        inv.setItem(2, ItemStack.EMPTY);
        tick(be, 1);
        slot(helper, inv, 1, Items.COAL, 0);

        helper.setBlock(POS, Blocks.AIR);
        be = machine(helper, MachineType.GRINDER);
        be.inventory().setItem(0, new ItemStack(Items.BONE, 64));
        be.inventory().setItem(1, new ItemStack(Items.LAVA_BUCKET));
        tick(be, 1);
        slot(helper, be.inventory(), 1, Items.BUCKET, 1);
        helper.assertValueEqual(save(helper, be).getIntOr("BurnTime", 0), 19999, "burn time left of lava");
        // energy goes first
        be.energyStorage().setStored(100);
        tick(be, 1);
        helper.assertValueEqual(be.energyStorage().getAmount(), 80L, "energy left");
        helper.succeed();
    }

    /** Stops when the output is full and goes on when there is room. Progress does not carry over to another recipe. */
    @GameTest
    public void outputAndProgress(GameTestHelper helper) {
        AbstractMachineBlockEntity be = machine(helper, MachineType.GRINDER);
        Container inv = be.inventory();
        be.energyStorage().setStored(20000);
        inv.setItem(0, new ItemStack(Items.BONE, 10));
        inv.setItem(2, new ItemStack(Items.BONE_MEAL, 60));
        tick(be, 100);
        slot(helper, inv, 2, Items.BONE_MEAL, 60);
        slot(helper, inv, 0, Items.BONE, 10);
        inv.setItem(2, new ItemStack(Items.BONE_MEAL, 59));
        tick(be, 80);
        slot(helper, inv, 2, Items.BONE_MEAL, 64);
        slot(helper, inv, 0, Items.BONE, 9);

        inv.setItem(2, ItemStack.EMPTY);
        tick(be, 50);
        helper.assertValueEqual(progress(helper, be), 50, "progress");
        inv.setItem(0, new ItemStack(ModItems.DRIED_TOBACCO.get(), 4));
        tick(be, 1);
        helper.assertValueEqual(progress(helper, be), 1, "progress after changing the ingredient");
        // same ingredient, other amount: goes on
        inv.setItem(0, new ItemStack(ModItems.DRIED_TOBACCO.get(), 3));
        tick(be, 1);
        helper.assertValueEqual(progress(helper, be), 2, "progress after changing the amount");
        helper.succeed();
    }

    /** Without a fan or fume hood: lower quality, fumes, and accidents that ruin the batch. */
    @GameTest(maxTicks = 100)
    public void unventilatedReactor(GameTestHelper helper) {
        AbstractMachineBlockEntity be = machine(helper, MachineType.REACTOR);
        Container inv = be.inventory();
        LivingEntity pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, POS.offset(2, 0, 2));
        inv.setItem(0, new ItemStack(ModItems.PRECURSOR.get(), 64));
        inv.setItem(1, new ItemStack(ModItems.CATALYST.get(), 64));
        inv.setItem(2, new ItemStack(ModItems.SOLVENT.get(), 64));
        be.energyStorage().setStored(20000);
        helper.succeedWhen(() -> { // the fumes come every 40 ticks of the world
            helper.assertTrue(pig.hasEffect(ModEffects.TOXIC_FUMES.getDelegate()), "no fumes");
            helper.assertTrue(progress(helper, be) > 0, "the reactor does not run");
            int batches = 0, ruined = 0;
            while (batches < 600) {
                inv.setItem(0, new ItemStack(ModItems.PRECURSOR.get(), 64));
                inv.setItem(1, new ItemStack(ModItems.CATALYST.get(), 64));
                inv.setItem(2, new ItemStack(ModItems.SOLVENT.get(), 64));
                inv.setItem(4, ItemStack.EMPTY);
                be.energyStorage().setStored(20000);
                int before = inv.getItem(1).getCount();
                for (int i = 0; i < 800 && inv.getItem(1).getCount() == before; i++) be.serverTick();
                batches++;
                ItemStack out = inv.getItem(4);
                if (out.isEmpty()) ruined++;
                else helper.assertTrue(Quality.get(out) == 1 || Quality.get(out) == 2, "quality " + Quality.get(out)); // 2 without a quality, -1, sometimes +1
            }
            helper.assertTrue(ruined > 15 && ruined < 100, ruined + " of 600 batches ruined, expected 8 %");
        });
    }

    @GameTest(maxTicks = 60)
    public void crystallizerCooling(GameTestHelper helper) {
        AbstractMachineBlockEntity be = machine(helper, MachineType.CRYSTALLIZER);
        Container inv = be.inventory();
        inv.setItem(0, stack(ModItems.METH_BATCH.get(), 4, 2));
        tick(be, 100);
        helper.assertValueEqual(progress(helper, be), 0, "progress in the warm");
        helper.assertTrue(!inv.canPlaceItem(1, new ItemStack(Items.COAL)) && inv.canPlaceItem(1, new ItemStack(Items.ICE)), "the wrong things fit into the coolant slot");

        // coolant: full speed and one more star
        inv.setItem(1, new ItemStack(Items.ICE, 2));
        tick(be, 1200);
        slot(helper, inv, 2, ModItems.CRYSTAL_METH.get(), 4);
        helper.assertValueEqual(Quality.get(inv.getItem(2)), 3, "quality with coolant");
        slot(helper, inv, 1, Items.ICE, 0);
        helper.assertValueEqual(save(helper, be).getIntOr("BurnTime", 0), 400, "cooling left of two blocks of ice");

        // packed ice next to it: the same for free
        helper.setBlock(POS, Blocks.AIR);
        helper.setBlock(POS.north(), Blocks.PACKED_ICE);
        AbstractMachineBlockEntity deep = machine(helper, MachineType.CRYSTALLIZER);
        deep.inventory().setItem(0, stack(ModItems.METH_BATCH.get(), 4, 2));
        tick(deep, 1200);
        slot(helper, deep.inventory(), 2, ModItems.CRYSTAL_METH.get(), 4);
        helper.assertValueEqual(Quality.get(deep.inventory().getItem(2)), 3, "quality in deep cold");

        // plain ice: half speed, but always lit
        helper.setBlock(POS, Blocks.AIR);
        helper.setBlock(POS.north(), Blocks.ICE);
        AbstractMachineBlockEntity cold = machine(helper, MachineType.CRYSTALLIZER);
        cold.inventory().setItem(0, stack(ModItems.METH_BATCH.get(), 4, 2));
        long start = helper.getTick();
        helper.runAfterDelay(40, () -> {
            int p = progress(helper, cold);
            helper.assertTrue(p >= 19 && p <= 21, "progress in plain cold after " + (helper.getTick() - start) + " ticks: " + p);
            helper.assertTrue(lit(helper), "not lit in plain cold");
            helper.succeed();
        });
    }

    // ---------------- Hoppers, pipes, cables ----------------

    /** A hopper on top feeds, one below takes only the product. More of one ingredient does not block the other slots. */
    @GameTest(maxTicks = 700)
    public void hoppers(GameTestHelper helper) {
        AbstractMachineBlockEntity be = machine(helper, MachineType.LAB);
        be.energyStorage().setStored(20000);
        helper.setBlock(POS.above(), Blocks.HOPPER);
        helper.setBlock(POS.below(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        HopperBlockEntity in = helper.getBlockEntity(POS.above(), HopperBlockEntity.class), out = helper.getBlockEntity(POS.below(), HopperBlockEntity.class);
        in.setItem(0, new ItemStack(Items.GUNPOWDER, 2));
        in.setItem(1, new ItemStack(ModItems.REAGENT.get(), 2));
        in.setItem(2, new ItemStack(Items.SUGAR, 12));
        helper.succeedWhen(() -> {
            helper.assertTrue(in.getItem(0).isEmpty() && in.getItem(1).isEmpty(), "not everything fed yet");
            int precursor = 0;
            for (int i = 0; i < out.getContainerSize(); i++) {
                ItemStack stack = out.getItem(i);
                if (stack.is(ModItems.PRECURSOR.get())) precursor += stack.getCount();
                else if (!stack.isEmpty()) helper.fail("the lower hopper took " + stack);
            }
            helper.assertValueEqual(precursor, 2, "precursor in the lower hopper");
        });
    }

    /** The same rules on every side, and what a cancelled transaction does. */
    @GameTest
    public void automationRules(GameTestHelper helper) {
        AbstractMachineBlockEntity be = machine(helper, MachineType.REACTOR);
        Container inv = be.inventory();
        for (Direction side : Direction.values()) {
            inv.clearContent();
            helper.assertValueEqual(insert(helper, POS, side, new ItemStack(ModItems.PRECURSOR.get(), 64)), 64L, "precursor from " + side);
            helper.assertValueEqual(insert(helper, POS, side, new ItemStack(ModItems.PRECURSOR.get(), 64)), 0L, "a second stack of precursor from " + side);
            helper.assertValueEqual(insert(helper, POS, side, new ItemStack(ModItems.AROMATIC_OIL.get(), 4)), 0L, "ingredient of another recipe from " + side);
            helper.assertValueEqual(insert(helper, POS, side, new ItemStack(ModItems.CATALYST.get(), 5)), 5L, "catalyst from " + side);
            helper.assertValueEqual(insert(helper, POS, side, new ItemStack(ModItems.SOLVENT.get(), 4)), 4L, "solvent from " + side);
            helper.assertValueEqual(insert(helper, POS, side, new ItemStack(Items.DIRT, 4)), 0L, "dirt from " + side);
            helper.assertValueEqual(insert(helper, POS, side, new ItemStack(Items.COAL, 4)), 4L, "coal from " + side);
            slot(helper, inv, 3, Items.COAL, 4);
            helper.assertValueEqual(extract(helper, POS, side, new ItemStack(ModItems.CATALYST.get(), 5)), 0L, "catalyst taken out from " + side);
            helper.assertValueEqual(extract(helper, POS, side, new ItemStack(Items.COAL, 4)), 0L, "fuel taken out from " + side);
            inv.setItem(4, new ItemStack(ModItems.METH_BATCH.get(), 3));
            helper.assertValueEqual(extract(helper, POS, side, new ItemStack(ModItems.METH_BATCH.get(), 3)), 3L, "product from " + side);
            helper.assertValueEqual(insert(helper, POS, side, new ItemStack(ModItems.METH_BATCH.get(), 3)), 0L, "product put into the output from " + side);
        }
        inv.clearContent();
        try (Transaction tx = Transaction.openOuter()) {
            be.itemStorage().insert(ItemVariant.of(ModItems.PRECURSOR.get()), 10, tx);
            be.energyStorage().insert(100, tx);
        }
        helper.assertTrue(inv.isEmpty() && be.energyStorage().getAmount() == 0, "a cancelled transaction left something behind");

        EnergyStorage energy = EnergyStorage.SIDED.find(helper.getLevel(), helper.absolutePos(POS), Direction.NORTH);
        try (Transaction tx = Transaction.openOuter()) {
            helper.assertValueEqual(energy.insert(5000, tx), 400L, "energy accepted at once");
            helper.assertValueEqual(energy.extract(100, tx), 0L, "energy taken out");
            for (int i = 0; i < 100; i++) energy.insert(400, tx);
            tx.commit();
        }
        helper.assertValueEqual(energy.getAmount(), 20000L, "full storage");
        helper.succeed();
    }

    /** What a pipe puts in must be noticed by the machine (it caches its recipe). */
    @GameTest
    public void pipesStartTheMachine(GameTestHelper helper) {
        AbstractMachineBlockEntity be = machine(helper, MachineType.PRESS);
        be.energyStorage().setStored(20000);
        insert(helper, POS, Direction.UP, new ItemStack(ModItems.CANNABIS_RESIN.get(), 2));
        tick(be, 20);
        helper.assertValueEqual(progress(helper, be), 0, "progress with 2 resin of 3");
        insert(helper, POS, Direction.UP, new ItemStack(ModItems.CANNABIS_RESIN.get(), 1));
        tick(be, 20);
        helper.assertValueEqual(progress(helper, be), 20, "progress with 3 resin");
        helper.succeed();
    }

    // ---------------- Menu ----------------

    @GameTest
    public void menu(GameTestHelper helper) {
        AbstractMachineBlockEntity be = machine(helper, MachineType.PRESS);
        be.energyStorage().setStored(10000);
        be.inventory().setItem(0, new ItemStack(ModItems.CANNABIS_RESIN.get(), 1));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(Vec3.atCenterOf(POS.west())));
        player.getInventory().setItem(0, new ItemStack(ModItems.CANNABIS_RESIN.get(), 5));
        player.getInventory().setItem(1, new ItemStack(Items.COAL, 5));
        player.getInventory().setItem(2, new ItemStack(Items.DIRT, 5));
        MachineMenu menu = (MachineMenu) be.createMenu(1, player.getInventory(), player);
        helper.assertTrue(menu.stillValid(player), "the menu closes at once");
        helper.assertValueEqual(menu.slots.size(), 3 + 36, "slots");
        helper.assertTrue(!menu.slots.get(0).mayPlace(new ItemStack(Items.DIRT)) && !menu.slots.get(1).mayPlace(new ItemStack(Items.DIRT))
                && !menu.slots.get(2).mayPlace(new ItemStack(ModItems.HASHISH.get())), "a slot takes what does not belong there");
        int hotbar = menu.machineSlotCount() + 27;
        tick(be, 5);
        helper.assertValueEqual(progress(helper, be), 0, "progress with 1 resin");
        for (int i = 0; i < 3; i++) menu.quickMoveStack(player, hotbar + i);
        slot(helper, be.inventory(), 0, ModItems.CANNABIS_RESIN.get(), 6);
        slot(helper, be.inventory(), 1, Items.COAL, 5);
        helper.assertTrue(player.getInventory().getItem(9).is(Items.DIRT), "the dirt did not go into the inventory");
        tick(be, 50); // the merge into the stack that was there already must be noticed
        helper.assertValueEqual(menu.data(MachineType.DATA_PROGRESS), 50, "progress in the menu");
        helper.assertValueEqual(menu.data(MachineType.DATA_MAX_PROGRESS), 400, "length in the menu");
        helper.assertValueEqual(menu.data(MachineType.DATA_ENERGY), 10000 - 50 * ENERGY, "energy in the menu");
        tick(be, 350);
        menu.quickMoveStack(player, 2);
        helper.assertTrue(player.getInventory().contains(new ItemStack(ModItems.HASHISH.get())), "the product did not go into the inventory");
        helper.setBlock(POS, Blocks.AIR);
        helper.assertTrue(!menu.stillValid(player), "the menu stays open without the machine");
        helper.succeed();
    }

    // ---------------- Saving, breaking, comparator ----------------

    @GameTest
    public void contentsSurviveAndDrop(GameTestHelper helper) {
        var level = helper.getLevel();
        for (MachineType type : MachineType.values()) {
            helper.setBlock(POS, Blocks.AIR);
            AbstractMachineBlockEntity be = machine(helper, type);
            for (int i = 0; i < type.slotCount(); i++) be.inventory().setItem(i, new ItemStack(Items.STICK, i + 1));
            be.energyStorage().setStored(1234);
            CompoundTag tag = be.saveWithFullMetadata(level.registryAccess());
            tag.putInt("Progress", 7);
            BlockEntity copy = BlockEntity.loadStatic(be.getBlockPos(), be.getBlockState(), tag, level.registryAccess());
            helper.assertTrue(copy instanceof AbstractMachineBlockEntity, type + " cannot be loaded");
            Container items = ((AbstractMachineBlockEntity) copy).inventory();
            for (int i = 0; i < type.slotCount(); i++) slot(helper, items, i, Items.STICK, i + 1);
            helper.assertValueEqual(((AbstractMachineBlockEntity) copy).energyStorage().getAmount(), 1234L, "energy of " + type);
            helper.assertValueEqual(progress(helper, copy), 7, "progress of " + type);
            helper.assertTrue(level.getBlockState(be.getBlockPos()).getAnalogOutputSignal(level, be.getBlockPos(), Direction.NORTH) == 1, "comparator of " + type);

            int slots = type.slotCount(), before = lying(helper, Items.STICK);
            level.destroyBlock(helper.absolutePos(POS), true);
            helper.assertValueEqual(lying(helper, Items.STICK) - before, slots * (slots + 1) / 2, "sticks dropped by " + type);
            helper.assertTrue(lying(helper, ModMenus.blockFor(type).asItem()) == 1, type + " did not drop itself once");
        }
        helper.succeed();
    }

    // ---------------- Grow tent ----------------

    private static GrowTentBlockEntity tent(GameTestHelper helper) {
        BlockState lower = ModBlocks.GROW_TENT.get().defaultBlockState();
        helper.setBlock(POS, lower);
        ModBlocks.GROW_TENT.get().setPlacedBy(helper.getLevel(), helper.absolutePos(POS), lower, null, ItemStack.EMPTY);
        return helper.getBlockEntity(POS, GrowTentBlockEntity.class);
    }

    private static long fill(GameTestHelper helper, BlockPos pos, FluidVariant fluid, long mb) {
        try (Transaction tx = Transaction.openOuter()) {
            long n = FluidStorage.SIDED.find(helper.getLevel(), helper.absolutePos(pos), Direction.UP).insert(fluid, mb * FluidConstants.BUCKET / 1000, tx);
            tx.commit();
            return n * 1000 / FluidConstants.BUCKET;
        }
    }

    @GameTest
    public void tentStoragesOnBothHalves(GameTestHelper helper) {
        GrowTentBlockEntity be = tent(helper);
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(POS.above())) == null, "the upper half has a block entity");
        for (BlockPos half : new BlockPos[] {POS, POS.above()}) {
            int before = be.water();
            helper.assertValueEqual(fill(helper, half, FluidVariant.of(Fluids.LAVA), 500), 0L, "lava");
            helper.assertValueEqual(fill(helper, half, FluidVariant.of(Fluids.WATER), 250), 250L, "water");
            helper.assertValueEqual(be.water(), before + 250, "water in the tent");
            helper.assertValueEqual(insert(helper, half, Direction.UP, new ItemStack(ModItems.CANNABIS_SEEDS.get(), 2)), 2L, "seeds");
            var energy = EnergyStorage.SIDED.find(helper.getLevel(), helper.absolutePos(half), Direction.UP);
            try (Transaction tx = Transaction.openOuter()) {
                helper.assertValueEqual(energy.insert(400, tx), 400L, "energy");
                tx.commit();
            }
        }
        helper.assertValueEqual(fill(helper, POS.above(), FluidVariant.of(Fluids.WATER), 9000), 3500L, "water until full");
        try (Transaction tx = Transaction.openOuter()) {
            helper.assertValueEqual(be.waterStorage().extract(FluidVariant.of(Fluids.WATER), 81000, tx), 0L, "water taken out");
        }
        slot(helper, be.inventory(), 0, ModItems.CANNABIS_SEEDS.get(), 4);
        helper.assertValueEqual(be.energyStorage().getAmount(), 800L, "energy in the tent");
        helper.assertValueEqual(save(helper, be).getIntOr("Water", 0), 4000, "saved water");
        // the bucket comes back, but only the empty one can be taken out
        be.inventory().setItem(2, new ItemStack(Items.WATER_BUCKET));
        helper.assertValueEqual(extract(helper, POS, Direction.DOWN, new ItemStack(Items.WATER_BUCKET)), 0L, "full bucket taken out");
        be.inventory().setItem(2, new ItemStack(Items.BUCKET));
        helper.assertValueEqual(extract(helper, POS, Direction.DOWN, new ItemStack(Items.BUCKET)), 1L, "empty bucket taken out");
        helper.succeed();
    }

    @GameTest
    public void tentGrows(GameTestHelper helper) {
        GrowTentBlockEntity be = tent(helper);
        Container inv = be.inventory();
        inv.setItem(0, new ItemStack(ModItems.TOBACCO_SEEDS.get(), 3));
        inv.setItem(1, new ItemStack(ModItems.FERTILIZER.get(), 1));
        inv.setItem(2, new ItemStack(Items.WATER_BUCKET));
        var recipe = helper.getLevel().recipeAccess().getAllOfType(ModRecipes.GROWING.get()).stream()
                .filter(r -> r.value().seed().test(new ItemStack(ModItems.TOBACCO_SEEDS.get()))).findFirst().orElseThrow().value();
        be.energyStorage().setStored(15 * 10);
        tick(be, 10);
        slot(helper, inv, 2, Items.BUCKET, 1);
        slot(helper, inv, 1, ModItems.FERTILIZER.get(), 0);
        helper.assertValueEqual(be.water(), 1000, "water");
        helper.assertValueEqual(be.energyStorage().getAmount(), 0L, "energy after 10 ticks");
        helper.assertValueEqual(progress(helper, be), 30, "progress with fertilizer"); // 3 half ticks per tick
        helper.assertTrue(lit(helper) && helper.getBlockState(POS.above()).getValue(MachineBlock.LIT), "the lamp is not lit in both halves");
        helper.assertTrue(be.displayBlock() == ModBlocks.TOBACCO_CROP.get(), "shows " + be.displayBlock());

        int left = (recipe.growthTime() * 2 - 30 + 2) / 3;
        for (int i = 0; i < left - 1; i++) {
            be.energyStorage().setStored(15);
            be.serverTick();
        }
        slot(helper, inv, 3, Items.AIR, 0);
        be.energyStorage().setStored(15);
        be.serverTick();
        slot(helper, inv, 3, ModItems.TOBACCO_LEAF.get(), 2);
        int q = Quality.get(inv.getItem(3)); // 1, fertilizer, lamp, too little water, sometimes one more
        helper.assertTrue(q == 3 || q == 4, "quality " + q);
        slot(helper, inv, 0, ModItems.TOBACCO_SEEDS.get(), 2);
        helper.assertTrue(inv.getItem(4).is(ModItems.TOBACCO_SEEDS.get()) && !Quality.has(inv.getItem(4)), "second output: " + inv.getItem(4));
        helper.assertValueEqual(be.water(), 1000 - recipe.water(), "water after the harvest");

        // other seeds start from zero
        be.energyStorage().setStored(20000);
        tick(be, 100);
        helper.assertValueEqual(progress(helper, be), 200, "progress without fertilizer");
        inv.setItem(0, new ItemStack(ModItems.MUSHROOM_SPORES.get(), 4));
        tick(be, 1);
        helper.assertValueEqual(progress(helper, be), 2, "progress after changing the seeds");
        helper.succeed();
    }

    /** Either half takes the whole tent down; one item, all contents. */
    @GameTest
    public void tentBreaks(GameTestHelper helper) {
        var level = helper.getLevel();
        Block block = ModBlocks.GROW_TENT.get();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (BlockPos half : new BlockPos[] {POS, POS.above()}) {
            tent(helper).inventory().setItem(0, new ItemStack(ModItems.CANNABIS_SEEDS.get(), 7));
            BlockPos pos = helper.absolutePos(half);
            block.playerWillDestroy(level, pos, level.getBlockState(pos), player);
            level.destroyBlock(pos, half.equals(POS), player);
            helper.assertBlockPresent(Blocks.AIR, POS);
            helper.assertBlockPresent(Blocks.AIR, POS.above());
        }
        helper.assertValueEqual(lying(helper, ModItems.GROW_TENT.get()), 2, "tents dropped");
        helper.assertValueEqual(lying(helper, ModItems.CANNABIS_SEEDS.get()), 14, "seeds dropped");
        // a lower half alone gets its roof as soon as there is room
        helper.setBlock(POS.above(), Blocks.STONE);
        helper.setBlock(POS, block);
        GrowTentBlockEntity be = helper.getBlockEntity(POS, GrowTentBlockEntity.class);
        tick(be, 50);
        helper.assertBlockPresent(Blocks.STONE, POS.above());
        helper.setBlock(POS.above(), Blocks.AIR);
        helper.assertBlockPresent(block, POS);
        tick(be, 50);
        helper.assertTrue(GrowTentBlock.hasUpperHalf(level, helper.absolutePos(POS)), "no roof");
        helper.succeed();
    }

    // ---------------- Drying rack, scale ----------------

    @GameTest(maxTicks = 40)
    public void dryingRack(GameTestHelper helper) {
        helper.setBlock(POS, ModBlocks.DRYING_RACK.get());
        DryingRackBlockEntity be = helper.getBlockEntity(POS, DryingRackBlockEntity.class);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack buds = stack(ModItems.CANNABIS_BUD.get(), 3, 4);
        player.setItemInHand(InteractionHand.MAIN_HAND, buds);
        helper.useBlock(POS, player);
        helper.assertValueEqual(buds.getCount(), 2, "buds left in the hand");
        helper.assertValueEqual(insert(helper, POS, Direction.UP, stack(ModItems.CANNABIS_BUD.get(), 10, 4)), 3L, "buds from a pipe");
        helper.assertValueEqual(insert(helper, POS, Direction.UP, stack(ModItems.CANNABIS_BUD.get(), 10, 4)), 0L, "buds into a full rack");
        helper.assertValueEqual(extract(helper, POS, Direction.DOWN, stack(ModItems.CANNABIS_BUD.get(), 1, 4)), 0L, "wet buds taken out");
        helper.assertTrue(!be.canDry(new ItemStack(Items.DIRT)) && !be.canDry(new ItemStack(ModItems.DRIED_CANNABIS_BUD.get())), "dries the wrong things");
        long start = helper.getLevel().getGameTime();
        helper.onEachTick(() -> {
            if (helper.getLevel().getGameTime() != start + 10 + (start & 1)) return; // the rack works in every second tick
            for (int i = 0; i < 2500 && be.items().get(0).is(ModItems.CANNABIS_BUD.get()); i++) be.serverTick();
            for (ItemStack stack : be.items()) helper.assertTrue(stack.is(ModItems.DRIED_CANNABIS_BUD.get()) && Quality.get(stack) == 4, "hanging there: " + stack);
            helper.assertValueEqual(extract(helper, POS, Direction.DOWN, stack(ModItems.DRIED_CANNABIS_BUD.get(), 4, 4)), 4L, "dry buds taken out");

            // a new bud starts from zero, and the rack keeps its contents when saved and drops them when broken
            be.addItem(stack(ModItems.TOBACCO_LEAF.get(), 1, 2));
            helper.assertValueEqual(be.progress(0), 0f, "progress of the new leaf");
            be.serverTick();
            var level = helper.getLevel();
            BlockEntity copy = BlockEntity.loadStatic(be.getBlockPos(), be.getBlockState(), be.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
            helper.assertTrue(copy instanceof DryingRackBlockEntity rack && rack.items().get(0).is(ModItems.TOBACCO_LEAF.get()) && rack.progress(0) == be.progress(0)
                    && be.progress(0) > 0, "the copy differs");
            level.destroyBlock(helper.absolutePos(POS), true);
            helper.assertValueEqual(lying(helper, ModItems.TOBACCO_LEAF.get()), 1, "leaves dropped");
            helper.assertValueEqual(lying(helper, ModItems.DRYING_RACK.get()), 1, "racks dropped");
            helper.succeed();
        });
    }

    @GameTest
    public void scaleKeepsTheGoods(GameTestHelper helper) {
        helper.setBlock(POS, ModBlocks.PRECISION_SCALE.get());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack goods = stack(ModItems.COCAINE.get(), 5, 4);
        player.setItemInHand(InteractionHand.MAIN_HAND, goods);
        helper.useBlock(POS, player);
        helper.assertTrue(goods.getCount() == 5 && !player.isUsingItem(), "the scale used the goods");
        helper.succeed();
    }
}
