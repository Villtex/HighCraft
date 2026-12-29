package de.highcraft.gametest;

import com.mojang.authlib.GameProfile;
import de.highcraft.HighCraft;
import de.highcraft.drug.DrugDoses;
import de.highcraft.drug.DrugHandler;
import de.highcraft.drug.DrugType;
import de.highcraft.drug.PlayerDrugData;
import de.highcraft.drug.Withdrawal;
import de.highcraft.lab.LabSafety;
import de.highcraft.recipe.MachineRecipeDisplay;
import de.highcraft.registry.ModAttachments;
import de.highcraft.registry.ModBlocks;
import de.highcraft.registry.ModEffects;
import de.highcraft.registry.ModItems;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.display.RecipeDisplayEntry;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/** Addiction, withdrawal, overdose and what the events do. Expected values come from the 1.21.1 sources, except for addiction and withdrawal. */
public class DrugTests {
    private static final BlockPos FLOOR = new BlockPos(3, 1, 3);

    /** Runs the test with a player who is really on the server (ticks, has a connection), and removes them afterwards. */
    static void withPlayer(GameTestHelper helper, String name, Consumer<ServerPlayer> test) {
        ServerPlayer player = join(helper, name);
        try {
            test.accept(player);
        } finally {
            leave(helper, name);
        }
        helper.succeed();
    }

