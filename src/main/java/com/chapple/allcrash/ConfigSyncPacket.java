package com.chapple.allcrash;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

public class ConfigSyncPacket implements CustomPacketPayload {
    public static final Type<ConfigSyncPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AllCrash.MOD_ID, "config_sync"));

    public static final StreamCodec<ByteBuf, ConfigSyncPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()),
            ConfigSyncPacket::crashModList,
            ConfigSyncPacket::new
    );

    private final List<String> crashModList;

    public ConfigSyncPacket(List<String> crashModList) {
        this.crashModList = crashModList;
    }

    public List<String> crashModList() {
        return crashModList;
    }

    public static void handle(ConfigSyncPacket packet, IPayloadContext context) {
        // 处理器默认在主线程执行（PayloadRegistrar 会将其包装为 MainThreadPayloadHandler）
        AllCrash.LOGGER.info("Received ConfigSyncPacket on client side!");

        List<String> serverList = packet.crashModList;
        for (String modId : serverList) {
            if (ModList.get().isLoaded(modId)) {
                throw new RuntimeException("Never gonna give you up, never gonna let you down, Never gonna run around and desert you.(" + modId + " is loaded)");
            }
        }

        AllCrash.LOGGER.info("Client verification passed, sending ack.");
        // 确认
        PacketDistributor.sendToServer(new AckPacket());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
