package de.highcraft.gametest;

import de.highcraft.item.GunItem;
import de.highcraft.registry.ModDataComponents;
import de.highcraft.registry.ModItems;
import de.highcraft.registry.ModVillagers;
import de.highcraft.villager.ArmedNpcs;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/** The Glock: shots, magazine, switch. */
public class GunTests {
    private static ItemStack glock(int ammo, boolean automatic) {
        ItemStack gun = new ItemStack(ModItems.GLOCK.get());
        gun.set(ModDataComponents.AMMO.get(), ammo);
        if (automatic) gun.set(ModDataComponents.GLOCK_SWITCH.get(), Unit.INSTANCE);
        return gun;
    }

    /** Looks from 4/2/1 to the south. */
    private static Player shooter(GameTestHelper helper, ItemStack gun) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.snapTo(helper.absoluteVec(new Vec3(4.5, 2, 1.5)), 0, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        return player;
    }

    private static LivingEntity target(GameTestHelper helper) {
        LivingEntity target = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(4, 2, 6));
        target.setNoGravity(true);
        return target;
    }

    private static void waited(GameTestHelper helper, ItemStack gun, int ticks) {
        gun.set(ModDataComponents.LAST_SHOT.get(), helper.getLevel().getGameTime() - ticks);
    }

    @GameTest
    public void glockSemiAutomatic(GameTestHelper helper) {
        ItemStack gun = glock(17, false);
        Player player = shooter(helper, gun);
        LivingEntity target = target(helper);
        float health = target.getHealth();
        gun.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(GunItem.ammo(gun), 16, "rounds after one shot");
        helper.assertValueEqual(target.getHealth(), health - GunItem.DAMAGE, "health after one hit");
        helper.assertTrue(player.isUsingItem(), "the trigger is not held");
        waited(helper, gun, 10);
        gun.onUseTick(helper.getLevel(), player, 100);
        helper.assertValueEqual(GunItem.ammo(gun), 16, "rounds after holding the button");
        // the next click, no pause for the target after a hit
        player.stopUsingItem();
        gun.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(target.getHealth(), health - 2 * GunItem.DAMAGE, "health after two hits");
        helper.succeed();
    }

    @GameTest
    public void glockAutomatic(GameTestHelper helper) {
        ItemStack gun = glock(3, true);
        Player player = shooter(helper, gun);
        gun.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        gun.onUseTick(helper.getLevel(), player, 100);
        helper.assertValueEqual(GunItem.ammo(gun), 2, "two shots in the same tick");
        for (int i = 0; i < 4; i++) {
            waited(helper, gun, 1);
            gun.onUseTick(helper.getLevel(), player, 100);
        }
        helper.assertValueEqual(GunItem.ammo(gun), 0, "rounds after holding the button");
        helper.assertTrue(!player.isUsingItem(), "an empty magazine ends the burst");
        helper.succeed();
    }

    /** Sneak + right-click aims and does not shoot, not even when the button is held with the switch; the same again ends it. */
    @GameTest
    public void glockAiming(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (boolean automatic : new boolean[]{false, true}) {
            ItemStack gun = glock(17, automatic);
            Player player = shooter(helper, gun);
            player.setShiftKeyDown(true);
            click(level, player, gun);
            helper.assertTrue(GunItem.isAiming(gun) && GunItem.ammo(gun) == 17, "aiming " + GunItem.isAiming(gun) + " with " + GunItem.ammo(gun));
            player.setShiftKeyDown(false);
            gun.use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(GunItem.isAiming(gun) && GunItem.ammo(gun) == 16, "a shot while aiming: " + GunItem.ammo(gun));
            player.stopUsingItem();
            gun.inventoryTick(level, player, EquipmentSlot.MAINHAND);
            helper.assertTrue(GunItem.isAiming(gun), "stops to aim by itself");
            waited(helper, gun, 20);
            player.setShiftKeyDown(true);
            click(level, player, gun);
            helper.assertTrue(!GunItem.isAiming(gun) && GunItem.ammo(gun) == 16, "still aiming");
            // putting it away and running end it
            for (boolean running : new boolean[]{false, true}) {
                gun.set(ModDataComponents.AIMING.get(), Unit.INSTANCE);
                player.setSprinting(running);
                gun.inventoryTick(level, player, running ? EquipmentSlot.MAINHAND : null);
                helper.assertTrue(!GunItem.isAiming(gun), running ? "aims while running" : "aims in the pocket");
            }
        }
        helper.succeed();
    }

    /** The button is held for a while. */
    private static void click(ServerLevel level, Player player, ItemStack gun) {
        gun.use(level, player, InteractionHand.MAIN_HAND);
        for (int i = 0; i < 10; i++) gun.onUseTick(level, player, 100);
        player.stopUsingItem();
    }

    /** A quarter of the spread. */
    @GameTest
    public void glockAimsBetter(GameTestHelper helper) {
        double[] wide = new double[2];
        for (int aimed = 0; aimed < 2; aimed++) {
            for (int i = 0; i < 200; i++) {
                ItemStack gun = glock(17, true);
                if (aimed == 1) gun.set(ModDataComponents.AIMING.get(), Unit.INSTANCE);
                Player player = shooter(helper, gun);
                Vec3 look = GunItem.direction(player, gun);
                wide[aimed] += look.subtract(player.getLookAngle()).length() / 200;
            }
        }
        helper.assertTrue(wide[1] < wide[0] * 0.4 && wide[1] > 0, "spread " + wide[0] + ", aimed " + wide[1]);
        helper.succeed();
    }

    @GameTest
    public void glockStopsAtWalls(GameTestHelper helper) {
        for (int x = 3; x < 6; x++) for (int y = 2; y < 6; y++) helper.setBlock(x, y, 4, Blocks.STONE);
        Player player = shooter(helper, glock(17, false));
        LivingEntity target = target(helper);
        float health = target.getHealth();
        player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(target.getHealth(), health, "health behind a wall");
        helper.succeed();
    }

    @GameTest
    public void glockReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack gun = glock(0, false);
        Player player = shooter(helper, gun);
        gun.use(level, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(!GunItem.isReloading(gun), "reloads without rounds");
        player.getInventory().add(new ItemStack(ModItems.PISTOL_AMMO.get(), 10));
        gun.set(ModDataComponents.AMMO.get(), 2);
        GunItem.reload(player, gun);
        helper.assertTrue(GunItem.isReloading(gun), "does not reload");
        gun.inventoryTick(level, player, EquipmentSlot.MAINHAND);
        helper.assertValueEqual(GunItem.ammo(gun), 2, "rounds while reloading");
        // putting it away stops it
        gun.inventoryTick(level, player, null);
        helper.assertTrue(!GunItem.isReloading(gun) && GunItem.ammo(gun) == 2, "reloads in the pocket");
        gun.set(ModDataComponents.RELOAD_START.get(), level.getGameTime() - GunItem.RELOAD_TICKS);
        gun.inventoryTick(level, player, EquipmentSlot.MAINHAND);
        helper.assertValueEqual(GunItem.ammo(gun), 12, "rounds after reloading");
        helper.assertValueEqual(player.getInventory().countItem(ModItems.PISTOL_AMMO.get()), 0, "rounds left over");
        helper.succeed();
    }

    @GameTest
    public void glockSwitchOnAndOff(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack gun = glock(7, false), carried = new ItemStack(ModItems.GLOCK_SWITCH.get(), 2);
        SimpleContainer hand = new SimpleContainer(carried), box = new SimpleContainer(gun);
        SlotAccess cursor = SlotAccess.of(() -> hand.getItem(0), stack -> hand.setItem(0, stack));
        Slot slot = new Slot(box, 0, 0, 0, Slot.Section.EQUIPMENT);
        helper.assertTrue(!gun.overrideOtherStackedOnMe(carried, slot, ClickAction.PRIMARY, player, cursor), "left-click must stay free");
        helper.assertTrue(gun.overrideOtherStackedOnMe(carried, slot, ClickAction.SECONDARY, player, cursor), "switch not put on");
        helper.assertTrue(GunItem.isAutomatic(gun) && carried.getCount() == 1, "switch not used up");
        helper.assertTrue(!gun.overrideOtherStackedOnMe(carried, slot, ClickAction.SECONDARY, player, cursor), "second switch");
        helper.assertTrue(gun.overrideOtherStackedOnMe(ItemStack.EMPTY, slot, ClickAction.SECONDARY, player, cursor), "switch not taken off");
        helper.assertTrue(!GunItem.isAutomatic(gun) && hand.getItem(0).is(ModItems.GLOCK_SWITCH.get()), "switch lost");
        helper.assertValueEqual(GunItem.ammo(gun), 7, "rounds");
        helper.succeed();
    }

    @GameTest
    public void glockCrafting(GameTestHelper helper) {
        ItemStack result = craft(helper, 2, List.of(glock(9, false), new ItemStack(ModItems.GLOCK_SWITCH.get())));
        helper.assertTrue(GunItem.isAutomatic(result) && GunItem.ammo(result) == 9, "Glock and switch give " + result);
        helper.assertTrue(craft(helper, 2, List.of(glock(9, true), new ItemStack(ModItems.GLOCK_SWITCH.get()))).isEmpty(), "a second switch is wasted");
        ItemStack i = new ItemStack(Items.IRON_INGOT), b = new ItemStack(Items.CONCRETE.black()), o = ItemStack.EMPTY;
        result = craft(helper, 3, List.of(i, i.copy(), i.copy(), b, new ItemStack(Items.TRIPWIRE_HOOK), new ItemStack(Items.PISTON), o, o, b.copy()));
        helper.assertTrue(result.is(ModItems.GLOCK.get()), "recipe of the Glock gives " + result);
        helper.succeed();
    }

    /** About a quarter of our professions carries one, always the same ones, nobody else. */
    @GameTest
    public void someNpcsAreArmed(GameTestHelper helper) {
        int armed = 0;
        for (int i = 0; i < 10_000; i++) if (ArmedNpcs.isChosen(UUID.randomUUID())) armed++;
        helper.assertTrue(armed > 2200 && armed < 2800, armed + " of 10000 have a Glock");
        Holder<VillagerProfession> farmer = helper.getLevel().registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION).getOrThrow(VillagerProfession.FARMER);
        helper.assertTrue(!ArmedNpcs.isArmed(npc(helper, farmer, true, new BlockPos(2, 2, 2))), "armed farmer");
        helper.assertTrue(!ArmedNpcs.isArmed(npc(helper, ModVillagers.DEALER.getDelegate(), false, new BlockPos(5, 2, 5))), "a dealer who was not chosen");
        helper.assertTrue(ArmedNpcs.isArmed(npc(helper, ModVillagers.GROWER.getDelegate(), true, new BlockPos(5, 2, 2))), "a grower who was chosen");
        helper.succeed();
    }

    private static Villager npc(GameTestHelper helper, Holder<VillagerProfession> job, boolean chosen, BlockPos pos) {
        Villager npc = EntityTypes.VILLAGER.create(helper.getLevel(), EntitySpawnReason.COMMAND);
        UUID id = UUID.randomUUID();
        while (ArmedNpcs.isChosen(id) != chosen) id = UUID.randomUUID();
        npc.setUUID(id);
        npc.snapTo(helper.absoluteVec(Vec3.atBottomCenterOf(pos)));
        npc.setVillagerData(npc.getVillagerData().withProfession(job).withLevel(2));        // level 1 without a workstation loses the profession
        helper.getLevel().addFreshEntity(npc);
        return npc;
    }

    /** The whole way: equips himself, sees the husk, shoots, reloads. The farmer in between is not hurt. */
    @GameTest(maxTicks = 700)
    public void armedNpcDefendsHimself(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) helper.setBlock(x, 1, z, Blocks.STONE);
        Villager dealer = npc(helper, ModVillagers.DEALER.getDelegate(), true, new BlockPos(4, 2, 1));
        LivingEntity farmer = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(4, 2, 4));
        LivingEntity husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new BlockPos(4, 2, 7));
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        husk.setHealth(1000);
        boolean[] seen = new boolean[1];
        helper.onEachTick(() -> seen[0] |= GunItem.isReloading(dealer.getMainHandItem()));
        helper.succeedWhen(() -> {
            helper.assertTrue(husk.getHealth() < 970, "the husk was not hit: " + husk.getHealth());
            helper.assertTrue(seen[0] && GunItem.ammo(dealer.getMainHandItem()) > 0, "not reloaded");
            helper.assertValueEqual(farmer.getHealth(), farmer.getMaxHealth(), "health of the farmer in between");
        });
    }

    /** A guard of the cartel villa: the crossbow becomes a Glock when he is loaded, he shoots, reloads and leaves the other guard alone. */
    @GameTest(maxTicks = 900)
    public void villaGuardShoots(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) helper.setBlock(x, 1, z, Blocks.STONE);
        Pillager guard = EntityTypes.PILLAGER.create(helper.getLevel(), EntitySpawnReason.COMMAND);
        guard.addTag(ArmedNpcs.GUARD);
        guard.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
        guard.snapTo(helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(4, 2, 1))));
        helper.getLevel().addFreshEntity(guard);
        helper.assertTrue(guard.getMainHandItem().is(ModItems.GLOCK.get()), "no Glock but " + guard.getMainHandItem());
        LivingEntity other = helper.spawnWithNoFreeWill(EntityTypes.PILLAGER, new BlockPos(4, 2, 4));
        LivingEntity golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(4, 2, 7));
        golem.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        golem.setHealth(1000);
        boolean[] seen = new boolean[1];
        helper.onEachTick(() -> {
            guard.setTarget(golem);
            seen[0] |= GunItem.isReloading(guard.getMainHandItem());
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(golem.getHealth() < 970, "the golem was not hit: " + golem.getHealth());
            helper.assertTrue(seen[0] && GunItem.ammo(guard.getMainHandItem()) > 0, "not reloaded");
            helper.assertValueEqual(other.getHealth(), other.getMaxHealth(), "health of the guard in between");
        });
    }

    private static ItemStack craft(GameTestHelper helper, int width, List<ItemStack> items) {
        CraftingInput input = CraftingInput.of(width, items.size() / width, items);
        return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(r -> r.value().assemble(input)).orElse(ItemStack.EMPTY);
    }
}
