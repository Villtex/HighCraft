package de.highcraft.villager;

import de.highcraft.block.CocaBushBlock;
import de.highcraft.block.entity.DryingRackBlockEntity;
import de.highcraft.registry.ModBlocks;
import de.highcraft.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Work of a grower with coca or opium poppies nearby. Fully grown coca bushes are picked: it carries the leaves to its drying rack, hangs them up and puts what
 * does not fit into a barrel next to or below the rack. Ripe poppies are cut and sown again, like the vanilla farmer does it, the pods go into the barrel; scoring them for
 * opium is left to the players. Full rack and full barrel: the grower stops picking.
 * Like the harvest of the vanilla farmer it needs the game rule for mob griefing.
 */
public class GrowerHarvest extends Behavior<Villager> {
    /** How far the grower looks for the next bush, and how far from its rack it goes. */
    private static final int SEARCH_XZ = 24, SEARCH_Y = 8, MAX_FROM_RACK = 48;
    /** So many leaves and pods are enough for one round. */
    private static final int BASKET = 16;
    private static final int ROUND_TICKS = 1200, WALK_TICKS = 300, LOST_TICKS = 40, WORK_TICKS = 20, FORGET_TICKS = 6000;
    private static final double REACH = 1.7;

    private final float speed;
    @Nullable
    private BlockPos target;
    /** What the grower could not get to (cliffs, holes); it tries again after some minutes. */
    private final Set<BlockPos> unreachable = new HashSet<>();
    private long forgetAt;
    private long giveUpAt;
    private int worked;
    private long nextRound;

    public GrowerHarvest(float speed) {
        super(Map.of(MemoryModuleType.JOB_SITE, MemoryStatus.VALUE_PRESENT, MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED,
                MemoryModuleType.LOOK_TARGET, MemoryStatus.REGISTERED, MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE, MemoryStatus.REGISTERED), ROUND_TICKS);
        this.speed = speed;
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, Villager body) {
        if (level.getGameTime() < nextRound || !mayWork(level, body)) return false;
        if (level.getGameTime() > forgetAt) {
            unreachable.clear();
            forgetAt = level.getGameTime() + FORGET_TICKS;
        }
        chooseTarget(level, body);
        if (target == null) nextRound = level.getGameTime() + 200;
        return target != null;
    }

    @Override
    protected boolean canStillUse(ServerLevel level, Villager body, long time) {
        return target != null && mayWork(level, body);
    }

    /** A running behaviour is not ended by a change of activity (night, panic) or by a customer. */
    private static boolean mayWork(ServerLevel level, Villager body) {
        return body.getBrain().isActive(Activity.WORK) && !body.isTrading() && rack(level, body) != null && level.getGameRules().get(GameRules.MOB_GRIEFING);
    }

