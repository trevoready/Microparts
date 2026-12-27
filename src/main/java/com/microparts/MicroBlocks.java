package com.microparts;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * The public API: put parts in a block space, read them back, take them away. Server side only
 * (clients get the parts automatically).
 *
 * <pre>{@code
 * // A stone post with a water line running past it, gone again in 10 seconds:
 * MicroBlocks.set(level, pos, List.of(
 *         MicroPart.box(6, 0, 6, 10, 16, 10, Blocks.STONE.defaultBlockState()),
 *         MicroPart.fluid(0, 0, 7, 6, 1, 9, Fluids.WATER)),
 *     Block.UPDATE_ALL, 200);
 * }</pre>
 */
public final class MicroBlocks {
    private MicroBlocks() {}

    static final int UPDATE_ALL = Block.UPDATE_ALL;

    /** True for either microblock block. */
    public static boolean is(BlockState state) {
        return state.getBlock() instanceof MicroBlock;
    }

    /** The parts at a spot (empty if it isn't a microblock). */
    public static List<MicroPart> get(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof MicroBlockEntity be ? be.parts() : List.of();
    }

    /** {@link #set(Level, BlockPos, List, int, int)} with full block updates, staying until removed. */
    public static boolean set(Level level, BlockPos pos, List<MicroPart> parts) {
        return set(level, pos, parts, Block.UPDATE_ALL, 0);
    }

    /**
     * Makes the block space hold exactly these parts, replacing whatever is there (or an existing
     * microblock's parts). No parts removes the microblock. With no solid part it's a soft
     * microblock: no collision, and replaced by placing a block or pouring water.
     *
     * @param flags    block update flags used when the block itself has to change (see {@link Block})
     * @param lifetime ticks until it removes itself (0 = it stays). Calling again resets the time.
     * @return false if there was nothing to do or the spot isn't loaded
     */
    public static boolean set(Level level, BlockPos pos, List<MicroPart> parts, int flags, int lifetime) {
        if (level.isClientSide() || !level.isLoaded(pos)) return false;
        if (parts.isEmpty()) return remove(level, pos, flags);
        boolean solid = false;
        for (MicroPart p : parts) solid |= p.solid();
        MicroBlock block = solid ? Microparts.MICRO : Microparts.MICRO_SOFT;
        if (level.getBlockState(pos).getBlock() != block) {
            if (!level.setBlock(pos, block.defaultBlockState(), flags)) return false;
        }
        if (!(level.getBlockEntity(pos) instanceof MicroBlockEntity be)) return false;
        be.setParts(parts);
        expire(level, pos, be, block, lifetime);
        return true;
    }

    /** Adds one part to whatever parts are there already (making a microblock if needed). */
    public static boolean add(Level level, BlockPos pos, MicroPart part) {
        List<MicroPart> parts = new ArrayList<>(get(level, pos));
        parts.add(part);
        return set(level, pos, parts);
    }

    /** Pushes back a temporary microblock's removal to {@code lifetime} ticks from now. */
    public static void keep(Level level, BlockPos pos, int lifetime) {
        if (level.getBlockEntity(pos) instanceof MicroBlockEntity be) expire(level, pos, be, (MicroBlock) be.getBlockState().getBlock(), lifetime);
    }

    private static void expire(Level level, BlockPos pos, MicroBlockEntity be, MicroBlock block, int lifetime) {
        if (lifetime <= 0) {
            be.setExpiresAt(0);
            return;
        }
        boolean wasTemporary = be.expiresAt() != 0;
        be.setExpiresAt(level.getGameTime() + lifetime);
        // One pending tick does it: when it fires early it waits for the rest of the time.
        if (!wasTemporary || !level.getBlockTicks().hasScheduledTick(pos, block)) level.scheduleTick(pos, block, lifetime);
    }

    /** Removes a microblock (leaves anything else alone). */
    public static boolean remove(Level level, BlockPos pos, int flags) {
        if (!is(level.getBlockState(pos))) return false;
        return level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
    }
}
