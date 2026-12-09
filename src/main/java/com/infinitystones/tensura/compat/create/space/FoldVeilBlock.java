package com.infinitystones.tensura.compat.create.space;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Fills the 3x3 opening of a formed Fold Ring. Invisible, no collision, replaceable: players, mobs and items cross
 * the portal exactly as before. It only exists so Create's trains see a portal block where a track points into the
 * ring (see {@link FoldRingTrains}). A veil left behind by a ring broken while unloaded clears itself.
 */
public class FoldVeilBlock extends Block {
    public FoldVeilBlock(Properties p) { super(p); }

    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.INVISIBLE; }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return Shapes.empty(); }
    @Override protected VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return Shapes.empty(); }
    @Override protected boolean canBeReplaced(BlockState s, BlockPlaceContext c) { return true; }
    @Override protected boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) { return true; }
    @Override protected float getShadeBrightness(BlockState s, BlockGetter l, BlockPos p) { return 1F; }

    @Override
    protected void neighborChanged(BlockState s, Level l, BlockPos p, Block b, BlockPos from, boolean moving) {
        if (!l.isClientSide) l.scheduleTick(p, this, 2);
    }

    @Override
    protected void onPlace(BlockState s, Level l, BlockPos p, BlockState old, boolean moving) {
        if (!l.isClientSide) l.scheduleTick(p, this, 20);
    }

    @Override
    protected void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
        if (FoldRingTrains.ringOf(l, p) == null) l.removeBlock(p, false);
    }

    @Override
    protected BlockState updateShape(BlockState s, Direction d, BlockState n, net.minecraft.world.level.LevelAccessor l, BlockPos p, BlockPos np) {
        if (l instanceof ServerLevel sl) sl.scheduleTick(p, this, 2);
        return s;
    }
}
