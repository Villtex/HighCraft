package de.highcraft.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import de.highcraft.client.ClientPhone;
import de.highcraft.client.DrugVisuals;
import de.highcraft.client.screen.FannyPackScreen;
import de.highcraft.client.screen.PhoneScreen;
import de.highcraft.phone.Contact;
import de.highcraft.phone.Phone;
import de.highcraft.phone.PhonePayloads.Action;
import de.highcraft.registry.ModItems;
import de.highcraft.registry.ModVillagers;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;

import java.util.UUID;

/** Fanny pack, phone and eye drops, used with real keys and clicks. A second player without a client answers. */
@SuppressWarnings("UnstableApiUsage")
final class HelperScenes {
    private static final String FRIEND = "Guenther";
    private static final int PHONE_W = 150, PHONE_H = 222;

    private HelperScenes() {}

    static void run(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!ClientTests.wanted("helper")) return;
        ClientTests.scene(context, game, "helper_ground", "time set 6000", "tp @a 0.5 -60 200.5 0 15", "clear @a", "effect clear @a", "fill -3 -60 203 3 -58 209 air",
                "give @a highcraft:fanny_pack[container=[{slot:0,item:{id:\"highcraft:joint\",count:12}},{slot:3,item:{id:\"highcraft:dried_cannabis_bud\",count:40}}]]",
                "give @a highcraft:dealer_phone", "give @a highcraft:eye_drops");
        use(context, 0);
        context.waitForScreen(FannyPackScreen.class);
        ClientTests.scene(context, game, "helper_pack");
        context.setScreen(() -> null);
        phone(context, game);
        drops(context, game);
        game.getServer().runCommand("clear @a");
    }

    private static void use(ClientGameTestContext context, int slot) {
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(slot));
        context.waitTicks(2);
        context.getInput().pressKey(options -> options.keyUse);
    }

    /** x and y as seen from the upper left corner of the phone, in GUI pixels. */
    private static void tap(ClientGameTestContext context, int x, int y) {
        double[] at = context.computeOnClient(mc -> {
            var w = mc.getWindow();
            double scale = w.getGuiScale();
            return new double[]{((w.getGuiScaledWidth() - PHONE_W) / 2 + x) * scale, (Math.max(2, (w.getGuiScaledHeight() - PHONE_H) / 2) + y) * scale};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTick();
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    private static ServerPlayer friend(MinecraftServer server) { return server.getPlayerList().getPlayerByName(FRIEND); }

    private static void friendDoes(TestSingleplayerContext game, Action.Kind kind, String text) {
        game.getServer().runOnServer(server -> {
            UUID me = server.getPlayerList().getPlayers().stream().filter(p -> !p.getPlainTextName().equals(FRIEND)).findFirst().orElseThrow().getUUID();
            Phone.handle(friend(server), new Action(kind, me, text));
        });
    }

    private static void phone(ClientGameTestContext context, TestSingleplayerContext game) {
        game.getServer().runCommand("summon villager 3 -60 212 {NoAI:1b,VillagerData:{profession:\"highcraft:dealer\",level:3,type:\"minecraft:plains\"}}");
        game.getServer().runCommand("summon villager -9 -60 192 {NoAI:1b,VillagerData:{profession:\"highcraft:grower\",level:2,type:\"minecraft:plains\"}}");
        game.getServer().runOnServer(server -> {
            // fixed offers, the rolled ones do not always buy something
            for (Villager v : server.overworld().getEntities(EntityTypes.VILLAGER, v -> true)) {
                boolean dealer = v.getVillagerData().profession().is(ModVillagers.DEALER.getId());
                v.getOffers().clear();
                v.getOffers().add(buys(dealer ? ModItems.JOINT.get() : ModItems.CANNABIS_LEAF.get(), dealer ? 3 : 12, dealer ? 3 : 1));
                if (dealer) v.getOffers().add(buys(ModItems.COCAINE.get(), 1, 7));
                if (dealer) v.getOffers().getLast().setToOutOfStock();
            }
            CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), FRIEND), false);
            ServerPlayer player = new ServerPlayer(server, server.overworld(), cookie.gameProfile(), cookie.clientInformation());
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            new EmbeddedChannel(connection);
            server.getPlayerList().placeNewPlayer(connection, player, cookie);
            player.getInventory().add(new ItemStack(ModItems.DEALER_PHONE.get()));
        });
        context.waitTicks(5);
        use(context, 1);
        context.waitForScreen(PhoneScreen.class);
        ClientTests.scene(context, game, "helper_phone_market");
        tap(context, 125, 206);             // tab "Add"
        ClientTests.scene(context, game, "helper_phone_add");
        tap(context, 60, 44);               // the only player
        context.waitFor(mc -> ClientPhone.visible(mc).stream().anyMatch(c -> c.status() == Contact.Status.OUTGOING), 100);
        friendDoes(game, Action.Kind.ADD, "");
        context.waitFor(mc -> ClientPhone.visible(mc).stream().anyMatch(c -> c.status() == Contact.Status.FRIEND), 100);
        tap(context, 75, 206);              // tab "Chats"
        tap(context, 60, 44);
        context.getInput().typeChars("yo, got any seeds left? the grow tent is empty again");
        context.waitTick();
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitFor(mc -> ClientPhone.visible(mc).stream().anyMatch(c -> c.lines().size() == 1), 100);
        friendDoes(game, Action.Kind.SEND, "sure, meet me at the lab");
        context.waitTicks(10);
        friendDoes(game, Action.Kind.SEND, "bring snacks");
        context.waitFor(mc -> ClientPhone.visible(mc).stream().anyMatch(c -> c.lines().size() == 3 && c.unread() == 0), 100); // read, the chat is open
        ClientTests.scene(context, game, "helper_phone_chat");
        context.setScreen(() -> null);
        friendDoes(game, Action.Kind.SEND, "where are you??");
        game.getServer().runOnServer(server -> {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (!p.getPlainTextName().equals(FRIEND) && !Phone.dealerWrites(p)) throw new AssertionError("no dealer writes");
            }
        });
        context.waitFor(mc -> ClientPhone.unread(mc) == 2, 100);
        context.waitTicks(15);
        ClientTests.scene(context, game, "helper_phone_ring");
        use(context, 1);
        context.waitForScreen(PhoneScreen.class);
        ClientTests.scene(context, game, "helper_phone_chats");
        tap(context, 60, 44);               // the dealer wrote last
        ClientTests.scene(context, game, "helper_phone_dealer");
        context.setScreen(() -> null);
        game.getServer().runOnServer(server -> server.getPlayerList().remove(friend(server)));
        game.getServer().runCommand("kill @e[type=villager]");
    }

    private static MerchantOffer buys(Item item, int count, int emeralds) {
        return new MerchantOffer(new ItemCost(item, count), new ItemStack(Items.EMERALD, emeralds), 16, 2, 0.05f);
    }

    private static void drops(ClientGameTestContext context, TestSingleplayerContext game) {
        DrugVisuals.reset();
        game.getServer().runCommand("effect give @a highcraft:trip 120 1 true");
        context.waitFor(mc -> DrugVisuals.get(DrugVisuals.TRIP, 1f) > 0.75f, 400);
        ClientTests.scene(context, game, "helper_drops_before");
        use(context, 2);
        context.waitFor(mc -> !DrugVisuals.anyActive(), 100);
        ClientTests.scene(context, game, "helper_drops_after");
        context.runOnClient(mc -> {
            if (!mc.player.hasEffect(de.highcraft.registry.ModEffects.TRIP.getDelegate())) throw new AssertionError("the eye drops ended the trip");
        });
        game.getServer().runCommand("effect clear @a");
    }
}
