package de.highcraft.item;

import de.highcraft.phone.Phone;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Shows who buys what nearby and holds the messages, see {@link Phone}. */
public class DealerPhoneItem extends TooltipItem {
    public DealerPhoneItem(Properties properties) { super(properties, "dealer_phone"); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer server) Phone.open(server);
        return InteractionResult.SUCCESS;
    }
}
