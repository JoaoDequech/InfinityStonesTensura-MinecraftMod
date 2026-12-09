package com.infinitystones.tensura.compat.create.space;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Fold Casing. Loose it is a plain casing; once a controller forms its ring it turns each casing into a ring piece
 * (bar or corner emitter base) so the ring reads as one machine. Corners are named by where their two neighbours are:
 * P/N = towards +/- the ring's horizontal axis, U/D = up/down.
 */
public class FoldCasingBlock extends Block {
    public enum Part implements StringRepresentable {
        LOOSE, BAR_H, BAR_V, CORNER_PU, CORNER_NU, CORNER_PD, CORNER_ND;
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
        static Part corner(boolean towardsPositive, boolean up) {
            return towardsPositive ? up ? CORNER_PU : CORNER_PD : up ? CORNER_NU : CORNER_ND;
        }
    }

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    /** Horizontal axis the ring runs along (X or Z). */
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

    public FoldCasingBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(PART, Part.LOOSE).setValue(AXIS, Direction.Axis.X));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(PART, AXIS); }
}
