package de.highcraft.registry;

import com.google.common.collect.ImmutableSet;
import de.highcraft.HighCraft;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.trading.TradeSet;
import net.minecraft.world.level.block.Block;

public final class ModVillagers {
    public static final Registrar<VillagerProfession> PROFESSIONS = new Registrar<>(BuiltInRegistries.VILLAGER_PROFESSION);

    public static final ResourceKey<PoiType> DEALER_POI = poi("dealer", ModBlocks.PRECISION_SCALE.get());
    public static final ResourceKey<PoiType> GROWER_POI = poi("grower", ModBlocks.DRYING_RACK.get());
    public static final ResourceKey<PoiType> CHEMIST_POI = poi("chemist", ModBlocks.CHEMICAL_REACTOR.get());

    /** Dealer - workstation: precision scale. Buys finished products, sells accessories and rare seeds. */
    public static final Reg<VillagerProfession> DEALER = profession("dealer", DEALER_POI, ImmutableSet.of(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER);

    /** Grower - workstation: drying rack. Buys harvests, sells seeds, fertilizer and growing equipment. */
    public static final Reg<VillagerProfession> GROWER = profession("grower", GROWER_POI,
            ImmutableSet.of(ModItems.CANNABIS_SEEDS.get(), ModItems.TOBACCO_SEEDS.get()), SoundEvents.VILLAGER_WORK_FARMER);

    /**
     * Chemist - workstation: chemical reactor. Sells lab chemicals, glassware and safety gear, buys lab products.
     * Every village drug lab spawns one (see {@code tools/gen_structures.py}).
     */
    public static final Reg<VillagerProfession> CHEMIST = profession("chemist", CHEMIST_POI, ImmutableSet.of(), SoundEvents.VILLAGER_WORK_CLERIC);

    /** No villager becomes one by himself: only the strangers of the dealer phone (phone.Stranger). Only in the Fabric version. */
    public static final Reg<VillagerProfession> JUNKIE = PROFESSIONS.register("junkie", () -> new VillagerProfession(
            Component.translatable("entity.minecraft.villager.highcraft.junkie"), h -> false, h -> false, ImmutableSet.of(), ImmutableSet.of(), null, new Int2ObjectOpenHashMap<>()));

    private static ResourceKey<PoiType> poi(String name, Block block) {
        ResourceKey<PoiType> key = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, HighCraft.id(name));
        PoiTypes.register(key, ImmutableSet.copyOf(block.getStateDefinition().getPossibleStates()), 1, 1);
        return key;
    }

    /** The trades are data: {@code data/highcraft/trade_set/<name>/level_<1..5>.json}. */
    private static Reg<VillagerProfession> profession(String name, ResourceKey<PoiType> poi, ImmutableSet<Item> requestedItems, SoundEvent workSound) {
        Int2ObjectMap<ResourceKey<TradeSet>> trades = new Int2ObjectOpenHashMap<>();
        for (int level = 1; level <= 5; level++) {
            trades.put(level, ResourceKey.create(Registries.TRADE_SET, HighCraft.id(name + "/level_" + level)));
        }
        return PROFESSIONS.register(name, () -> new VillagerProfession(Component.translatable("entity.minecraft.villager.highcraft." + name),
                h -> h.is(poi), h -> h.is(poi), requestedItems, ImmutableSet.of(), workSound, trades));
    }

    private ModVillagers() {}
}
