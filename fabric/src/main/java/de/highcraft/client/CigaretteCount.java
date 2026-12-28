package de.highcraft.client;

import com.mojang.serialization.MapCodec;
import de.highcraft.item.CaseContents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Property of item models, {@code highcraft:cigarettes}: how many are in the pack (tools/cigarette_pack.py). */
public record CigaretteCount() implements RangeSelectItemModelProperty {
    public static final MapCodec<CigaretteCount> CODEC = MapCodec.unit(new CigaretteCount());

    @Override
    public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) { return CaseContents.count(stack); }

    @Override
    public MapCodec<CigaretteCount> type() { return CODEC; }
}
