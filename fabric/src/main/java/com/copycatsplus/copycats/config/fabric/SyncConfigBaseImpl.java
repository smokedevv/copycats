package com.copycatsplus.copycats.config.fabric;

import com.copycatsplus.copycats.Copycats;
import com.copycatsplus.copycats.config.SyncConfigBase;
import com.copycatsplus.copycats.network.CCPackets;
import com.copycatsplus.copycats.network.ConfigSyncPacket;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public abstract class SyncConfigBaseImpl extends SyncConfigBase {

    private static SyncConfigBaseImpl instance;
    private static MinecraftServer currentServer;


    public void register() {
        instance = this;
        ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> {
            currentServer = server;
            syncToPlayer(listener.getPlayer());
        });
    }

    public void syncToPlayer(ServerPlayer player) {
        if (player == null) return;
        CCPackets.network().sendToClient(player, new ConfigSyncPacket(getSyncConfig(), type()));
        Copycats.LOGGER.debug("Sync Config: Sending server config to {}", player.getName().getString());
    }

    public static void syncToAllPlayers() {
        if (currentServer == null) {
            Copycats.LOGGER.debug("Sync Config: Config sync skipped due to null server");
            return;
        }
        Copycats.LOGGER.debug("Sync Config: Sending server config to all players on reload");
        CCPackets.network().sendToAllClients(new ConfigSyncPacket(instance.getSyncConfig(), instance.type()));
    }
}
