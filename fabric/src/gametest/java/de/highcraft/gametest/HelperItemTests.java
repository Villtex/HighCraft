package de.highcraft.gametest;

import de.highcraft.block.entity.SnusCansBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import de.highcraft.drug.DrugType;
import de.highcraft.drug.Quality;
import de.highcraft.item.CaseContents;
import de.highcraft.item.CigarettePackItem;
import de.highcraft.item.EyeDropsItem;
import de.highcraft.menu.FannyPackMenu;
import de.highcraft.phone.Buyer;
import de.highcraft.phone.Contact;
import de.highcraft.phone.Phone;
import de.highcraft.phone.PhoneData;
import de.highcraft.phone.Deal;
import de.highcraft.phone.Deals;
import de.highcraft.phone.MeetingVillager;
import de.highcraft.phone.PhonePayloads.Action;
import de.highcraft.phone.Stranger;
import de.highcraft.item.SnusCanItem;
import de.highcraft.item.SnusRollItem;
import de.highcraft.registry.ModAttachments;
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
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MerchantMenu;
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

/** Fanny pack, dealer phone, eye drops, mushroom chocolate, crack and snus: only the Fabric version has them. */
public class HelperItemTests {
    private static final int HOTBAR = FannyPackMenu.SIZE + 27;

    @GameTest
    public void recipesExist(GameTestHelper helper) {
        for (String name : List.of("fanny_pack", "dealer_phone", "eye_drops", "strain_handbook", "mushroom_chocolate", "nicotine_pouch", "snus_can", "shrink_wrap", "cigarette_pack", "lab/crack", "extracting/nicotine_extract")) {
            var key = ResourceKey.create(Registries.RECIPE, de.highcraft.HighCraft.id(name));
            helper.assertTrue(helper.getLevel().getServer().getRecipeManager().byKey(key).isPresent(), "no recipe " + name);
        }
        helper.succeed();
    }

    // ---------------- Mushroom chocolate, crack, snus ----------------

    /** A right-click with other on the can in the first slot; returns what is on the cursor then. */
    private static ItemStack click(ServerPlayer player, ItemStack can, ItemStack other) {
        player.getInventory().setItem(0, can);
        player.inventoryMenu.setCarried(other);
        player.inventoryMenu.clicked(36, 1, ContainerInput.PICKUP, player);
        return player.inventoryMenu.getCarried();
    }

    private static ItemStack pouches(int count, int quality) { return Quality.set(new ItemStack(ModItems.NICOTINE_POUCH.get(), count), quality); }

