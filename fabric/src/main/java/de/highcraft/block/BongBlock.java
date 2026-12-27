package de.highcraft.block;

import de.highcraft.drug.Quality;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

// placeholder until part 2
public class BongBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty WATER = BooleanProperty.create("water");
    public static final EnumProperty<Load> LOAD = EnumProperty.create("load", Load.class);
    public static final IntegerProperty QUALITY = IntegerProperty.create("quality", 0, Quality.MAX);

    public enum Load implements StringRepresentable {
        EMPTY("empty"), CANNABIS("cannabis"), TOBACCO("tobacco"), OPIUM("opium");

        private final String name;

        Load(String name) { this.name = name; }

        @Override
        public String getSerializedName() { return name; }
    }

    public BongBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(WATER, false).setValue(LOAD, Load.EMPTY).setValue(QUALITY, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, WATER, LOAD, QUALITY); }
}
