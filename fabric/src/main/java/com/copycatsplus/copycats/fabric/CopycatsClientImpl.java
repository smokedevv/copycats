package com.copycatsplus.copycats.fabric;

import com.copycatsplus.copycats.CopycatsClient;
import com.copycatsplus.copycats.config.CCConfigs;
import com.copycatsplus.copycats.config.SyncConfigBase;
import com.copycatsplus.copycats.foundation.copycat.CopycatCatTextures;
import com.copycatsplus.copycats.foundation.copycat.model.kinetic.RendererReloadCache;
import dev.engine_room.flywheel.api.event.ReloadLevelRendererCallback;
import net.createmod.catnip.config.ConfigBase;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

public class CopycatsClientImpl implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        CopycatsClient.init();

        ReloadLevelRendererCallback.EVENT.register(level -> {
            RendererReloadCache.clearAll();
            CopycatCatTextures.clearCache();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            for (ConfigBase config : CCConfigs.CONFIGS.values()) {
                if (config instanceof SyncConfigBase syncConfig) {
                    syncConfig.clearSyncConfig();
                }
            }
            CopycatCatTextures.clearCache();
        });
    }
}
