package com.microparts.client;

import com.microparts.Microparts;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.Block;

/** Hooks the microblock model up to both microblock blocks. */
public final class MicropartsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModelLoadingPlugin.register(ctx -> {
            for (Block b : new Block[]{Microparts.MICRO, Microparts.MICRO_SOFT}) {
                ctx.registerBlockStateResolver(b, r -> {
                    MicroModel model = new MicroModel();
                    for (var state : b.getStateDefinition().getPossibleStates()) r.setModel(state, model);
                });
            }
        });
        // Textures can change on a resource reload: forget which sprite each material uses.
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public ResourceLocation getFabricId() {
                return Microparts.id("model_cache");
            }

            @Override
            public void onResourceManagerReload(ResourceManager manager) {
                MicroModel.clearCaches();
            }
        });
    }
}
