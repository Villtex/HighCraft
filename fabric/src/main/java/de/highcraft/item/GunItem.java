package de.highcraft.item;

import de.highcraft.HighCraft;
import de.highcraft.registry.ModDataComponents;
import de.highcraft.registry.ModItems;
import de.highcraft.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The Glock: one shot per right-click, with the switch one per tick as long as the button is held. Hits at once, no projectile.
 * Sneak + right-click switches aiming down the sights on and off. Everything happens on the server; the clients see shots and reloading through the components on the item (GunRenderer).
 */
public class GunItem extends Item {
    public static final int MAGAZINE = 17;
    public static final int RELOAD_TICKS = 32;
    public static final float DAMAGE = 5;
    private static final int SEMI_DELAY = 3;
    /** Spread while aiming, compared to shooting from the hip. */
    private static final double AIMED = 0.25;
    private static final double RANGE = 80;
    public static final ResourceKey<DamageType> GUNSHOT = ResourceKey.create(Registries.DAMAGE_TYPE, HighCraft.id("gunshot"));

    public GunItem(Properties properties) { super(properties); }

    public static int ammo(ItemStack stack) { return stack.getOrDefault(ModDataComponents.AMMO.get(), 0); }
    public static boolean isAutomatic(ItemStack stack) { return stack.has(ModDataComponents.GLOCK_SWITCH.get()); }
    public static boolean isReloading(ItemStack stack) { return stack.has(ModDataComponents.RELOAD_START.get()); }

    public static boolean isAiming(ItemStack stack) { return stack.has(ModDataComponents.AIMING.get()); }

    // ---------------- Shooting ----------------
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (isReloading(stack)) return InteractionResult.FAIL;
        // "using" the item until the button is released: a held button shoots only once without the switch
        player.startUsingItem(hand);
        if (level instanceof ServerLevel server) {
            if (player.isShiftKeyDown()) aim(stack, !isAiming(stack));
            else if (ammo(stack) == 0) reload(player, stack);
            else if (sinceLastShot(level, stack) >= SEMI_DELAY || isAutomatic(stack)) shootWhereLooking(server, player, stack);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int ticksRemaining) {
        if (!(level instanceof ServerLevel server) || !isAutomatic(stack) || isReloading(stack)) return;
        // only goes on with a burst: the click that starts to aim does not shoot
        long time = sinceLastShot(level, stack);
        if (time < 1 || time > SEMI_DELAY) return;
        if (ammo(stack) > 0) shootWhereLooking(server, entity, stack);
        else entity.stopUsingItem();
    }

    private static void aim(ItemStack stack, boolean on) {
        if (on) stack.set(ModDataComponents.AIMING.get(), Unit.INSTANCE);
        else stack.remove(ModDataComponents.AIMING.get());
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) { return APPROXIMATELY_INFINITE_USE_DURATION; }

    /** A clock that was set back (another world, /time) must not block the pistol. */
    private static long sinceLastShot(Level level, ItemStack stack) {
        Long last = stack.get(ModDataComponents.LAST_SHOT.get());
        long time = last == null ? Long.MAX_VALUE : level.getGameTime() - last;
        return time < 0 ? Long.MAX_VALUE : time;
    }

    private static void shootWhereLooking(ServerLevel level, LivingEntity shooter, ItemStack stack) {
        shoot(level, shooter, stack, direction(shooter, stack), 0, e -> true);
    }

    /** Where the next bullet of a player goes: where he looks, with the spread. */
    public static Vec3 direction(LivingEntity shooter, ItemStack stack) {
        double spread = (isAutomatic(stack) ? 0.045 : 0.008) * (isAiming(stack) ? AIMED : 1);
        return scatter(shooter.getLookAngle(), shooter.getRandom(), spread);
    }

    private static Vec3 scatter(Vec3 direction, RandomSource random, double spread) {
        return direction.add(random.nextGaussian() * spread, random.nextGaussian() * spread, random.nextGaussian() * spread).normalize();
    }

