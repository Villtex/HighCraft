package de.highcraft.registry;

import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;

public final class ModDataComponents {
    public static final Registrar<DataComponentType<?>> COMPONENTS = new Registrar<>(BuiltInRegistries.DATA_COMPONENT_TYPE);

    /** Quality 1..5 */
    public static final Reg<DataComponentType<Integer>> QUALITY = COMPONENTS.register("quality",
            () -> DataComponentType.<Integer>builder().persistent(Codec.intRange(1, 5)).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    private ModDataComponents() {}
}
