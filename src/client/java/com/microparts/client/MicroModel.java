package com.microparts.client;

import com.microparts.MicroPart;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Draws a microblock: every part as a box, each face with the texture and tint its material
 * shows on that side, textures lined up with the world grid so neighbouring parts and blocks
 * match. Faces on the edge of the block space are dropped when a full neighbour hides them.
 * Fluid parts use the fluid's still texture on top and bottom and its flowing texture on the
 * sides, in the fluid's colour, see-through.
 */
public final class MicroModel implements BlockStateModel.UnbakedRoot, BlockStateModel {
    private static final Direction[] DIRS = Direction.values();
    /** Per material: the sprite, layer and tint index of each face (cleared on resource reload). */
    private static final Map<BlockState, Face[]> FACES = new ConcurrentHashMap<>();

    private record Face(Material.Baked material, ChunkSectionLayer layer, int tint) {}

    private Material.Baked particle;

    static void clearCaches() {
        FACES.clear();
    }

    // ------------------------------------------------------------------ unbaked

    @Override
    public void resolveDependencies(ResolvableModel.Resolver resolver) {}

    @Override
    public BlockStateModel bake(BlockState state, ModelBaker baker) {
        if (particle == null) {
            particle = baker.materials().get(new Material(Identifier.withDefaultNamespace("block/stone")), () -> "microparts:micro");
        }
        return this;
    }

    @Override
    public Object visualEqualityGroup(BlockState state) {
        return this;
    }

    // ------------------------------------------------------------------ baked (vanilla side: nothing)

    @Override
    public void collectParts(RandomSource random, List<BlockStateModelPart> output) {}

    @Override
    public Material.Baked particleMaterial() { return particle; }

    @Override
    public int materialFlags() { return BakedQuad.FLAG_TRANSLUCENT | BakedQuad.FLAG_ANIMATED; }

    // ------------------------------------------------------------------ drawing

    @Override
    @SuppressWarnings("unchecked")
    public void emitQuads(QuadEmitter e, BlockAndTintGetter view, BlockPos pos, BlockState state, RandomSource random, Predicate<Direction> cullTest) {
        if (!(view.getBlockEntityRenderData(pos) instanceof List<?> parts) || parts.isEmpty()) return;
        for (Object o : parts) {
            if (o instanceof MicroPart p && !p.material().isAir()) emitPart(view, pos, p, e, (List<MicroPart>) parts);
        }
    }

    private static void emitPart(BlockAndTintGetter view, BlockPos pos, MicroPart p, QuadEmitter e, List<MicroPart> own) {
        float x0 = p.x0() / 16f, y0 = p.y0() / 16f, z0 = p.z0() / 16f;
        float x1 = p.x1() / 16f, y1 = p.y1() / 16f, z1 = p.z1() / 16f;
        BlockState m = p.material();
        FluidState fluid = m.getFluidState();
        Material.Baked still = null, flowing = null;
        int fluidColor = -1;
        ChunkSectionLayer fluidLayer = null;
        Face[] faces = null;
        if (!fluid.isEmpty()) {
            FluidModel fm = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fluid);
            still = fm.stillMaterial();
            flowing = fm.flowingMaterial();
            fluidLayer = fm.layer();
            fluidColor = fm.tintSource() != null ? 0xFF000000 | fm.tintSource().colorInWorld(m, view, pos) : -1;
        } else {
            faces = faces(m);
        }
        for (Direction d : DIRS) {
            float yb = y0; // bottom of the side faces
            if (faces == null) {
                // Water against the same water (next door or in this block): no face, or only the
                // part above the surface of the water standing against it.
                if (d.getAxis().isVertical()) {
                    if (MicroFluids.verticalCover(view, pos, own, p, d, fluid.getType())) continue;
                } else {
                    int cover = MicroFluids.sideCover(view, pos, own, p, d, fluid.getType());
                    if (cover >= p.y1()) continue;
                    yb = Math.max(y0, cover / 16f);
                }
            }
            switch (d) {
                case DOWN -> e.square(d, x0, z0, x1, z1, y0);
                case UP -> e.square(d, x0, 1 - z1, x1, 1 - z0, 1 - y1);
                case NORTH -> e.square(d, 1 - x1, yb, 1 - x0, y1, z0);
                case SOUTH -> e.square(d, x0, yb, x1, y1, 1 - z1);
                case WEST -> e.square(d, z0, yb, z1, y1, x0);
                case EAST -> e.square(d, 1 - z1, yb, 1 - z0, y1, 1 - x1);
            }
            int color;
            Material.Baked material;
            if (faces == null) {
                material = d.getAxis().isVertical() ? still : flowing;
                color = fluidColor;
                e.chunkLayer(fluidLayer);
                e.ambientOcclusion(TriState.FALSE);
            } else {
                Face f = faces[d.ordinal()];
                material = f.material();
                color = f.tint() >= 0 ? tint(m, view, pos, f.tint()) : -1;
                e.chunkLayer(f.layer());
            }
            e.materialBake(material, MutableQuadView.BAKE_LOCK_UV);
            e.color(color, color, color, color);
            e.emit();
        }
    }

    private static int tint(BlockState m, BlockAndTintGetter view, BlockPos pos, int index) {
        BlockTintSource src = Minecraft.getInstance().getBlockColors().getTintSource(m, index);
        return src == null ? -1 : 0xFF000000 | src.colorInWorld(m, view, pos);
    }

    /** What a material shows on each side: the first quad its own model draws there. */
    private static Face[] faces(BlockState m) {
        Face[] cached = FACES.get(m);
        if (cached != null) return cached;
        BlockStateModel model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(m);
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(RandomSource.create(42L), parts);
        Face[] faces = new Face[6];
        for (Direction d : DIRS) {
            BakedQuad q = null;
            for (BlockStateModelPart part : parts) {
                q = first(part.getQuads(d), null);
                if (q == null) q = first(part.getQuads(null), d);
                if (q != null) break;
            }
            faces[d.ordinal()] = q != null
                    ? new Face(new Material.Baked(q.materialInfo().sprite(), false), q.materialInfo().layer(), q.materialInfo().tintIndex())
                    : new Face(model.particleMaterial(), ChunkSectionLayer.SOLID, -1);
        }
        FACES.put(m, faces);
        return faces;
    }

    private static BakedQuad first(List<BakedQuad> quads, Direction facing) {
        for (BakedQuad q : quads) {
            if (facing == null || q.direction() == facing) return q;
        }
        return null;
    }
}
