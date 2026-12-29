package de.highcraft.compat.jei;

import de.highcraft.HighCraft;
import de.highcraft.block.MachineType;
import de.highcraft.drug.Strain;
import de.highcraft.client.screen.MachineScreen;
import de.highcraft.menu.MachineMenu;
import de.highcraft.recipe.GrowingRecipe;
import de.highcraft.recipe.MachineRecipe;
import de.highcraft.registry.ModItems;
import de.highcraft.registry.ModMenus;
import de.highcraft.registry.ModRecipes;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.*;
import net.fabricmc.fabric.api.recipe.v1.sync.SynchronizedRecipes;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.ItemLike;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * JEI integration: own categories for all machines, catalysts, clickable progress arrows,
 * recipe transfer (+ button) and info pages for plants and tools. Entry point jei_mod_plugin in fabric.mod.json.
 */
public class HighCraftJeiPlugin implements IModPlugin {
    public static final IRecipeType<RecipeHolder<MachineRecipe>> DRYING = IRecipeType.create(ModRecipes.DRYING.get());
    public static final IRecipeType<RecipeHolder<MachineRecipe>> GRINDING = IRecipeType.create(ModRecipes.GRINDING.get());
    public static final IRecipeType<RecipeHolder<MachineRecipe>> EXTRACTING = IRecipeType.create(ModRecipes.EXTRACTING.get());
    public static final IRecipeType<RecipeHolder<MachineRecipe>> LAB = IRecipeType.create(ModRecipes.LAB.get());
    public static final IRecipeType<RecipeHolder<MachineRecipe>> PRESSING = IRecipeType.create(ModRecipes.PRESSING.get());
    public static final IRecipeType<RecipeHolder<GrowingRecipe>> GROWING = IRecipeType.create(ModRecipes.GROWING.get());
    public static final IRecipeType<RecipeHolder<MachineRecipe>> REACTING = IRecipeType.create(ModRecipes.REACTING.get());
    public static final IRecipeType<RecipeHolder<MachineRecipe>> CRYSTALLIZING = IRecipeType.create(ModRecipes.CRYSTALLIZING.get());
    public static final IRecipeType<RecipeHolder<MachineRecipe>> PILL_PRESSING = IRecipeType.create(ModRecipes.PILL_PRESSING.get());
    public static final IRecipeType<RecipeHolder<MachineRecipe>> ROSIN_PRESSING = IRecipeType.create(ModRecipes.ROSIN_PRESSING.get());
    public static final IRecipeType<RecipeHolder<MachineRecipe>> BREWING = IRecipeType.create(ModRecipes.BREWING.get());
    public static final IRecipeType<RecipeHolder<MachineRecipe>> FERMENTING = IRecipeType.create(ModRecipes.FERMENTING.get());
    public static final IRecipeType<RecipeHolder<MachineRecipe>> DISTILLING = IRecipeType.create(ModRecipes.DISTILLING.get());
    public static final IRecipeType<RecipeHolder<MachineRecipe>> AGING = IRecipeType.create(ModRecipes.AGING.get());

    public static final IRecipeType<Strain> BREEDING = IRecipeType.create(HighCraft.id("breeding"), Strain.class);

    /** Runtime reference (e.g. for tests or to open recipes from our own GUIs). */
    public static mezz.jei.api.runtime.IJeiRuntime runtime;

