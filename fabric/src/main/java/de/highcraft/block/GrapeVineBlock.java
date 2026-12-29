package de.highcraft.block;

import de.highcraft.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Grapevine, only in the Fabric version: perennial, also grows on plain soil, likes it warm. Right-click picks the grapes. */
public class GrapeVineBlock extends HighCropBlock {
    public GrapeVineBlock(Properties properties) {
        super(properties, () -> ModItems.VINE_CUTTING.get());
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(BlockTags.SUBSTRATE_OVERWORLD) || super.mayPlaceOn(state, level, pos);
    }

    @Override
    protected float environmentFactor(BlockState state, ServerLevel level, BlockPos pos) {
        float temp = level.getBiome(pos).value().getBaseTemperature();
        float base = level.getBlockState(pos.below()).is(BlockTags.SUBSTRATE_OVERWORLD) ? 1.6f : 1.0f; // on dirt: base growth like on farmland
        return temp >= 0.7f ? base * 1.3f : temp < 0.3f ? base * 0.4f : base;
    }

    @Override
    protected int getRegrowAge() { return 5; }

    @Override
    protected List<ItemStack> getHarvestDrops(BlockState state, RandomSource random) {
        return List.of(new ItemStack(ModItems.GRAPES.get(), 2 + random.nextInt(2)));
    }
}
