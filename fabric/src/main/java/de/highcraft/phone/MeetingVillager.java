package de.highcraft.phone;

import de.highcraft.villager.ArmedNpcs.Gunman;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Waits at a meeting point for one player, makes one trade and is gone. Never saved ({@link Deals#tick} brings him back), and no use as a
 * villager: he cannot be hurt, moved by boat, bred or employed.
 * <p>Very rarely a junkie wants to rob the player ({@link PhoneData.Talk#trap}): he draws a Glock when the player is close. From then on he can be hurt, and what he
 * leaves behind is the Glock.
 */
public class MeetingVillager extends Villager {
    private @Nullable UUID owner;
    private @Nullable Stranger stranger;
    /** Ticks until he leaves after the trade, -1 = still waiting. */
    private int leaving = -1;
    private static final double ROB_DISTANCE = 7, SHOOT_DISTANCE = 12, LOSE_DISTANCE = 48;
    private static final int ROB_TICKS = 1200;
    private @Nullable ServerPlayer victim;
    private @Nullable Gunman gunman;
    private int robbing;

    public MeetingVillager(EntityType<? extends MeetingVillager> type, Level level) {
        super(type, level);
        setCanPickUpLoot(false);
        setPermanentlyInvulnerable(true);
        setPersistenceRequired();
    }

    void expect(UUID owner, Stranger stranger) {
        this.owner = owner;
        this.stranger = stranger;
        setVillagerData(getVillagerData().withProfession(level().registryAccess(), stranger.kind.profession));
        setCustomName(stranger.displayName());
    }

    boolean isFor(UUID owner, Stranger stranger) { return owner.equals(this.owner) && stranger == this.stranger; }

    /** No brain: he stands there and looks at whoever comes. */
    @Override
    protected void customServerAiStep(ServerLevel level) {
        if (victim != null && gunman != null) {
            rob(level, victim, gunman);
            return;
        }
        if (!isTrading() && (leaving >= 0 ? leaving-- == 0 : tickCount % 20 == 0 && !Deals.expects(level, owner, stranger, this))) {
            vanish(level);
            return;
        }
        if (leaving < 0 && owner != null && level.getServer().getPlayerList().getPlayer(owner) instanceof ServerPlayer player && player.level() == level
                && distanceToSqr(player) < ROB_DISTANCE * ROB_DISTANCE && draws(level, player)) return;
        Player near = level.getNearestPlayer(this, 12);
        if (near != null) getLookControl().setLookAt(near, 30, 30);
    }

    private void vanish(ServerLevel level) {
        level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 20, 0.3, 0.6, 0.3, 0.02);
        discard();
    }

    private boolean draws(ServerLevel level, ServerPlayer player) {
        if (stranger == null || level.getDifficulty() == Difficulty.PEACEFUL || player.hasInfiniteMaterials() || player.isSpectator()
                || !Deals.isTrap(level, player.getUUID(), stranger) || !hasLineOfSight(player)) return false;
        victim = player;
        gunman = new Gunman(this, 10);
        gunman.ready(level);
        setGuaranteedDrop(EquipmentSlot.MAINHAND);
        setPermanentlyInvulnerable(false);
        makeSound(SoundEvents.VILLAGER_NO);
        Deals.robbed(player, stranger);
        return true;
    }

    /** Until the player is dead or gone, or he is dead himself. */
    private void rob(ServerLevel level, ServerPlayer player, Gunman gunman) {
        if (leaving < 0 && (++robbing > ROB_TICKS || !player.isAlive() || player.isRemoved() || player.level() != level || player.hasInfiniteMaterials()
                || distanceToSqr(player) > LOSE_DISTANCE * LOSE_DISTANCE)) leaving = 40;
        if (leaving >= 0) {
            getNavigation().stop();
            if (leaving-- == 0) vanish(level);
            return;
        }
        if (!gunman.ready(level)) return;
        boolean sees = gunman.aimAt(level, player, 0.05, e -> e == player);
        if (sees && distanceToSqr(player) < SHOOT_DISTANCE * SHOOT_DISTANCE) {
            getNavigation().stop();
            setYBodyRot(getYHeadRot());
        } else if (robbing % 10 == 0) {
            getNavigation().moveTo(player, 0.8);
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (level().isClientSide() || !isAlive() || isTrading() || leaving >= 0 || victim != null) return InteractionResult.SUCCESS;
        if (!player.getUUID().equals(owner)) {
            makeSound(SoundEvents.VILLAGER_NO);
            player.sendOverlayMessage(Component.translatable("message.highcraft.wrong_guy"));
            return InteractionResult.SUCCESS;
        }
        Deal deal = level() instanceof ServerLevel server && stranger != null ? Deals.deal(server, owner, stranger) : null;
        if (deal == null) return InteractionResult.SUCCESS;
        offers = Deals.offers(deal, player); // depends on what the player has with him right now
        setTradingPlayer(player);
        openTradingScreen(player, getDisplayName(), 1);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        super.notifyTrade(offer);
        if (level().isClientSide() || leaving >= 0) return;
        getOffers().forEach(MerchantOffer::setToOutOfStock); // one trade, whichever quality it was
        leaving = 40;
        if (stranger != null && getTradingPlayer() instanceof ServerPlayer player) Deals.done(player, stranger);
    }

    /** He only has what was agreed. */
    @Override
    protected void updateTrades(ServerLevel level) {}

    @Override
    public boolean showProgressBar() { return false; }

    @Override
    public boolean canRestock() { return false; }

    @Override
    public boolean canBreed() { return false; }

    @Override
    protected boolean canRide(Entity vehicle) { return false; }

    @Override
    public void thunderHit(ServerLevel level, LightningBolt bolt) {}
}
