package de.highcraft.registry;

import com.mojang.serialization.MapCodec;
import de.highcraft.config.HighCraftConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

public final class ModLootConditions {
    public static final Registrar<MapCodec<? extends LootItemCondition>> CONDITIONS = new Registrar<>(BuiltInRegistries.LOOT_CONDITION_TYPE);

    /** {@code highcraft:grass_drops_seeds} - the config option of the same name. */
    public static final Reg<MapCodec<GrassDropsSeeds>> GRASS_DROPS_SEEDS = CONDITIONS.register("grass_drops_seeds", () -> GrassDropsSeeds.CODEC);

    public record GrassDropsSeeds() implements LootItemCondition {
        public static final MapCodec<GrassDropsSeeds> CODEC = MapCodec.unit(new GrassDropsSeeds());

        @Override
        public MapCodec<GrassDropsSeeds> codec() { return CODEC; }

        @Override
        public boolean test(LootContext ctx) { return HighCraftConfig.GRASS_DROPS_SEEDS.get(); }

        @Override
        public void validate(ValidationContext ctx) {}

        /** Never constant: the config can change while the game runs. */
        @Override
        public Boolean constantValue(ConstantConditionEvaluationContext ctx) { return null; }
    }

    private ModLootConditions() {}
}
