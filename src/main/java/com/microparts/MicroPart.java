package com.microparts;

import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One piece of a microblock: a box inside the block space, measured in sixteenths of a block
 * (0..16 on each axis), drawn with the look of a material.
 *
 * <p>The material is any block state: its textures and tint are used for the matching faces
 * (a stone part looks like stone, grass gets the biome's grass colour). A fluid's block state
 * (see {@link #fluid}) draws with the fluid's own textures and colour, see-through like the
 * fluid itself.</p>
 *
 * <p>Flags: {@link #SOLID} parts block movement; {@link #OUTLINE} parts can be targeted and
 * show an outline. A block whose parts are none of them solid is a <em>soft</em> microblock:
 * nothing collides with it and placing a block or pouring water replaces it, like grass.</p>
 */
public record MicroPart(int x0, int y0, int z0, int x1, int y1, int z1, BlockState material, int flags) {
    /** Blocks movement (has a collision box). */
    public static final int SOLID = 1;
    /** Can be targeted and shows an outline. */
    public static final int OUTLINE = 2;

    public MicroPart {
        if (x0 < 0 || y0 < 0 || z0 < 0 || x1 > 16 || y1 > 16 || z1 > 16 || x0 >= x1 || y0 >= y1 || z0 >= z1) {
            throw new IllegalArgumentException("Bad part box " + x0 + "," + y0 + "," + z0 + " to " + x1 + "," + y1 + "," + z1);
        }
        if (material == null) throw new IllegalArgumentException("Part needs a material");
    }

    /** A solid, targetable part (like a piece of a real block). */
    public static MicroPart box(int x0, int y0, int z0, int x1, int y1, int z1, BlockState material) {
        return new MicroPart(x0, y0, z0, x1, y1, z1, material, SOLID | OUTLINE);
    }

    /** A part of a fluid (a thin line of water, a sheet running down a wall): no collision, not targetable. */
    public static MicroPart fluid(int x0, int y0, int z0, int x1, int y1, int z1, Fluid fluid) {
        return new MicroPart(x0, y0, z0, x1, y1, z1, fluid.defaultFluidState().createLegacyBlock(), 0);
    }

    public MicroPart withFlags(int flags) {
        return new MicroPart(x0, y0, z0, x1, y1, z1, material, flags);
    }

    public boolean solid() { return (flags & SOLID) != 0; }

    public boolean outline() { return (flags & OUTLINE) != 0; }

    /** True if the material is a fluid (drawn with the fluid's textures). */
    public boolean isFluid() { return !material.getFluidState().isEmpty(); }

    /** Share of a full block this part fills, 0..1. */
    public float volume() {
        return (x1 - x0) * (y1 - y0) * (z1 - z0) / 4096f;
    }

    public VoxelShape shape() {
        return Block.box(x0, y0, z0, x1, y1, z1);
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putByteArray("box", new byte[]{(byte) x0, (byte) y0, (byte) z0, (byte) x1, (byte) y1, (byte) z1});
        t.put("material", NbtUtils.writeBlockState(material));
        t.putInt("flags", flags);
        return t;
    }

    /** Null if the saved part is broken. */
    static MicroPart load(CompoundTag t, HolderGetter<Block> blocks) {
        byte[] b = t.getByteArray("box").orElse(null);
        if (b == null || b.length != 6) return null;
        CompoundTag mat = t.getCompoundOrEmpty("material");
        if (!mat.contains("id") && mat.contains("Name")) mat = legacyState(mat);
        BlockState state = NbtUtils.readBlockState(blocks, mat);
        if (state.isAir()) return null; // unknown block: drop the part rather than draw a missing texture
        try {
            return new MicroPart(b[0], b[1], b[2], b[3], b[4], b[5], state, t.getIntOr("flags", 0));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Block states saved before Minecraft 26 used "Name"/"Properties"; now they are "id"/"properties". */
    private static CompoundTag legacyState(CompoundTag old) {
        CompoundTag t = new CompoundTag();
        old.getString("Name").ifPresent(n -> t.putString("id", n));
        old.getCompound("Properties").ifPresent(p -> t.put("properties", p.copy()));
        return t;
    }
}
