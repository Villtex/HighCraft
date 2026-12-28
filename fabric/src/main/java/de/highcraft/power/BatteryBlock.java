package de.highcraft.power;

import de.highcraft.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import java.util.function.Consumer;

/** Battery and car battery. CHARGE lights the lamps on the front. */
public class BatteryBlock extends PowerBlock {
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, 5);

    public BatteryBlock(Properties properties, PowerType type, double[]... northBoxes) {
        super(properties, type, northBoxes);
        registerDefaultState(defaultBlockState().setValue(CHARGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, CHARGE); }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {}

    /** The charge comes with a picked block in creative mode too. */
    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        ItemStack stack = super.getCloneItemStack(level, pos, state, includeData);
        if (level.getBlockEntity(pos) instanceof BatteryBlockEntity be) stack.applyComponents(be.collectComponents());
        return stack;
    }

    /** Shows the charge as a bar and in the tooltip. */
    public static class Item extends BlockItem {
        private final int capacity;

        public Item(BatteryBlock block, Properties properties) {
            super(block, properties);
            this.capacity = block.type.capacity;
        }

        private static int stored(ItemStack stack) { return stack.getOrDefault(ModDataComponents.STORED_ENERGY.get(), 0); }

        @Override
        public boolean isBarVisible(ItemStack stack) { return stored(stack) > 0; }

        @Override
        public int getBarWidth(ItemStack stack) { return Math.clamp(Math.round(13f * stored(stack) / capacity), 1, 13); }

        @Override
        public int getBarColor(ItemStack stack) { return 0x43E88D; }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
            tooltip.accept(Component.translatable("message.highcraft.power.battery", PowerBlockEntity.number(stored(stack)), PowerBlockEntity.number(capacity)).withStyle(ChatFormatting.GRAY));
        }
    }
}
