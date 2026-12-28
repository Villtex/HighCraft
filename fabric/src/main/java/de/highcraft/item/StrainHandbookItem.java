package de.highcraft.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Book about the cannabis strains: how to get them, what they do and what they sell for. */
public class StrainHandbookItem extends TooltipItem {
    /** Opens the screen; the client sets it. */
    public static Runnable open = () -> {};

    public StrainHandbookItem(Properties properties) { super(properties, "strain_handbook"); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) open.run();
        return InteractionResult.SUCCESS;
    }
}