    @Override
    protected void tick(ServerLevel level, Villager body, long time) {
        Brain<Villager> brain = body.getBrain();
        brain.setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(target));
        if (!target.closerToCenterThan(body.position(), REACH)) {
            // the walking itself notes since when there is no way; what is older than this target belongs to another one
            boolean lost = brain.getMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE).filter(since -> time - Math.max(since, giveUpAt - WALK_TICKS) > LOST_TICKS).isPresent();
            if (lost || time > giveUpAt) {
                brain.eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
                unreachable.add(target);
                chooseTarget(level, body);
            } else {
                brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(target, speed, 1));
            }
            return;
        }
        brain.eraseMemory(MemoryModuleType.WALK_TARGET);
        if (++worked < WORK_TICKS) return;
        BlockState state = level.getBlockState(target);
        if (isRipe(state)) {
            for (ItemStack drop : pick(level, body, target, state)) body.getInventory().addItem(drop);
        } else if (target.equals(rack(level, body))) {
            unload(level, body.getInventory(), target);
            target = null;                                      // end of the round
            return;
        }
        chooseTarget(level, body);
    }

    @Override
    protected void stop(ServerLevel level, Villager body, long time) {
        target = null;
        body.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        body.getBrain().eraseMemory(MemoryModuleType.LOOK_TARGET);
        // Something left over: nobody has emptied the barrel
        nextRound = time + (carried(body) >= BASKET ? 1200 : 200);
    }

    /** The next ripe bush, or the rack when the basket is full or nothing is ripe. */
    private void chooseTarget(ServerLevel level, Villager body) {
        BlockPos rack = rack(level, body);
        int carried = carried(body);
        target = null;
        if (rack == null) return;
        if (carried < BASKET) {
            for (BlockPos p : BlockPos.withinBoxByManhattanDistance(body.blockPosition(), SEARCH_XZ, SEARCH_Y, SEARCH_XZ)) {   // nearest first
                BlockState state = level.getBlockState(p);
                if (isRipe(state) && p.closerThan(rack, MAX_FROM_RACK) && !unreachable.contains(p) && body.getInventory().canAddItem(new ItemStack(goods(state)))) {
                    target = p.immutable();
                    break;
                }
            }
        }
        if (target == null && carried > 0 && !unreachable.contains(rack)) target = rack;
        giveUpAt = level.getGameTime() + WALK_TICKS;
        worked = 0;
    }

    private static boolean isRipe(BlockState state) {
        return state.is(ModBlocks.COCA_BUSH.get()) && state.getValue(CocaBushBlock.AGE) == ModBlocks.COCA_BUSH.get().getMaxAge()
                || state.is(ModBlocks.POPPY_CROP.get()) && ModBlocks.POPPY_CROP.get().isMaxAge(state);
    }

    private static Item goods(BlockState crop) {
        return crop.is(ModBlocks.COCA_BUSH.get()) ? ModItems.COCA_LEAVES.get() : ModItems.POPPY_POD.get();
    }

    private static int carried(Villager body) {
        return body.getInventory().countItem(ModItems.COCA_LEAVES.get()) + body.getInventory().countItem(ModItems.POPPY_POD.get());
    }

    private static List<ItemStack> pick(ServerLevel level, Villager body, BlockPos pos, BlockState state) {
        if (state.is(ModBlocks.COCA_BUSH.get())) return ModBlocks.COCA_BUSH.get().harvest(level, pos, state);
        List<ItemStack> drops = Block.getDrops(state, level, pos, null, body, ItemStack.EMPTY);
        drops.stream().filter(drop -> drop.is(ModItems.POPPY_SEEDS.get())).findFirst().ifPresent(seeds -> seeds.shrink(1));       // sown again
        level.playSound(null, pos, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.setBlock(pos, ModBlocks.POPPY_CROP.get().defaultBlockState(), Block.UPDATE_ALL);
        return drops.stream().filter(drop -> !drop.isEmpty()).toList();
    }

    @Nullable
    private static BlockPos rack(ServerLevel level, Villager body) {
        return body.getBrain().getMemory(MemoryModuleType.JOB_SITE).filter(site -> site.dimension() == level.dimension()).map(GlobalPos::pos).orElse(null);
    }

    private static boolean isHarvest(ItemStack stack) {
        return stack.is(ModItems.COCA_LEAVES.get()) || stack.is(ModItems.COCA_SEEDS.get()) || stack.is(ModItems.POPPY_POD.get()) || stack.is(ModItems.POPPY_SEEDS.get()) || stack.is(Items.DYE.red());
    }

    private static void unload(ServerLevel level, SimpleContainer basket, BlockPos rackPos) {
        for (int slot = 0; slot < basket.getContainerSize(); slot++) {
            ItemStack stack = basket.getItem(slot);
            if (!isHarvest(stack)) continue;
            if (stack.is(ModItems.COCA_LEAVES.get()) && level.getBlockEntity(rackPos) instanceof DryingRackBlockEntity rack) {
                while (!stack.isEmpty() && rack.addItem(stack)) { /* one leaf per slot of the rack */ }
            }
            for (BlockPos p : BlockPos.betweenClosed(rackPos.offset(-1, -1, -1), rackPos.offset(1, 0, 1))) {
                if (!stack.isEmpty() && level.getBlockEntity(p) instanceof BarrelBlockEntity barrel) stack = HopperBlockEntity.addItem(null, barrel, stack, null);
            }
            basket.setItem(slot, stack);
        }
    }
}
