package de.highcraft.registry;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

public final class ModCreativeTabs {
    public static final Registrar<CreativeModeTab> TABS = new Registrar<>(BuiltInRegistries.CREATIVE_MODE_TAB);

    public static final Reg<CreativeModeTab> MAIN = TABS.register("main", () -> FabricCreativeModeTab.builder()
            .title(Component.translatable("itemGroup.highcraft"))
            .icon(() -> new ItemStack(ModItems.CANNABIS_BUD.get()))
            .displayItems((params, out) -> ModItems.ITEMS.getEntries().forEach(e -> out.accept(e.get())))
            .build());

    private ModCreativeTabs() {}
}
