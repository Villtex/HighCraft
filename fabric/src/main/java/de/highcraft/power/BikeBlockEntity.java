package de.highcraft.power;

import de.highcraft.block.Seat;
import de.highcraft.registry.ModEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Whoever sits on it and holds "forward" pedals. Makes hungry; on meth or cocaine it goes faster. */
public class BikeBlockEntity extends PowerBlockEntity {
    public static final int RATE = 25, HIGH_RATE = 40;
    private static final float EXHAUSTION = 0.02f;

    public BikeBlockEntity(PowerType type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Override
    protected int produce(ServerLevel level) {
        int made = 0;
        for (Seat seat : level.getEntitiesOfClass(Seat.class, new AABB(worldPosition))) {
            if (seat.getFirstPassenger() instanceof ServerPlayer player && player.getLastClientInput().forward()) made = pedal(player);
        }
        setLit(made > 0);
        return made;
    }

    /** One tick of work; 0 if the player is too hungry (as for sprinting). */
    public static int pedal(Player player) {
        if (player.getFoodData().getFoodLevel() <= 6 && !player.hasInfiniteMaterials()) return 0;
        player.causeFoodExhaustion(EXHAUSTION);
        return player.hasEffect(ModEffects.METH_HIGH.getDelegate()) || player.hasEffect(ModEffects.RUSH.getDelegate()) ? HIGH_RATE : RATE;
    }
}
