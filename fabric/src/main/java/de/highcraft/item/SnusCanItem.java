package de.highcraft.item;

import de.highcraft.block.SnusCansBlock;
import de.highcraft.drug.DrugDoses;
import de.highcraft.drug.DrugHandler;
import de.highcraft.drug.Quality;
import de.highcraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * Can for {@value #SIZE} nicotine pouches of any quality. Using it takes one; filled and emptied by right-click in the inventory ({@link CaseContents}).
 */
public class SnusCanItem extends DrugItem {
    public static final int SIZE = 27;

    public SnusCanItem(Properties properties) { super(properties, DrugDoses.NICOTINE_POUCH, Style.TAB); }

    // ---------------- Contents ----------------
    private static final CaseContents CONTENTS = new CaseContents(ModItems.NICOTINE_POUCH, SIZE);

    public static ItemStack full() { return CONTENTS.full(new ItemStack(ModItems.SNUS_CAN.get())); }

    public static int count(ItemStack can) { return CaseContents.count(can); }

    /** Moves as many pouches as fit into the can. False if none did. */
    public static boolean fill(ItemStack can, ItemStack pouches) { return CONTENTS.fill(can, pouches); }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack can, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess carried) {
        return CONTENTS.clicked(can, other, slot, action, player, carried);
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack can, Slot slot, ClickAction action, Player player) { return CONTENTS.collect(can, slot, action, player); }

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
        ItemStack pouch = CaseContents.take(free ? can.copy() : can, 1);
        if (pouch.isEmpty()) return can;
        DrugHandler.consume(entity, dose(), Quality.multiplier(pouch));
        if (entity instanceof ServerPlayer player) player.awardStat(Stats.ITEM_USED.get(this));
        return can;
    }

    @Override
    public void onDestroyed(ItemEntity entity) { CaseContents.spill(entity); }

    // ---------------- Display ----------------
    @Override
    public boolean isBarVisible(ItemStack can) { return count(can) > 0; }

    @Override
    public int getBarWidth(ItemStack can) { return CONTENTS.barWidth(can); }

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
