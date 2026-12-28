package de.highcraft.villager;

import de.highcraft.config.HighCraftConfig;
import de.highcraft.item.GunItem;
import de.highcraft.phone.MeetingVillager;
import de.highcraft.registry.ModDataComponents;
import de.highcraft.registry.ModItems;
import de.highcraft.registry.ModVillagers;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Some of our dealers, growers and chemists carry a Glock and defend themselves with it: against what villagers are afraid of and against whoever hurt them.
 * Who has one depends on the UUID, so it stays the same for the whole life of a villager and nothing has to be saved.
 * Pillagers with the tag {@link #GUARD} in a structure (the cartel villa) get one when they are loaded: the game gives every pillager of a new chunk a crossbow.
 */
public final class ArmedNpcs {
    private static final double RANGE = 20, FLEE = 4;
    private static final int AIM_TICKS = 15;
    public static final String GUARD = "highcraft.glock";

    private ArmedNpcs() {}

    public static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Villager villager && !(villager instanceof MeetingVillager)) villager.getGoalSelector().addGoal(0, new DefendGoal(villager));
            if (entity instanceof Pillager guard && guard.entityTags().contains(GUARD)) {
                if (HighCraftConfig.NPC_GLOCK_CHANCE.get() > 0 && !(guard.getMainHandItem().getItem() instanceof GunItem)) guard.setItemSlot(EquipmentSlot.MAINHAND, loaded());
                guard.getGoalSelector().addGoal(3, new GuardGoal(guard));
            }
        });
    }

    public static boolean isArmed(Villager villager) {
        Holder<VillagerProfession> job = villager.getVillagerData().profession();
        return !villager.isBaby() && (job.value() == ModVillagers.DEALER.get() || job.value() == ModVillagers.GROWER.get() || job.value() == ModVillagers.CHEMIST.get())
                && isChosen(villager.getUUID());
    }

    public static boolean isChosen(UUID id) {
        return Math.floorMod(id.hashCode(), 1000) < HighCraftConfig.NPC_GLOCK_CHANCE.get() * 1000;
    }

    private static ItemStack loaded() {
        ItemStack gun = new ItemStack(ModItems.GLOCK.get());
        gun.set(ModDataComponents.AMMO.get(), GunItem.MAGAZINE);
        return gun;
    }

    /** Somebody with a Glock: draws, aims, shoots, reloads. */
    public static final class Gunman {
        private final Mob owner;
        private int aim;

        /** @param delay ticks more before the first shot */
        public Gunman(Mob owner, int delay) {
            this.owner = owner;
            this.aim = -delay;
        }

        /** To be called every tick: takes the Glock into an empty hand and finishes reloading. False if he holds something else. */
        public boolean ready(ServerLevel level) {
            ItemStack gun = owner.getMainHandItem();
            if (gun.isEmpty()) {                                                            // also after showing goods to a customer
                gun = loaded();
                owner.setItemSlot(EquipmentSlot.MAINHAND, gun);
            }
            if (!(gun.getItem() instanceof GunItem)) return false;
            gun.inventoryTick(level, owner, EquipmentSlot.MAINHAND);
            return true;
        }

        /** One tick of aiming at somebody. False if he does not see him. */
        public boolean aimAt(ServerLevel level, LivingEntity target, double spread, Predicate<Entity> canHit) {
            if (!owner.getSensing().hasLineOfSight(target)) {
                aim = Math.min(aim, 0);
                return false;
            }
            owner.getLookControl().setLookAt(target, 40, 40);
            ItemStack gun = owner.getMainHandItem();
            if (GunItem.isReloading(gun) || ++aim < AIM_TICKS) return true;
            if (GunItem.ammo(gun) == 0) {
                GunItem.startReload(owner, gun);
                return true;
            }
            aim = -owner.getRandom().nextInt(8);
            Vec3 direction = target.getBoundingBox().getCenter().subtract(owner.getEyePosition()).normalize();
            GunItem.shoot(level, owner, gun, direction, spread, canHit);
            return true;
        }
    }

    /** Runs next to the brain of the villager and takes no part of him for itself; the brain only is told to stand still while he shoots. */
    private static final class DefendGoal extends Goal {
        private final Villager villager;
        private final Gunman gunman;

        private DefendGoal(Villager villager) {
            this.villager = villager;
            this.gunman = new Gunman(villager, 0);
        }

        @Override
        public boolean canUse() { return villager.getMainHandItem().getItem() instanceof GunItem || isArmed(villager); }

        @Override
        public boolean requiresUpdateEveryTick() { return true; }

        @Override
        public void tick() {
            if (!(villager.level() instanceof ServerLevel level) || villager.isSleeping() || !gunman.ready(level)) return;
            LivingEntity target = target();
            if (target == null || !gunman.aimAt(level, target, 0.03, e -> e == target || e instanceof Enemy)) return;
            Brain<?> brain = villager.getBrain();
            brain.setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(target, true));
            if (villager.distanceToSqr(target) > FLEE * FLEE) {
                brain.eraseMemory(MemoryModuleType.WALK_TARGET);
                villager.getNavigation().stop();
                villager.setYBodyRot(villager.getYHeadRot());
            }
        }

        private @Nullable LivingEntity target() {
            LivingEntity attacker = villager.getLastHurtByMob();
            if (attacker != null && attacker.isAlive() && !(attacker instanceof AbstractVillager) && villager.distanceToSqr(attacker) < RANGE * RANGE
                    && !(attacker instanceof Player player && (player.hasInfiniteMaterials() || player.isSpectator()))) return attacker;
            return villager.getBrain().getMemory(MemoryModuleType.NEAREST_HOSTILE).filter(LivingEntity::isAlive).orElse(null);
        }
    }

    /** The Glock instead of the crossbow: comes closer until he sees his target well, then stands still and shoots. */
    private static final class GuardGoal extends Goal {
        private static final double CLOSE = 14, SPREAD = 0.06;
        private final Pillager guard;
        private final Gunman gunman;

        private GuardGoal(Pillager guard) {
            this.guard = guard;
            this.gunman = new Gunman(guard, 10);
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = guard.getTarget();
            return target != null && target.isAlive() && guard.getMainHandItem().getItem() instanceof GunItem;
        }

        @Override
        public boolean requiresUpdateEveryTick() { return true; }

        @Override
        public void start() { guard.setAggressive(true); }

        @Override
        public void stop() {
            guard.setAggressive(false);
            guard.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity target = guard.getTarget();
            if (target == null || !(guard.level() instanceof ServerLevel level) || !gunman.ready(level)) return;
            boolean near = guard.distanceToSqr(target) < CLOSE * CLOSE;
            if (near && gunman.aimAt(level, target, SPREAD, e -> e == target)) guard.getNavigation().stop();
            else if (guard.tickCount % 10 == 0) guard.getNavigation().moveTo(target, 1);
        }
    }
}
