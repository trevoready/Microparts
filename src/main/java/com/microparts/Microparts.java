package com.microparts;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Registers the microblock blocks and their block entity. Use {@link MicroBlocks} to place parts. */
public final class Microparts implements ModInitializer {
    public static final String MOD_ID = "microparts";

    /** Microblocks with at least one solid part. */
    public static final MicroBlock MICRO = Registry.register(BuiltInRegistries.BLOCK, id("micro"),
            new MicroBlock(BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(1f).sound(SoundType.STONE)
                    .noOcclusion().dynamicShape().pushReaction(PushReaction.BLOCK)));

    /** Microblocks with no solid parts: nothing collides with them and placing a block or pouring water replaces them. */
    public static final MicroBlock MICRO_SOFT = Registry.register(BuiltInRegistries.BLOCK, id("micro_soft"),
            new MicroBlock(BlockBehaviour.Properties.of().mapColor(MapColor.NONE).instabreak().noCollission().noOcclusion()
                    .replaceable().dynamicShape().pushReaction(PushReaction.DESTROY).sound(SoundType.EMPTY)));

    public static final BlockEntityType<MicroBlockEntity> MICRO_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("micro"),
            BlockEntityType.Builder.of(MicroBlockEntity::new, MICRO, MICRO_SOFT).build(null));

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        // Registration happens when the fields above are first touched; this makes sure that's at startup.
    }
}
