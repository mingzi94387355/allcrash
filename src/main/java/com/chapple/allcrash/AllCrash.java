package com.chapple.allcrash;

import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.slf4j.Logger;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Mod(AllCrash.MOD_ID)
public class AllCrash {
    public static final String MOD_ID = "allcrash";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final String PROTOCOL_VERSION = "1";

    // 待验证玩家管理
    public static final Map<UUID, ScheduledFuture<?>> pendingPlayers = new ConcurrentHashMap<>();
    private static final ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1);
    private static final long TIMEOUT_SECONDS = 5; // 5秒超时

    public AllCrash(IEventBus modEventBus, ModContainer modContainer) {
        // 注册网络包
        modEventBus.addListener(AllCrash::registerPayloads);

        // 客户端本地检查（启动时）
        modEventBus.addListener(this::onLoadComplete);

        // 服务器事件（登录、登出等）
        NeoForge.EVENT_BUS.register(this);

        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private static void registerPayloads(final RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToClient(ConfigSyncPacket.TYPE, ConfigSyncPacket.STREAM_CODEC, ConfigSyncPacket::handle);
        registrar.playToServer(AckPacket.TYPE, AckPacket.STREAM_CODEC, AckPacket::handle);
    }

    // 客户端本地检查（启动时）
    private void onLoadComplete(final FMLLoadCompleteEvent event) {
        if (FMLLoader.getDist() == Dist.CLIENT) {
            List<? extends String> list = Config.CRASH_MOD.get();
            for (String name : list) {
                if (ModList.get().isLoaded(name)) {
                    throw new RuntimeException("Never gonna give you up, never gonna let you down, Never gonna run around and desert you.(" + name + " is loaded)");
                }
            }
            LOGGER.info("client:no crash mod");
        }
    }

    // 玩家登录时：发送配置列表，并开始超时计时
    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            UUID uuid = player.getUUID();

            // 取消之前可能残留的任务
            ScheduledFuture<?> old = pendingPlayers.remove(uuid);
            if (old != null) old.cancel(false);

            // 发送配置包
            List<? extends String> serverList = Config.CRASH_MOD.get();
            ConfigSyncPacket packet = new ConfigSyncPacket(List.copyOf(serverList));
            PacketDistributor.sendToPlayer(player, packet);
            LOGGER.info("allcrash sent crash_mod list to player {}", player.getName().getString());

            // 安排超时任务
            ScheduledFuture<?> future = executor.schedule(() -> {
                if (pendingPlayers.containsKey(uuid)) {
                    // 超时未收到确认，踢出玩家
                    player.connection.disconnect(Component.literal("Verification timed out. Please try again."));
                    pendingPlayers.remove(uuid);
                    LOGGER.warn("Player {} timed out waiting for verification.", player.getName().getString());
                }
            }, TIMEOUT_SECONDS, TimeUnit.SECONDS);
            pendingPlayers.put(uuid, future);
        }
    }

    // 玩家登出时清理等待状态
    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ScheduledFuture<?> future = pendingPlayers.remove(player.getUUID());
            if (future != null) future.cancel(false);
        }
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        LOGGER.info("HELLO from server starting");
    }
}
