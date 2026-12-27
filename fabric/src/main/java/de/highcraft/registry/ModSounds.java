package de.highcraft.registry;

import de.highcraft.HighCraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/** Sound events; the files and sounds.json come from tools/gen_sounds.py. */
public final class ModSounds {
    public static final Registrar<SoundEvent> SOUNDS = new Registrar<>(BuiltInRegistries.SOUND_EVENT);

    public static final Reg<SoundEvent> LIGHTER = sound("lighter");
    public static final Reg<SoundEvent> INHALE = sound("inhale");
    public static final Reg<SoundEvent> EXHALE = sound("exhale");
    public static final Reg<SoundEvent> BONG = sound("bong");
    public static final Reg<SoundEvent> COUGH = sound("cough");
    public static final Reg<SoundEvent> SNORT = sound("snort");
    public static final Reg<SoundEvent> SYRINGE = sound("syringe");
    public static final Reg<SoundEvent> HEARTBEAT = sound("heartbeat");
    public static final Reg<SoundEvent> TRIP = sound("trip");

    public static final Reg<SoundEvent> GRINDER = sound("machine.grinder");
    public static final Reg<SoundEvent> EXTRACTOR = sound("machine.extractor");
    public static final Reg<SoundEvent> LAB_STATION = sound("machine.lab_station");
    public static final Reg<SoundEvent> PRESS = sound("machine.press");
    public static final Reg<SoundEvent> CHEMICAL_REACTOR = sound("machine.chemical_reactor");
    public static final Reg<SoundEvent> CRYSTALLIZER = sound("machine.crystallizer");
    public static final Reg<SoundEvent> PILL_PRESS = sound("machine.pill_press");
    public static final Reg<SoundEvent> FAN = sound("machine.fan");

    // Glock (tools/glock.py)
    public static final Reg<SoundEvent> GLOCK_SHOT = sound("glock.shot");
    public static final Reg<SoundEvent> GLOCK_EMPTY = sound("glock.empty");
    public static final Reg<SoundEvent> GLOCK_RELOAD = sound("glock.reload");
    public static final Reg<SoundEvent> GLOCK_ATTACH = sound("glock.attach");

    private static Reg<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(HighCraft.id(name)));
    }

    private ModSounds() {}
}
