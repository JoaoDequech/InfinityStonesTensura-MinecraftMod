package com.infinitystones.tensura.compat.create.space;

import com.infinitystones.tensura.compat.create.CreateBlocks;
import com.simibubi.create.api.contraption.train.PortalTrackProvider;
import net.createmod.catnip.math.BlockFace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * Create trains through a pair of Fold Rings in different dimensions. A track laid into the ring's opening (onto its veil) is joined by Create
 * to a track just outside the paired ring, at the same spot of the opening, heading the way a walker would leave it
 * (the pair turns travellers by the angle between the two rings, never mirrors them). Only while the portal is open.
 */
public final class FoldRingTrains {
    private FoldRingTrains() {}

    public static void register() {
        PortalTrackProvider.REGISTRY.register(CreateBlocks.FOLD_VEIL.get(), FoldRingTrains::exit);
    }

    /** The formed ring whose opening holds p: down the veil column to the bottom bar, then along it to the controller. */
    @Nullable
    static FoldControllerBlockEntity ringOf(Level l, BlockPos p) {
        int max = 2 * FoldControllerBlockEntity.MAX_SPAN;
        BlockPos b = p.below();
        // past veils and anything laid in the opening (a track) down to the bottom bar or the controller itself
        for (int i = 0; i < max && !l.getBlockState(b).is(CreateBlocks.FOLD_CASING.get()) && !l.getBlockState(b).is(CreateBlocks.FOLD_CONTROLLER.get()); i++) b = b.below();
        for (Direction d : Direction.Plane.HORIZONTAL) for (int i = 0; i < FoldControllerBlockEntity.MAX_SPAN; i++)
            if (l.getBlockEntity(b.relative(d, i)) instanceof FoldControllerBlockEntity f && f.formed() && f.inside(p)) return f;
        return null;
    }

    /** face: the track's block, pointing into the opening. Answer: the track spot outside the paired ring, pointing back in. */
    @Nullable
    static PortalTrackProvider.Exit exit(ServerLevel l, BlockFace face) {
        BlockPos veil = face.getConnectedPos();
        Direction in = face.getFace();
        FoldControllerBlockEntity a = ringOf(l, veil);
        if (a == null || !a.portalOpen() || in.getAxis() != a.facing().getAxis()) return null;
        FoldControllerBlockEntity b = a.pairedRing();
        if (b == null || !b.formed() || !(b.getLevel() instanceof ServerLevel bl)) return null;
        // shortcut: trains only between dimensions. Create keeps one carriage entity per dimension, so a carriage with an
        // end on each side of a same-dimension pair is drawn halfway between them; same-dimension pairs stay walk/item only.
        if (bl == l) return null;
        Direction ra = a.facing().getClockWise(), rb = b.facing().getClockWise();
        BlockPos rel = veil.subtract(a.getBlockPos());
        int u = rel.getX() * ra.getStepX() + rel.getZ() * ra.getStepZ();
        BlockPos veilB = b.getBlockPos().relative(rb, u).above(rel.getY());
        if (!b.inside(veilB)) return null;   // the paired ring is smaller and this spot is outside its opening
        Direction out = in == a.facing() ? b.facing() : b.facing().getOpposite();
        return new PortalTrackProvider.Exit(bl, new BlockFace(veilB.relative(out), out.getOpposite()));
    }

    /** Fills (or clears) the ring's opening with veil blocks: only air is filled, only veils are cleared. */
    static void veil(Level l, BlockPos controller, Direction facing, int span, boolean on) {
        Direction right = facing.getClockWise();
        Block veil = CreateBlocks.FOLD_VEIL.get();
        for (int u = 1 - span; u <= span - 1; u++) for (int v = 1; v < 2 * span; v++) {
            BlockPos p = controller.relative(right, u).above(v);
            if (on && l.getBlockState(p).isAir()) l.setBlock(p, veil.defaultBlockState(), Block.UPDATE_ALL);
            else if (!on && l.getBlockState(p).is(veil)) l.removeBlock(p, false);
        }
    }
}
