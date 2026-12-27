package de.highcraft.registry;

import de.highcraft.HighCraft;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Registers objects under the mod id, with the method names of NeoForge's DeferredRegister. Unlike there it happens at
 * once: the order is the order in which {@link HighCraft} initialises the classes, and an object may only use what stands above it.
 */
public class Registrar<R> {
    private final Registry<R> registry;
    private final List<Reg<? extends R>> entries = new ArrayList<>();

    public Registrar(Registry<R> registry) { this.registry = registry; }

    @SuppressWarnings("unchecked")
    public <T extends R> Reg<T> register(String name, Supplier<? extends T> factory) {
        Identifier id = HighCraft.id(name);
        T value = factory.get();
        Reg<T> reg = new Reg<>(value, (Holder<T>) Registry.registerForHolder(registry, id, value), id);
        entries.add(reg);
        return reg;
    }

    /** In the order of registration. */
    public List<Reg<? extends R>> getEntries() { return entries; }

    /** Loads the class that calls this and with it everything it registers. */
    public void init() {}

    public static final class Blocks extends Registrar<Block> {
        public Blocks() { super(BuiltInRegistries.BLOCK); }

        public <T extends Block> Reg<T> registerBlock(String name, Function<BlockBehaviour.Properties, ? extends T> factory, BlockBehaviour.Properties properties) {
            return register(name, () -> factory.apply(properties.setId(ResourceKey.create(Registries.BLOCK, HighCraft.id(name)))));
        }
    }

    public static final class Items extends Registrar<Item> {
        public Items() { super(BuiltInRegistries.ITEM); }

        public <T extends Item> Reg<T> registerItem(String name, Function<Item.Properties, ? extends T> factory) {
            return register(name, () -> factory.apply(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, HighCraft.id(name)))));
        }

        /** Item of a block: same id, named after the block. */
        public <T extends BlockItem> Reg<T> registerBlockItem(Reg<? extends Block> block, Function<Item.Properties, ? extends T> factory) {
            return registerItem(block.getId().getPath(), p -> factory.apply(p.useBlockDescriptionPrefix()));
        }

        public Reg<BlockItem> registerSimpleBlockItem(Reg<? extends Block> block) {
            return registerBlockItem(block, p -> new BlockItem(block.get(), p));
        }
    }
}
