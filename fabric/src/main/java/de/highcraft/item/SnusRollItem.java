package de.highcraft.item;

import de.highcraft.block.SnusCansBlock;
import de.highcraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** {@value #CANS} cans in shrink wrap ({@link Wrap}); a right-click tears it open. The cans keep what is in them. */
public class SnusRollItem extends Item {
    public static final int CANS = 10;

    public SnusRollItem(Properties properties) { super(properties); }

    /** Without contents (creative tab, /give) it is a new one from the factory: all cans full. */
    public static List<ItemStack> cans(ItemStack roll) {
        ItemContainerContents contents = roll.get(DataComponents.CONTAINER);
        return contents == null ? Stream.generate(SnusCanItem::full).limit(CANS).toList() : contents.nonEmptyItemCopyStream().toList();
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) { return SnusCansBlock.place(ctx); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        ItemStack roll = player.getItemInHand(hand);
        List<ItemStack> cans = cans(roll);
        roll.shrink(1);
        for (ItemStack can : cans) player.getInventory().placeItemBackInInventory(can, Prediction.SERVER_ONLY);
        level.playSound(null, player.blockPosition(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, 0.9f, 0.8f);
        return InteractionResult.SUCCESS;
    }

    /** Burnt or blown up: the cans fall out, as from a bundle. */
    @Override
    public void onDestroyed(ItemEntity entity) {
        List<ItemStack> cans = cans(entity.getItem());
        entity.getItem().set(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        ItemUtils.onContainerDestroyed(entity, cans.stream());
    }

    @Override
    public void appendHoverText(ItemStack roll, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        List<ItemStack> cans = cans(roll);
        tooltip.accept(Component.translatable("tooltip.highcraft.snus_roll.contents", cans.size(), cans.stream().mapToInt(SnusCanItem::count).sum()).withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.highcraft.snus_roll").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.accept(Component.translatable("tooltip.highcraft.snus_place").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** Shrink wrap: packs ten cans from the inventory, the fullest ones first. A crafting grid has only nine slots. */
    public static class Wrap extends TooltipItem {
        public Wrap(Properties properties) { super(properties, "shrink_wrap"); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            Inventory inventory = player.getInventory();
            List<ItemStack> found = new ArrayList<>();
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                if (inventory.getItem(i).is(ModItems.SNUS_CAN.get())) found.add(inventory.getItem(i));
            }
            if (found.size() < CANS) {
                player.sendOverlayMessage(Component.translatable("message.highcraft.shrink_wrap", found.size(), CANS).withStyle(ChatFormatting.GRAY));
                return InteractionResult.FAIL;
            }
            found.sort(Comparator.comparingInt(SnusCanItem::count).reversed());
            List<ItemStack> cans = found.subList(0, CANS);
            ItemStack roll = new ItemStack(ModItems.SNUS_ROLL.get());
            roll.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(cans.stream().map(ItemStack::copy).toList()));
            cans.forEach(can -> can.shrink(1));
            player.getItemInHand(hand).consume(1, player);
            inventory.placeItemBackInInventory(roll, Prediction.SERVER_ONLY);
            level.playSound(null, player.blockPosition(), SoundEvents.BUNDLE_INSERT, SoundSource.PLAYERS, 0.9f, 0.7f);
            return InteractionResult.SUCCESS;
        }
    }
}
