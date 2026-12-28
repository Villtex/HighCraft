package de.highcraft.world;

import de.highcraft.HighCraft;
import de.highcraft.config.HighCraftConfig;
import de.highcraft.drug.Strain;
import de.highcraft.registry.ModItems;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.List;

/**
 * Seeds from grass and ergot from wheat, the loot modifiers of the NeoForge version: our tables {@code inject/*} are rolled on top of
 * the finished drops, whatever a data pack made of the vanilla tables. Cannabis seeds found outdoors belong to the strain of the biome.
 */
public final class LootInjection {
    private static final ResourceKey<LootTable> SHORT_GRASS = table(Identifier.withDefaultNamespace("blocks/short_grass"));
    private static final ResourceKey<LootTable> TALL_GRASS = table(Identifier.withDefaultNamespace("blocks/tall_grass"));
    private static final ResourceKey<LootTable> WHEAT = table(Identifier.withDefaultNamespace("blocks/wheat"));
    private static final ResourceKey<LootTable> WILD_CANNABIS = table(HighCraft.id("blocks/wild_cannabis"));
    private static final ResourceKey<LootTable> GRASS_SEEDS = table(HighCraft.id("inject/grass_seeds"));
    private static final ResourceKey<LootTable> ERGOT = table(HighCraft.id("inject/ergot"));

    private LootInjection() {}

    public static void register() {
        LootTableEvents.MODIFY_DROPS.register(LootInjection::modifyDrops);
    }

    private static void modifyDrops(Holder<LootTable> table, LootContext ctx, List<ItemStack> drops) {
        if (table.is(SHORT_GRASS) || table.is(TALL_GRASS)) {
            ItemInstance tool = ctx.getOptional(LootContextParams.TOOL);
            boolean shears = tool != null && tool.is(Items.SHEARS);
            if (HighCraftConfig.GRASS_DROPS_SEEDS.get() && !shears && ctx.getRandom().nextFloat() < 0.06f) {
                add(GRASS_SEEDS, ctx, drops);
                wildStrain(ctx, drops);
            }
        } else if (table.is(WILD_CANNABIS)) {
            wildStrain(ctx, drops);
        } else if (table.is(WHEAT)) {
            BlockState state = ctx.getOptional(LootContextParams.BLOCK_STATE);
            boolean ripe = state != null && state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == CropBlock.MAX_AGE;
            if (ripe && ctx.getRandom().nextFloat() < 0.05f) add(ERGOT, ctx, drops);
        }
    }

    private static void wildStrain(LootContext ctx, List<ItemStack> drops) {
        var origin = ctx.getOptional(LootContextParams.ORIGIN);
        if (origin == null || ctx.getRandom().nextFloat() >= HighCraftConfig.WILD_STRAIN_CHANCE.get()) return;
        Strain strain = Strain.wildIn(ctx.getLevel().getBiome(BlockPos.containing(origin)));
        for (ItemStack stack : drops) if (stack.is(ModItems.CANNABIS_SEEDS.get())) Strain.set(stack, strain);
    }

    private static void add(ResourceKey<LootTable> table, LootContext ctx, List<ItemStack> drops) {
        ctx.getLevel().getServer().reloadableRegistries().getLootTable(table)
                .getRandomItemsRaw(ctx, LootTable.createStackSplitter(ctx.getLevel(), drops::add));
    }

    private static ResourceKey<LootTable> table(Identifier id) {
        return ResourceKey.create(Registries.LOOT_TABLE, id);
    }
}