    static ServerPlayer join(GameTestHelper helper, String name) {
        MinecraftServer server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket()); // before that nothing can hurt them
        player.setGameMode(GameType.SURVIVAL);
        helper.setBlock(FLOOR, Blocks.STONE);
        Vec3 pos = helper.absoluteVec(Vec3.atBottomCenterOf(FLOOR.above()));
        player.snapTo(pos.x, pos.y, pos.z);
        return player;
    }

    static void leave(GameTestHelper helper, String name) {
        var list = helper.getLevel().getServer().getPlayerList();
        list.remove(list.getPlayerByName(name)); // a respawn replaces the object
    }

    private static PlayerDrugData data(Player player) { return player.getAttachedOrCreate(ModAttachments.DRUG_DATA); }

    private static void near(GameTestHelper helper, float value, float expected, String name) {
        helper.assertTrue(Math.abs(value - expected) < 0.001f, name + " is " + value + " instead of " + expected);
    }

    private static void amplifier(GameTestHelper helper, LivingEntity entity, Holder<MobEffect> effect, int expected) {
        MobEffectInstance instance = entity.getEffect(effect);
        helper.assertTrue(instance != null, "no effect " + effect.getRegisteredName());
        helper.assertValueEqual(instance.getAmplifier(), expected, "amplifier of " + effect.getRegisteredName());
    }

    /** Once a second everything decays, called by the event and not by the test. */
    @GameTest(maxTicks = 80)
    public void playersTickOnceASecond(GameTestHelper helper) {
        PlayerDrugData data = data(join(helper, "hc_tick"));
        data.setIntoxication(DrugType.Family.OPIATE, 50);
        data.setTolerance(DrugType.LSD, 0.5f);
        data.setAddiction(DrugType.METH, 10);
        data.setSober(DrugType.METH, 1000);
        data.setAddiction(DrugType.COCAINE, 10); // taken just now: the addiction stays
        helper.runAfterDelay(60, () -> {
            leave(helper, "hc_tick");
            near(helper, data.intoxication(data.strongest()), 50 - 3 * 0.5f, "intoxication after 3 seconds");
            near(helper, data.tolerance(DrugType.LSD), 0.5f - 3 * 0.0005f, "tolerance after 3 seconds");
            near(helper, data.addiction(DrugType.METH), 10 - 3 * 0.01f, "addiction after 3 seconds");
            near(helper, data.addiction(DrugType.COCAINE), 10, "addiction while still using");
            helper.succeed();
        });
    }

    /** The first drug, whichever it is, puts all recipes of the mod into the recipe book, those of the machines too. */
    @GameTest
    public void firstDoseUnlocksRecipes(GameTestHelper helper) {
        withPlayer(helper, "hc_recipes", player -> {
            var ours = helper.getLevel().getServer().getRecipeManager().getRecipes().stream()
                    .filter(r -> r.id().identifier().getNamespace().equals("highcraft")).toList();
            long machines = ours.stream().filter(r -> r.value().isSpecial()).count();
            helper.assertTrue(machines > 20 && ours.size() - machines > 40, ours.size() + " recipes, " + machines + " of machines");
            for (var r : ours) {
                List<RecipeDisplayEntry> shown = new ArrayList<>();
                helper.getLevel().getServer().getRecipeManager().listDisplaysForRecipe(r.id(), shown::add);
                helper.assertTrue(shown.size() == 1 && shown.getFirst().display() instanceof MachineRecipeDisplay == r.value().isSpecial(), "picture of " + r.id());
            }
            helper.assertTrue(ours.stream().noneMatch(r -> player.getRecipeBook().contains(r.id())), "known before the first dose");
            new ItemStack(ModItems.CIGARETTE.get()).finishUsingItem(helper.getLevel(), player);
            var missing = ours.stream().filter(r -> !player.getRecipeBook().contains(r.id())).map(r -> r.id().identifier()).toList();
            helper.assertTrue(missing.isEmpty(), "not unlocked: " + missing);
        });
    }

    /** "Bist du schon high?" comes with the first weed, eaten or smoked, and not with tobacco. */
    @GameTest
    public void firstHigh(GameTestHelper helper) {
        var advancement = helper.getLevel().getServer().getAdvancements().get(HighCraft.id("first_high"));
        helper.assertTrue(advancement != null, "there is no such advancement");
        for (Item weed : List.of(ModItems.JOINT.get(), ModItems.SPACE_COOKIE.get(), ModItems.HASHISH.get())) {
            String name = "hc_high_" + weed.getDescriptionId().length();
            ServerPlayer player = join(helper, name);
            try {
                new ItemStack(ModItems.CIGARETTE.get()).finishUsingItem(helper.getLevel(), player);
                helper.assertTrue(!player.getAdvancements().getOrStartProgress(advancement).isDone(), "high from a cigarette");
                new ItemStack(weed).finishUsingItem(helper.getLevel(), player);
                helper.assertTrue(player.getAdvancements().getOrStartProgress(advancement).isDone(), "not high from " + weed);
            } finally {
                leave(helper, name);
            }
        }
        helper.succeed();
    }

    /** Craving, rise, worst point, fading, end: nicotine starts after 6 minutes and lasts 12. */
    @GameTest
    public void withdrawal(GameTestHelper helper) {
        withPlayer(helper, "hc_withdrawal", player -> {
            PlayerDrugData data = data(player);
            DrugType drug = DrugType.NICOTINE;
            data.setAddiction(drug, 100);
            data.setSober(drug, 100);
            phase(helper, data, drug, Withdrawal.Phase.SATISFIED);
            data.setSober(drug, 300);
            phase(helper, data, drug, Withdrawal.Phase.CRAVING);
            data.setSober(drug, 6 * 60 - 2);
            DrugHandler.tickPlayer(player);
            helper.assertTrue(!player.hasEffect(ModEffects.WITHDRAWAL.getDelegate()), "withdrawal too early");
            DrugHandler.tickPlayer(player);
            phase(helper, data, drug, Withdrawal.Phase.RISING);
            amplifier(helper, player, ModEffects.WITHDRAWAL.getDelegate(), 0);
            near(helper, Withdrawal.severity(data, drug), 0.35f * 0.65f * data.addiction(drug) / 100, "strength at the start");
            data.setSober(drug, 6 * 60 + 216);
            DrugHandler.tickPlayer(player);
            phase(helper, data, drug, Withdrawal.Phase.WORST);
            amplifier(helper, player, ModEffects.WITHDRAWAL.getDelegate(), 2);
            float worst = Withdrawal.severity(data, drug);
            // detox tea makes it easier, but neither ends it nor cures the addiction
            float addiction = data.addiction(drug);
            ServerTests.drink(player, new ItemStack(ModItems.DETOX_TEA.get()));
            near(helper, data.addiction(drug), addiction, "addiction after detox tea");
            near(helper, Withdrawal.severity(data, drug), worst / 2, "strength with detox tea");
            DrugHandler.tickPlayer(player);
            amplifier(helper, player, ModEffects.WITHDRAWAL.getDelegate(), 1);
            near(helper, data.addiction(drug), addiction - 0.06f, "addiction one second after the tea");
            data.setRelief(0);
            data.setSober(drug, 6 * 60 + 600);
            DrugHandler.tickPlayer(player);
            phase(helper, data, drug, Withdrawal.Phase.FADING);
            amplifier(helper, player, ModEffects.WITHDRAWAL.getDelegate(), 0);
            data.setSober(drug, 18 * 60);
            phase(helper, data, drug, Withdrawal.Phase.OVER);
            near(helper, Withdrawal.severity(data, drug), 0, "strength afterwards");
            // LSD never causes one, and a new dose ends it at once
            data.setAddiction(DrugType.LSD, 100);
            data.setSober(DrugType.LSD, 25 * 60);
            phase(helper, data, DrugType.LSD, Withdrawal.Phase.NONE);
            data.setSober(drug, 6 * 60 + 216);
            DrugHandler.tickPlayer(player);
            helper.assertTrue(player.hasEffect(ModEffects.WITHDRAWAL.getDelegate()), "no withdrawal");
            DrugHandler.consume(player, DrugDoses.CIGARETTE.get(), 1f);
            helper.assertTrue(!player.hasEffect(ModEffects.WITHDRAWAL.getDelegate()), "withdrawal after a cigarette");
        });
    }

    private static void phase(GameTestHelper helper, PlayerDrugData data, DrugType type, Withdrawal.Phase expected) {
        helper.assertValueEqual(Withdrawal.phase(data, type), expected, type + " after " + data.sober(type) + " s");
    }

    /** One whole withdrawal in fast motion: it ends by itself, the addiction is weaker, and the forecast of the report was right. */
    @GameTest
    public void coldTurkey(GameTestHelper helper) {
        withPlayer(helper, "hc_turkey", player -> {
            PlayerDrugData data = data(player);
            for (DrugType drug : DrugType.values()) {
                if (drug.withdrawalLength() == 0) continue;
                data.reset();
                data.setAddiction(drug, 100);
                data.setSober(drug, drug.cravingDelay());
                int forecast = Withdrawal.remaining(data, drug), seconds = 0;
                while (Withdrawal.phase(data, drug).isWithdrawal() && seconds < 5000) {
                    DrugHandler.tickPlayer(player);
                    seconds++;
                }
                helper.assertTrue(Math.abs(seconds - forecast) <= 2, drug + ": " + seconds + " s instead of " + forecast);
                helper.assertTrue(data.addiction(drug) < 100 - 0.029f * seconds, drug + " did not get weaker");
            }
        });
    }

    /** Weaker than the tea: a third less in the blood, half of a crash, a short relief, and a pause until the next one. */
    @GameTest
    public void charcoalTablets(GameTestHelper helper) {
        withPlayer(helper, "hc_charcoal", player -> {
            PlayerDrugData data = data(player);
            data.setIntoxication(DrugType.Family.OPIATE, 120);
            data.setIntoxication(DrugType.Family.ALCOHOL, 60);
            player.addEffect(new MobEffectInstance(ModEffects.CRASH.getDelegate(), 1000, 1));
            ItemStack tablets = new ItemStack(ModItems.CHARCOAL_TABLETS.get(), 2);
            ServerTests.drink(player, tablets);
            near(helper, data.intoxication(DrugType.Family.OPIATE), 80, "opiates left");
            near(helper, data.intoxication(DrugType.Family.ALCOHOL), 40, "alcohol left");
            helper.assertValueEqual(player.getEffect(ModEffects.CRASH.getDelegate()).getDuration(), 500, "crash left");
            amplifier(helper, player, ModEffects.CRASH.getDelegate(), 1);
            helper.assertTrue(data.relief() == 180 && data.pendingCrash() == 0 && tablets.getCount() == 1, "relief " + data.relief() + ", tablets " + tablets);
            helper.assertTrue(player.getCooldowns().isOnCooldown(tablets), "the next one at once");
            data.setRelief(500);
            ServerTests.drink(player, tablets);
            helper.assertValueEqual(data.relief(), 500, "relief of the tea before");
        });
    }

    /** Trying something twice never ends in a withdrawal, not even the worst; using it all the time does. */
    @GameTest
    public void addictionTakesAHabit(GameTestHelper helper) {
        withPlayer(helper, "hc_habit", player -> {
            PlayerDrugData data = data(player);
            for (var drug : List.of(DrugDoses.GLASS_PIPE_METH, DrugDoses.CRYSTAL_METH, DrugDoses.GLASS_PIPE_CRACK, DrugDoses.COCAINE, DrugDoses.MORPHINE, DrugDoses.BONG_OPIUM, DrugDoses.PIPE_OPIUM,
                    DrugDoses.ECSTASY, DrugDoses.VODKA, DrugDoses.CIGARETTE, DrugDoses.JOINT)) {
                DrugType type = drug.get().type();
                data.reset();
                int needed = 0;
                while (data.addiction(type) < Withdrawal.MIN_ADDICTION && needed < 50) {
                    DrugHandler.consume(player, drug.get(), 1f);
                    needed++;
                }
                helper.assertTrue(needed >= 3 && needed <= 20, needed + " doses of " + type + " make addicted");
                helper.assertTrue(needed >= 4 || type == DrugType.METH, type + " is too fast: " + needed);
            }
        });
    }

    /** A dose now and then counts half, regular use fully, and whoever was addicted before gets there twice as fast. */
    @GameTest
    public void relapseAndRelatedDrugs(GameTestHelper helper) {
        withPlayer(helper, "hc_relapse", player -> {
            PlayerDrugData data = data(player);
            float dose = DrugDoses.CIGARETTE.get().addiction() * DrugType.NICOTINE.addictiveness();
            DrugHandler.consume(player, DrugDoses.CIGARETTE.get(), 1f);
            near(helper, data.addiction(DrugType.NICOTINE), dose / 2 / 8, "after the first one");
            for (int i = 0; i < 7; i++) data.addDose(DrugType.NICOTINE);                 // from the eighth on they count fully
            data.setAddiction(DrugType.NICOTINE, 10);
            DrugHandler.consume(player, DrugDoses.CIGARETTE.get(), 1f);
            near(helper, data.addiction(DrugType.NICOTINE), 10 + dose * 1.1f, "regular use");
            data.setAddiction(DrugType.NICOTINE, 10);
            data.setSober(DrugType.NICOTINE, 13 * 60);
            DrugHandler.consume(player, DrugDoses.CIGARETTE.get(), 1f);
            near(helper, data.addiction(DrugType.NICOTINE), 10 + dose / 2 * 1.1f, "after a long break");
            data.setAddiction(DrugType.NICOTINE, 80);
            data.setAddiction(DrugType.NICOTINE, 10);
            DrugHandler.consume(player, DrugDoses.CIGARETTE.get(), 1f);
            near(helper, data.addiction(DrugType.NICOTINE), 10 + 2 * dose * 1.1f, "relapse");
            // LSD and mushrooms share half of the tolerance, nicotine has nothing to do with them
            data.setTolerance(DrugType.NICOTINE, 0);
            data.setTolerance(DrugType.LSD, 0.8f);
            near(helper, data.effectiveTolerance(DrugType.PSILOCYBIN), 0.4f, "tolerance of mushrooms after LSD");
            helper.assertTrue(data.effectiveTolerance(DrugType.NICOTINE) == 0, "LSD changed the tolerance of nicotine");
        });
    }

    @GameTest
    public void overdose(GameTestHelper helper) {
        withPlayer(helper, "hc_overdose", player -> {
            PlayerDrugData data = data(player);
            data.setIntoxication(DrugType.Family.OPIATE, 100);
            DrugHandler.tickPlayer(player); // 99.5 after the decay
            helper.assertTrue(!player.hasEffect(ModEffects.OVERDOSE.getDelegate()), "overdose below 100");
            data.setIntoxication(DrugType.Family.OPIATE, 101);
            DrugHandler.tickPlayer(player);
            amplifier(helper, player, ModEffects.OVERDOSE.getDelegate(), 0);
            data.setIntoxication(DrugType.Family.OPIATE, 145);
            DrugHandler.tickPlayer(player);
            amplifier(helper, player, ModEffects.OVERDOSE.getDelegate(), 2);
            float health = player.getHealth();
            ModEffects.OVERDOSE.get().applyEffectTick(player.level(), player, 2);
            helper.assertValueEqual(player.getHealth(), health - 3, "health after one hit of the overdose");
            data.setIntoxication(DrugType.Family.OPIATE, 171);
            DrugHandler.tickPlayer(player);
            helper.assertTrue(player.isDeadOrDying(), "survived a lethal dose");
        });
    }

    /** Opium and mushrooms have nothing to do with each other, cocaine and meth do. */
    @GameTest
    public void onlyRelatedDrugsAddUp(GameTestHelper helper) {
        withPlayer(helper, "hc_mixed", player -> {
            PlayerDrugData data = data(player);
            for (int i = 0; i < 3; i++) {
                DrugHandler.consume(player, DrugDoses.PIPE_OPIUM.get(), 1f);
                DrugHandler.consume(player, DrugDoses.DRIED_MAGIC_MUSHROOM.get(), 1f);
                DrugHandler.consume(player, DrugDoses.JOINT.get(), 1f);
                DrugHandler.consume(player, DrugDoses.VODKA.get(), 1f);
            }
            float all = 0;
            for (DrugType.Family f : DrugType.Family.values()) all += data.intoxication(f);
            helper.assertTrue(all > DrugHandler.LETHAL_THRESHOLD, "too little for this test: " + all);
            DrugHandler.tickPlayer(player);
            helper.assertTrue(!player.isDeadOrDying() && !player.hasEffect(ModEffects.OVERDOSE.getDelegate()), "different drugs add up: " + all);

            data.reset();
            DrugHandler.consume(player, DrugDoses.COCAINE.get(), 1.6f);
            DrugHandler.consume(player, DrugDoses.CRYSTAL_METH.get(), 1.6f);
            DrugHandler.tickPlayer(player);
            helper.assertTrue(player.hasEffect(ModEffects.OVERDOSE.getDelegate()), "cocaine and meth do not add up: " + data.intoxication(DrugType.Family.STIMULANT));
        });
    }

    /** The crash comes when the high runs out or milk ends it, not when a command removes it. */
    @GameTest
    public void hangoverAfterTheHigh(GameTestHelper helper) {
        withPlayer(helper, "hc_hangover", player -> {
            PlayerDrugData data = data(player);
            player.addEffect(new MobEffectInstance(ModEffects.RUSH.getDelegate(), 1000, 1));
            player.addEffect(new MobEffectInstance(ModEffects.EUPHORIA.getDelegate(), 1000, 0));
            player.removeAllEffects();
            helper.assertValueEqual(data.pendingCrash(), 0, "pending crash after removing the effects");

            player.addEffect(new MobEffectInstance(ModEffects.RUSH.getDelegate(), 2, 1));
            player.addEffect(new MobEffectInstance(ModEffects.METH_HIGH.getDelegate(), 2, 0));
            for (int i = 0; i < 3; i++) player.doTick();
            helper.assertTrue(!player.hasEffect(ModEffects.RUSH.getDelegate()), "the rush did not run out");
            helper.assertValueEqual(data.pendingCrash(), 2, "pending crash");
            helper.assertValueEqual(data.pendingComedown(), 1, "pending comedown");
            DrugHandler.tickPlayer(player);
            amplifier(helper, player, ModEffects.CRASH.getDelegate(), 1);
            amplifier(helper, player, ModEffects.COMEDOWN.getDelegate(), 0);
            helper.assertValueEqual(data.pendingCrash(), 0, "pending crash after it came");

            player.addEffect(new MobEffectInstance(ModEffects.EUPHORIA.getDelegate(), 1000, 2));
            ServerTests.drink(player, new ItemStack(Items.MILK_BUCKET));
            helper.assertTrue(!player.hasEffect(ModEffects.EUPHORIA.getDelegate()), "milk did not end the euphoria");
            helper.assertValueEqual(data.pendingComedown(), 3, "pending comedown after milk");
        });
    }

    @GameTest
    public void noSleepOnMeth(GameTestHelper helper) {
        withPlayer(helper, "hc_sleep", player -> {
            BlockPos bed = FLOOR.above();
            helper.setBlock(bed.relative(Direction.SOUTH), Blocks.STONE);
            helper.setBlock(bed, Blocks.BED.white());
            BlockState state = helper.getBlockState(bed);
            BedRule always = new BedRule(BedRule.Rule.ALWAYS, BedRule.Rule.ALWAYS, false, false, Optional.empty());
            player.addEffect(new MobEffectInstance(ModEffects.METH_HIGH.getDelegate(), 1000));
            var result = player.startSleepInBed((AbstractBedBlock) state.getBlock(), state, always, helper.absolutePos(bed));
            helper.assertTrue(result.left().isPresent() && result.left().get().message() != null
                    && result.left().get().message().toString().contains("too_wired"), "slept on meth: " + result);
            helper.assertTrue(player.getRespawnConfig() != null, "the bed did not set the spawn point");
            player.removeEffect(ModEffects.METH_HIGH.getDelegate());
            result = player.startSleepInBed((AbstractBedBlock) state.getBlock(), state, always, helper.absolutePos(bed));
            helper.assertTrue(result.right().isPresent(), "cannot sleep without meth: " + result);
            player.stopSleepInBed(true, true);
            player.addEffect(new MobEffectInstance(ModEffects.WITHDRAWAL.getDelegate(), 1000, 1));
            result = player.startSleepInBed((AbstractBedBlock) state.getBlock(), state, always, helper.absolutePos(bed));
            helper.assertTrue(result.left().isPresent(), "slept during a serious withdrawal");
        });
    }

    /** Death clears the intoxication, but not the addiction. Coming back from the End changes nothing. */
    @GameTest
    public void respawn(GameTestHelper helper) {
        withPlayer(helper, "hc_respawn", player -> {
            PlayerDrugData data = data(player);
            data.setAddiction(DrugType.OPIATES, 33);
            data.setTolerance(DrugType.OPIATES, 0.4f);
            data.setIntoxication(DrugType.Family.OPIATE, 90);
            data.setPendingCrash(1);
            data.setPendingComedown(1);
            var list = helper.getLevel().getServer().getPlayerList();
            player = list.respawn(player, true, Entity.RemovalReason.CHANGED_DIMENSION);
            near(helper, data(player).intoxication(data(player).strongest()), 90, "intoxication after the End");
            helper.assertValueEqual(data(player).pendingCrash(), 1, "pending crash after the End");
            player = list.respawn(player, false, Entity.RemovalReason.KILLED);
            near(helper, data(player).intoxication(data(player).strongest()), 0, "intoxication after death");
            helper.assertValueEqual(data(player).pendingCrash() + data(player).pendingComedown(), 0, "pending effects after death");
            near(helper, data(player).addiction(DrugType.OPIATES), 33, "addiction after death");
            near(helper, data(player).tolerance(DrugType.OPIATES), 0.4f, "tolerance after death");
        });
    }

    @GameTest
    public void commands(GameTestHelper helper) {
        withPlayer(helper, "hc_command", player -> {
            MinecraftServer server = helper.getLevel().getServer();
            run(server, "highcraft addiction hc_command meth 42.5");
            near(helper, data(player).addiction(DrugType.METH), 42.5f, "addiction set by the command");
            run(server, "highcraft addiction hc_command opiates 50 12");
            helper.assertValueEqual(data(player).sober(DrugType.OPIATES), 12 * 60, "seconds without opiates");
            run(server, "highcraft addiction hc_command nonsense 50");
            run(server, "highcraft addiction hc_command meth 101");
            near(helper, data(player).addiction(DrugType.METH), 42.5f, "addiction after wrong commands");
            // a player without rights may look at their own status, but change nothing
            for (String command : new String[] {"highcraft status", "highcraft reset", "highcraft reset hc_command", "highcraft addiction hc_command meth 1"}) {
                server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), command);
            }
            near(helper, data(player).addiction(DrugType.METH), 42.5f, "addiction after commands without rights");
            run(server, "highcraft reset hc_command");
            near(helper, data(player).addiction(DrugType.METH), 0, "addiction after the reset");
        });
    }

    private static void run(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
    }

    // ---------------- Lab ----------------

    private static void wear(LivingEntity entity, boolean suit) {
        entity.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.GAS_MASK.get()));
        if (!suit) return;
        entity.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.HAZMAT_SUIT.get()));
        entity.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.HAZMAT_PANTS.get()));
        entity.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.HAZMAT_BOOTS.get()));
    }

    @GameTest
    public void fumesAndProtection(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LivingEntity bare = helper.spawn(EntityTypes.ZOMBIE, 2, 2, 2), mask = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 4), suit = helper.spawn(EntityTypes.ZOMBIE, 5, 2, 5);
        for (LivingEntity zombie : new LivingEntity[] {bare, mask, suit}) for (EquipmentSlot slot : EquipmentSlot.values()) zombie.setItemSlot(slot, ItemStack.EMPTY);
        wear(mask, false);
        wear(suit, true);
        BlockPos reactor = helper.absolutePos(new BlockPos(3, 2, 3));
        LabSafety.emitFumes(level, reactor);
        amplifier(helper, bare, ModEffects.TOXIC_FUMES.getDelegate(), 0);
        helper.assertTrue(!mask.hasEffect(ModEffects.TOXIC_FUMES.getDelegate()), "fumes through the gas mask");
        helper.assertTrue(!suit.hasEffect(ModEffects.TOXIC_FUMES.getDelegate()), "fumes through the suit");
        // a mask protects from fumes, only the full suit from an accident
        float health = bare.getHealth();
        ModEffects.TOXIC_FUMES.get().applyEffectTick(level, bare, 0);
        helper.assertTrue(bare.getHealth() < health, "fumes do not hurt");
        helper.assertTrue(mask.hurtServer(level, LabSafety.accidentSource(level), 2), "the mask protects from an accident");
        helper.assertTrue(!suit.hurtServer(level, LabSafety.accidentSource(level), 2), "the suit does not protect from an accident");
        helper.assertTrue(suit.hurtServer(level, level.damageSources().generic(), 2), "the suit protects from everything");
        // the explosion breaks no blocks
        helper.setBlock(3, 3, 4, Blocks.GLASS);
        LabSafety.accident(level, reactor);
        helper.assertBlockPresent(Blocks.GLASS, 3, 3, 4);
        helper.succeed();
    }

    @GameTest
    public void ventilationAndCooling(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(3, 2, 3), pos = helper.absolutePos(rel);
        helper.assertTrue(!LabSafety.isVentilated(level, pos), "ventilated without a fan");
        helper.setBlock(rel.offset(4, 3, 4), ModBlocks.EXHAUST_FAN.get());
        helper.assertTrue(LabSafety.isVentilated(level, pos), "the fan does not count");
        int warm = LabSafety.passiveCooling(level, pos);
        helper.assertValueEqual(warm, 0, "cooling without ice");
        helper.setBlock(rel.north(), Blocks.SNOW_BLOCK);
        helper.assertValueEqual(LabSafety.passiveCooling(level, pos), 1, "cooling with snow");
        helper.setBlock(rel.above(), Blocks.PACKED_ICE);
        helper.assertValueEqual(LabSafety.passiveCooling(level, pos), 2, "cooling with packed ice");
        helper.succeed();
    }
}
