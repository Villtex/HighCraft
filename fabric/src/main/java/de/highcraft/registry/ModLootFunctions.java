package de.highcraft.registry;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.highcraft.block.CropQuality;
import de.highcraft.drug.Quality;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public final class ModLootFunctions {
    public static final Registrar<MapCodec<? extends LootItemFunction>> FUNCTIONS = new Registrar<>(BuiltInRegistries.LOOT_FUNCTION_TYPE);

    /** {@code highcraft:crop_quality} - sets the harvest quality based on the growing conditions. */
    public static final Reg<MapCodec<CropQualityFunction>> CROP_QUALITY = FUNCTIONS.register("crop_quality", () -> CropQualityFunction.CODEC);

    public static class CropQualityFunction extends LootItemConditionalFunction {
        public static final MapCodec<CropQualityFunction> CODEC = RecordCodecBuilder.mapCodec(
                i -> commonFields(i).apply(i, CropQualityFunction::new));

        protected CropQualityFunction(Optional<Holder<LootItemCondition>> condition) {
            super(condition);
        }

        @Override
        protected ItemStack run(ItemStack stack, LootContext ctx) {
            BlockState state = ctx.getOptional(LootContextParams.BLOCK_STATE);
            Vec3 origin = ctx.getOptional(LootContextParams.ORIGIN);
            if (state == null || origin == null) return stack;
            int q = CropQuality.compute(ctx.getLevel(), BlockPos.containing(origin), state);
            return Quality.set(stack, q);
        }

        @Override
        public MapCodec<CropQualityFunction> codec() { return CODEC; }

        @Override
        protected void validateCustom(ValidationContext ctx) {}
    }

    private ModLootFunctions() {}
}
