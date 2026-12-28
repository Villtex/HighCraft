package de.highcraft.item;

import de.highcraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/** Pack for {@value #SIZE} cigarettes of any quality. Using it takes one out; filled and emptied by right-click in the inventory ({@link CaseContents}). */
public class CigarettePackItem extends Item {
    public static final int SIZE = 20;
    public static final CaseContents CONTENTS = new CaseContents(ModItems.CIGARETTE, SIZE);

    public CigarettePackItem(Properties properties) { super(properties); }

    public static ItemStack full() { return CONTENTS.full(new ItemStack(ModItems.CIGARETTE_PACK.get())); }

    /** One cigarette into the other hand, or into the inventory if that is not free. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        if (player.getItemInHand(other).is(ModItems.CIGARETTE.get())) return InteractionResult.PASS;      // the other hand is next: it smokes
        ItemStack pack = player.getItemInHand(hand);
        if (CaseContents.count(pack) == 0) {
            if (!level.isClientSide()) player.sendOverlayMessage(Component.translatable("message.highcraft.cigarette_pack_empty").withStyle(ChatFormatting.GRAY));
            return InteractionResult.FAIL;
        }
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        ItemStack cigarette = CaseContents.take(pack, 1);
        if (player.getItemInHand(other).isEmpty()) player.setItemInHand(other, cigarette);
        else player.getInventory().placeItemBackInInventory(cigarette, Prediction.SERVER_ONLY);
        level.playSound(null, player.blockPosition(), SoundEvents.BUNDLE_REMOVE_ONE, SoundSource.PLAYERS, 0.8f, 1.4f);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack pack, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess carried) {
        return CONTENTS.clicked(pack, other, slot, action, player, carried);
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack pack, Slot slot, ClickAction action, Player player) { return CONTENTS.collect(pack, slot, action, player); }

    @Override
    public void onDestroyed(ItemEntity entity) { CaseContents.spill(entity); }

    @Override
    public boolean isBarVisible(ItemStack pack) { return CaseContents.count(pack) > 0; }

    @Override
    public int getBarWidth(ItemStack pack) { return CONTENTS.barWidth(pack); }

    @Override
    public int getBarColor(ItemStack pack) { return 0xDC9A54; }

    @Override
    public void appendHoverText(ItemStack pack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.highcraft.cigarette_pack.cigarettes", CaseContents.count(pack), SIZE).withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.highcraft.cigarette_pack.take").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.accept(Component.translatable("tooltip.highcraft.cigarette_pack").withStyle(ChatFormatting.DARK_GRAY));
    }
}
