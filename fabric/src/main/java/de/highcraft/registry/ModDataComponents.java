package de.highcraft.registry;

import com.mojang.serialization.Codec;
import de.highcraft.drug.Strain;
import de.highcraft.item.GunItem;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Unit;

public final class ModDataComponents {
    public static final Registrar<DataComponentType<?>> COMPONENTS = new Registrar<>(BuiltInRegistries.DATA_COMPONENT_TYPE);

    /** Quality 1..5 */
    public static final Reg<DataComponentType<Integer>> QUALITY = COMPONENTS.register("quality",
            () -> DataComponentType.<Integer>builder().persistent(Codec.intRange(1, 5)).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    /** Cannabis strain; ordinary hemp has none */
    public static final Reg<DataComponentType<Strain>> STRAIN = COMPONENTS.register("strain",
            () -> DataComponentType.<Strain>builder().persistent(Strain.CODEC).build());

    // ---------------- Glock ----------------
    /** Rounds in the magazine */
    public static final Reg<DataComponentType<Integer>> AMMO = COMPONENTS.register("ammo",
            () -> DataComponentType.<Integer>builder().persistent(Codec.intRange(0, GunItem.MAGAZINE)).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    /** The switch is on the pistol */
    public static final Reg<DataComponentType<Unit>> GLOCK_SWITCH = COMPONENTS.register("glock_switch",
            () -> DataComponentType.<Unit>builder().persistent(Unit.CODEC).networkSynchronized(Unit.STREAM_CODEC).build());
    /** The player looks down the sights; not saved, so nobody aims after loading */
    public static final Reg<DataComponentType<Unit>> AIMING = COMPONENTS.register("aiming",
            () -> DataComponentType.<Unit>builder().networkSynchronized(Unit.STREAM_CODEC).build());
    /** Game time of the last shot and of the start of reloading: the clients draw their animations from them */
    public static final Reg<DataComponentType<Long>> LAST_SHOT = time("last_shot");
    public static final Reg<DataComponentType<Long>> RELOAD_START = time("reload_start");

    // ---------------- Power ----------------
    /** FE in a battery that is an item */
    public static final Reg<DataComponentType<Integer>> STORED_ENERGY = COMPONENTS.register("stored_energy",
            () -> DataComponentType.<Integer>builder().persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    /** The plug where the hanging cable in the hand begins */
    public static final Reg<DataComponentType<GlobalPos>> CABLE_START = COMPONENTS.register("cable_start",
            () -> DataComponentType.<GlobalPos>builder().persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC).build());

    private static Reg<DataComponentType<Long>> time(String name) {
        return COMPONENTS.register(name, () -> DataComponentType.<Long>builder().persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build());
    }

    private ModDataComponents() {}
}
