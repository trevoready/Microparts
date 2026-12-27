package com.microparts.client;

import com.microparts.MicroPart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

import java.util.ArrayList;
import java.util.List;

/**
 * How fluid parts meet real fluid and each other, so water made of parts and water blocks read
 * as one body: no faces drawn where water touches the same water (in the same block or the next
 * one), side faces cut down to the part above whatever water stands against them, and a water
 * block under a floor of water parts filling right up to it.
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

    /** Parts of this fluid at pos covering the whole bottom of the block space together. */
    public static boolean fluidOnBottom(BlockAndTintGetter view, BlockPos pos, Fluid fluid) {
        List<MicroPart> floor = new ArrayList<>();
        for (MicroPart p : parts(view, pos)) {
            if (same(p, fluid) && p.y0() == 0) floor.add(p);
        }
        return !floor.isEmpty() && coversArea(floor, 0, 16, 0, 16);
    }

    /** Every sixteenth of the x/z rectangle lies under one of the parts. */
    private static boolean coversArea(List<MicroPart> parts, int x0, int x1, int z0, int z1) {
        for (int x = x0; x < x1; x++) {
            for (int z = z0; z < z1; z++) {
                boolean hit = false;
                for (MicroPart q : parts) {
                    if (q.x0() <= x && x < q.x1() && q.z0() <= z && z < q.z1()) {
                        hit = true;
                        break;
                    }
                }
                if (!hit) return false;
            }
        }
        return true;
    }

    private static boolean onEdge(MicroPart p, Direction d) {
        return switch (d) {
            case DOWN -> p.y0() == 0;
            case UP -> p.y1() == 16;
            case NORTH -> p.z0() == 0;
            case SOUTH -> p.z1() == 16;
            case WEST -> p.x0() == 0;
            case EAST -> p.x1() == 16;
        };
    }

    /**
     * How high (sixteenths) the same fluid stands against a side face of a part, all along its
     * width: from the block next door (a fluid block's surface, or parts touching the shared face)
     * or from parts of the same block touching it. The face only needs drawing above this.
     */
    static int sideCover(BlockAndTintGetter view, BlockPos pos, List<MicroPart> own, MicroPart p, Direction side, Fluid fluid) {
        List<MicroPart> touching = new ArrayList<>();
        if (onEdge(p, side)) {
            BlockPos n = pos.relative(side);
            FluidState fs = view.getFluidState(n);
            if (!fs.isEmpty() && fs.getType().isSame(fluid)) return Math.round(fs.getHeight(view, n) * 16f);
            for (MicroPart q : parts(view, n)) {
                boolean t = switch (side) {
                    case NORTH -> q.z1() == 16;
                    case SOUTH -> q.z0() == 0;
                    case WEST -> q.x1() == 16;
                    case EAST -> q.x0() == 0;
                    default -> false;
                };
                if (t && same(q, fluid) && q.y0() <= p.y0()) touching.add(q);
            }
        } else {
            for (MicroPart q : own) {
                if (q == p) continue;
                boolean t = switch (side) {
                    case NORTH -> q.z1() == p.z0();
                    case SOUTH -> q.z0() == p.z1();
                    case WEST -> q.x1() == p.x0();
                    case EAST -> q.x0() == p.x1();
                    default -> false;
                };
                if (t && same(q, fluid) && q.y0() <= p.y0()) touching.add(q);
            }
        }
        if (touching.isEmpty()) return 0;
        boolean alongX = side.getAxis() == Direction.Axis.Z; // a north or south face runs along x
        int a0 = alongX ? p.x0() : p.z0(), a1 = alongX ? p.x1() : p.z1();
        int lowest = Integer.MAX_VALUE;
        for (int u = a0; u < a1 && lowest > 0; u++) {
            int best = 0;
            for (MicroPart q : touching) {
                int q0 = alongX ? q.x0() : q.z0(), q1 = alongX ? q.x1() : q.z1();
                if (q0 <= u && u < q1) best = Math.max(best, q.y1());
            }
            lowest = Math.min(lowest, best);
        }
        return lowest;
    }

    /** The same fluid fills the whole face above or below a part (the next block, or parts of this one). */
    static boolean verticalCover(BlockAndTintGetter view, BlockPos pos, List<MicroPart> own, MicroPart p, Direction side, Fluid fluid) {
        List<MicroPart> touching = new ArrayList<>();
        if (onEdge(p, side)) {
            BlockPos n = pos.relative(side);
            FluidState fs = view.getFluidState(n);
            if (!fs.isEmpty() && fs.getType().isSame(fluid)) return true;
            for (MicroPart q : parts(view, n)) {
                if (same(q, fluid) && (side == Direction.UP ? q.y0() == 0 : q.y1() == 16)) touching.add(q);
            }
        } else {
            for (MicroPart q : own) {
                if (q != p && same(q, fluid) && (side == Direction.UP ? q.y0() == p.y1() : q.y1() == p.y0())) touching.add(q);
            }
        }
        return !touching.isEmpty() && coversArea(touching, p.x0(), p.x1(), p.z0(), p.z1());
    }
}
