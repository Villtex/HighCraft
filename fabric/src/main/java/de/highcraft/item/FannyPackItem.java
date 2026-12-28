package de.highcraft.item;

import de.highcraft.menu.FannyPackMenu;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;

/** Small bag for the goods of this mod. The contents are in the item (component minecraft:container), which also lists them in the tooltip. */
public class FannyPackItem extends TooltipItem {
    public FannyPackItem(Properties properties) { super(properties, "fanny_pack"); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            ItemStack pack = player.getItemInHand(hand);
            player.openMenu(new SimpleMenuProvider((id, inv, p) -> new FannyPackMenu(id, inv, pack), pack.getHoverName()));
            level.playSound(null, player.blockPosition(), SoundEvents.BUNDLE_INSERT, SoundSource.PLAYERS, 0.8f, 0.8f);
        }
        return InteractionResult.SUCCESS;
    }

    /** Burnt or blown up: the goods fall out, as from a bundle. */
    @Override
    public void onDestroyed(ItemEntity entity) {
        ItemContainerContents contents = entity.getItem().getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        entity.getItem().set(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        ItemUtils.onContainerDestroyed(entity, contents.nonEmptyItemCopyStream());
    }
}
