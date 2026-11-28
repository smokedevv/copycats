package com.copycatsplus.copycats.utility;

import dev.architectury.injectables.annotations.ExpectPlatform;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Consumer;

public interface NetworkHelper {

    /**
     * Register all packets for this mod.
     */
    void registerPackets();

    /**
     * Send a packet to the server.
     */
    <T extends CustomPacketPayload> void sendToServer(T packet);

    /**
     * Send a packet to a specific player.
     */
    <T extends CustomPacketPayload> void sendToClient(ServerPlayer player, T packet);

    /**
     * Send a packet to all players on the server.
     */
    <T extends CustomPacketPayload> void sendToAllClients(T packet);

    /**
     * Send a packet to all players tracking a chunk.
     */
    <T extends CustomPacketPayload> void sendToTracking(T packet, Object trackingTarget);

    /**
     * Get a packet type for registration.
     */
    <T extends CustomPacketPayload> CustomPacketPayload.Type<T> getPacketType(String name, Class<T> clazz, StreamCodec<? super RegistryFriendlyByteBuf, T> codec);
}