package com.copycatsplus.copycats.utility;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public interface PacketTypeProvider {
    <T extends CustomPacketPayload> CustomPacketPayload.Type<T> getType();
}