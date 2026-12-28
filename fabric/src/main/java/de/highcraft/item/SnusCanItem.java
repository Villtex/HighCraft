package de.highcraft.item;

import de.highcraft.block.SnusCansBlock;
import de.highcraft.drug.DrugDoses;
import de.highcraft.drug.DrugHandler;
import de.highcraft.drug.Quality;
import de.highcraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Can for {@value #SIZE} nicotine pouches of any quality. Using it takes one; filled and emptied by right-click in the inventory, like a bundle.
 */
public class SnusCanItem extends DrugItem {
    public static final int SIZE = 27;

    public SnusCanItem(Properties properties) { super(properties, DrugDoses.NICOTINE_POUCH, Style.TAB); }

    // ---------------- Contents ----------------
    private static List<ItemStack> contents(ItemStack can) {
        return new ArrayList<>(can.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().toList());
    }

    private static void store(ItemStack can, List<ItemStack> pouches) {
        pouches.removeIf(ItemStack::isEmpty);
        can.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(pouches));
    }

    public static ItemStack full() {
        ItemStack can = new ItemStack(ModItems.SNUS_CAN.get());
        ItemStack pouches = new ItemStack(ModItems.NICOTINE_POUCH.get());
        // stack by stack: contents above the stack size are invalid and read as empty
        for (int left = SIZE; left > 0; left -= pouches.getMaxStackSize()) fill(can, pouches.copyWithCount(Math.min(left, pouches.getMaxStackSize())));
        return can;
    }

    public static int count(ItemStack can) {
        return contents(can).stream().mapToInt(ItemStack::getCount).sum();
    }

    /** Moves as many pouches as fit into the can. False if none did. */
    public static boolean fill(ItemStack can, ItemStack pouches) {
        int left = Math.min(SIZE - count(can), pouches.getCount());
        if (!pouches.is(ModItems.NICOTINE_POUCH.get()) || left <= 0) return false;
        List<ItemStack> contents = contents(can);
        for (ItemStack stack : contents) {
            if (!ItemStack.isSameItemSameComponents(stack, pouches)) continue;
            int n = Math.min(left, stack.getMaxStackSize() - stack.getCount());
            stack.grow(n);
            pouches.shrink(n);
            left -= n;
        }
        if (left > 0) contents.add(pouches.split(left));
        store(can, contents);
        return true;
    }

    /** The pouches put in last, at most max of them. */
    private static ItemStack take(ItemStack can, int max) {
        List<ItemStack> contents = contents(can);
        if (contents.isEmpty()) return ItemStack.EMPTY;
        ItemStack taken = contents.getLast().split(max);
        store(can, contents);
        return taken;
    }

    // ---------------- Inventory ----------------
    /** The can lies in the slot: right-click with pouches fills it, with an empty cursor takes a stack out. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack can, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess carried) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player)) return false;
        if (other.isEmpty()) {
            ItemStack taken = take(can, Item.ABSOLUTE_MAX_STACK_SIZE);
            if (taken.isEmpty()) return false;
            carried.set(taken);
            player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8f, 1.2f);
            return true;
        }
        if (!fill(can, other)) return false;
        player.playSound(SoundEvents.BUNDLE_INSERT, 0.8f, 1.2f);
        return true;
    }

    /** The can is on the cursor: right-click on pouches collects them. */
    @Override
    public boolean overrideStackedOnOther(ItemStack can, Slot slot, ClickAction action, Player player) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player) || !fill(can, slot.getItem())) return false;
        slot.setChanged();
        player.playSound(SoundEvents.BUNDLE_INSERT, 0.8f, 1.2f);
        return true;
    }

    // ---------------- Use ----------------
    @Override
    public InteractionResult useOn(UseOnContext ctx) { return SnusCansBlock.place(ctx); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (count(player.getItemInHand(hand)) > 0) return super.use(level, player, hand);
        if (!level.isClientSide()) player.sendOverlayMessage(Component.translatable("message.highcraft.snus_can_empty").withStyle(ChatFormatting.GRAY));
        return InteractionResult.FAIL;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack can, Level level, LivingEntity entity) {
        if (level.isClientSide()) return can;
        boolean free = entity instanceof Player player && player.getAbilities().instabuild;
        ItemStack pouch = take(free ? can.copy() : can, 1);
        if (pouch.isEmpty()) return can;
        DrugHandler.consume(entity, dose(), Quality.multiplier(pouch));
        if (entity instanceof ServerPlayer player) player.awardStat(Stats.ITEM_USED.get(this));
        return can;
    }

    /** Burnt or blown up: the pouches fall out, as from a bundle. */
    @Override
    public void onDestroyed(ItemEntity entity) {
        List<ItemStack> contents = contents(entity.getItem());
        entity.getItem().set(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        ItemUtils.onContainerDestroyed(entity, contents.stream());
    }

    // ---------------- Display ----------------
    @Override
    public boolean isBarVisible(ItemStack can) { return count(can) > 0; }

    @Override
    public int getBarWidth(ItemStack can) { return Math.max(1, Math.round(13f * count(can) / SIZE)); }

    @Override
    public int getBarColor(ItemStack can) { return 0xF2C94C; }

    @Override
    public void appendHoverText(ItemStack can, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.highcraft.snus_can.pouches", count(can), SIZE).withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.highcraft.snus_can").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.accept(Component.translatable("tooltip.highcraft.snus_place").withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(can, context, display, tooltip, flag);
    }
}
