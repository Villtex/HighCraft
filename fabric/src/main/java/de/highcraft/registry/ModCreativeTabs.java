package de.highcraft.registry;

import de.highcraft.drug.Strain;
import de.highcraft.item.CigarettePackItem;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class ModCreativeTabs {
    public static final Registrar<CreativeModeTab> TABS = new Registrar<>(BuiltInRegistries.CREATIVE_MODE_TAB);

    public static final Reg<CreativeModeTab> MAIN = TABS.register("main", () -> FabricCreativeModeTab.builder()
            .title(Component.translatable("itemGroup.highcraft"))
            .icon(() -> new ItemStack(ModItems.CANNABIS_BUD.get()))
            .displayItems((params, out) -> {
                ModItems.ITEMS.getEntries().forEach(e -> {
                    out.accept(e.get());
                    if (e.get() == ModItems.CIGARETTE_PACK.get()) out.accept(CigarettePackItem.full());
                });
                // at the end, by strain: seeds, bud and joint
                for (Strain s : Strain.values()) {
                    if (s == Strain.HEMP) continue;
                    for (var item : List.of(ModItems.CANNABIS_SEEDS, ModItems.CANNABIS_BUD, ModItems.JOINT)) out.accept(Strain.set(new ItemStack(item.get()), s));
                }
            })
            .build());

    private ModCreativeTabs() {}
}
