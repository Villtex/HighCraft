package de.highcraft.phone;

import de.highcraft.drug.Quality;
import de.highcraft.phone.PhoneData.Talk;
import de.highcraft.registry.ModEntities;
import de.highcraft.registry.ModItems;
import de.highcraft.villager.QualityOffers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Meetings with strangers: one writes what he sells or wants, the player says yes, gets coordinates nearby, and there a
 * {@link MeetingVillager} waits. State: {@link Talk#deal}.
 */
public final class Deals {
    /** How long an offer stands, and how long somebody waits at the meeting point (ticks). */
    private static final int OFFER_TIME = 6000, MEET_TIME = 12000;
    private static final int MAX_DEALS = 2;
    /** Distance of the meeting point. Inside the smallest simulation distance, so that it is a place that exists. */
    private static final int MIN_DISTANCE = 35, MAX_DISTANCE = 75;
    /** The stranger is only there when the player comes near. */
    private static final int NEAR = 48, STRAY = 24;
    private static final int TEXTS = 3;

    /** Goods and their price; quality = the item can carry stars, better ones cost as much more as villagers pay for them. */
    private record Good(Supplier<? extends Item> item, int count, int emeralds, boolean quality) {}

    /** A little above what dealers in villages pay for finished goods, below what they take for the rest. */
    private static final List<Good> DEALER_SELLS = List.of(
            new Good(ModItems.JOINT, 6, 8, true), new Good(ModItems.HASHISH, 2, 6, true), new Good(ModItems.ROSIN, 1, 7, true), new Good(ModItems.COCAINE, 1, 9, true),
            new Good(ModItems.CRYSTAL_METH, 1, 11, true), new Good(ModItems.ECSTASY_PILL_PINK, 8, 7, true),
            new Good(ModItems.COCA_SEEDS, 2, 9, false), new Good(ModItems.MUSHROOM_SPORES, 4, 15, false), new Good(ModItems.ERGOT, 4, 8, false),
            new Good(ModItems.CRACK, 2, 11, true), new Good(ModItems.MUSHROOM_CHOCOLATE, 3, 8, true), new Good(ModItems.NICOTINE_POUCH, 9, 4, true),
            new Good(ModItems.PRECURSOR, 4, 9, false), new Good(ModItems.CATALYST, 8, 7, false), new Good(ModItems.SOLVENT, 4, 4, false));
    /** Better prices than in a village: the player has to go there. */
    private static final List<Good> JUNKIE_WANTS = List.of(
            new Good(ModItems.COCAINE, 1, 9, true), new Good(ModItems.CRYSTAL_METH, 1, 11, true), new Good(ModItems.OPIUM, 1, 7, true),
            new Good(ModItems.CRACK, 2, 11, true), new Good(ModItems.MORPHINE_SYRINGE, 1, 12, true), new Good(ModItems.ECSTASY_PILL_BLUE, 4, 4, true),
            new Good(ModItems.VODKA, 2, 10, true));
    private static final List<Good> JOBLESS_WANTS = List.of(
            new Good(ModItems.JOINT, 3, 4, true), new Good(ModItems.CIGARETTE, 6, 2, true), new Good(ModItems.NICOTINE_POUCH, 4, 2, true), new Good(ModItems.HASHISH, 2, 5, true),
            new Good(ModItems.ROSIN, 1, 6, true), new Good(ModItems.ROSIN_JOINT, 1, 7, true),
            new Good(ModItems.SPACE_COOKIE, 4, 4, false), new Good(ModItems.MUSHROOM_CHOCOLATE, 2, 4, true), new Good(ModItems.DRIED_CANNABIS_BUD, 6, 3, true),
            new Good(ModItems.BEER, 6, 4, true), new Good(ModItems.WINE, 1, 3, true), new Good(ModItems.SCHNAPPS, 1, 4, true));

    private Deals() {}

    /** Somebody of this kind writes. False if it cannot be: no phone, not in the overworld, enough open deals. */
    public static boolean propose(ServerPlayer player, Stranger.Kind kind) { return propose(player, kind, false); }

    /** @param trap he comes with a Glock instead of emeralds */
    public static boolean propose(ServerPlayer player, Stranger.Kind kind, boolean trap) {
        if (!kind.enabled() || !Phone.hasPhone(player) || player.level().dimension() != Level.OVERWORLD) return false;
        MinecraftServer server = player.level().getServer();
        PhoneData data = PhoneData.get(server);
        if (data.of(player.getUUID()).stream().filter(t -> t.deal != null).count() >= MAX_DEALS) return false;
        List<Stranger> free = kind.members().stream().filter(s -> {
            Talk talk = data.find(player.getUUID(), s.id);
            return talk == null || talk.deal == null;
        }).toList();
        if (free.isEmpty()) return false;
        RandomSource random = player.getRandom();
        Stranger stranger = free.get(random.nextInt(free.size()));
        Deal deal = roll(kind, random, player.level().getGameTime() + OFFER_TIME);
        Talk talk = data.talk(stranger, player.getUUID());
        talk.deal = deal;
        talk.trap = trap;
        Phone.write(server, data, talk, stranger.id, text(deal.selling() ? "dealer.sell" : kind.name().toLowerCase(Locale.ROOT), random,
                deal.goods().getCount(), deal.goods().getItemName(), deal.emeralds()));
        return true;
    }

    private static Deal roll(Stranger.Kind kind, RandomSource random, long until) {
        List<Good> goods = switch (kind) {
            case DEALER -> DEALER_SELLS;
            case JUNKIE -> JUNKIE_WANTS;
            case JOBLESS -> JOBLESS_WANTS;
        };
        Good good = goods.get(random.nextInt(goods.size()));
        boolean selling = kind == Stranger.Kind.DEALER;
        int times = selling ? 1 : 1 + random.nextInt(2);
        ItemStack stack = new ItemStack(good.item.get(), good.count * times);
        int emeralds = good.emeralds * times;
        if (selling && good.quality) {
            int stars = 3 + random.nextInt(3);
            Quality.set(stack, stars);
            emeralds = stars == 5 ? emeralds * 2 : stars == 4 ? emeralds * 3 / 2 : emeralds;
        }
        return new Deal(stack, emeralds, selling, Optional.empty(), until);
    }

    private static Component text(String key, RandomSource random, Object... args) {
        return Component.translatable("phone.highcraft." + key + "." + random.nextInt(TEXTS), args);
    }

    /** The player tapped yes or no; a no after a yes calls it off. */
    static void answer(ServerPlayer player, PhoneData data, Talk talk, Stranger stranger, boolean yes) {
        MinecraftServer server = player.level().getServer();
        if (talk.deal == null || yes && talk.deal.meet().isPresent()) return;
        if (!yes) {
            boolean meeting = talk.deal.meet().isPresent();
            talk.deal = null;
            Phone.write(server, data, talk, player.getUUID(), Component.translatable(meeting ? "phone.highcraft.call_off" : "phone.highcraft.no"));
            return;
        }
        BlockPos spot = player.level().dimension() == Level.OVERWORLD ? spot(player.level(), player) : null;
        if (spot == null) {
            Phone.write(server, data, talk, stranger.id, Component.translatable("phone.highcraft.no_spot"));
            return;
        }
        Phone.write(server, data, talk, player.getUUID(), Component.translatable("phone.highcraft.yes"));
        talk.deal = talk.deal.at(spot, player.level().getGameTime() + MEET_TIME);
        Phone.write(server, data, talk, stranger.id, text("meet", player.getRandom(), spot.getX(), spot.getY(), spot.getZ()));
    }

    /** Open ground under the sky near the player, better natural than built. Only loaded chunks, nothing is generated for it. */
    private static @Nullable BlockPos spot(ServerLevel level, ServerPlayer player) {
        RandomSource random = player.getRandom();
        BlockPos second = null;
        for (int i = 0; i < 40; i++) {
            double angle = random.nextDouble() * Math.PI * 2, distance = MIN_DISTANCE + random.nextDouble() * (MAX_DISTANCE - MIN_DISTANCE);
            BlockPos column = BlockPos.containing(player.getX() + Math.cos(angle) * distance, 0, player.getZ() + Math.sin(angle) * distance);
            if (!level.hasChunkAt(column) || !level.getWorldBorder().isWithinBounds(column)) continue;
            BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (!stands(level, pos)) continue;
            BlockState ground = level.getBlockState(pos.below());
            if (ground.is(BlockTags.SUBSTRATE_OVERWORLD) || ground.is(BlockTags.SAND) || ground.is(BlockTags.BASE_STONE_OVERWORLD) || ground.is(BlockTags.SNOW)) return pos;
            if (second == null) second = pos;
        }
        return second;
    }

    private static boolean stands(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP) && free(level, pos) && free(level, pos.above());
    }

    private static boolean free(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty();
    }

    /** Once a second per player: offers run out, and whoever is expected appears. */
    static void tick(ServerPlayer player) {
        ServerLevel level = player.level();
        PhoneData data = PhoneData.get(level.getServer());
        for (Talk talk : data.of(player.getUUID())) {
            Stranger stranger = Stranger.byId(talk.other(player.getUUID()));
            Deal deal = talk.deal;
            if (stranger == null || deal == null) continue;
            MeetingVillager there = deal.meet().map(pos -> find(level.getServer().overworld(), pos, player.getUUID(), stranger)).orElse(null);
            if (level.getGameTime() >= deal.until()) {
                if (there != null && there.isTrading()) continue;
                talk.deal = null;
                if (deal.meet().isPresent()) Phone.write(level.getServer(), data, talk, stranger.id, Component.translatable("phone.highcraft.missed"));
                else Phone.changed(level.getServer(), data, talk, player.getUUID());
            } else if (there == null && deal.meet().isPresent() && level.dimension() == Level.OVERWORLD) {
                BlockPos pos = deal.meet().get();
                double dx = pos.getX() + 0.5 - player.getX(), dz = pos.getZ() + 0.5 - player.getZ();
                if (dx * dx + dz * dz < NEAR * NEAR && level.isPositionEntityTicking(pos)) appear(level, pos, player.getUUID(), stranger, deal);
            }
        }
    }

    private static @Nullable MeetingVillager find(ServerLevel level, BlockPos pos, UUID owner, Stranger stranger) {
        List<MeetingVillager> found = level.getEntitiesOfClass(MeetingVillager.class, new AABB(pos).inflate(STRAY + 8), v -> v.isAlive() && v.isFor(owner, stranger));
        return found.isEmpty() ? null : found.getFirst();
    }

    private static void appear(ServerLevel level, BlockPos pos, UUID owner, Stranger stranger, Deal deal) {
        MeetingVillager villager = ModEntities.MEETING_VILLAGER.get().create(level, EntitySpawnReason.EVENT);
        if (villager == null) return;
        BlockPos at = stands(level, pos) ? pos : level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos); // somebody built there
        villager.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
        villager.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.EVENT, null);
        villager.expect(owner, stranger);
        level.addFreshEntity(villager);
    }

    /**
     * Always a single trade. Whoever buys pays more for four and five stars and for exotic strains, as in a village: the best price for what the player has with him.
     */
    static MerchantOffers offers(Deal deal, Player player) {
        MerchantOffers offers = new MerchantOffers();
        ItemStack goods = deal.goods();
        if (deal.selling()) {
            offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, deal.emeralds()), goods.copy(), 1, 1, 0));
        } else {
            offers.add(new MerchantOffer(new ItemCost(goods.getItem(), goods.getCount()), new ItemStack(Items.EMERALD, deal.emeralds()), 1, 0, 0));
            QualityOffers.addTo(offers); // five stars, four stars, any
            QualityOffers.addStrains(offers, player.getInventory());
            MerchantOffer best = offers.stream().filter(o -> has(player, o.getItemCostA())).findFirst().orElse(offers.getLast());
            offers.clear();
            offers.add(best);
        }
        return offers;
    }

    private static boolean has(Player player, ItemCost cost) {
        int count = 0;
        for (ItemStack stack : player.getInventory()) if (cost.test(stack)) count += stack.getCount();
        return count >= cost.count();
    }

    /** The agreed deal, null if there is none (any more). */
    static @Nullable Deal deal(ServerLevel level, UUID owner, Stranger stranger) {
        Talk talk = PhoneData.get(level.getServer()).find(owner, stranger.id);
        return talk == null || talk.deal == null || talk.deal.meet().isEmpty() ? null : talk.deal;
    }

    /** Still wanted here? Otherwise the villager leaves: deal over, called off, chat deleted, player gone. */
    static boolean expects(ServerLevel level, @Nullable UUID owner, @Nullable Stranger stranger, MeetingVillager villager) {
        if (owner == null || stranger == null || level.getServer().getPlayerList().getPlayer(owner) == null) return false;
        Deal deal = deal(level, owner, stranger);
        return deal != null && deal.meet().orElseThrow().closerToCenterThan(villager.position(), STRAY);
    }

    static boolean isTrap(ServerLevel level, UUID owner, Stranger stranger) {
        Talk talk = PhoneData.get(level.getServer()).find(owner, stranger.id);
        return talk != null && talk.deal != null && talk.trap;
    }

    /** He has drawn: there is no deal any more, whatever happens now. */
    static void robbed(ServerPlayer player, Stranger stranger) {
        MinecraftServer server = player.level().getServer();
        PhoneData data = PhoneData.get(server);
        Talk talk = data.find(player.getUUID(), stranger.id);
        if (talk == null) return;
        talk.deal = null;
        talk.trap = false;
        Phone.write(server, data, talk, stranger.id, Component.translatable("phone.highcraft.robbery"));
    }

    static void done(ServerPlayer player, Stranger stranger) {
        MinecraftServer server = player.level().getServer();
        PhoneData data = PhoneData.get(server);
        Talk talk = data.find(player.getUUID(), stranger.id);
        if (talk == null) return;
        talk.deal = null;
        Phone.write(server, data, talk, stranger.id, text("done", player.getRandom()));
    }
}
