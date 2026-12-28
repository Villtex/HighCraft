package de.highcraft.gametest;

import de.highcraft.HighCraft;
import de.highcraft.block.Seat;
import de.highcraft.block.SeatBlock;
import de.highcraft.block.SeatShape;
import de.highcraft.registry.ModBlocks;
import de.highcraft.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Sofa, bean bag, park bench, pallet table and lab stool (only in the Fabric version). */
public class FurnitureTests {
    private static final BlockPos SEAT = new BlockPos(3, 2, 3);

    private static BlockState sofa(Direction facing) { return ModBlocks.SOFA.get().defaultBlockState().setValue(SeatBlock.FACING, facing); }

    private static void shape(GameTestHelper helper, int x, int z, SeatShape expected) {
        BlockPos pos = new BlockPos(x, 2, z);
        helper.assertBlockProperty(pos, SeatBlock.Sofa.SHAPE, expected);
    }

    /** Facing north the left hand is in the west. Two rows around a corner, on both sides. */
    @GameTest
    public void sofasJoin(GameTestHelper helper) {
        for (int x = 1; x <= 5; x++) helper.setBlock(new BlockPos(x, 2, 5), sofa(Direction.NORTH));
        shape(helper, 1, 5, SeatShape.LEFT);
        shape(helper, 3, 5, SeatShape.MIDDLE);
        shape(helper, 5, 5, SeatShape.RIGHT);
        helper.setBlock(new BlockPos(1, 2, 4), sofa(Direction.EAST));
        helper.setBlock(new BlockPos(5, 2, 4), sofa(Direction.WEST));
        shape(helper, 1, 5, SeatShape.CORNER_LEFT);
        shape(helper, 2, 5, SeatShape.MIDDLE);
        shape(helper, 5, 5, SeatShape.CORNER_RIGHT);
        shape(helper, 1, 4, SeatShape.LEFT);        // its right hand is at the corner
        shape(helper, 5, 4, SeatShape.RIGHT);
        helper.setBlock(new BlockPos(6, 2, 5), sofa(Direction.NORTH));
        shape(helper, 6, 5, SeatShape.SINGLE);      // behind the back of the corner
        helper.setBlock(new BlockPos(5, 2, 4), Blocks.AIR);
        shape(helper, 5, 5, SeatShape.MIDDLE);
        helper.setBlock(new BlockPos(3, 2, 5), sofa(Direction.SOUTH));
        shape(helper, 3, 5, SeatShape.SINGLE);
        shape(helper, 2, 5, SeatShape.RIGHT);
        helper.succeed();
    }

    @GameTest
    public void benchesJoin(GameTestHelper helper) {
        BlockState bench = ModBlocks.PARK_BENCH.get().defaultBlockState();
        for (int x = 1; x <= 3; x++) helper.setBlock(new BlockPos(x, 2, 5), bench);
        helper.setBlock(new BlockPos(1, 2, 4), bench.setValue(SeatBlock.FACING, Direction.EAST));
        helper.assertBlockProperty(new BlockPos(1, 2, 5), SeatBlock.Bench.SHAPE, SeatShape.LEFT);
        helper.assertBlockProperty(new BlockPos(2, 2, 5), SeatBlock.Bench.SHAPE, SeatShape.MIDDLE);
        helper.assertBlockProperty(new BlockPos(1, 2, 4), SeatBlock.Bench.SHAPE, SeatShape.SINGLE);
        helper.succeed();
    }

    private static BlockHitResult hit(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(SEAT);
        return new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
    }

    private static InteractionResult sit(GameTestHelper helper, ServerPlayer player) {
        return helper.getBlockState(SEAT).useWithoutItem(helper.getLevel(), player, hit(helper));
    }

    /** Every seat: sit down, only one person each, get up in front of it. */
    @GameTest
    public void sitDownAndGetUp(GameTestHelper helper) {
        helper.setBlock(SEAT.north().below(), Blocks.STONE);
        DrugTests.withPlayer(helper, "hc_sit", player -> {
            for (Block block : List.of(ModBlocks.SOFA.get(), ModBlocks.BEAN_BAG.get(), ModBlocks.PARK_BENCH.get(), ModBlocks.LAB_STOOL.get())) {
                helper.setBlock(SEAT, block.defaultBlockState());
                helper.assertTrue(!block.defaultBlockState().isPathfindable(PathComputationType.LAND), "villagers walk against " + block);
                player.setYRot(0);
                sit(helper, player);
                helper.assertTrue(player.getVehicle() instanceof Seat, "does not sit on " + block);
                Seat seat = (Seat) player.getVehicle();
                helper.assertTrue(helper.absolutePos(SEAT).equals(seat.blockPosition()), "seat at " + seat.position());
                helper.assertTrue(block == ModBlocks.LAB_STOOL.get() ? player.getYRot() == 0 : Math.abs(player.getYRot()) == 180, block + " turns to " + player.getYRot());
                helper.assertTrue(sit(helper, player) == InteractionResult.PASS, "sits already");
                seat.tick();
                helper.assertTrue(!seat.isRemoved(), "the seat is gone under the player");
                player.stopRiding();
                helper.assertTrue(player.position().distanceTo(helper.absoluteVec(Vec3.atBottomCenterOf(SEAT.north()))) < 0.01, "got up to " + helper.relativeVec(player.position()));
                seat.tick();
                helper.assertTrue(seat.isRemoved(), "an empty seat stays behind");
            }
        });
    }