    /** One round. canHit: the bullet flies through everything else that lives. */
    public static void shoot(ServerLevel level, LivingEntity shooter, ItemStack stack, Vec3 direction, double spread, Predicate<Entity> canHit) {
        stack.set(ModDataComponents.AMMO.get(), ammo(stack) - 1);
        stack.set(ModDataComponents.LAST_SHOT.get(), level.getGameTime());
        sound(shooter, ModSounds.GLOCK_SHOT.get(), 3f, 0.94f + shooter.getRandom().nextFloat() * 0.12f);

        Vec3 from = shooter.getEyePosition();
        Vec3 look = scatter(direction, shooter.getRandom(), spread);
        Vec3 to = from.add(look.scale(RANGE));
        BlockHitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
        to = block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(shooter, from, to, new AABB(from, to).inflate(1),
                e -> e.isPickable() && !e.isSpectator() && canHit.test(e), from.distanceToSqr(to));
        if (hit != null) {
            hit.getEntity().hurtServer(level, level.damageSources().source(GUNSHOT, shooter), DAMAGE);
        } else if (block.getType() == HitResult.Type.BLOCK) {
            BlockState state = level.getBlockState(block.getBlockPos());
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), to.x, to.y, to.z, 6, 0.03, 0.03, 0.03, 0.05);
            BlockPos pos = block.getBlockPos();
            state.getSoundsAsHolder(level).flatMap(set -> set.value().hitSound()).ifPresent(sound ->
                    level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, sound, SoundSource.BLOCKS, 0.8f, 1.2f));
        }
    }

    // ---------------- Reloading ----------------
    /** Starts to change the magazine; {@link #inventoryTick} finishes it. Aiming goes on afterwards. */
    public static void reload(Player player, ItemStack stack) {
        if (!(stack.getItem() instanceof GunItem) || player.isSpectator() || isReloading(stack) || ammo(stack) == MAGAZINE) return;
        if (!player.hasInfiniteMaterials() && takeRounds(player, 1, true) == 0) {
            sound(player, ModSounds.GLOCK_EMPTY.get(), 0.7f, 1);
            player.sendOverlayMessage(Component.translatable("message.highcraft.no_ammo").withStyle(ChatFormatting.RED));
            return;
        }
        player.stopUsingItem();
        startReload(player, stack);
    }

    public static void startReload(LivingEntity owner, ItemStack stack) {
        stack.set(ModDataComponents.RELOAD_START.get(), owner.level().getGameTime());
        sound(owner, ModSounds.GLOCK_RELOAD.get(), 0.8f, 1);
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
        if (isAiming(stack) && (slot != EquipmentSlot.MAINHAND || owner.isSprinting())) aim(stack, false);
        Long start = stack.get(ModDataComponents.RELOAD_START.get());
        if (start == null) return;
        long time = level.getGameTime() - start;
        boolean inHand = slot == EquipmentSlot.MAINHAND && time >= 0;
        if (inHand && time < RELOAD_TICKS) return;
        stack.remove(ModDataComponents.RELOAD_START.get());
        if (inHand) {
            int missing = MAGAZINE - ammo(stack);
            stack.set(ModDataComponents.AMMO.get(), ammo(stack) + (owner instanceof Player player && !player.hasInfiniteMaterials() ? takeRounds(player, missing, false) : missing));
        }
    }

    private static int takeRounds(Player player, int count, boolean onlyCount) {
        return ContainerHelper.clearOrCountMatchingItems(player.getInventory(), s -> s.is(ModItems.PISTOL_AMMO.get()), count, onlyCount);
    }

    // ---------------- Switch ----------------
    /** In the inventory: right-click with a switch puts it on, right-click with an empty cursor takes it off. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack gun, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess carried) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player)) return false;
        DataComponentType<Unit> on = ModDataComponents.GLOCK_SWITCH.get();
        if (other.is(ModItems.GLOCK_SWITCH.get()) && !gun.has(on)) {
            other.shrink(1);
            gun.set(on, Unit.INSTANCE);
        } else if (other.isEmpty() && gun.has(on)) {
            gun.remove(on);
            carried.set(new ItemStack(ModItems.GLOCK_SWITCH.get()));
        } else {
            return false;
        }
        player.playSound(ModSounds.GLOCK_ATTACH.get(), 0.8f, 1);
        return true;
    }

    // ---------------- Display ----------------
    private static void sound(LivingEntity entity, SoundEvent sound, float volume, float pitch) {
        entity.level().playSound(null, entity.getX(), entity.getEyeY(), entity.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** Every shot changes the components: the hand must not go down for it. */
    @Override
    public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack, ItemStack newStack) { return false; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        boolean auto = isAutomatic(stack);
        tooltip.accept(Component.translatable("tooltip.highcraft.glock.ammo", ammo(stack), MAGAZINE).withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.highcraft.glock." + (auto ? "auto" : "semi")).withStyle(auto ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.highcraft.glock.aim").withStyle(ChatFormatting.DARK_GRAY));
        if (auto) tooltip.accept(Component.translatable("tooltip.highcraft.glock.remove").withStyle(ChatFormatting.DARK_GRAY));
    }
}
