package com.microparts.client;

import com.microparts.MicroPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

import java.util.List;

/**
 * How fluid parts meet real fluid and each other, so water made of parts and water blocks read
 * as one body: no faces drawn where water touches the same water, and a water block under a
 * layer of water parts fills right up to it.
 */
public final class MicroFluids {
    private MicroFluids() {}

    @SuppressWarnings("unchecked")
    static List<MicroPart> parts(BlockAndTintGetter view, BlockPos pos) {
        return view.getBlockEntityRenderData(pos) instanceof List<?> l ? (List<MicroPart>) l : List.of();
    }

    private static boolean same(MicroPart p, Fluid fluid) {
        return p.isFluid() && p.material().getFluidState().getType().isSame(fluid);
    }

    /** A part of this fluid covering the whole bottom of the block space at pos. */
    public static boolean fluidOnBottom(BlockAndTintGetter view, BlockPos pos, Fluid fluid) {
        for (MicroPart p : parts(view, pos)) {
            if (same(p, fluid) && p.y0() == 0 && p.x0() == 0 && p.z0() == 0 && p.x1() == 16 && p.z1() == 16) return true;
        }
        return false;
    }

    /**
     * How high (sixteenths) the same fluid stands against one side of a part, in the neighbouring
     * block on that side: a fluid block's surface, or the top of a fluid part there that touches
     * the shared face and spans the part's width. 0 if none.
     */
    static int coverOnSide(BlockAndTintGetter view, BlockPos pos, Direction side, MicroPart part, Fluid fluid) {
        BlockPos n = pos.relative(side);
        FluidState fs = view.getFluidState(n);
        if (!fs.isEmpty() && fs.getType().isSame(fluid)) return Math.round(fs.getHeight(view, n) * 16f);
        int best = 0;
        for (MicroPart q : parts(view, n)) {
            if (!same(q, fluid) || q.y0() > part.y0()) continue;
            boolean touches = switch (side) {
                case NORTH -> q.z1() == 16;
                case SOUTH -> q.z0() == 0;
                case WEST -> q.x1() == 16;
                case EAST -> q.x0() == 0;
                default -> false;
            };
            boolean spans = side.getAxis() == Direction.Axis.X
                    ? q.z0() <= part.z0() && q.z1() >= part.z1()
                    : q.x0() <= part.x0() && q.x1() >= part.x1();
            if (touches && spans) best = Math.max(best, q.y1());
        }
        return best;
    }

    /** The same fluid fills the block above or below (a fluid block, or a part touching the shared face). */
    static boolean coverVertical(BlockAndTintGetter view, BlockPos pos, Direction side, MicroPart part, Fluid fluid) {
        BlockPos n = pos.relative(side);
        FluidState fs = view.getFluidState(n);
        if (!fs.isEmpty() && fs.getType().isSame(fluid)) return true;
        for (MicroPart q : parts(view, n)) {
            if (!same(q, fluid)) continue;
            boolean touches = side == Direction.UP ? q.y0() == 0 : q.y1() == 16;
            if (touches && q.x0() <= part.x0() && q.x1() >= part.x1() && q.z0() <= part.z0() && q.z1() >= part.z1()) return true;
        }
        return false;
    }
}
