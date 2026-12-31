package com.copycatsplus.copycats.fabric;

import com.copycatsplus.copycats.Copycats;
import com.copycatsplus.copycats.config.CCConfigs;
import com.copycatsplus.copycats.config.SyncConfigBase;
import com.copycatsplus.copycats.datagen.recipes.fabric.CCCraftingConditions;
import com.copycatsplus.copycats.utility.LogicalSidedProvider;
import net.createmod.catnip.config.ConfigBase;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;

public class CopycatsImpl implements ModInitializer {
    @Override
    public void onInitialize() {
        Copycats.init();
        Copycats.getRegistrate().register();
        CCCreativeTabsImpl.register();

        CCCraftingConditions.register();
        ServerLifecycleEvents.SERVER_STARTING.register(this::serverStarting);
        ServerLifecycleEvents.SERVER_STOPPED.register(this::serverStopped);
        ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> {
            for (ConfigBase config : CCConfigs.CONFIGS.values()) {
                if (config instanceof SyncConfigBase syncConfig) {
                    syncConfig.syncToPlayer(listener.getPlayer());
                }
            }
        });
    }

    private void serverStarting(MinecraftServer server) {
        LogicalSidedProvider.setServer(() -> server);
    }

    private void serverStopped(MinecraftServer server) {
        LogicalSidedProvider.setServer(null);
    }
}