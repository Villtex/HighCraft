package de.highcraft.registry;

import de.highcraft.HighCraft;
import de.highcraft.block.Seat;
import de.highcraft.phone.MeetingVillager;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import de.highcraft.power.HangingCable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.npc.villager.Villager;

public final class ModEntities {
    public static final Registrar<EntityType<?>> ENTITIES = new Registrar<>(BuiltInRegistries.ENTITY_TYPE);

    /** Not saved and not summonable: only the dealer phone brings him (phone.Deals). */
    public static final Reg<EntityType<MeetingVillager>> MEETING_VILLAGER = ENTITIES.register("meeting_villager",
            () -> EntityType.Builder.<MeetingVillager>of(MeetingVillager::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(10)
                    .noSave().noSummon().noLootTable().build(ResourceKey.create(Registries.ENTITY_TYPE, HighCraft.id("meeting_villager"))));

    /** Under everybody who sits on furniture (block.SeatBlock). */
    public static final Reg<EntityType<Seat>> SEAT = ENTITIES.register("seat", () -> EntityType.Builder.<Seat>of(Seat::new, MobCategory.MISC).sized(0.5f, 0.05f)
            .passengerAttachments(0f).noLootTable().clientTrackingRange(10).updateInterval(Integer.MAX_VALUE).build(ResourceKey.create(Registries.ENTITY_TYPE, HighCraft.id("seat"))));

    /** power.HangingCableItem */
    public static final Reg<EntityType<HangingCable>> HANGING_CABLE = ENTITIES.register("hanging_cable", () -> EntityType.Builder.<HangingCable>of(HangingCable::new, MobCategory.MISC)
            .sized(0.1f, 0.1f).noSummon().fireImmune().noLootTable().clientTrackingRange(10).updateInterval(Integer.MAX_VALUE).build(ResourceKey.create(Registries.ENTITY_TYPE, HighCraft.id("hanging_cable"))));

    static {
        FabricDefaultAttributeRegistry.register(MEETING_VILLAGER.get(), Villager.createAttributes());
    }

    private ModEntities() {}
}