    @GameTest
    public void snusCanHoldsPouches(GameTestHelper helper) {
        DrugTests.withPlayer(helper, "hc_snus", player -> {
            ItemStack can = new ItemStack(ModItems.SNUS_CAN.get());
            var data = player.getAttachedOrCreate(ModAttachments.DRUG_DATA);
            player.setItemInHand(InteractionHand.MAIN_HAND, can);
            helper.assertFalse(can.use(player.level(), player, InteractionHand.MAIN_HAND).consumesAction(), "an empty can can be used");
            for (int i = 0; i < 3; i++) helper.assertTrue(click(player, can, pouches(8, i == 2 ? 5 : 3)).isEmpty(), "eight do not fit");
            helper.assertValueEqual(click(player, can, pouches(8, 5)).getCount(), 5, "left on the cursor, the can is full");
            helper.assertValueEqual(SnusCanItem.count(can), 27, "pouches in the can");
            helper.assertValueEqual(click(player, can, new ItemStack(ModItems.JOINT.get())).getItem(), ModItems.SNUS_CAN.get(), "a joint is not a pouch: both change places");
            ItemStack out = click(player, can, ItemStack.EMPTY);
            helper.assertValueEqual(Quality.get(out), 5, "stars of the ones put in last");
            helper.assertValueEqual(SnusCanItem.count(can) + out.getCount(), 27, "pouches altogether");
            click(player, can, out);
            // the can on the cursor collects from a slot
            click(player, can, ItemStack.EMPTY);
            player.getInventory().setItem(1, player.inventoryMenu.getCarried());
            player.inventoryMenu.setCarried(can);
            player.inventoryMenu.clicked(37, 1, ContainerInput.PICKUP, player);
            helper.assertTrue(player.getInventory().getItem(1).isEmpty() && SnusCanItem.count(can) == 27, "not collected: " + player.getInventory().getItem(1));
            player.inventoryMenu.setCarried(ItemStack.EMPTY);
            ServerTests.drink(player, can);
            helper.assertValueEqual(data.doses(DrugType.NICOTINE), 1, "doses of nicotine");
            helper.assertTrue(Math.abs(data.intoxication(data.strongest()) - 7 * 1.6f) < 0.01f, "five stars: " + data.intoxication(data.strongest()));
            helper.assertValueEqual(player.getEffect(ModEffects.NICOTINE_BUZZ.getDelegate()).getAmplifier(), 1, "strength of the buzz");
            for (int i = 0; i < 26; i++) ServerTests.drink(player, can);
            helper.assertTrue(player.getMainHandItem() == can && SnusCanItem.count(can) == 0, "the empty can stays");
            helper.assertValueEqual(data.doses(DrugType.NICOTINE), 27, "doses from a can");
            ServerTests.drink(player, pouches(2, 0));
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "loose pouches left");
            helper.assertValueEqual(data.doses(DrugType.NICOTINE), 28, "doses with the loose one");
        });
    }

    /** Twenty fit in; a right-click takes one into the other hand, the next one smokes it. */
    @GameTest
    public void cigarettePackHoldsTwenty(GameTestHelper helper) {
        DrugTests.withPlayer(helper, "hc_pack", player -> {
            ItemStack pack = new ItemStack(ModItems.CIGARETTE_PACK.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, pack);
            helper.assertFalse(pack.use(player.level(), player, InteractionHand.MAIN_HAND).consumesAction(), "something came out of an empty pack");
            helper.assertTrue(click(player, pack, new ItemStack(ModItems.CIGARETTE.get(), 15)).isEmpty(), "fifteen do not fit");
            helper.assertValueEqual(click(player, pack, Quality.set(new ItemStack(ModItems.CIGARETTE.get(), 8), 5)).getCount(), 3, "left on the cursor, the pack is full");
            helper.assertValueEqual(CaseContents.count(pack), 20, "cigarettes in the pack");
            helper.assertValueEqual(click(player, pack, new ItemStack(ModItems.CIGAR.get())).getItem(), ModItems.CIGARETTE_PACK.get(), "a cigar is no cigarette: both change places");
            player.inventoryMenu.setCarried(ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND, pack);
            use(player);
            helper.assertTrue(player.getOffhandItem().is(ModItems.CIGARETTE.get()) && Quality.get(player.getOffhandItem()) == 5, "in the other hand: " + player.getOffhandItem());
            helper.assertValueEqual(pack.use(player.level(), player, InteractionHand.MAIN_HAND), InteractionResult.PASS, "with a cigarette in the other hand");
            helper.assertValueEqual(CaseContents.count(pack), 19, "cigarettes after one was taken");
            // the other hand is not free: into the inventory
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.LIGHTER.get()));
            use(player);
            helper.assertValueEqual(player.getInventory().countItem(ModItems.CIGARETTE.get()), 1, "cigarettes in the inventory");
            for (int i = 0; i < 30; i++) use(player);
            helper.assertValueEqual(player.getInventory().countItem(ModItems.CIGARETTE.get()), 19, "all of the pack");
            helper.assertTrue(player.getMainHandItem() == pack && CaseContents.count(pack) == 0, "the empty pack stays");
            helper.assertValueEqual(CaseContents.count(CigarettePackItem.full()), 20, "cigarettes in a full pack");
        });
    }

    /** Ten cans become a roll and come out of it as they were. */
    @GameTest
    public void tenCansMakeARoll(GameTestHelper helper) {
        DrugTests.withPlayer(helper, "hc_roll", player -> {
            Inventory inv = player.getInventory();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SHRINK_WRAP.get(), 2));
            for (int i = 1; i <= 9; i++) inv.setItem(i, SnusCanItem.full());
            use(player);
            helper.assertTrue(player.getMainHandItem().getCount() == 2 && inv.countItem(ModItems.SNUS_CAN.get()) == 9, "wrapped with nine cans");
            inv.setItem(10, new ItemStack(ModItems.SNUS_CAN.get()));
            ItemStack good = new ItemStack(ModItems.SNUS_CAN.get());
            SnusCanItem.fill(good, pouches(3, 5));
            inv.setItem(11, good);
            use(player);
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "wrap left");
            helper.assertValueEqual(inv.countItem(ModItems.SNUS_ROLL.get()), 1, "rolls");
            helper.assertValueEqual(inv.countItem(ModItems.SNUS_CAN.get()), 1, "cans left");
            helper.assertValueEqual(SnusCanItem.count(inv.getItem(10)), 0, "the empty can is left over");
            int slot = inv.findSlotMatchingItem(inv.getNonEquipmentItems().stream().filter(s -> s.is(ModItems.SNUS_ROLL.get())).findFirst().orElseThrow());
            ItemStack roll = inv.getItem(slot);
            inv.setItem(slot, ItemStack.EMPTY);
            inv.setItem(10, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND, roll);
            use(player);
            helper.assertValueEqual(inv.countItem(ModItems.SNUS_ROLL.get()), 0, "rolls after opening");
            List<ItemStack> cans = inv.getNonEquipmentItems().stream().filter(s -> s.is(ModItems.SNUS_CAN.get())).toList();
            helper.assertValueEqual(cans.size(), 10, "cans from the roll");
            helper.assertValueEqual(cans.stream().mapToInt(SnusCanItem::count).sum(), 9 * 27 + 3, "pouches from the roll");
            helper.assertTrue(cans.stream().anyMatch(can -> ItemStack.isSameItemSameComponents(can, good) || SnusCanItem.count(can) == 3), "the can with three");
            helper.assertValueEqual(SnusRollItem.cans(new ItemStack(ModItems.SNUS_ROLL.get())).stream().mapToInt(SnusCanItem::count).sum(), 270, "pouches in a new roll");
        });
    }

    /** Sneaking right-click with the stack on the block; x, y, z in pixels from its corner. */
    private static boolean place(GameTestHelper helper, ServerPlayer player, ItemStack stack, BlockPos block, double x, double y, double z, Direction face) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos pos = helper.absolutePos(block);
        Vec3 at = Vec3.atLowerCornerOf(pos).add(x / 16, y / 16, z / 16);
        return stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(at, face, pos, false))).consumesAction();
    }

    @GameTest
    public void cansStandInTheWorld(GameTestHelper helper) {
        BlockPos floor = new BlockPos(4, 1, 4), pos = floor.above();
        helper.setBlock(floor, Blocks.STONE);
        DrugTests.withPlayer(helper, "hc_place", player -> {
            ItemStack can = new ItemStack(ModItems.SNUS_CAN.get());
            SnusCanItem.fill(can, pouches(4, 5));
            ItemStack roll = new ItemStack(ModItems.SNUS_ROLL.get());
            helper.assertFalse(place(helper, player, can.copy(), floor, 4, 16, 4, Direction.UP), "placed without sneaking");
            player.setShiftKeyDown(true);
            helper.assertFalse(place(helper, player, can.copy(), floor, 4, 8, 0, Direction.NORTH), "placed on a wall");
            helper.assertTrue(place(helper, player, can.copy(), floor, 4, 16, 4, Direction.UP), "first can");
            helper.assertTrue(player.getMainHandItem().isEmpty(), "the can is still in the hand");
            VoxelShape shape = helper.getBlockState(pos).getShape(helper.getLevel(), helper.absolutePos(pos));
            helper.assertTrue(shape.bounds().getXsize() < 0.32 && shape.bounds().getYsize() < 0.11 && shape.bounds().minX < 0.1, "hitbox " + shape.bounds());
            helper.assertTrue(place(helper, player, roll.copy(), floor, 12, 16, 12, Direction.UP), "roll beside it");
            helper.assertTrue(place(helper, player, new ItemStack(ModItems.SNUS_CAN.get()), pos, 4, 1.6, 4, Direction.UP), "second can on the first");
            helper.assertFalse(place(helper, player, can.copy(), pos, 12, 16, 12, Direction.UP), "a can on a roll does not fit into the block");
            helper.assertTrue(place(helper, player, can.copy(), pos, 6.5, 1, 4, Direction.EAST), "beside the first can");
            var cans = helper.getBlockEntity(pos, SnusCansBlockEntity.class);
            helper.assertValueEqual(cans.placed().size(), 4, "standing there");
            helper.assertValueEqual(cans.bottom(cans.placed().get(2)), 1.6, "height of the second can");
            // an empty hand takes the lower one, the upper one comes down
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            BlockPos abs = helper.absolutePos(pos);
            BlockHitResult hit = new BlockHitResult(Vec3.atLowerCornerOf(abs).add(1.5 / 16, 0.5 / 16, 4 / 16.0), Direction.WEST, abs, false);
            helper.getBlockState(pos).useWithoutItem(helper.getLevel(), player, hit);
            helper.assertValueEqual(SnusCanItem.count(player.getMainHandItem()), 4, "pouches in the can taken back");
            helper.assertValueEqual(cans.bottom(cans.placed().get(1)), 0.0, "height after that");
            // saved and loaded
            var loaded = new SnusCansBlockEntity(abs, helper.getBlockState(pos));
            loaded.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), cans.saveWithoutMetadata(helper.getLevel().registryAccess())));
            helper.assertTrue(loaded.placed().size() == 3 && loaded.shape().bounds().equals(cans.shape().bounds()), "loaded: " + loaded.placed());
            // without the floor all of them drop
            helper.setBlock(floor, Blocks.AIR);
            helper.assertBlockPresent(Blocks.AIR, pos);
            var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(1.5)).stream().map(ItemEntity::getItem).toList();
            helper.assertValueEqual(drops.stream().filter(s -> s.is(ModItems.SNUS_CAN.get())).mapToInt(ItemStack::getCount).sum(), 2, "cans dropped: " + drops);
            helper.assertValueEqual(drops.stream().filter(s -> s.is(ModItems.SNUS_ROLL.get())).count(), 1L, "rolls dropped: " + drops);
        });
    }

    /** Bottles stand beside each other and beside cans, but not on top; each has a hitbox of its own size. */
    @GameTest
    public void bottlesStandInTheWorld(GameTestHelper helper) {
        BlockPos floor = new BlockPos(4, 1, 4), pos = floor.above();
        helper.setBlock(floor, Blocks.STONE);
        DrugTests.withPlayer(helper, "hc_bottle", player -> {
            helper.assertFalse(place(helper, player, new ItemStack(ModItems.BEER.get(), 3), floor, 4, 16, 4, Direction.UP), "placed without sneaking");
            player.setShiftKeyDown(true);
            ItemStack beer = Quality.set(new ItemStack(ModItems.BEER.get(), 3), 4);
            helper.assertTrue(place(helper, player, beer, floor, 4, 16, 4, Direction.UP), "first bottle");
            helper.assertValueEqual(beer.getCount(), 2, "bottles left in the hand");
            AABB box = helper.getBlockState(pos).getShape(helper.getLevel(), helper.absolutePos(pos)).bounds();
            helper.assertTrue(Math.abs(box.getXsize() - 3 / 16.0) < 0.001 && Math.abs(box.getZsize() - 3 / 16.0) < 0.001 && box.maxY > 0.6 && box.maxY < 0.64, "hitbox " + box);
            helper.assertTrue(place(helper, player, new ItemStack(ModItems.VODKA.get()), pos, 4.5, 9.9, 4, Direction.UP), "a click on the first one");
            helper.assertTrue(place(helper, player, new ItemStack(ModItems.SNUS_CAN.get()), floor, 12, 16, 12, Direction.UP), "a can beside them");
            var cans = helper.getBlockEntity(pos, SnusCansBlockEntity.class);
            helper.assertValueEqual(cans.placed().size(), 3, "standing there");
            for (var one : cans.placed()) helper.assertValueEqual(cans.bottom(one), 0.0, "height of " + one);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            BlockPos abs = helper.absolutePos(pos);
            helper.getBlockState(pos).useWithoutItem(helper.getLevel(), player, new BlockHitResult(Vec3.atLowerCornerOf(abs).add(2.5 / 16, 5 / 16.0, 4 / 16.0), Direction.WEST, abs, false));
            ItemStack taken = player.getMainHandItem();
            helper.assertTrue(taken.is(ModItems.BEER.get()) && taken.getCount() == 1 && Quality.get(taken) == 4, "took " + taken);
            helper.setBlock(pos, Blocks.AIR);
        });
    }

    private static void use(ServerPlayer player) { player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND); }

    /** The glass pipe takes meth first as ever, unless the crack lies in the off hand. */
    @GameTest
    public void crackInTheGlassPipe(GameTestHelper helper) {
        DrugTests.withPlayer(helper, "hc_crack", player -> {
            var data = player.getAttachedOrCreate(ModAttachments.DRUG_DATA);
            player.getInventory().setItem(5, new ItemStack(ModItems.CRYSTAL_METH.get()));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.CRACK.get(), 2));
            ItemStack pipe = new ItemStack(ModItems.GLASS_PIPE.get());
            ServerTests.drink(player, pipe);
            helper.assertValueEqual(data.doses(DrugType.COCAINE), 1, "doses of crack");
            helper.assertValueEqual(player.getOffhandItem().getCount(), 1, "crack left");
            var rush = player.getEffect(ModEffects.RUSH.getDelegate());
            helper.assertTrue(rush != null && rush.getAmplifier() == 2 && rush.getDuration() <= 40 * 20, "rush " + rush);
            player.getInventory().setItem(6, player.getOffhandItem().copy());
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            ServerTests.drink(player, pipe);
            helper.assertValueEqual(data.doses(DrugType.METH), 1, "doses of meth");
            ServerTests.drink(player, pipe);
            helper.assertValueEqual(data.doses(DrugType.COCAINE), 2, "crack from the inventory");
            helper.assertTrue(player.getInventory().getItem(6).isEmpty(), "crack left in the inventory");
        });
    }

    @GameTest
    public void chocolateFeedsAndTrips(GameTestHelper helper) {
        DrugTests.withPlayer(helper, "hc_choc", player -> {
            player.getFoodData().setFoodLevel(10);
            ServerTests.drink(player, new ItemStack(ModItems.MUSHROOM_CHOCOLATE.get(), 2));
            helper.assertValueEqual(player.getFoodData().getFoodLevel(), 14, "food level");
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "bars left");
            helper.assertTrue(player.hasEffect(ModEffects.TRIP.getDelegate()), "no trip");
            helper.assertValueEqual(player.getAttachedOrCreate(ModAttachments.DRUG_DATA).doses(DrugType.PSILOCYBIN), 1, "doses");
        });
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
            Contact unknown = contact(player, Stranger.DEALER.id).orElseThrow();
            helper.assertTrue(unknown.status() == Contact.Status.STRANGER && unknown.unread() == 1, "message of the dealer " + unknown);
            tap(player, Action.Kind.SEND, Stranger.DEALER.id, "who is this");
            helper.assertValueEqual(contact(player, Stranger.DEALER.id).orElseThrow().lines().size(), 1, "no answer possible");
        });
    }

    // ---------------- Meetings ----------------

    private static PhoneData.Talk talk(ServerPlayer player, Stranger stranger) {
        return PhoneData.get(player.level().getServer()).talk(stranger, player.getUUID());
    }

    /** An agreed meeting two blocks from the player. */
    private static BlockPos meet(GameTestHelper helper, ServerPlayer player, Stranger stranger, ItemStack goods, int emeralds, boolean selling, int ticks) {
        BlockPos floor = new BlockPos(5, 1, 3);
        helper.setBlock(floor, net.minecraft.world.level.block.Blocks.STONE);
        BlockPos pos = helper.absolutePos(floor.above());
        talk(player, stranger).deal = new Deal(goods, emeralds, selling, Optional.of(pos), helper.getLevel().getGameTime() + ticks);
        return pos;
    }

    private static Optional<MeetingVillager> stranger(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getEntitiesOfClass(MeetingVillager.class, new net.minecraft.world.phys.AABB(pos).inflate(3)).stream().findFirst();
    }

    @GameTest
    public void strangersWrite(GameTestHelper helper) {
        DrugTests.withPlayer(helper, "hc_text", player -> {
            helper.assertFalse(Deals.propose(player, Stranger.Kind.JUNKIE), "a message without a phone");
            player.getInventory().add(new ItemStack(ModItems.DEALER_PHONE.get()));
            for (Stranger.Kind kind : List.of(Stranger.Kind.JUNKIE, Stranger.Kind.DEALER)) {
                helper.assertTrue(Deals.propose(player, kind), "nobody writes: " + kind);
                Contact c = Phone.contacts(player.level().getServer(), player.getUUID()).stream().filter(x -> Stranger.byId(x.id()).kind == kind).findFirst().orElseThrow();
                Deal deal = c.deal().orElseThrow();
                helper.assertTrue(c.unread() == 1 && deal.meet().isEmpty() && deal.selling() == (kind == Stranger.Kind.DEALER), "deal " + deal);
                helper.assertTrue(deal.emeralds() > 0 && deal.emeralds() <= 64 && deal.goods().getCount() <= deal.goods().getMaxStackSize(), "price " + deal);
            }
            helper.assertFalse(Deals.propose(player, Stranger.Kind.JOBLESS), "a third open deal");
            tap(player, Action.Kind.NO, Stranger.DEALER.id, "");
            helper.assertTrue(contact(player, Stranger.DEALER.id).orElseThrow().deal().isEmpty(), "declined");
            helper.assertTrue(Deals.propose(player, Stranger.Kind.JOBLESS), "room for another one");
        });
    }

    /** He appears, sells to nobody else, pays more for quality, trades once and leaves. */
    @GameTest(maxTicks = 160)
    public void strangerBuysAtTheMeeting(GameTestHelper helper) {
        ServerPlayer player = caller(helper, "hc_meet"), other = DrugTests.join(helper, "hc_meet_other");
        BlockPos pos = meet(helper, player, Stranger.STEVE, new ItemStack(ModItems.COCAINE.get()), 9, false, 2000);
        player.getInventory().add(Quality.set(new ItemStack(ModItems.COCAINE.get(), 3), 5));
        helper.runAfterDelay(45, () -> {
            MeetingVillager steve = stranger(helper, pos).orElseThrow(() -> new AssertionError("nobody came"));
            helper.assertFalse(Phone.buyers(player).stream().anyMatch(b -> b.pos().equals(steve.blockPosition())), "he is no dealer of the price list");
            steve.mobInteract(other, InteractionHand.MAIN_HAND);
            helper.assertFalse(steve.isTrading(), "trades with somebody else");
            steve.mobInteract(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.containerMenu instanceof MerchantMenu, "no trade");
            MerchantMenu menu = (MerchantMenu) player.containerMenu;
            helper.assertValueEqual(menu.getOffers().size(), 1, "trades");
            menu.setSelectionHint(0);
            menu.tryMoveItems(0);
            menu.clicked(2, 0, ContainerInput.QUICK_MOVE, player);
            helper.assertValueEqual(player.getInventory().countItem(Items.EMERALD), 18, "emeralds for one with five stars");
            helper.assertTrue(talk(player, Stranger.STEVE).deal == null, "the deal is still open");
            menu.clicked(2, 0, ContainerInput.QUICK_MOVE, player);
            helper.assertValueEqual(player.getInventory().countItem(Items.EMERALD), 18, "emeralds after a second try");
            player.closeContainer();
            helper.assertValueEqual(player.getInventory().countItem(ModItems.COCAINE.get()), 2, "left over");
        });
        helper.runAfterDelay(110, () -> {
            helper.assertTrue(stranger(helper, pos).isEmpty(), "he is still there");
            DrugTests.leave(helper, "hc_meet");
            DrugTests.leave(helper, "hc_meet_other");
            helper.succeed();
        });
    }

    /** A trap: he draws when the player is there, shoots, can be killed and leaves the Glock behind. */
    @GameTest(maxTicks = 500)
    public void junkieRobsThePlayer(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) helper.setBlock(x, 1, z, net.minecraft.world.level.block.Blocks.STONE);
        ServerPlayer player = caller(helper, "hc_robbed");
        BlockPos pos = meet(helper, player, Stranger.TOOTH, new ItemStack(ModItems.COCAINE.get()), 9, false, 2000);
        talk(player, Stranger.TOOTH).trap = true;
        boolean[] shot = new boolean[1];
        helper.succeedWhen(() -> {
            if (!shot[0]) {
                helper.assertTrue(player.getHealth() < player.getMaxHealth(), "nobody shoots");
                MeetingVillager tooth = stranger(helper, pos).orElseThrow(() -> helper.assertionException("he is gone"));
                helper.assertTrue(tooth.getMainHandItem().is(ModItems.GLOCK.get()) && talk(player, Stranger.TOOTH).deal == null, "Glock or deal");
                tooth.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 100);
                helper.assertFalse(tooth.isAlive(), "he cannot be killed");
                shot[0] = true;
                DrugTests.leave(helper, "hc_robbed");
            }
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(4),
                    e -> e.getItem().is(ModItems.GLOCK.get())).size() == 1, "no Glock left behind");
        });
    }

    /** One trade, at the best price for what the player has: enough of one quality is needed. */
    @GameTest(maxTicks = 80)
    public void strangerPaysForWhatIsThere(GameTestHelper helper) {
        ServerPlayer player = caller(helper, "hc_best");
        BlockPos pos = meet(helper, player, Stranger.JOE, new ItemStack(ModItems.JOINT.get(), 3), 4, false, 2000);
        helper.runAfterDelay(45, () -> {
            MeetingVillager joe = stranger(helper, pos).orElseThrow(() -> new AssertionError("nobody came"));
            int[][] stock = {{0, 0, 4}, {2, 4, 4}, {5, 2, 4}, {3, 1, 4}, {4, 3, 6}, {5, 3, 8}}; // stars, count, price then
            for (int[] s : stock) {
                if (s[1] > 0) player.getInventory().add(Quality.set(new ItemStack(ModItems.JOINT.get(), s[1]), s[0]));
                joe.mobInteract(player, InteractionHand.MAIN_HAND);
                var offers = ((MerchantMenu) player.containerMenu).getOffers();
                helper.assertValueEqual(offers.size(), 1, "trades");
                helper.assertValueEqual(offers.getFirst().getResult().getCount(), s[2], "price after " + s[1] + " more with " + s[0] + " stars");
                player.closeContainer();
            }
            DrugTests.leave(helper, "hc_best");
            helper.succeed();
        });
    }

    /** Too late: he goes and says so. */
    @GameTest(maxTicks = 160)
    public void strangerDoesNotWaitForever(GameTestHelper helper) {
        ServerPlayer player = caller(helper, "hc_late");
        BlockPos pos = meet(helper, player, Stranger.DEALER, new ItemStack(ModItems.JOINT.get(), 6), 8, true, 60);
        helper.runAfterDelay(45, () -> {
            MeetingVillager dealer = stranger(helper, pos).orElseThrow(() -> new AssertionError("nobody came"));
            dealer.mobInteract(player, InteractionHand.MAIN_HAND);
            player.closeContainer();
            helper.assertTrue(dealer.getOffers().size() == 1 && dealer.getOffers().getFirst().getCostA().is(Items.EMERALD)
                    && dealer.getOffers().getFirst().getResult().getCount() == 6, "what he sells");
        });
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(stranger(helper, pos).isEmpty() && talk(player, Stranger.DEALER).deal == null, "he still waits");
            helper.assertValueEqual(contact(player, Stranger.DEALER.id).orElseThrow().lines().size(), 1, "messages");
            DrugTests.leave(helper, "hc_late");
            helper.succeed();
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
        ItemStack good = Quality.set(new ItemStack(ModItems.COCAINE.get(), 2), 4);
        data.talk(Stranger.RITA, a).deal = new Deal(good, 18, false, Optional.of(new BlockPos(1, 64, -3)), 99);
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
        Deal deal = loaded.talk(Stranger.RITA, a).deal;
        helper.assertTrue(deal != null && ItemStack.matches(deal.goods(), good) && deal.emeralds() == 18 && deal.meet().isPresent() && deal.until() == 99, "deal " + deal);
        helper.assertValueEqual(same.messages.size(), PhoneData.MAX_MESSAGES, "messages");
        helper.assertValueEqual(same.unread(b), PhoneData.MAX_MESSAGES + 5, "unread");
        helper.assertValueEqual(same.messages.getLast(), talk.messages.getLast(), "last message");
        helper.succeed();
    }
}
