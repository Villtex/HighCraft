package de.highcraft.registry;

import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;

/**
 * A registered object, with the method names of NeoForge's DeferredHolder. The value is kept next to the holder,
 * because holders only get theirs when the registries freeze, after all mods have loaded.
 */
public record Reg<T>(T get, Holder<T> getDelegate, Identifier getId) implements Supplier<T> {}
