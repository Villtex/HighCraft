package de.highcraft.registry;

import de.highcraft.HighCraft;
import de.highcraft.drug.PlayerDrugData;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

public final class ModAttachments {
    /**
     * Addiction/tolerance/intoxication per player - kept on death (intoxication is reset on respawn).
     * Read it with {@code player.getAttachedOrCreate(DRUG_DATA)}; the object is changed in place and saved with the player.
     */
    public static final AttachmentType<PlayerDrugData> DRUG_DATA = AttachmentRegistry.create(HighCraft.id("drug_data"),
            b -> b.persistent(PlayerDrugData.CODEC).initializer(PlayerDrugData::new).copyOnDeath());

    private ModAttachments() {}

    /** Loads this class: a type that is unknown when a player is loaded loses its saved data. */
    public static void init() {}
}
