package com.microparts.client.mixin;

import com.microparts.client.MicroFluids;
import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A fluid block with a layer of the same fluid made of parts on top of it fills right up to it
 * (as it does under another fluid block) and draws no surface in between.
 */
@Mixin(LiquidBlockRenderer.class)
public abstract class LiquidBlockRendererMixin {
    @Inject(method = "getHeight(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/world/level/material/Fluid;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)F",
            at = @At("HEAD"), cancellable = true)
    private void microparts$fullUnderParts(BlockAndTintGetter view, Fluid fluid, BlockPos pos, BlockState state, FluidState fluidState,
                                          CallbackInfoReturnable<Float> cir) {
        if (!fluidState.isEmpty() && fluidState.getType().isSame(fluid) && MicroFluids.fluidOnBottom(view, pos.above(), fluid)) cir.setReturnValue(1f);
    }

    @Inject(method = "shouldRenderFace", at = @At("HEAD"), cancellable = true)
    private static void microparts$noFaceUnderParts(BlockAndTintGetter view, BlockPos pos, FluidState fluidState, BlockState state,
                                                    Direction side, FluidState neighbor, CallbackInfoReturnable<Boolean> cir) {
        if (side == Direction.UP && !fluidState.isEmpty() && MicroFluids.fluidOnBottom(view, pos.above(), fluidState.getType())) cir.setReturnValue(false);
    }
}
