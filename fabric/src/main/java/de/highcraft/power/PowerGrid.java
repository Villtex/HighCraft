package de.highcraft.power;

import de.highcraft.block.entity.MachineEnergyStorage;
import de.highcraft.config.HighCraftConfig;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.lookup.v1.block.BlockApiCache;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import team.reborn.energy.api.EnergyStorage;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The grids of one level. A grid is everything joined by {@link PowerCableBlock cable blocks}, {@link HangingCable hanging cables} or by standing right next to
 * a source, battery or fuse box. Nothing about it is saved: it is searched again once a second and whenever a cable changes.
 * Per tick the sources feed the machines, batteries fill the gap or take what is left.
 */
public final class PowerGrid {
    private static final Map<ServerLevel, PowerGrid> GRIDS = new WeakHashMap<>();
    private static final int MAX_NODES = 4096, REBUILD_TICKS = 20;
    /** FE per tick for a machine of another mod. Ours get a quarter more than they use, so that they fill up slowly. */
    private static final int OTHER_MODS = 100;

    private final ServerLevel level;
    private final Map<BlockPos, Net> nets = new HashMap<>();
    private final Map<BlockPos, List<HangingCable>> links = new HashMap<>();
    private long builtAt;

    private PowerGrid(ServerLevel level) { this.level = level; }

    public static PowerGrid of(ServerLevel level) { return GRIDS.computeIfAbsent(level, PowerGrid::new); }

