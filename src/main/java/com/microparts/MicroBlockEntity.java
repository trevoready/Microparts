package com.microparts;

import net.fabricmc.fabric.api.blockview.v2.RenderDataBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/** Holds a microblock's parts: saved with the world, sent to clients, handed to the model to draw. */
public class MicroBlockEntity extends BlockEntity implements RenderDataBlockEntity {
    private List<MicroPart> parts = List.of();
    /** Game time the block removes itself at (0 = it stays). */
    private long expiresAt;
    private VoxelShape collision, outline;

    public MicroBlockEntity(BlockPos pos, BlockState state) {
        super(Microparts.MICRO_ENTITY, pos, state);
    }

    public List<MicroPart> parts() { return parts; }

    public long expiresAt() { return expiresAt; }

    void setExpiresAt(long time) {
        if (expiresAt == time) return;
        expiresAt = time;
        setChanged();
    }

    /** Replaces the parts and sends them to clients. */
    void setParts(List<MicroPart> parts) {
        if (this.parts.equals(parts)) return;
        this.parts = List.copyOf(parts);
        collision = outline = null;
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    VoxelShape collisionShape() {
        if (collision == null) collision = union(true);
        return collision;
    }

    VoxelShape outlineShape() {
        if (outline == null) outline = union(false);
        return outline;
    }

    private VoxelShape union(boolean solid) {
        VoxelShape s = Shapes.empty();
        for (MicroPart p : parts) {
            if (solid ? p.solid() : p.outline()) s = Shapes.or(s, p.shape());
        }
        return s.optimize();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (MicroPart p : parts) list.add(p.save());
        tag.put("parts", list);
        if (expiresAt != 0) tag.putLong("expires", expiresAt);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        var blocks = registries.lookupOrThrow(Registries.BLOCK);
        List<MicroPart> loaded = new ArrayList<>();
        for (Tag t : tag.getList("parts", Tag.TAG_COMPOUND)) {
            MicroPart p = MicroPart.load((CompoundTag) t, blocks);
            if (p != null) loaded.add(p);
        }
        parts = List.copyOf(loaded);
        expiresAt = tag.getLong("expires");
        collision = outline = null;
        // New parts arrived from the server: redraw the block.
        if (level != null && level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    /** The parts, for the model (an immutable list). */
    @Override
    public Object getRenderData() {
        return parts;
    }
}
