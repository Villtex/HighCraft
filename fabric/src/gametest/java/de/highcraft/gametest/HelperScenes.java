package de.highcraft.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import de.highcraft.client.ClientPhone;
import de.highcraft.client.DrugVisuals;
import de.highcraft.client.screen.FannyPackScreen;
import de.highcraft.client.screen.PhoneScreen;
import de.highcraft.phone.Contact;
import de.highcraft.phone.Deal;
import de.highcraft.phone.MeetingVillager;
import de.highcraft.phone.Phone;
import de.highcraft.phone.PhonePayloads.Action;
import de.highcraft.registry.ModItems;
import de.highcraft.registry.ModVillagers;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.core.BlockPos;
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
        if (ClientTests.wanted("recipes")) recipes(context, game);
        if (!ClientTests.wanted("helper")) return;
        ClientTests.scene(context, game, "helper_ground", "time set 6000", "tp @a 0.5 -60 200.5 0 15", "clear @a", "effect clear @a", "fill -3 -60 203 3 -58 209 air",
                "give @a highcraft:fanny_pack[container=[{slot:0,item:{id:\"highcraft:joint\",count:12}},{slot:3,item:{id:\"highcraft:dried_cannabis_bud\",count:40}}]]",
                "give @a highcraft:dealer_phone", "give @a highcraft:eye_drops");
        use(context, 0);
        context.waitForScreen(FannyPackScreen.class);
        ClientTests.scene(context, game, "helper_pack");
        context.setScreen(() -> null);
        phone(context, game);
        meeting(context, game);
        drops(context, game);
        game.getServer().runCommand("clear @a");
    }

    /** The first dose: message of the recipe book, and the book itself. */
    private static void recipes(ClientGameTestContext context, TestSingleplayerContext game) {
        game.getServer().runCommand("gamemode survival @a");
        game.getServer().runCommand("give @a highcraft:cannabis_resin 16");
        game.getServer().runCommand("give @a highcraft:cannabis_bud 4");
        game.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            new ItemStack(ModItems.SPACE_COOKIE.get()).finishUsingItem(player.level(), player);
        });
        context.waitTicks(20);
        ClientTests.scene(context, game, "recipes_unlocked");
        context.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        point(context, 26, -13);            // button of the book
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        ClientTests.scene(context, game, "recipes_book");
        point(context, -173, 41);           // last tab: machines
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        point(context, -136 + 25, -40);
        ClientTests.scene(context, game, "recipes_machines");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT); // must do nothing
        context.waitTicks(3);
        point(context, -100, -64);          // search field
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.getInput().typeChars("hash");
        context.waitTicks(3);
        point(context, -173, -67);          // first tab: everything
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        point(context, -136, -40);
        ClientTests.scene(context, game, "recipes_search");
        context.setScreen(() -> null);
        game.getServer().runCommand("gamemode creative @a");
        game.getServer().runCommand("effect clear @a");
    }

    /** Mouse to a place as seen from the middle of the screen, in GUI pixels. */
    private static void point(ClientGameTestContext context, int x, int y) {
        double[] at = context.computeOnClient(mc -> {
            var w = mc.getWindow();
            return new double[]{(w.getGuiScaledWidth() / 2 + x) * w.getGuiScale(), (w.getGuiScaledHeight() / 2 + y) * w.getGuiScale()};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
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

    /** Somebody wants to buy, the player says yes, walks there and trades. */
    private static void meeting(ClientGameTestContext context, TestSingleplayerContext game) {
        if (!ClientTests.wanted("helper_meet")) return;
        game.getServer().runCommand("gamemode survival @a");
        game.getServer().runCommand("give @a highcraft:cocaine[highcraft:quality=5] 8");
        game.getServer().runCommand("give @a highcraft:crystal_meth 8");
        game.getServer().runCommand("give @a highcraft:opium 8");
        game.getServer().runCommand("give @a highcraft:morphine_syringe 8");
        game.getServer().runCommand("give @a highcraft:ecstasy_pill_blue 8");
        game.getServer().runCommand("execute as @a run highcraft text junkie");
        context.waitFor(mc -> ClientPhone.visible(mc).stream().anyMatch(c -> c.deal().isPresent()), 100);
        use(context, 1);
        context.waitForScreen(PhoneScreen.class);
        context.runOnClient(mc -> mc.gui.toastManager().clear()); // advancements for the goods
        tap(context, 60, 44);
        ClientTests.scene(context, game, "helper_meet_offer");
        tap(context, 35, 185);   // "Deal"
        context.waitFor(mc -> ClientPhone.visible(mc).stream().anyMatch(c -> c.deal().flatMap(Deal::meet).isPresent()), 100);
        ClientTests.scene(context, game, "helper_meet_place");
        BlockPos pos = context.computeOnClient(mc -> ClientPhone.visible(mc).stream().flatMap(c -> c.deal().flatMap(Deal::meet).stream()).findFirst().orElseThrow());
        context.setScreen(() -> null);
        context.waitTicks(15);
        ClientTests.scene(context, game, "helper_meet_way");
        // a wall between the player and the meeting point
        game.getServer().runCommand("tp @a " + (pos.getX() + 0.5) + " " + pos.getY() + " " + (pos.getZ() - 14) + " 0 0");
        game.getServer().runCommand("fill " + (pos.getX() - 6) + " " + pos.getY() + " " + (pos.getZ() - 8) + " " + (pos.getX() + 6) + " " + (pos.getY() + 5) + " " + (pos.getZ() - 8) + " stone_bricks");
        context.waitTicks(40);
        ClientTests.scene(context, game, "helper_meet_marker");
        game.getServer().runCommand("fill " + (pos.getX() - 6) + " " + pos.getY() + " " + (pos.getZ() - 8) + " " + (pos.getX() + 6) + " " + (pos.getY() + 5) + " " + (pos.getZ() - 8) + " air");
        game.getServer().runCommand("tp @a " + (pos.getX() + 0.5) + " " + pos.getY() + " " + (pos.getZ() - 1.7) + " 0 5");
        context.waitFor(mc -> mc.level.getEntitiesOfClass(MeetingVillager.class, mc.player.getBoundingBox().inflate(8)).size() == 1, 200);
        context.waitTicks(20);
        ClientTests.scene(context, game, "helper_meet_junkie");
        context.getInput().pressKey(options -> options.keyUse);
        context.waitForScreen(MerchantScreen.class);
        ClientTests.scene(context, game, "helper_meet_trade");
        context.setScreen(() -> null);
        game.getServer().runCommand("gamemode creative @a");
        game.getServer().runCommand("tp @a ~ ~ ~-20"); // or the phone in the hand means the junkie
        context.waitTicks(5);
        game.getServer().runCommand("execute as @a run highcraft text jobless");
        context.waitFor(mc -> ClientPhone.visible(mc).stream().filter(c -> c.deal().isPresent()).count() == 2, 100);
        use(context, 1);
        context.waitForScreen(PhoneScreen.class);
        tap(context, 60, 44);
        tap(context, 35, 185);
        context.waitFor(mc -> ClientPhone.visible(mc).stream().filter(c -> c.deal().flatMap(Deal::meet).isPresent()).count() == 2, 100);
        BlockPos second = context.computeOnClient(mc -> ClientPhone.visible(mc).getFirst().deal().orElseThrow().meet().orElseThrow());
        context.setScreen(() -> null);
        game.getServer().runCommand("tp @a " + (second.getX() + 0.5) + " " + second.getY() + " " + (second.getZ() - 2.2) + " 0 5");
        context.waitTicks(40);
        ClientTests.scene(context, game, "helper_meet_jobless");
        game.getServer().runCommand("tp @a ~ ~ ~-20");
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
