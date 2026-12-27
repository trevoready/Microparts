package com.microparts.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.microparts.client.MicroFluids;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.core.BlockPos;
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
@Mixin(FluidRenderer.class)
public abstract class LiquidBlockRendererMixin {
    @Inject(method = "getHeight(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/world/level/material/Fluid;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)F",
            at = @At("HEAD"), cancellable = true)
    private void microparts$fullUnderParts(BlockAndTintGetter view, Fluid fluid, BlockPos pos, BlockState state, FluidState fluidState,
                                          CallbackInfoReturnable<Float> cir) {
        if (!fluidState.isEmpty() && fluidState.is(fluid) && MicroFluids.fluidOnBottom(view, pos.above(), fluid)) cir.setReturnValue(1f);
    }

    /** The top face: treat a floor of the same fluid's parts above like the same fluid. */
    @WrapOperation(method = "tesselate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/block/FluidRenderer;isNeighborSameFluid(Lnet/minecraft/world/level/material/FluidState;Lnet/minecraft/world/level/material/FluidState;)Z",
            ordinal = 0))
    private boolean microparts$noFaceUnderParts(FluidState self, FluidState above, Operation<Boolean> original,
                                                BlockAndTintGetter view, BlockPos pos) {
        if (original.call(self, above)) return true;
        return !self.isEmpty() && MicroFluids.fluidOnBottom(view, pos.above(), self.getType());
    }
}
