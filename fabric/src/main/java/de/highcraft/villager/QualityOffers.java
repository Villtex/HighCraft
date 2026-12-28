package de.highcraft.villager;

import de.highcraft.HighCraft;
import de.highcraft.drug.Quality;
import de.highcraft.drug.Strain;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.List;
import java.util.Optional;

/**
 * Dealer, chemist and grower pay more for good quality: every offer that buys goods gets companions for 4 stars (+50 %) and
 * 5 stars (+100 %). They are added when a player talks to the villager and stand in front of the normal offer - goods put into
 * the trade slots by hand therefore always get the best price. The normal offers are data ({@code tools/port/trades.py}).
 * Cannabis strains pay by how exotic they are ({@link Strain#price}): there are too many to list them all, so a villager only names
 * the prices for what his customer carries.
 */
public final class QualityOffers {
    /** Goods that can carry quality stars. */
    public static final TagKey<Item> QUALITY_GOODS = TagKey.create(Registries.ITEM, HighCraft.id("quality_goods"));

    private QualityOffers() {}

    /** Runs before the villager opens its menu. */
    public static void register() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!level.isClientSide() && entity instanceof Villager villager) refresh(villager, player);
            return InteractionResult.PASS;
        });
    }

    /** Adds the better prices if they are missing. */
    public static void refresh(Villager villager, Player customer) {
        if (!isTrader(villager) || villager.isTrading()) return;
        addTo(villager.getOffers());
        addStrains(villager.getOffers(), customer.getInventory());
    }

    /**
     * Prices for the strains among the goods. Those of the last customer go, except for used ones: they have to stay until the villager
     * restocks, or he would buy without end.
     */
    public static void addStrains(MerchantOffers offers, Iterable<ItemStack> goods) {
        offers.removeIf(o -> strainOf(o) != Strain.HEMP && o.getUses() == 0);
        for (MerchantOffer base : List.copyOf(offers)) {
            if (!buysAnything(base) || qualityOf(base) > 0 || strainOf(base) != Strain.HEMP || !base.getItemCostA().itemStack().is(Strain.GOODS)) continue;
            Item item = base.getItemCostA().itemStack().getItem();
            for (ItemStack stack : goods) {
                Strain strain = Strain.get(stack);
                if (!stack.is(item) || strain == Strain.HEMP) continue;
                int stars = Quality.get(stack) >= 4 ? Quality.get(stack) : 0;
                if (offers.stream().anyMatch(o -> o.getItemCostA().itemStack().is(item) && strainOf(o) == strain && qualityOf(o) == stars)) continue;
                int price = Math.min(64, Math.round(base.getResult().getCount() * strain.price() * (stars == 5 ? 2f : stars == 4 ? 1.5f : 1f)));
                if (price <= base.getResult().getCount()) continue;
                // the best price first: goods put in by hand get the first offer that fits
                int at = 0;
                while (!offers.get(at).getItemCostA().itemStack().is(item) || !buysAnything(offers.get(at)) || offers.get(at).getResult().getCount() > price) at++;
                offers.add(at, premium(base, item, stars, strain, price));
            }
        }
    }

    private static Strain strainOf(MerchantOffer offer) {
        return Strain.get(offer.getItemCostA().itemStack());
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
            if (!buysGoods(offer) || qualityOf(offer) > 0 || strainOf(offer) != Strain.HEMP) continue;
            Item item = offer.getItemCostA().itemStack().getItem();
            if (offers.stream().anyMatch(o -> buysGoods(o) && qualityOf(o) > 0 && strainOf(o) == Strain.HEMP && o.getItemCostA().itemStack().is(item))) continue;
            int price = offer.getResult().getCount();
            for (int stars = 4; stars <= 5; stars++) {                       // 5 stars end up first
                int better = stars == 5 ? price * 2 : price * 3 / 2;
                if (better <= price) continue;
                offers.add(i, premium(offer, item, stars, Strain.HEMP, Math.min(64, better)));
            }
        }
    }

    private static boolean buysGoods(MerchantOffer offer) {
        return buysAnything(offer) && offer.getItemCostA().itemStack().is(QUALITY_GOODS);
    }

    private static int qualityOf(MerchantOffer offer) {
        return Quality.get(offer.getItemCostA().itemStack());
    }

    private static MerchantOffer premium(MerchantOffer base, Item item, int stars, Strain strain, int emeralds) {
        ItemCost cost = new ItemCost(item, base.getItemCostA().count()).withComponents(b -> {
            if (stars > 0) b.expect(ModDataComponents.QUALITY.get(), stars);
            if (strain != Strain.HEMP) b.expect(ModDataComponents.STRAIN.get(), strain);
            return b;
        });
        return new MerchantOffer(cost, Optional.empty(), new ItemStack(Items.EMERALD, emeralds), base.getMaxUses(), base.getXp() + 1, 0.05f);
    }
}
