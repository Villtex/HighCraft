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
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.UUID;
import java.util.function.Predicate;

/**
 * Some of our dealers, growers and chemists carry a Glock and defend themselves with it: against what villagers are afraid of and against whoever hurt them.
 * Who has one depends on the UUID, so it stays the same for the whole life of a villager and nothing has to be saved.
 */
public final class ArmedNpcs {
    private static final double RANGE = 20, FLEE = 4;
    private static final int AIM_TICKS = 15;

    private ArmedNpcs() {}

    public static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Villager villager && !(villager instanceof MeetingVillager)) villager.getGoalSelector().addGoal(0, new DefendGoal(villager));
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

    /** A villager with a Glock: draws, aims, shoots, reloads. */
    public static final class Gunman {
        private final Villager villager;
        private int aim;

        /** @param delay ticks more before the first shot */
        public Gunman(Villager villager, int delay) {
            this.villager = villager;
            this.aim = -delay;
        }

        /** To be called every tick: takes the Glock into an empty hand and finishes reloading. False if he holds something else. */
        public boolean ready(ServerLevel level) {
            ItemStack gun = villager.getMainHandItem();
            if (gun.isEmpty()) {                                                            // also after showing goods to a customer
                gun = new ItemStack(ModItems.GLOCK.get());
                gun.set(ModDataComponents.AMMO.get(), GunItem.MAGAZINE);
                villager.setItemSlot(EquipmentSlot.MAINHAND, gun);
            }
            if (!(gun.getItem() instanceof GunItem)) return false;
            gun.inventoryTick(level, villager, EquipmentSlot.MAINHAND);
            return true;
        }

        /** One tick of aiming at somebody. False if he does not see him. */
        public boolean aimAt(ServerLevel level, LivingEntity target, double spread, Predicate<Entity> canHit) {
            if (!villager.getSensing().hasLineOfSight(target)) {
                aim = Math.min(aim, 0);
                return false;
            }
            villager.getLookControl().setLookAt(target, 40, 40);
            ItemStack gun = villager.getMainHandItem();
            if (GunItem.isReloading(gun) || ++aim < AIM_TICKS) return true;
            if (GunItem.ammo(gun) == 0) {
                GunItem.startReload(villager, gun);
                return true;
            }
            aim = -villager.getRandom().nextInt(8);
            Vec3 direction = target.getBoundingBox().getCenter().subtract(villager.getEyePosition()).normalize();
            GunItem.shoot(level, villager, gun, direction, spread, canHit);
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
}
