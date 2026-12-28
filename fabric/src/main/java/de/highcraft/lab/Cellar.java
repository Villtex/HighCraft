package de.highcraft.lab;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

/** What the fermentation vat and the oak cask think of their place. Only in the Fabric version. */
public final class Cellar {
    /** Temperature of the vat. */
    public static final int COLD = 0, RIGHT = 1, HOT = 2;
    /** The cask is happy. */
    public static final int DARK = 1;
    private static final int MAX_LIGHT = 7;
    private static final float HOT_BIOME = 1.5f;

    private Cellar() {}

    /** Biome and neighbours: ice cools, magma and a lit campfire heat. Cold and heat together are just right. */
    public static int temperature(Level level, BlockPos pos) {
        boolean cold = LabSafety.passiveCooling(level, pos) > 0;
        boolean hot = level.getBiome(pos).value().getBaseTemperature() >= HOT_BIOME;
        for (Direction d : Direction.values()) {
            BlockState s = level.getBlockState(pos.relative(d));
            hot |= s.is(Blocks.MAGMA_BLOCK) || s.is(BlockTags.CAMPFIRES) && s.getValue(CampfireBlock.LIT);
        }
        return cold == hot ? RIGHT : cold ? COLD : HOT;
    }

    /** Like in a cellar, at night a meadow is not one. */
    public static boolean isDark(Level level, BlockPos pos) {
        return level.getBrightness(LightLayer.SKY, pos) <= MAX_LIGHT && level.getBrightness(LightLayer.BLOCK, pos) <= MAX_LIGHT;
    }
}
