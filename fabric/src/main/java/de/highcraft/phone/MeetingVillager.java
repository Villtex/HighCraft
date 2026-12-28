package de.highcraft.phone;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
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
 */
public class MeetingVillager extends Villager {
    private @Nullable UUID owner;
    private @Nullable Stranger stranger;
    /** Ticks until he leaves after the trade, -1 = still waiting. */
    private int leaving = -1;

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
        if (!isTrading() && (leaving >= 0 ? leaving-- == 0 : tickCount % 20 == 0 && !Deals.expects(level, owner, stranger, this))) {
            level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 20, 0.3, 0.6, 0.3, 0.02);
            discard();
            return;
        }
        Player near = level.getNearestPlayer(this, 12);
        if (near != null) getLookControl().setLookAt(near, 30, 30);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (level().isClientSide() || !isAlive() || isTrading() || leaving >= 0) return InteractionResult.SUCCESS;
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
