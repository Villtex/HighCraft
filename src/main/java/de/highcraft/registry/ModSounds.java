package de.highcraft.registry;

import de.highcraft.HighCraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Sound events; the files and sounds.json come from tools/gen_sounds.py. */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, HighCraft.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> LIGHTER = sound("lighter");
    public static final DeferredHolder<SoundEvent, SoundEvent> INHALE = sound("inhale");
    public static final DeferredHolder<SoundEvent, SoundEvent> EXHALE = sound("exhale");
    public static final DeferredHolder<SoundEvent, SoundEvent> BONG = sound("bong");
    public static final DeferredHolder<SoundEvent, SoundEvent> COUGH = sound("cough");
    public static final DeferredHolder<SoundEvent, SoundEvent> SNORT = sound("snort");
    public static final DeferredHolder<SoundEvent, SoundEvent> SYRINGE = sound("syringe");
    public static final DeferredHolder<SoundEvent, SoundEvent> HEARTBEAT = sound("heartbeat");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRIP = sound("trip");

    public static final DeferredHolder<SoundEvent, SoundEvent> GRINDER = sound("machine.grinder");
    public static final DeferredHolder<SoundEvent, SoundEvent> EXTRACTOR = sound("machine.extractor");
    public static final DeferredHolder<SoundEvent, SoundEvent> LAB_STATION = sound("machine.lab_station");
    public static final DeferredHolder<SoundEvent, SoundEvent> PRESS = sound("machine.press");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHEMICAL_REACTOR = sound("machine.chemical_reactor");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRYSTALLIZER = sound("machine.crystallizer");
    public static final DeferredHolder<SoundEvent, SoundEvent> PILL_PRESS = sound("machine.pill_press");
    public static final DeferredHolder<SoundEvent, SoundEvent> FAN = sound("machine.fan");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(HighCraft.id(name)));
    }

    private ModSounds() {}
}
