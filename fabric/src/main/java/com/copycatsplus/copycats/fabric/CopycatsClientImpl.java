package com.copycatsplus.copycats.fabric;

import com.copycatsplus.copycats.CopycatsClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;

public class CopycatsClientImpl implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        CopycatsClient.init();

        // Register creative tabs on client - they're client-side only
        CCCreativeTabsImpl.register();

        ServerChunkEvents.CHUNK_UNLOAD.register(CopycatsImpl::onChunkUnload);
        ServerWorldEvents.UNLOAD.register(CopycatsImpl::onLevelUnload);
    }
}
