package de.highcraft.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Reference for the whole mod, only found in chests of structures ({@link de.highcraft.world.LootInjection}). Content: {@code tools/junkie_book.py}. */
public class JunkieHandbookItem extends TooltipItem {
    /** Opens the screen; the client sets it. */
    public static Runnable open = () -> {};

    public JunkieHandbookItem(Properties properties) { super(properties, "junkie_handbook"); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) open.run();
        return InteractionResult.SUCCESS;
    }
}
