package com.microparts;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Registers the microblock blocks and their block entity. Use {@link MicroBlocks} to place parts. */
public final class Microparts implements ModInitializer {
    public static final String MOD_ID = "microparts";

    /** Microblocks with at least one solid part. */
    public static final MicroBlock MICRO = Registry.register(BuiltInRegistries.BLOCK, id("micro"),
            new MicroBlock(BlockBehaviour.Properties.of().setId(blockKey("micro")).mapColor(MapColor.NONE).strength(1f).sound(BlockSoundSets.STONE)
                    .noOcclusion().dynamicShape().pushReaction(PushReaction.IMMOVEABLE)));

    /** Microblocks with no solid parts: nothing collides with them and placing a block or pouring water replaces them. */
    public static final MicroBlock MICRO_SOFT = Registry.register(BuiltInRegistries.BLOCK, id("micro_soft"),
            new MicroBlock(BlockBehaviour.Properties.of().setId(blockKey("micro_soft")).mapColor(MapColor.NONE).instabreak().noCollision().noOcclusion()
                    .replaceable().dynamicShape().pushReaction(PushReaction.POPPED)));

    public static final BlockEntityType<MicroBlockEntity> MICRO_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("micro"),
            new BlockEntityType<>(MicroBlockEntity::new, java.util.Set.of(MICRO, MICRO_SOFT)));

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    private static ResourceKey<Block> blockKey(String path) {
        return ResourceKey.create(Registries.BLOCK, id(path));
    }

    @Override
    public void onInitialize() {
        // Registration happens when the fields above are first touched; this makes sure that's at startup.
    }
}
