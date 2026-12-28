package de.highcraft.phone;

import de.highcraft.HighCraft;
import de.highcraft.config.HighCraftConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Everybody who writes without being a player. The order is saved with the messages (the id is the ordinal): only add at the end. */
public enum Stranger {
    DEALER(Kind.DEALER),
    STEVE(Kind.JUNKIE), RITA(Kind.JUNKIE), TOOTH(Kind.JUNKIE),
    JOE(Kind.JOBLESS), BERTA(Kind.JOBLESS), KEVIN(Kind.JOBLESS);

    public enum Kind {
        /** Sells to the player. */
        DEALER(ResourceKey.create(Registries.VILLAGER_PROFESSION, HighCraft.id("dealer"))),
        /** Want to buy something from the player: the hard stuff .. */
        JUNKIE(ResourceKey.create(Registries.VILLAGER_PROFESSION, HighCraft.id("junkie"))),
        /** .. and the light one. */
        JOBLESS(VillagerProfession.NONE);

        public final ResourceKey<VillagerProfession> profession;

        Kind(ResourceKey<VillagerProfession> profession) { this.profession = profession; }

        public boolean enabled() { return this == DEALER ? HighCraftConfig.DEALER_MESSAGES.get() : HighCraftConfig.CUSTOMER_MESSAGES.get(); }

        public List<Stranger> members() { return Arrays.stream(Stranger.values()).filter(s -> s.kind == this).toList(); }
    }

    public final Kind kind;
    public final UUID id = new UUID(0, ordinal());

    Stranger(Kind kind) { this.kind = kind; }

    public static @Nullable Stranger byId(UUID id) {
        for (Stranger s : values()) if (s.id.equals(id)) return s;
        return null;
    }

    public Component displayName() { return Component.translatable("phone.highcraft.name." + ordinal()); }
}