    public static void register() {
        LightningCatcherBlockEntity.drawLightning();
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof HangingCable cable) of(level).link(cable);
            else if (entity instanceof LightningBolt bolt) LightningCatcherBlockEntity.onLightning(bolt, level);
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (entity instanceof HangingCable cable) of(level).unlink(cable);
        });
    }

    public void invalidate() { nets.clear(); }

    // ---------------- Hanging cables ----------------
    private void link(HangingCable cable) {
        for (BlockPos end : List.of(cable.from(), cable.to())) links.computeIfAbsent(end, p -> new ArrayList<>()).add(cable);
        invalidate();
    }

    private void unlink(HangingCable cable) {
        for (BlockPos end : List.of(cable.from(), cable.to())) {
            links.computeIfPresent(end, (p, list) -> {
                list.remove(cable);
                return list.isEmpty() ? null : list;
            });
        }
        invalidate();
    }

    /** Hanging cables that end at this block. */
    public List<HangingCable> cablesAt(BlockPos pos) { return List.copyOf(links.getOrDefault(pos, List.of())); }

    // ---------------- What belongs to a grid ----------------
    /** Something with a plug: ours, or a machine of another mod. side: where the cable arrives. */
    public static boolean isDevice(LevelReader reader, BlockPos pos, BlockState state, Direction side) {
        if (!state.hasBlockEntity() && !(state.getBlock() instanceof de.highcraft.block.GrowTentBlock) || !(reader instanceof Level level)) return false;
        return level.getBlockEntity(pos) instanceof PowerBlockEntity || EnergyStorage.SIDED.find(level, pos, state, null, side) != null;
    }

    /** Where a hanging cable can end. */
    public static boolean isPlug(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof PowerCableBlock || isDevice(level, pos, state, Direction.UP);
    }

    private record Consumer(BlockPos pos, BlockApiCache<EnergyStorage, Direction> cache, Direction side) {}

    private static final class Net {
        final List<PowerBlockEntity> sources = new ArrayList<>(), batteries = new ArrayList<>();
        final List<FuseBoxBlockEntity> fuses = new ArrayList<>();
        final List<Consumer> consumers = new ArrayList<>();
        long lastTick = Long.MIN_VALUE;
    }

    private Net build(BlockPos start) {
        Net net = new Net();
        Set<BlockPos> seen = new HashSet<>();
        Set<EnergyStorage> storages = new HashSet<>(); // both halves of a grow tent are the same one
        ArrayDeque<PowerCableBlock.Target> queue = new ArrayDeque<>();
        queue.add(new PowerCableBlock.Target(start.immutable(), Direction.UP));
        while (!queue.isEmpty() && seen.size() < MAX_NODES) {
            var node = queue.poll();
            BlockPos pos = node.pos();
            if (!level.isLoaded(pos) || !seen.add(pos)) continue;
            BlockState state = level.getBlockState(pos);
            for (HangingCable cable : links.getOrDefault(pos, List.of())) queue.add(new PowerCableBlock.Target(cable.other(pos), Direction.UP));
            if (state.getBlock() instanceof PowerCableBlock) {
                queue.addAll(PowerCableBlock.targets(level, pos, state));
                continue;
            }
            boolean own = level.getBlockEntity(pos) instanceof PowerBlockEntity;
            if (level.getBlockEntity(pos) instanceof PowerBlockEntity be) {
                nets.put(pos, net);
                if (be instanceof FuseBoxBlockEntity fuse) net.fuses.add(fuse);
                else (be.powerType().isBattery() ? net.batteries : net.sources).add(be);
            } else {
                EnergyStorage storage = EnergyStorage.SIDED.find(level, pos, node.side());
                if (storage == null) continue;
                if (storages.add(storage) && storage.supportsInsertion()) net.consumers.add(new Consumer(pos, BlockApiCache.create(EnergyStorage.SIDED, level, pos), node.side()));
            }
            for (Direction d : Direction.values()) {
                BlockPos next = pos.relative(d);
                if (!level.isLoaded(next)) continue;
                BlockState other = level.getBlockState(next);
                // a cable that hangs above or lies behind something and only touches it with its free side does not join it
                if (other.getBlock() instanceof PowerCableBlock ? other.getValue(PowerCableBlock.FACE) != d
                        : level.getBlockEntity(next) instanceof PowerBlockEntity || own && isDevice(level, next, other, d.getOpposite())) {
                    queue.add(new PowerCableBlock.Target(next, d.getOpposite()));
                }
            }
        }
        return net;
    }

    // ---------------- Every tick ----------------
    /** Called by every power block; the first one of a grid does the work for all of them. */
    void tick(PowerBlockEntity be) {
        long now = level.getGameTime();
        if (now - builtAt >= REBUILD_TICKS || now < builtAt) {
            invalidate();
            builtAt = now;
        }
        Net net = nets.get(be.getBlockPos());
        if (net == null) {
            net = build(be.getBlockPos());
            nets.put(be.getBlockPos(), net);
        }
        if (net.lastTick == now) return;
        net.lastTick = now;
        run(net);
    }

    private void run(Net net) {
        net.sources.removeIf(PowerBlockEntity::isRemoved);
        net.batteries.removeIf(PowerBlockEntity::isRemoved);
        net.fuses.removeIf(PowerBlockEntity::isRemoved);
        boolean on = net.fuses.stream().allMatch(FuseBoxBlockEntity::isOn);
        int used = on ? feed(net) : 0;
        if (net.fuses.isEmpty()) return;
        int made = 0;
        for (PowerBlockEntity source : net.sources) made += source.rate();
        long stored = 0, capacity = 0;
        for (PowerBlockEntity battery : net.batteries) {
            stored += battery.energy.amount;
            capacity += battery.energy.capacity;
        }
        int percent = capacity == 0 ? -1 : (int) (stored * 100 / capacity);
        for (FuseBoxBlockEntity fuse : net.fuses) fuse.measure(level, made, used, percent);
    }

    /** Hands out what there is and returns how much went to machines. */
    private int feed(Net net) {
        long supply = 0;
        for (PowerBlockEntity source : net.sources) supply += source.energy.amount;
        for (PowerBlockEntity battery : net.batteries) supply += Math.min(PowerBlockEntity.THROUGHPUT, battery.energy.amount);
        long given = 0;
        if (supply > 0 && !net.consumers.isEmpty()) {
            try (Transaction tx = Transaction.openOuter()) {
                int left = net.consumers.size();
                // whoever wants less than an equal share leaves the rest to those who come later
                for (Consumer consumer : net.consumers) {
                    long share = (supply - given + left - 1) / left--;
                    EnergyStorage storage = level.isLoaded(consumer.pos) ? consumer.cache.find(consumer.side) : null;
                    if (storage != null && share > 0) given += storage.insert(Math.min(share, limit(storage)), tx);
                }
                tx.commit();
            }
        }
        long open = given;
        for (PowerBlockEntity source : net.sources) open -= take(source, open);
        for (PowerBlockEntity battery : net.batteries) open -= take(battery, Math.min(open, PowerBlockEntity.THROUGHPUT));
        for (PowerBlockEntity battery : net.batteries) {
            long room = Math.min(battery.room(), PowerBlockEntity.THROUGHPUT);
            for (PowerBlockEntity source : net.sources) {
                if (room <= 0) break;
                long moved = take(source, room);
                room -= moved;
                if (moved > 0) battery.setStored(battery.energy.amount + moved);
            }
        }
        return (int) given;
    }

    private static long take(PowerBlockEntity from, long wanted) {
        long n = Math.min(wanted, from.energy.amount);
        if (n > 0) from.setStored(from.energy.amount - n);
        return n;
    }

    private static long limit(EnergyStorage storage) {
        return storage instanceof MachineEnergyStorage ? Math.max(1, HighCraftConfig.MACHINE_ENERGY_PER_TICK.get() * 5L / 4) : OTHER_MODS;
    }
}
