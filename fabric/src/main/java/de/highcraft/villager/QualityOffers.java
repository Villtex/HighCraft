package de.highcraft.villager;

import de.highcraft.HighCraft;
import de.highcraft.drug.Quality;
import de.highcraft.phone.MeetingVillager;
import de.highcraft.registry.ModDataComponents;
import de.highcraft.registry.ModVillagers;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.Optional;

/**
 * Dealer, chemist and grower pay more for good quality: every offer that buys goods gets companions for 4 stars (+50 %) and
 * 5 stars (+100 %). They are added when a player talks to the villager and stand in front of the normal offer - goods put into
 * the trade slots by hand therefore always get the best price. The normal offers are data ({@code tools/port/trades.py}).
 */
public final class QualityOffers {
    /** Goods that can carry quality stars. */
    public static final TagKey<Item> QUALITY_GOODS = TagKey.create(Registries.ITEM, HighCraft.id("quality_goods"));

    private QualityOffers() {}

    /** Runs before the villager opens its menu. */
    public static void register() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!level.isClientSide() && entity instanceof Villager villager) refresh(villager);
            return InteractionResult.PASS;
        });
    }

    /** Adds the better prices if they are missing. */
    public static void refresh(Villager villager) {
        if (isTrader(villager) && !villager.isTrading()) addTo(villager.getOffers());
    }

    public static boolean isTrader(Villager villager) {
        Holder<VillagerProfession> p = villager.getVillagerData().profession();
        return !villager.isBaby() && !(villager instanceof MeetingVillager) && (p.is(ModVillagers.DEALER.getId()) || p.is(ModVillagers.CHEMIST.getId()) || p.is(ModVillagers.GROWER.getId()));
    }

    /** The villager pays emeralds for something. */
    public static boolean buysAnything(MerchantOffer offer) {
        return offer.getItemCostB().isEmpty() && offer.getResult().is(Items.EMERALD);
    }

    public static void addTo(MerchantOffers offers) {
        for (int i = 0; i < offers.size(); i++) {
            MerchantOffer offer = offers.get(i);
            if (!buysGoods(offer) || qualityOf(offer) > 0) continue;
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
        return buysAnything(offer) && offer.getItemCostA().itemStack().is(QUALITY_GOODS);
    }

    private static int qualityOf(MerchantOffer offer) {
        return Quality.get(offer.getItemCostA().itemStack());
    }

    private static MerchantOffer premium(MerchantOffer base, Item item, int stars, int emeralds) {
        ItemCost cost = new ItemCost(item, base.getItemCostA().count()).withComponents(b -> b.expect(ModDataComponents.QUALITY.get(), stars));
        return new MerchantOffer(cost, Optional.empty(), new ItemStack(Items.EMERALD, emeralds), base.getMaxUses(), base.getXp() + 1, 0.05f);
    }
}