    @Override
    public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
    }

    @Override
    public Identifier getPluginUid() {
        return HighCraft.id("jei_plugin");
    }

    /** Strains are items of their own in the list; recipes apply to all of them. */
    @Override
    public void registerItemSubtypes(ISubtypeRegistration reg) {
        for (var item : List.of(ModItems.CANNABIS_SEEDS, ModItems.CANNABIS_BUD, ModItems.JOINT)) {
            reg.registerSubtypeInterpreter(item.get(), (stack, context) -> context == UidContext.Ingredient && Strain.get(stack) != Strain.HEMP ? Strain.get(stack) : null);
        }
    }

    public static IRecipeType<?> typeFor(MachineType machine) {
        return switch (machine) {
            case GRINDER -> GRINDING;
            case EXTRACTOR -> EXTRACTING;
            case LAB -> LAB;
            case PRESS -> PRESSING;
            case GROW_TENT -> GROWING;
            case REACTOR -> REACTING;
            case CRYSTALLIZER -> CRYSTALLIZING;
            case PILL_PRESS -> PILL_PRESSING;
            case ROSIN_PRESS -> ROSIN_PRESSING;
            case BREW_KETTLE -> BREWING;
            case VAT -> FERMENTING;
            case STILL -> DISTILLING;
            case CASK -> AGING;
            case BREEDING_STATION -> BREEDING;
        };
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration reg) {
        IGuiHelper gui = reg.getJeiHelpers().getGuiHelper();
        reg.addRecipeCategories(
                new MachineRecipeCategory(gui, DRYING, MachineRecipe.Kind.DRYING, ModItems.DRYING_RACK.get(), false),
                new MachineRecipeCategory(gui, GRINDING, MachineRecipe.Kind.GRINDING, ModItems.GRINDER.get(), true),
                new MachineRecipeCategory(gui, EXTRACTING, MachineRecipe.Kind.EXTRACTING, ModItems.EXTRACTOR.get(), true),
                new MachineRecipeCategory(gui, LAB, MachineRecipe.Kind.LAB, ModItems.LAB_STATION.get(), true),
                new MachineRecipeCategory(gui, PRESSING, MachineRecipe.Kind.PRESSING, ModItems.PRESS.get(), true),
                new GrowingRecipeCategory(gui, GROWING),
                new MachineRecipeCategory(gui, REACTING, MachineRecipe.Kind.REACTING, ModItems.CHEMICAL_REACTOR.get(), true),
                new MachineRecipeCategory(gui, CRYSTALLIZING, MachineRecipe.Kind.CRYSTALLIZING, ModItems.CRYSTALLIZER.get(), false),
                new MachineRecipeCategory(gui, PILL_PRESSING, MachineRecipe.Kind.PILL_PRESSING, ModItems.PILL_PRESS.get(), true),
                new MachineRecipeCategory(gui, ROSIN_PRESSING, MachineRecipe.Kind.ROSIN_PRESSING, ModItems.ROSIN_PRESS.get(), true),
                new MachineRecipeCategory(gui, BREWING, MachineRecipe.Kind.BREWING, ModItems.BREW_KETTLE.get(), true),
                new MachineRecipeCategory(gui, FERMENTING, MachineRecipe.Kind.FERMENTING, ModItems.FERMENTATION_VAT.get(), false),
                new MachineRecipeCategory(gui, DISTILLING, MachineRecipe.Kind.DISTILLING, ModItems.POT_STILL.get(), true),
                new MachineRecipeCategory(gui, AGING, MachineRecipe.Kind.AGING, ModItems.OAK_CASK.get(), false),
                new BreedingCategory(gui, BREEDING));
    }

    @Override
    public void registerRecipes(IRecipeRegistration reg) {
        if (Minecraft.getInstance().level == null) return;
        SynchronizedRecipes recipes = Minecraft.getInstance().level.recipeAccess().getSynchronizedRecipes();
        reg.addRecipes(DRYING, List.copyOf(recipes.getAllOfType(ModRecipes.DRYING.get())));
        reg.addRecipes(GRINDING, List.copyOf(recipes.getAllOfType(ModRecipes.GRINDING.get())));
        reg.addRecipes(EXTRACTING, List.copyOf(recipes.getAllOfType(ModRecipes.EXTRACTING.get())));
        reg.addRecipes(LAB, List.copyOf(recipes.getAllOfType(ModRecipes.LAB.get())));
        reg.addRecipes(PRESSING, List.copyOf(recipes.getAllOfType(ModRecipes.PRESSING.get())));
        reg.addRecipes(GROWING, List.copyOf(recipes.getAllOfType(ModRecipes.GROWING.get())));
        reg.addRecipes(REACTING, List.copyOf(recipes.getAllOfType(ModRecipes.REACTING.get())));
        reg.addRecipes(CRYSTALLIZING, List.copyOf(recipes.getAllOfType(ModRecipes.CRYSTALLIZING.get())));
        reg.addRecipes(PILL_PRESSING, List.copyOf(recipes.getAllOfType(ModRecipes.PILL_PRESSING.get())));
        reg.addRecipes(ROSIN_PRESSING, List.copyOf(recipes.getAllOfType(ModRecipes.ROSIN_PRESSING.get())));
        reg.addRecipes(BREWING, List.copyOf(recipes.getAllOfType(ModRecipes.BREWING.get())));
        reg.addRecipes(FERMENTING, List.copyOf(recipes.getAllOfType(ModRecipes.FERMENTING.get())));
        reg.addRecipes(DISTILLING, List.copyOf(recipes.getAllOfType(ModRecipes.DISTILLING.get())));
        reg.addRecipes(AGING, List.copyOf(recipes.getAllOfType(ModRecipes.AGING.get())));

        reg.addRecipes(BREEDING, Arrays.stream(Strain.values()).filter(Strain::isCross).toList());

        // Info pages
        info(reg, ModItems.CANNABIS_SEEDS.get(), "cannabis");
        info(reg, ModItems.TOBACCO_SEEDS.get(), "tobacco");
        info(reg, ModItems.COCA_SEEDS.get(), "coca");
        info(reg, ModItems.POPPY_SEEDS.get(), "poppy");
        info(reg, ModItems.RAW_OPIUM.get(), "raw_opium");
        info(reg, ModItems.MUSHROOM_SPORES.get(), "mushroom");
        info(reg, ModItems.FERTILIZER.get(), "fertilizer");
        info(reg, ModItems.ERGOT.get(), "ergot");
        info(reg, ModItems.LSD_BLOTTER.get(), "lsd");
        info(reg, ModItems.GROW_LAMP.get(), "grow_lamp");
        info(reg, ModItems.GROW_TENT.get(), "grow_tent");
        info(reg, ModItems.DRYING_RACK.get(), "drying_rack");
        info(reg, ModItems.BONG.get(), "bong");
        info(reg, ModItems.PRECISION_SCALE.get(), "precision_scale");
        info(reg, ModItems.DRUG_TEST.get(), "drug_test");
        info(reg, ModItems.DETOX_TEA.get(), "detox_tea");
        info(reg, ModItems.CHARCOAL_TABLETS.get(), "charcoal_tablets");
        info(reg, ModItems.LIGHTER.get(), "lighter");
        info(reg, ModItems.SMOKING_PIPE.get(), "smoking_pipe");
        info(reg, ModItems.COCAINE.get(), "addiction");
        info(reg, ModItems.CHEMICAL_REACTOR.get(), "chemical_reactor");
        info(reg, ModItems.CRYSTALLIZER.get(), "crystallizer");
        info(reg, ModItems.PILL_PRESS.get(), "pill_press");
        info(reg, ModItems.ROSIN_PRESS.get(), "rosin_press");
        info(reg, ModItems.ROSIN.get(), "rosin_press");
        info(reg, ModItems.BREEDING_STATION.get(), "breeding_station");
        for (var item : List.of(ModItems.HOP_RHIZOME, ModItems.HOPS, ModItems.HOP_TRELLIS)) info(reg, item.get(), "hops");
        for (var item : List.of(ModItems.VINE_CUTTING, ModItems.GRAPES)) info(reg, item.get(), "grapes");
        for (var item : List.of(ModItems.BEER, ModItems.WINE, ModItems.VODKA, ModItems.SCHNAPPS)) info(reg, item.get(), "alcohol");
        info(reg, ModItems.BREW_KETTLE.get(), "brew_kettle");
        info(reg, ModItems.FERMENTATION_VAT.get(), "fermentation_vat");
        info(reg, ModItems.POT_STILL.get(), "pot_still");
        info(reg, ModItems.OAK_CASK.get(), "oak_cask");
        info(reg, ModItems.FUME_HOOD.get(), "ventilation");
        info(reg, ModItems.EXHAUST_FAN.get(), "ventilation");
        info(reg, ModItems.GAS_MASK.get(), "gas_mask");
        info(reg, ModItems.CRYSTAL_METH.get(), "meth");
        info(reg, ModItems.GLASS_PIPE.get(), "meth");
        for (var pill : List.of(ModItems.ECSTASY_PILL_PINK, ModItems.ECSTASY_PILL_BLUE, ModItems.ECSTASY_PILL_YELLOW, ModItems.ECSTASY_PILL_PURPLE)) {
            info(reg, pill.get(), "ecstasy");
        }
        reg.addItemStackInfo(List.of(new ItemStack(ModItems.GRINDER.get()), new ItemStack(ModItems.EXTRACTOR.get()),
                new ItemStack(ModItems.LAB_STATION.get()), new ItemStack(ModItems.PRESS.get())),
                Component.translatable("jei.highcraft.info.machines"));
    }

    private static void info(IRecipeRegistration reg, ItemLike item, String key) {
        reg.addItemStackInfo(new ItemStack(item), Component.translatable("jei.highcraft.info." + key));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration reg) {
        reg.addCraftingStation(DRYING, ModItems.DRYING_RACK.get());
        reg.addCraftingStation(GRINDING, ModItems.GRINDER.get());
        reg.addCraftingStation(EXTRACTING, ModItems.EXTRACTOR.get());
        reg.addCraftingStation(LAB, ModItems.LAB_STATION.get());
        reg.addCraftingStation(PRESSING, ModItems.PRESS.get());
        reg.addCraftingStation(GROWING, ModItems.GROW_TENT.get());
        reg.addCraftingStation(REACTING, ModItems.CHEMICAL_REACTOR.get());
        reg.addCraftingStation(REACTING, ModItems.FUME_HOOD.get());
        reg.addCraftingStation(CRYSTALLIZING, ModItems.CRYSTALLIZER.get());
        reg.addCraftingStation(PILL_PRESSING, ModItems.PILL_PRESS.get());
        reg.addCraftingStation(ROSIN_PRESSING, ModItems.ROSIN_PRESS.get());
        reg.addCraftingStation(BREWING, ModItems.BREW_KETTLE.get());
        reg.addCraftingStation(FERMENTING, ModItems.FERMENTATION_VAT.get());
        reg.addCraftingStation(DISTILLING, ModItems.POT_STILL.get());
        reg.addCraftingStation(AGING, ModItems.OAK_CASK.get());
        reg.addCraftingStation(BREEDING, ModItems.BREEDING_STATION.get());
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration reg) {
        reg.addGuiContainerHandler(MachineScreen.class, new IGuiContainerHandler<>() {
            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(MachineScreen screen, double mouseX, double mouseY) {
                MachineType m = screen.machine();
                return List.of(IGuiClickableArea.createBasic(m.arrowPos[0], m.arrowPos[1], 24, 17, typeFor(m)));
            }
        });
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration reg) {
        transfer(reg, MachineType.GRINDER, GRINDING);
        transfer(reg, MachineType.EXTRACTOR, EXTRACTING);
        transfer(reg, MachineType.LAB, LAB);
        transfer(reg, MachineType.PRESS, PRESSING);
        transfer(reg, MachineType.REACTOR, REACTING);
        transfer(reg, MachineType.CRYSTALLIZER, CRYSTALLIZING);
        transfer(reg, MachineType.PILL_PRESS, PILL_PRESSING);
        transfer(reg, MachineType.ROSIN_PRESS, ROSIN_PRESSING);
        transfer(reg, MachineType.BREW_KETTLE, BREWING);
        transfer(reg, MachineType.VAT, FERMENTING);
        transfer(reg, MachineType.STILL, DISTILLING);
        transfer(reg, MachineType.CASK, AGING);
        reg.addRecipeTransferHandler(MachineMenu.class, ModMenus.get(MachineType.GROW_TENT), GROWING,
                0, 1, MachineType.GROW_TENT.slotCount(), 36);
    }

    private static void transfer(IRecipeTransferRegistration reg, MachineType m, IRecipeType<RecipeHolder<MachineRecipe>> type) {
        reg.addRecipeTransferHandler(MachineMenu.class, ModMenus.get(m), type, 0, m.inputCount(), m.slotCount(), 36);
    }
}
