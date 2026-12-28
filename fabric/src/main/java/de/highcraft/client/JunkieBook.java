package de.highcraft.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.highcraft.HighCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Content of the junkie's handbook, read from {@code assets/highcraft/junkie_handbook.json}, which {@code tools/junkie_book.py} writes. */
public record JunkieBook(List<Section> sections) {
    private static final Identifier FILE = HighCraft.id("junkie_handbook.json");

    /** A bookmark with its topics. */
    public record Section(String title, ItemStack icon, int color, List<Chapter> chapters) {}
    /** @param line stands below the title */
    public record Chapter(String title, String line, ItemStack icon, List<Block> blocks) {}

    /** A piece of a chapter. */
    public sealed interface Block permits Text, Entry, Recipe, Dose, NextPage {}
    public enum Kind { TEXT, HEADING, FACT, NOTE }
    public record Text(String key, Kind kind) implements Block {}
    /** Something that is found or harvested. */
    public record Entry(ItemStack item, String key) implements Block {}
    /** @param cells what fits into each place, empty for a gap; the places fill rows of the given width */
    public record Recipe(ItemStack station, int time, int width, List<List<ItemStack>> cells, ItemStack result) implements Block {}
    /** Effects of a drug, taken from the item. */
    public record Dose(ItemStack item) implements Block {}
    public record NextPage() implements Block {}

    public static JunkieBook load() {
        try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(FILE)) {
            List<Section> sections = new ArrayList<>();
            for (JsonElement e : GsonHelper.getAsJsonArray(GsonHelper.parse(reader), "sections")) {
                JsonObject section = e.getAsJsonObject();
                List<Chapter> chapters = new ArrayList<>();
                for (JsonElement f : GsonHelper.getAsJsonArray(section, "chapters")) {
                    JsonObject c = f.getAsJsonObject();
                    List<Block> blocks = new ArrayList<>();
                    for (JsonElement b : GsonHelper.getAsJsonArray(c, "blocks")) blocks.add(block(b.getAsJsonObject()));
                    chapters.add(new Chapter(GsonHelper.getAsString(c, "title"), GsonHelper.getAsString(c, "line"), stack(GsonHelper.getAsString(c, "icon"), 1), blocks));
                }
                sections.add(new Section(GsonHelper.getAsString(section, "title"), stack(GsonHelper.getAsString(section, "icon"), 1), 0xFF000000 | GsonHelper.getAsInt(section, "color"), chapters));
            }
            return new JunkieBook(sections);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Block block(JsonObject b) {
        if (b.has("recipe")) return recipe(b.getAsJsonObject("recipe"));
        if (b.has("dose")) return new Dose(stack(b.get("dose").getAsString(), 1));
        if (b.has("item")) return new Entry(stack(b.get("item").getAsString(), 1), b.get("text").getAsString());
        if (b.has("next")) return new NextPage();
        for (Kind kind : Kind.values()) {
            String name = kind.name().toLowerCase(Locale.ROOT);
            if (b.has(name)) return new Text(b.get(name).getAsString(), kind);
        }
        throw new IllegalArgumentException("unknown block " + b);
    }

    private static Recipe recipe(JsonObject r) {
        List<List<ItemStack>> cells = new ArrayList<>();
        for (JsonElement e : GsonHelper.getAsJsonArray(r, "cells")) {
            JsonObject cell = e.getAsJsonObject();
            List<ItemStack> options = new ArrayList<>();
            for (JsonElement o : GsonHelper.getAsJsonArray(cell, "options")) options.addAll(options(o.getAsString(), GsonHelper.getAsInt(cell, "count")));
            cells.add(options);
        }
        return new Recipe(stack(GsonHelper.getAsString(r, "station"), 1), GsonHelper.getAsInt(r, "time"), GsonHelper.getAsInt(r, "width"), cells,
                stack(GsonHelper.getAsString(r, "result"), GsonHelper.getAsInt(r, "count")));
    }

    /** An id, all items of a "#tag", or "water" for a bottle of it. */
    private static List<ItemStack> options(String what, int count) {
        if (what.equals("water")) return List.of(PotionContents.createItemStack(Items.POTION, Potions.WATER));
        if (!what.startsWith("#")) return List.of(stack(what, count));
        List<ItemStack> out = new ArrayList<>();
        for (Holder<Item> item : BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, Identifier.parse(what.substring(1))))) out.add(new ItemStack(item, count));
        return out;
    }

    private static ItemStack stack(String id, int count) { return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)), count); }
}
