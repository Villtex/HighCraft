package de.highcraft.item;

import net.minecraft.world.item.component.TooltipDisplay;
import java.util.function.Consumer;

import de.highcraft.drug.DrugDose;
import de.highcraft.drug.DrugDoses;
import de.highcraft.drug.DrugHandler;
import de.highcraft.drug.Quality;
import de.highcraft.registry.ModItems;
import de.highcraft.registry.ModParticles;
import de.highcraft.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Supplier;

/**
 * Pipe - automatically smokes weed, tobacco, opium or rosin from the inventory (in that order); what lies in the other hand goes first.
 */
public class SmokingPipeItem extends Item {
    public record Fill(Supplier<? extends Item> item, Supplier<DrugDose> dose) {}

    // Suppliers: this class loads while ModItems is still registering, what comes later is null until then
    /** Wooden pipe: weed, tobacco or opium. */
    public static final List<Fill> PIPE_FILLS = List.of(
            new Fill(() -> ModItems.GROUND_CANNABIS.get(), DrugDoses.PIPE_CANNABIS),
            new Fill(() -> ModItems.CUT_TOBACCO.get(), DrugDoses.PIPE_TOBACCO),
            new Fill(() -> ModItems.OPIUM.get(), DrugDoses.PIPE_OPIUM),
            new Fill(() -> ModItems.ROSIN.get(), DrugDoses.PIPE_ROSIN));
    /** Glass pipe: crystal meth or rosin. */
    public static final List<Fill> GLASS_PIPE_FILLS = List.of(
            new Fill(() -> ModItems.CRYSTAL_METH.get(), DrugDoses.GLASS_PIPE_METH),
            new Fill(() -> ModItems.ROSIN.get(), DrugDoses.PIPE_ROSIN));

    private final List<Fill> fills;
    private final String key;

    public SmokingPipeItem(Properties properties) {
        this(properties, PIPE_FILLS, "pipe");
    }

    public SmokingPipeItem(Properties properties, List<Fill> fills, String key) {
        super(properties);
        this.fills = fills;
        this.key = key;
    }

    private ItemStack findFill(Player player, Fill[] out) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            for (Fill f : fills) {
                if (held.is(f.item().get())) {
                    out[0] = f;
                    return held;
                }
            }
        }
        for (Fill f : fills) {
            for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
                if (s.is(f.item().get())) {
                    out[0] = f;
                    return s;
                }
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Fill[] f = new Fill[1];
        if (findFill(player, f).isEmpty()) {
            if (!level.isClientSide()) player.sendOverlayMessage(Component.translatable("message.highcraft." + key + "_empty").withStyle(ChatFormatting.GRAY));
            return InteractionResult.FAIL;
        }
        if (!LighterHelper.hasLighter(player)) {
            if (!level.isClientSide()) player.sendOverlayMessage(Component.translatable("message.highcraft.need_lighter").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) LighterHelper.useLighter(player);
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (level.isClientSide() && remaining % 5 == 0) {
            Vec3 look = entity.getLookAngle();
            Vec3 tip = entity.getEyePosition().add(look.scale(0.55)).add(0, -0.1, 0);
            level.addParticle(ModParticles.SMOKE_PUFF.get(), tip.x, tip.y, tip.z, 0, 0.02, 0);
        }
        if (!level.isClientSide() && remaining == DrugItem.INHALE_TICK) {
            level.playSound(null, entity.blockPosition(), ModSounds.INHALE.get(), SoundSource.PLAYERS, 0.7f, 0.9f);
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide() && entity instanceof Player player) {
            Fill[] f = new Fill[1];
            ItemStack fill = findFill(player, f);
            if (!fill.isEmpty()) {
                float mult = Quality.multiplier(fill);
                if (!player.getAbilities().instabuild) fill.shrink(1);
                DrugHandler.consume(player, f[0].dose().get(), mult);
                DrugHandler.exhaleSmoke(player, 8);
                level.playSound(null, player.blockPosition(), ModSounds.EXHALE.get(), SoundSource.PLAYERS, 0.7f, 1.0f);
                stack.hurtAndBreak(1, player, player.getUsedItemHand());
            }
        }
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) { return 48; }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.TOOT_HORN; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.highcraft." + key).withStyle(ChatFormatting.GRAY));
    }
}
