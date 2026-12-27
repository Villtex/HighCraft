package de.highcraft.registry;

import de.highcraft.HighCraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;

import java.util.Map;

/** Lab protective gear: gas mask and hazmat suit. */
public final class ModArmorMaterials {
    public static final ArmorMaterial GAS_MASK = new ArmorMaterial(12,
            Map.of(ArmorType.HELMET, 1, ArmorType.CHESTPLATE, 1, ArmorType.LEGGINGS, 1, ArmorType.BOOTS, 1, ArmorType.BODY, 1),
            8, SoundEvents.ARMOR_EQUIP_LEATHER, 0.0f, 0.0f, ItemTags.REPAIRS_LEATHER_ARMOR,
            ResourceKey.create(EquipmentAssets.ROOT_ID, HighCraft.id("gas_mask")));

    public static final ArmorMaterial HAZMAT = new ArmorMaterial(12,
            Map.of(ArmorType.HELMET, 1, ArmorType.CHESTPLATE, 4, ArmorType.LEGGINGS, 3, ArmorType.BOOTS, 1, ArmorType.BODY, 4),
            10, SoundEvents.ARMOR_EQUIP_LEATHER, 0.0f, 0.0f, ItemTags.REPAIRS_LEATHER_ARMOR,
            ResourceKey.create(EquipmentAssets.ROOT_ID, HighCraft.id("hazmat")));

    private ModArmorMaterials() {}
}
