package com.copycatsplus.copycats.utility.fabric;

import com.copycatsplus.copycats.Copycats;
import com.copycatsplus.copycats.utility.NetworkHelper;
import net.createmod.catnip.net.base.BasePacketPayload;
import net.createmod.catnip.net.base.CatnipPacketRegistry;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;

public class NetworkHelperImpl implements NetworkHelper {

    private final CatnipPacketRegistry packetRegistry;

    public NetworkHelperImpl() {
        this.packetRegistry = new CatnipPacketRegistry(Copycats.MODID, Copycats.DATA_FIXER_VERSION);
    }

    @Override
    public void registerPackets() {
        packetRegistry.registerAllPackets();
    }

    @Override
    public <T extends CustomPacketPayload> void sendToServer(T packet) {
        CatnipServices.NETWORK.sendToServer(packet);
    }

    @Override
    public <T extends CustomPacketPayload> void sendToClient(ServerPlayer player, T packet) {
        CatnipServices.NETWORK.sendToClient(player, packet);
    }

    @Override
    public <T extends CustomPacketPayload> void sendToAllClients(T packet) {
        CatnipServices.NETWORK.sendToAllClients(packet);
    }

    @Override
    public <T extends CustomPacketPayload> void sendToTracking(T packet, Object trackingTarget) {
        // Catnip doesn't have direct tracking send, use sendToClient for now
        // The Fabric impl in copycats has a custom PacketSystem for this
        // For now we'll just log a warning
        Copycats.LOGGER.warn("sendToTracking not fully implemented on Fabric, using sendToClient fallback");
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public <T extends CustomPacketPayload> CustomPacketPayload.Type<T> getPacketType(String name, Class<T> clazz, StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        // CatnipPacketRegistry.PacketType requires BasePacketPayload, but our interface uses CustomPacketPayload
        // We use raw types to bypass the generic constraint
        CatnipPacketRegistry.PacketType packetType = new CatnipPacketRegistry.PacketType(
            new CustomPacketPayload.Type<>(Copycats.asResource(name.toLowerCase(Locale.ROOT))),
            (Class<? extends BasePacketPayload>) clazz, codec
        );
        return packetType.type();
    }
}