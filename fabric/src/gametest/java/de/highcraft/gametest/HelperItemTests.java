package de.highcraft.gametest;

import de.highcraft.drug.Quality;
import de.highcraft.item.EyeDropsItem;
import de.highcraft.menu.FannyPackMenu;
import de.highcraft.phone.Buyer;
import de.highcraft.phone.Contact;
import de.highcraft.phone.Phone;
import de.highcraft.phone.PhoneData;
import de.highcraft.phone.PhonePayloads.Action;
import de.highcraft.registry.ModEffects;
import de.highcraft.registry.ModItems;
import de.highcraft.registry.ModVillagers;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.storage.SavedDataStorage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Fanny pack, dealer phone and eye drops: only the Fabric version has them. */
public class HelperItemTests {
    private static final int HOTBAR = FannyPackMenu.SIZE + 27;

    @GameTest
    public void recipesExist(GameTestHelper helper) {
        for (String name : List.of("fanny_pack", "dealer_phone", "eye_drops")) {
            var key = ResourceKey.create(Registries.RECIPE, de.highcraft.HighCraft.id(name));
            helper.assertTrue(helper.getLevel().getServer().getRecipeManager().byKey(key).isPresent(), "no recipe " + name);
        }
        helper.succeed();
    }

    // ---------------- Fanny pack ----------------