    /** With a table in front people stand on the seat and not in the back or on the table; a broken seat lets go. */
    @GameTest
    public void getUpWithoutRoom(GameTestHelper helper) {
        helper.setBlock(SEAT, sofa(Direction.NORTH));
        helper.setBlock(SEAT.north(), ModBlocks.PALLET_TABLE.get().defaultBlockState());
        DrugTests.withPlayer(helper, "hc_table", player -> {
            sit(helper, player);
            player.stopRiding();
            Vec3 at = helper.relativeVec(player.position());
            helper.assertTrue(BlockPos.containing(at).equals(SEAT) && helper.getLevel().noCollision(player), "stands at " + at);
            helper.getLevel().getEntitiesOfClass(Seat.class, player.getBoundingBox().inflate(1)).forEach(Seat::tick);
            sit(helper, player);
            Seat seat = (Seat) player.getVehicle();
            helper.setBlock(SEAT, Blocks.AIR);
            seat.tick();
            helper.assertTrue(seat.isRemoved() && !player.isPassenger(), "still sits on a broken sofa");
        });
    }

    /** Whoever logs out on the sofa sits there again afterwards. */
    @GameTest
    public void seatIsSavedWithThePlayer(GameTestHelper helper) {
        helper.setBlock(SEAT, sofa(Direction.NORTH));
        DrugTests.withPlayer(helper, "hc_logout", player -> {
            sit(helper, player);
            var registries = helper.getLevel().registryAccess();
            TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
            player.saveWithoutId(out);
            Seat old = (Seat) player.getVehicle();
            player.stopRiding();
            old.discard();
            player.loadAndSpawnParentVehicle(TagValueInput.create(ProblemReporter.DISCARDING, registries, out.buildResult()));
            helper.assertTrue(player.getVehicle() instanceof Seat seat && helper.absolutePos(SEAT).equals(seat.blockPosition()), "does not sit any more");
        });
    }

    @GameTest
    public void dyeing(GameTestHelper helper) {
        helper.setBlock(SEAT, sofa(Direction.EAST));
        DrugTests.withPlayer(helper, "hc_dye", player -> {
            ItemStack dye = new ItemStack(Items.DYE.pick(DyeColor.RED), 3);
            for (int i = 0; i < 2; i++) { // the second time it is red already
                helper.getBlockState(SEAT).useItemOn(dye, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit(helper));
                helper.assertBlockProperty(SEAT, SeatBlock.COLOR, DyeColor.RED);
                helper.assertBlockProperty(SEAT, SeatBlock.FACING, Direction.EAST);
                helper.assertValueEqual(dye.getCount(), 2, "dye left");
            }
        });
    }

    /** The item keeps the colour; an undyed one stacks with a crafted one. */
    @GameTest
    public void dropsKeepTheColour(GameTestHelper helper) {
        for (BlockItem item : List.of(ModItems.SOFA.get(), ModItems.BEAN_BAG.get())) {
            for (DyeColor color : List.of(DyeColor.BROWN, DyeColor.LIME)) {
                BlockState state = item.getBlock().defaultBlockState().setValue(SeatBlock.COLOR, color);
                List<ItemStack> drops = Block.getDrops(state, helper.getLevel(), helper.absolutePos(SEAT), null, null, ItemStack.EMPTY);
                helper.assertTrue(drops.size() == 1 && drops.getFirst().is(item), "drops " + drops);
                helper.assertValueEqual(drops.getFirst().get(DataComponents.BLOCK_STATE).apply(item.getBlock().defaultBlockState()), state, "colour of the item");
                helper.assertTrue(ItemStack.isSameItemSameComponents(drops.getFirst(), new ItemStack(item)) == (color == DyeColor.BROWN), color + " and a crafted one");
            }
        }
        for (Block block : List.of(ModBlocks.PARK_BENCH.get(), ModBlocks.PALLET_TABLE.get(), ModBlocks.LAB_STOOL.get())) {
            List<ItemStack> drops = Block.getDrops(block.defaultBlockState(), helper.getLevel(), helper.absolutePos(SEAT), null, null, ItemStack.EMPTY);
            helper.assertTrue(drops.size() == 1 && drops.getFirst().is(block.asItem()), block + " drops " + drops);
        }
        for (String name : List.of("sofa", "bean_bag", "park_bench", "pallet_table", "lab_stool")) {
            var key = ResourceKey.create(Registries.RECIPE, HighCraft.id(name));
            helper.assertTrue(helper.getLevel().getServer().getRecipeManager().byKey(key).isPresent(), "no recipe " + name);
        }
        helper.succeed();
    }
}
