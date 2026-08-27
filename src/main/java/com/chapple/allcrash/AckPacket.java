package com.chapple.allcrash;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;
import java.util.concurrent.ScheduledFuture;

public class AckPacket implements CustomPacketPayload {
    public static final Type<AckPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(AllCrash.MOD_ID, "ack"));

    public static final StreamCodec<ByteBuf, AckPacket> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> {
            },
            buf -> new AckPacket()
    );

    public AckPacket() {
    }

    public static void handle(AckPacket packet, IPayloadContext context) {
        // 处理器默认在主线程执行（PayloadRegistrar 会将其包装为 MainThreadPayloadHandler）
        if (context.player() instanceof ServerPlayer player) {
            UUID uuid = player.getUUID();
            ScheduledFuture<?> future = AllCrash.pendingPlayers.remove(uuid);
            if (future != null) {
                future.cancel(false);
                AllCrash.LOGGER.info("Player {} verified successfully.", player.getName().getString());
            }
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
