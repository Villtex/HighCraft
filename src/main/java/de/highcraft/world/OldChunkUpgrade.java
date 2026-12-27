package de.highcraft.world;

import de.highcraft.HighCraft;
import de.highcraft.block.LabDeviceBlock;
import de.highcraft.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;

/**
 * Chunks saved before 1.3.0 (JSON block models) lack two things the GeckoLib models need:
 * <ul>
 *     <li>exhaust fans and fume hoods had no block entity - without one they would be invisible</li>
 *     <li>the grinder was an opaque block, so darkness is stored at its position - the model would be black</li>
 * </ul>
 * Sections without these blocks are skipped with a palette check.
 */
@EventBusSubscriber(modid = HighCraft.MODID)
public final class OldChunkUpgrade {
    private OldChunkUpgrade() {}

    private static boolean affected(BlockState state) {
        return state.getBlock() instanceof LabDeviceBlock || state.is(ModBlocks.GRINDER.get());
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.isNewChunk() || !(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        for (int i = 0; i < chunk.getSectionsCount(); i++) {
            LevelChunkSection section = chunk.getSection(i);
            if (section.hasOnlyAir() || !section.maybeHas(OldChunkUpgrade::affected)) continue;
            int y0 = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                BlockState state = section.getBlockState(x, y, z);
                if (!affected(state)) continue;
                BlockPos pos = new BlockPos(chunk.getPos().getMinBlockX() + x, y0 + y, chunk.getPos().getMinBlockZ() + z);
                if (state.getBlock() instanceof LabDeviceBlock) {
                    chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.IMMEDIATE); // creates a missing one, otherwise does nothing
                } else {
                    level.getChunkSource().getLightEngine().checkBlock(pos);
                }
            }
        }
    }
}
