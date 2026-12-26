package com.microparts;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The block that holds parts. Its shape, collision and hardness come from its parts; it lets
 * light through and never hides its neighbours' faces. It drops nothing by itself: whoever
 * places parts decides what breaking them gives back.
 */
public class MicroBlock extends BaseEntityBlock {
    public static final MapCodec<MicroBlock> CODEC = simpleCodec(MicroBlock::new);

    public MicroBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MicroBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    private static MicroBlockEntity entity(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof MicroBlockEntity be ? be : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        MicroBlockEntity be = entity(level, pos);
        return be != null ? be.outlineShape() : Shapes.empty();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        MicroBlockEntity be = entity(level, pos);
        return be != null ? be.collisionShape() : Shapes.empty();
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1f;
    }

    /** As hard to break as its hardest part's material. */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        MicroBlockEntity be = entity(level, pos);
        if (be == null || be.parts().isEmpty()) return 1f;
        float slowest = Float.MAX_VALUE;
        for (MicroPart p : be.parts()) {
            if (p.isFluid()) continue;
            slowest = Math.min(slowest, p.material().getDestroyProgress(player, level, pos));
        }
        return slowest == Float.MAX_VALUE ? 1f : slowest;
    }

    /** Temporary microblocks remove themselves when their time is up (see {@link MicroBlocks#set}). */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        MicroBlockEntity be = entity(level, pos);
        if (be == null || be.expiresAt() == 0) return;
        long left = be.expiresAt() - level.getGameTime();
        if (left > 0) level.scheduleTick(pos, this, (int) Math.min(left, Integer.MAX_VALUE));
        else level.setBlock(pos, Blocks.AIR.defaultBlockState(), MicroBlocks.UPDATE_ALL);
    }
}
