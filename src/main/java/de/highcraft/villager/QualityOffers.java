package de.highcraft.villager;

import de.highcraft.HighCraft;
import de.highcraft.drug.Quality;
import de.highcraft.registry.ModDataComponents;
import de.highcraft.registry.ModItems;
import de.highcraft.registry.ModVillagers;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Optional;

/**
 * Dealer, chemist and grower pay more for good quality: every offer that buys goods gets companions for 4 stars (+50 %) and
 * 5 stars (+100 %). They are added when a player talks to the villager, so villagers from older worlds have them too, and stand
 * in front of the normal offer - goods put into the trade slots by hand therefore always get the best price.
 */
@EventBusSubscriber(modid = HighCraft.MODID)
public final class QualityOffers {
    /** Goods that can carry quality stars. */
    public static final TagKey<Item> QUALITY_GOODS = TagKey.create(Registries.ITEM, HighCraft.id("quality_goods"));

    private QualityOffers() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide || !(event.getTarget() instanceof Villager villager) || villager.isBaby() || villager.isTrading()) return;
        VillagerProfession p = villager.getVillagerData().getProfession();
        if (p == ModVillagers.DEALER.get() || p == ModVillagers.CHEMIST.get() || p == ModVillagers.GROWER.get()) addTo(villager.getOffers());
    }

    public static void addTo(MerchantOffers offers) {
        for (int i = 0; i < offers.size(); i++) {
            MerchantOffer offer = offers.get(i);
            if (!buysGoods(offer) || qualityOf(offer) > 0) continue;
            offer = updatePrice(offers, i, offer);
            Item item = offer.getItemCostA().itemStack().getItem();
            if (offers.stream().anyMatch(o -> buysGoods(o) && qualityOf(o) > 0 && o.getItemCostA().itemStack().is(item))) continue;
            int price = offer.getResult().getCount();
            for (int stars = 4; stars <= 5; stars++) {                       // 5 stars end up first
                int better = stars == 5 ? price * 2 : price * 3 / 2;
                if (better <= price) continue;
                offers.add(i, premium(offer, item, stars, Math.min(64, better)));
            }
        }
    }

    private static boolean buysGoods(MerchantOffer offer) {
        return offer.getItemCostB().isEmpty() && offer.getResult().is(Items.EMERALD) && offer.getItemCostA().itemStack().is(QUALITY_GOODS);
    }

    private static int qualityOf(MerchantOffer offer) {
        return Quality.get(offer.getItemCostA().itemStack());
    }

    private static MerchantOffer premium(MerchantOffer base, Item item, int stars, int emeralds) {
        ItemCost cost = new ItemCost(item, base.getItemCostA().count()).withComponents(b -> b.expect(ModDataComponents.QUALITY.get(), stars));
        return new MerchantOffer(cost, Optional.empty(), new ItemStack(Items.EMERALD, emeralds), base.getMaxUses(), base.getXp() + 1, 0.05f);
    }

    /** Dealers and chemists from before 1.4.0 still pay the old, far too high prices for ecstasy (3 pills or 2 powder). */
    private static MerchantOffer updatePrice(MerchantOffers offers, int i, MerchantOffer offer) {
        ItemStack cost = offer.getItemCostA().itemStack();
        boolean pills = (cost.is(ModItems.ECSTASY_PILL_PINK.get()) || cost.is(ModItems.ECSTASY_PILL_BLUE.get())) && cost.getCount() < ModTrades.PILLS;
        boolean powder = cost.is(ModItems.MDMA_POWDER.get()) && cost.getCount() < ModTrades.POWDER;
        if (!pills && !powder) return offer;
        MerchantOffer updated = new MerchantOffer(new ItemCost(cost.getItem(), pills ? ModTrades.PILLS : ModTrades.POWDER), Optional.empty(),
                new ItemStack(Items.EMERALD, pills ? ModTrades.PILLS_PRICE : ModTrades.POWDER_PRICE), offer.getUses(), offer.getMaxUses(), offer.getXp(), 0.05f);
        offers.set(i, updated);
        return updated;
    }
}