    private static FannyPackMenu open(GameTestHelper helper, ServerPlayer player) {
        player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.containerMenu instanceof FannyPackMenu, "the pack does not open");
        return (FannyPackMenu) player.containerMenu;
    }

    private static List<ItemStack> contents(ItemStack pack) {
        return pack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().toList();
    }

    @GameTest
    public void packKeepsOnlyOurGoods(GameTestHelper helper) {
        DrugTests.withPlayer(helper, "hc_pack", player -> {
            Inventory inv = player.getInventory();
            inv.setItem(0, new ItemStack(ModItems.FANNY_PACK.get()));
            inv.setItem(1, new ItemStack(ModItems.JOINT.get(), 5));
            inv.setItem(2, new ItemStack(Items.DIRT, 3));
            inv.setItem(3, new ItemStack(ModItems.FANNY_PACK.get()));
            FannyPackMenu menu = open(helper, player);
            for (int i = 1; i <= 3; i++) menu.clicked(HOTBAR + i, 0, ContainerInput.QUICK_MOVE, player);
            helper.assertTrue(inv.getItem(1).isEmpty() && inv.getItem(2).getCount() == 3 && !inv.getItem(3).isEmpty(), "only the joints belong into the pack");
            player.closeContainer();
            List<ItemStack> kept = contents(inv.getItem(0));
            helper.assertTrue(kept.size() == 1 && kept.getFirst().is(ModItems.JOINT.get()) && kept.getFirst().getCount() == 5, "in the pack: " + kept);
            menu = open(helper, player);
            menu.clicked(0, 0, ContainerInput.QUICK_MOVE, player);
            helper.assertTrue(contents(inv.getItem(0)).isEmpty() && inv.countItem(ModItems.JOINT.get()) == 5, "taken out again");
        });
    }

    /** Whatever is clicked, the open pack stays in the hand, and without it the menu is not valid any more. */
    @GameTest
    public void openPackCannotBeDuplicated(GameTestHelper helper) {
        DrugTests.withPlayer(helper, "hc_dupe", player -> {
            Inventory inv = player.getInventory();
            ItemStack pack = new ItemStack(ModItems.FANNY_PACK.get());
            pack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(ModItems.JOINT.get(), 5))));
            inv.setItem(0, pack);
            FannyPackMenu menu = open(helper, player);
            menu.clicked(HOTBAR, 0, ContainerInput.PICKUP, player);
            menu.clicked(HOTBAR, 0, ContainerInput.QUICK_MOVE, player);
            menu.clicked(HOTBAR, 1, ContainerInput.THROW, player);
            menu.clicked(HOTBAR, 5, ContainerInput.SWAP, player);
            menu.clicked(HOTBAR + 4, 0, ContainerInput.SWAP, player);
            menu.clicked(0, 0, ContainerInput.SWAP, player);
            menu.clicked(HOTBAR, Inventory.SLOT_OFFHAND, ContainerInput.SWAP, player);
            helper.assertTrue(player.getMainHandItem() == pack && menu.getCarried().isEmpty() && menu.stillValid(player), "the pack left the hand");
            helper.assertValueEqual(contents(pack).size(), 1, "stacks in the pack");
            inv.setItem(0, ItemStack.EMPTY); // dropped, dead, taken by a command
            helper.assertFalse(menu.stillValid(player), "menu without its pack");
        });
    }

    // ---------------- Eye drops ----------------

    @GameTest
    public void eyeDropsLeaveTheHigh(GameTestHelper helper) {
        DrugTests.withPlayer(helper, "hc_drops", player -> {
            ItemStack drops = new ItemStack(ModItems.EYE_DROPS.get());
            player.getInventory().setItem(0, drops);
            player.addEffect(new MobEffectInstance(ModEffects.STONED.getDelegate(), 600));
            drops.use(player.level(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.hasEffect(ModEffects.STONED.getDelegate()), "the high is over");
            helper.assertValueEqual(player.getEffect(ModEffects.CLEAR_EYES.getDelegate()).getDuration(), EyeDropsItem.DURATION, "duration");
            helper.assertValueEqual(drops.getDamageValue(), 1, "used up");
        });
    }

    // ---------------- Phone ----------------

    private static void tap(ServerPlayer player, Action.Kind kind, UUID target, String text) { Phone.handle(player, new Action(kind, target, text)); }

    private static Optional<Contact> contact(ServerPlayer player, UUID other) {
        return Phone.contacts(player.level().getServer(), player.getUUID()).stream().filter(c -> c.id().equals(other)).findFirst();
    }

    private static void status(GameTestHelper helper, ServerPlayer player, UUID other, Contact.Status expected) {
        helper.assertValueEqual(contact(player, other).map(Contact::status).orElse(Contact.Status.GONE), expected, "how " + player.getPlainTextName() + " sees it");
    }

    private static ServerPlayer caller(GameTestHelper helper, String name) {
        ServerPlayer player = DrugTests.join(helper, name);
        player.getInventory().add(new ItemStack(ModItems.DEALER_PHONE.get()));
        return player;
    }

    /** Ask, accept, write, also to somebody who has left; the steps are apart because of the pause between two messages. */
    @GameTest(maxTicks = 60)
    public void phoneChat(GameTestHelper helper) {
        ServerPlayer a = caller(helper, "hc_call_a"), b = caller(helper, "hc_call_b");
        UUID ida = a.getUUID(), idb = b.getUUID();
        tap(a, Action.Kind.SEND, idb, "nobody asked");
        helper.assertTrue(contact(b, ida).isEmpty(), "a message without being contacts");
        tap(a, Action.Kind.ADD, idb, "");
        status(helper, a, idb, Contact.Status.OUTGOING);
        status(helper, b, ida, Contact.Status.INCOMING);
        tap(a, Action.Kind.ADD, idb, "");
        status(helper, a, idb, Contact.Status.OUTGOING); // nobody accepts for the other one
        tap(b, Action.Kind.ADD, ida, "");
        status(helper, a, idb, Contact.Status.FRIEND);
        helper.runAfterDelay(8, () -> {
            tap(a, Action.Kind.SEND, idb, "  \u00a7chi\n there ");
            tap(a, Action.Kind.SEND, idb, "too fast");
            Contact seen = contact(b, ida).orElseThrow();
            helper.assertValueEqual(seen.lines().size(), 1, "messages");
            helper.assertValueEqual(seen.lines().getFirst().text().getString(), "chi there", "text without codes");
            helper.assertValueEqual(seen.name(), "hc_call_a", "name");
            helper.assertValueEqual(seen.unread(), 1, "unread");
            tap(b, Action.Kind.READ, ida, "");
            helper.assertValueEqual(contact(b, ida).orElseThrow().unread(), 0, "unread after reading");
            DrugTests.leave(helper, "hc_call_b");
        });
        helper.runAfterDelay(16, () -> {
            tap(a, Action.Kind.SEND, idb, "you there?");
            helper.assertValueEqual(contact(b, ida).orElseThrow().unread(), 1, "message for somebody offline");
            a.getInventory().clearContent();
        });
        helper.runAfterDelay(24, () -> {
            tap(a, Action.Kind.SEND, idb, "without a phone");
            helper.assertValueEqual(contact(b, ida).orElseThrow().lines().size(), 2, "messages");
            ItemStack pack = new ItemStack(ModItems.FANNY_PACK.get());
            pack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(ModItems.DEALER_PHONE.get()))));
            a.getInventory().add(pack);
            helper.assertTrue(Phone.hasPhone(a), "the phone in the pack");
            tap(a, Action.Kind.REMOVE, idb, "");
            helper.assertTrue(contact(a, idb).isEmpty() && contact(b, ida).isEmpty(), "removed for both");
            DrugTests.leave(helper, "hc_call_a");
            helper.succeed();
        });
    }

    /** A "no" stays a "no", and whoever asked is not told. */
    @GameTest(maxTicks = 60)
    public void phoneDecline(GameTestHelper helper) {
        ServerPlayer a = caller(helper, "hc_no_a"), b = caller(helper, "hc_no_b");
        UUID ida = a.getUUID(), idb = b.getUUID();
        tap(a, Action.Kind.ADD, idb, "");
        tap(b, Action.Kind.REMOVE, ida, "");
        status(helper, a, idb, Contact.Status.OUTGOING);
        status(helper, b, ida, Contact.Status.GONE);
        tap(a, Action.Kind.REMOVE, idb, "");
        status(helper, a, idb, Contact.Status.GONE);
        helper.runAfterDelay(8, () -> {
            tap(a, Action.Kind.ADD, idb, "");
            status(helper, b, ida, Contact.Status.GONE);
            tap(a, Action.Kind.REMOVE, idb, "");
            tap(b, Action.Kind.ADD, ida, ""); // a does not want it any more: b has to ask
            status(helper, a, idb, Contact.Status.INCOMING);
            status(helper, b, ida, Contact.Status.OUTGOING);
            tap(a, Action.Kind.ADD, idb, "");
            status(helper, b, ida, Contact.Status.FRIEND);
            DrugTests.leave(helper, "hc_no_a");
            DrugTests.leave(helper, "hc_no_b");
            helper.succeed();
        });
    }

    @GameTest
    public void phoneKnowsPrices(GameTestHelper helper) {
        DrugTests.withPlayer(helper, "hc_price", player -> {
            Villager dealer = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(4, 2, 4));
            dealer.setVillagerData(dealer.getVillagerData().withProfession(ModVillagers.DEALER.getDelegate()).withLevel(1));
            // the rolled offers are not always ones that buy: fixed ones instead
            dealer.getOffers().clear();
            dealer.getOffers().add(new MerchantOffer(new ItemCost(Items.EMERALD, 2), new ItemStack(ModItems.LIGHTER.get()), 8, 2, 0.05f));
            dealer.getOffers().add(new MerchantOffer(new ItemCost(ModItems.JOINT.get(), 3), new ItemStack(Items.EMERALD, 3), 16, 3, 0.05f));
            Buyer buyer = Phone.buyers(player).stream().filter(b -> b.pos().equals(dealer.blockPosition())).findFirst().orElseThrow();
            helper.assertValueEqual(buyer.offers().stream().map(o -> o.goods().getCount() + "x" + Quality.get(o.goods()) + "* " + o.emeralds()).toList(),
                    List.of("3x5* 6", "3x4* 4", "3x0* 3"), "offers with the prices for quality");
            dealer.getOffers().getLast().setToOutOfStock();
            helper.assertTrue(Phone.buyers(player).stream().filter(b -> b.pos().equals(dealer.blockPosition())).findFirst().orElseThrow().offers().getLast().soldOut(), "sold out");
            helper.assertFalse(Phone.dealerWrites(player), "a message without a phone");
            player.getInventory().add(new ItemStack(ModItems.DEALER_PHONE.get()));
            helper.assertTrue(Phone.dealerWrites(player), "no message");
            Contact unknown = contact(player, PhoneData.DEALER).orElseThrow();
            helper.assertTrue(unknown.status() == Contact.Status.DEALER && unknown.unread() == 1, "message of the dealer " + unknown);
            tap(player, Action.Kind.SEND, PhoneData.DEALER, "who is this");
            helper.assertValueEqual(contact(player, PhoneData.DEALER).orElseThrow().lines().size(), 1, "no answer possible");
        });
    }

    /** Written to the disk and read again (Fabric has to accept the missing data fixer), with a message that is a translated text. */
    @GameTest
    public void phoneDataIsSaved(GameTestHelper helper) throws IOException {
        MinecraftServer server = helper.getLevel().getServer();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        PhoneData data = new PhoneData();
        data.rename(a, "Anna");
        PhoneData.Talk talk = data.add(new PhoneData.Talk(a, b, PhoneData.Talk.State.FRIENDS));
        for (int i = 0; i < PhoneData.MAX_MESSAGES + 5; i++) talk.write(a, net.minecraft.network.chat.Component.translatable("phone.highcraft.unread", i));
        Path folder = Files.createTempDirectory("hc_phone");
        try (SavedDataStorage disk = new SavedDataStorage(folder, server.getFixerUpper(), server.registryAccess())) {
            disk.set(PhoneData.TYPE, data);
            disk.saveAndJoin();
        }
        PhoneData loaded;
        try (SavedDataStorage disk = new SavedDataStorage(folder, server.getFixerUpper(), server.registryAccess())) {
            loaded = disk.get(PhoneData.TYPE);
        }
        helper.assertTrue(loaded != null && loaded != data, "nothing was read");
        PhoneData.Talk same = loaded.find(b, a);
        helper.assertValueEqual(loaded.name(a), "Anna", "name");
        helper.assertValueEqual(same.messages.size(), PhoneData.MAX_MESSAGES, "messages");
        helper.assertValueEqual(same.unread(b), PhoneData.MAX_MESSAGES + 5, "unread");
        helper.assertValueEqual(same.messages.getLast(), talk.messages.getLast(), "last message");
        helper.succeed();
    }
}
