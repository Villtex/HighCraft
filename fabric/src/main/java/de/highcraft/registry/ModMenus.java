package de.highcraft.registry;

import de.highcraft.block.MachineType;
import de.highcraft.menu.FannyPackMenu;
import de.highcraft.menu.MachineMenu;
import de.highcraft.power.PowerMenu;
import de.highcraft.power.PowerType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;

import java.util.EnumMap;
import java.util.Map;

public final class ModMenus {
    public static final Registrar<MenuType<?>> MENUS = new Registrar<>(BuiltInRegistries.MENU);

    public static final Reg<MenuType<MachineMenu>> GRINDER = menu(MachineType.GRINDER);
    public static final Reg<MenuType<MachineMenu>> EXTRACTOR = menu(MachineType.EXTRACTOR);
    public static final Reg<MenuType<MachineMenu>> LAB_STATION = menu(MachineType.LAB);
    public static final Reg<MenuType<MachineMenu>> PRESS = menu(MachineType.PRESS);
    public static final Reg<MenuType<MachineMenu>> GROW_TENT = menu(MachineType.GROW_TENT);
    public static final Reg<MenuType<MachineMenu>> CHEMICAL_REACTOR = menu(MachineType.REACTOR);
    public static final Reg<MenuType<MachineMenu>> CRYSTALLIZER = menu(MachineType.CRYSTALLIZER);
    public static final Reg<MenuType<MachineMenu>> PILL_PRESS = menu(MachineType.PILL_PRESS);
    public static final Reg<MenuType<MachineMenu>> ROSIN_PRESS = menu(MachineType.ROSIN_PRESS);
    public static final Reg<MenuType<MachineMenu>> BREW_KETTLE = menu(MachineType.BREW_KETTLE);
    public static final Reg<MenuType<MachineMenu>> FERMENTATION_VAT = menu(MachineType.VAT);
    public static final Reg<MenuType<MachineMenu>> POT_STILL = menu(MachineType.STILL);
    public static final Reg<MenuType<MachineMenu>> OAK_CASK = menu(MachineType.CASK);
    public static final Reg<MenuType<MachineMenu>> BREEDING_STATION = menu(MachineType.BREEDING_STATION);

    public static final Reg<MenuType<FannyPackMenu>> FANNY_PACK = MENUS.register("fanny_pack", () -> new MenuType<>(FannyPackMenu::new, FeatureFlags.VANILLA_SET));

    /** Generator, biogas tank, fuse box. */
    public static final Map<PowerType, Reg<MenuType<PowerMenu>>> POWER = new EnumMap<>(PowerType.class);

    static {
        for (PowerType type : PowerType.values()) {
            if (type.hasMenu()) POWER.put(type, MENUS.register(type.id, () -> new MenuType<>((id, inv) -> PowerMenu.client(type, id, inv), FeatureFlags.VANILLA_SET)));
        }
    }

    private static Reg<MenuType<MachineMenu>> menu(MachineType type) {
        return MENUS.register(type.id, () -> new MenuType<>((id, inv) -> MachineMenu.client(type, id, inv), FeatureFlags.VANILLA_SET));
    }

    public static MenuType<MachineMenu> get(MachineType type) {
        return holder(type).get();
    }

    public static Reg<MenuType<MachineMenu>> holder(MachineType type) {
        return switch (type) {
            case GRINDER -> GRINDER;
            case EXTRACTOR -> EXTRACTOR;
            case LAB -> LAB_STATION;
            case PRESS -> PRESS;
            case GROW_TENT -> GROW_TENT;
            case REACTOR -> CHEMICAL_REACTOR;
            case CRYSTALLIZER -> CRYSTALLIZER;
            case PILL_PRESS -> PILL_PRESS;
            case ROSIN_PRESS -> ROSIN_PRESS;
            case BREW_KETTLE -> BREW_KETTLE;
            case VAT -> FERMENTATION_VAT;
            case STILL -> POT_STILL;
            case CASK -> OAK_CASK;
            case BREEDING_STATION -> BREEDING_STATION;
        };
    }

    public static Block blockFor(MachineType type) {
        return switch (type) {
            case GRINDER -> ModBlocks.GRINDER.get();
            case EXTRACTOR -> ModBlocks.EXTRACTOR.get();
            case LAB -> ModBlocks.LAB_STATION.get();
            case PRESS -> ModBlocks.PRESS.get();
            case GROW_TENT -> ModBlocks.GROW_TENT.get();
            case REACTOR -> ModBlocks.CHEMICAL_REACTOR.get();
            case CRYSTALLIZER -> ModBlocks.CRYSTALLIZER.get();
            case PILL_PRESS -> ModBlocks.PILL_PRESS.get();
            case ROSIN_PRESS -> ModBlocks.ROSIN_PRESS.get();
            case BREW_KETTLE -> ModBlocks.BREW_KETTLE.get();
            case VAT -> ModBlocks.FERMENTATION_VAT.get();
            case STILL -> ModBlocks.POT_STILL.get();
            case CASK -> ModBlocks.OAK_CASK.get();
            case BREEDING_STATION -> ModBlocks.BREEDING_STATION.get();
        };
    }

    private ModMenus() {}
}
