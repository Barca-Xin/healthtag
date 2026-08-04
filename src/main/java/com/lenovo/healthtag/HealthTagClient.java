package com.lenovo.healthtag;

import com.lenovo.healthtag.client.HealthTagRenderer;
import com.lenovo.healthtag.config.HealthTagConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

public class HealthTagClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        HealthTagConfig.get();
        WorldRenderEvents.AFTER_ENTITIES.register(HealthTagRenderer::render);
    }
}
