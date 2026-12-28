package de.highcraft.power;

import de.highcraft.item.TooltipItem;
import de.highcraft.registry.ModDataComponents;
import de.highcraft.registry.ModItems;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

/** Click one plug, then the other. Sneaking takes down all hanging cables of a plug. */
public class HangingCableItem extends TooltipItem {
    public HangingCableItem(Properties properties) { super(properties, "hanging_cable"); }

    /** Before the block gets the click, or every machine would open its screen. */
    public static void register() { UseBlockCallback.EVENT.register(HangingCableItem::use); }

    private static InteractionResult use(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        BlockPos pos = hit.getBlockPos();
        if (!(stack.getItem() instanceof HangingCableItem) || player.isSpectator() || !player.mayBuild() || !level.mayInteract(player, pos) || !PowerGrid.isPlug(level, pos)) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            Component message = player.isSecondaryUseActive() ? takeDown(server, player, pos) : click(server, player, stack, pos);
            player.sendOverlayMessage(message);
        }
        return InteractionResult.SUCCESS;
    }

    private static Component text(String key, Object... args) { return Component.translatable("message.highcraft.cable." + key, args); }

    private static Component click(ServerLevel level, Player player, ItemStack stack, BlockPos pos) {
        GlobalPos start = stack.get(ModDataComponents.CABLE_START.get());
        if (start == null || start.dimension() != level.dimension() || !PowerGrid.isPlug(level, start.pos())) {
            stack.set(ModDataComponents.CABLE_START.get(), GlobalPos.of(level.dimension(), pos));
            level.playSound(null, pos, SoundEvents.LEAD_TIED, SoundSource.BLOCKS);
            return text("start");
        }
        BlockPos from = start.pos();
        double length = Math.sqrt(from.distSqr(pos));
        if (!from.equals(pos) && length > HangingCable.MAX_LENGTH) return text("too_far", (int) Math.ceil(length), (int) HangingCable.MAX_LENGTH);
        stack.remove(ModDataComponents.CABLE_START.get());
        if (from.equals(pos)) return text("cancelled");
        if (PowerGrid.of(level).cablesAt(pos).stream().anyMatch(c -> c.other(pos).equals(from))) return text("already");
        level.addFreshEntity(HangingCable.between(level, from, pos));
        level.playSound(null, pos, SoundEvents.LEAD_TIED, SoundSource.BLOCKS);
        stack.consume(1, player);
        return text("done");
    }

    private static Component takeDown(ServerLevel level, Player player, BlockPos pos) {
        List<HangingCable> cables = PowerGrid.of(level).cablesAt(pos);
        for (HangingCable cable : cables) {
            cable.discard();
            if (!player.hasInfiniteMaterials()) Block.popResource(level, pos, new ItemStack(ModItems.HANGING_CABLE.get()));
        }
        if (!cables.isEmpty()) level.playSound(null, pos, SoundEvents.LEAD_UNTIED, SoundSource.BLOCKS);
        return text("removed", cables.size());
    }

    /** Shines while one end is in the hand. */
    @Override
    public boolean isFoil(ItemStack stack) { return stack.has(ModDataComponents.CABLE_START.get()) || super.isFoil(stack); }
}
