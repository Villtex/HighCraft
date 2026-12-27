package de.highcraft.registry;

import com.mojang.serialization.MapCodec;
import de.highcraft.HighCraft;
import de.highcraft.config.HighCraftConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModLootConditions {
    public static final DeferredRegister<LootItemConditionType> CONDITIONS = DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, HighCraft.MODID);

    /** {@code highcraft:grass_drops_seeds} - the config option of the same name. */
    public static final DeferredHolder<LootItemConditionType, LootItemConditionType> GRASS_DROPS_SEEDS =
            CONDITIONS.register("grass_drops_seeds", () -> new LootItemConditionType(GrassDropsSeeds.CODEC));

    public record GrassDropsSeeds() implements LootItemCondition {
        public static final MapCodec<GrassDropsSeeds> CODEC = MapCodec.unit(new GrassDropsSeeds());

        @Override
        public LootItemConditionType getType() { return GRASS_DROPS_SEEDS.get(); }

        @Override
        public boolean test(LootContext ctx) { return HighCraftConfig.GRASS_DROPS_SEEDS.get(); }
    }

    private ModLootConditions() {}
}
