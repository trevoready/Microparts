package com.microparts.client;

import com.microparts.MicroPart;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandler;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandlerRegistry;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Draws a microblock: every part as a box, each face with the texture and tint its material
 * shows on that side, textures lined up with the world grid so neighbouring parts and blocks
 * match. Faces on the edge of the block space are dropped when a full neighbour hides them.
 * Fluid parts use the fluid's still texture on top and bottom and its flowing texture on the
 * sides, in the fluid's colour, see-through.
 */
public final class MicroModel implements UnbakedModel, BakedModel {
    private static final Direction[] DIRS = Direction.values();
    /** Per material: the sprite and tint index of each face (cleared on resource reload). */
    private static final Map<BlockState, Face[]> FACES = new ConcurrentHashMap<>();
    private static final Map<BlendMode, RenderMaterial> MATERIALS = new ConcurrentHashMap<>();
    private static final Map<BlendMode, RenderMaterial> FLUID_MATERIALS = new ConcurrentHashMap<>();

    private record Face(TextureAtlasSprite sprite, int tint) {}

    private TextureAtlasSprite particle;

    static void clearCaches() {
        FACES.clear();
    }

    // ------------------------------------------------------------------ unbaked

    @Override
    public Collection<ResourceLocation> getDependencies() { return List.of(); }

    @Override
    public void resolveParents(Function<ResourceLocation, UnbakedModel> resolver) {}

    @Override
    public BakedModel bake(ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state) {
        particle = sprites.apply(new Material(TextureAtlas.LOCATION_BLOCKS, ResourceLocation.withDefaultNamespace("block/stone")));
        return this;
    }

    // ------------------------------------------------------------------ baked (vanilla side: nothing)

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) { return List.of(); }

    @Override
    public boolean useAmbientOcclusion() { return true; }

    @Override
    public boolean isGui3d() { return false; }

    @Override
    public boolean usesBlockLight() { return true; }

    @Override
    public boolean isCustomRenderer() { return false; }

    @Override
    public TextureAtlasSprite getParticleIcon() { return particle; }

    @Override
    public ItemTransforms getTransforms() { return ItemTransforms.NO_TRANSFORMS; }

    @Override
    public ItemOverrides getOverrides() { return ItemOverrides.EMPTY; }

    @Override
    public boolean isVanillaAdapter() { return false; }

    // ------------------------------------------------------------------ drawing

    @Override
    public void emitBlockQuads(BlockAndTintGetter view, BlockState state, BlockPos pos, Supplier<RandomSource> random, RenderContext ctx) {
        if (!(view.getBlockEntityRenderData(pos) instanceof List<?> parts) || parts.isEmpty()) return;
        QuadEmitter e = ctx.getEmitter();
        for (Object o : parts) {
            if (o instanceof MicroPart p) emitPart(view, pos, p, e);
        }
    }

    private static void emitPart(BlockAndTintGetter view, BlockPos pos, MicroPart p, QuadEmitter e) {
        float x0 = p.x0() / 16f, y0 = p.y0() / 16f, z0 = p.z0() / 16f;
        float x1 = p.x1() / 16f, y1 = p.y1() / 16f, z1 = p.z1() / 16f;
        BlockState m = p.material();
        FluidState fluid = m.getFluidState();
        TextureAtlasSprite still = null, flowing = null;
        int fluidColor = -1;
        RenderMaterial material;
        Face[] faces = null;
        if (!fluid.isEmpty()) {
            FluidRenderHandler h = FluidRenderHandlerRegistry.INSTANCE.get(fluid.getType());
            if (h == null) return;
            TextureAtlasSprite[] s = h.getFluidSprites(view, pos, fluid);
            still = s[0];
            flowing = s.length > 1 && s[1] != null ? s[1] : s[0];
            fluidColor = 0xFF000000 | h.getFluidColor(view, pos, fluid);
            material = FLUID_MATERIALS.computeIfAbsent(BlendMode.fromRenderLayer(ItemBlockRenderTypes.getRenderLayer(fluid)),
                    b -> renderer().materialFinder().blendMode(b).ambientOcclusion(TriState.FALSE).find());
        } else {
            faces = faces(m);
            material = MATERIALS.computeIfAbsent(BlendMode.fromRenderLayer(ItemBlockRenderTypes.getChunkRenderType(m)),
                    b -> renderer().materialFinder().blendMode(b).find());
        }
        for (Direction d : DIRS) {
            float yb = y0; // bottom of the side faces
            if (faces == null && onEdge(p, d)) {
                // Water against the same water: no face (or only the part above the neighbour's surface).
                if (d.getAxis().isVertical()) {
                    if (MicroFluids.coverVertical(view, pos, d, p, fluid.getType())) continue;
                } else {
                    int cover = MicroFluids.coverOnSide(view, pos, d, p, fluid.getType());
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
            TextureAtlasSprite sprite;
            if (faces == null) {
                sprite = d.getAxis().isVertical() ? still : flowing;
                color = fluidColor;
            } else {
                Face f = faces[d.ordinal()];
                sprite = f.sprite();
                color = f.tint() >= 0 ? 0xFF000000 | Minecraft.getInstance().getBlockColors().getColor(m, view, pos, f.tint()) : -1;
            }
            e.spriteBake(sprite, MutableQuadView.BAKE_LOCK_UV);
            e.color(color, color, color, color);
            e.material(material);
            e.emit();
        }
    }

    /** The face on that side lies on the edge of the block space. */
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

    private static Renderer renderer() {
        return RendererAccess.INSTANCE.getRenderer();
    }

    /** What a material shows on each side: the first quad its own model draws there. */
    private static Face[] faces(BlockState m) {
        Face[] cached = FACES.get(m);
        if (cached != null) return cached;
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(m);
        Face[] faces = new Face[6];
        for (Direction d : DIRS) {
            BakedQuad q = first(model.getQuads(m, d, RandomSource.create(42L)), null);
            if (q == null) q = first(model.getQuads(m, null, RandomSource.create(42L)), d);
            faces[d.ordinal()] = q != null ? new Face(q.getSprite(), q.isTinted() ? q.getTintIndex() : -1)
                    : new Face(model.getParticleIcon(), -1);
        }
        FACES.put(m, faces);
        return faces;
    }

    private static BakedQuad first(List<BakedQuad> quads, Direction facing) {
        for (BakedQuad q : quads) {
            if (facing == null || q.getDirection() == facing) return q;
        }
        return null;
    }
}
